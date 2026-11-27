package `in`.sarthi.guide

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.*
import android.speech.*
import android.util.Log

/** Started only by the visible, consented trial activity. Sampling requires a panel tap. */
class TrialMic : Service(), RecognitionListener {
    companion object { internal var current: TrialMic? = null; private set }
    private var recognizer: SpeechRecognizer? = null
    private var output: ((String) -> Unit)? = null
    @Volatile private var running = false
    @Volatile private var busy = false
    internal val listening get() = busy
    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("trial", "Sarthi device trial", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0, Intent(this, TrialMic::class.java).setAction("stop"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val note = Notification.Builder(this, "trial").setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Sarthi device trial").setContentText("Microphone test available on request.")
            .addAction(Notification.Action.Builder(null, "Stop trial", stop).build()).build()
        startForeground(19, note)
        current = this
        running = true
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop" || TrialService.current?.active != true) {
            TrialService.current?.finishTrial()
            stopSelf()
        }
        return START_NOT_STICKY
    }
    fun listen(language: String, report: (String) -> Unit) {
        if (busy || !running) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            report("Microphone permission is off."); return
        }
        busy = true
        output = report
        if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            runCatching {
                recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this).also {
                    it.setRecognitionListener(this)
                    it.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language))
                }
                report("Listening…")
            }.onFailure { complete("Offline recognition could not start.") }
        } else {
            report("Checking microphone for one second…")
            Thread {
                val count = runCatching { measureInput() }.getOrDefault(0)
                Handler(mainLooper).post {
                    if (running) {
                        Log.i("SarthiTrial", "mic_samples=$count offline_recognizer=false")
                        complete(if (count > 0) "Microphone works · no offline recognizer." else "Microphone input unavailable.")
                    }
                }
            }.start()
        }
    }
    @android.annotation.SuppressLint("MissingPermission")
    private fun measureInput(): Int {
        val rate = 16000
        val frame = ShortArray(1024)
        val buffer = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (buffer <= 0) return 0
        val record = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(buffer, frame.size * 2))
        try {
            if (!running || record.state != AudioRecord.STATE_INITIALIZED) return 0
            record.startRecording()
            val deadline = SystemClock.elapsedRealtime() + 1200
            var samples = 0
            while (running && SystemClock.elapsedRealtime() < deadline) {
                val read = record.read(frame, 0, frame.size, AudioRecord.READ_NON_BLOCKING)
                if (read < 0) break
                samples += read
                SystemClock.sleep(20)
            }
            return samples
        } finally {
            frame.fill(0)
            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop()
            record.release()
        }
    }
    private fun complete(message: String) {
        recognizer?.destroy()
        recognizer = null
        busy = false
        output?.invoke(message)
        output = null
    }
    override fun onResults(results: Bundle) {
        val heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        complete(if (heard.isNullOrBlank()) "No speech recognized." else "Heard: " + heard.take(70))
    }
    override fun onError(error: Int) = complete("Offline recognition unavailable (Android $error).")
    override fun onReadyForSpeech(params: Bundle?) { output?.invoke("Listening…") }
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() { output?.invoke("Checking speech…") }
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
    override fun onDestroy() {
        running = false
        output = null
        recognizer?.destroy()
        current = null
        super.onDestroy()
    }
}
