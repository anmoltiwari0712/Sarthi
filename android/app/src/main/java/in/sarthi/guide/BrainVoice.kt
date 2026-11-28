package `in`.sarthi.guide

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private val speechHttp = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(55, TimeUnit.SECONDS)
    .writeTimeout(25, TimeUnit.SECONDS)
    .callTimeout(60, TimeUnit.SECONDS)
    .build()
private const val BASE = "http://127.0.0.1:8080/v1/voice/"

internal class Recording(
    val language: String,
    private val handsFree: Boolean = false,
    private val quietLimitBytes: Int = 14400,
) {
    val stop = AtomicBoolean(false)
    @Volatile var cancelled = false
    @Volatile var call: Call? = null
    @Volatile var maxPeakSeen = 0
        private set
    fun cancel() { cancelled = true; stop.set(true); call?.cancel() }

    @SuppressLint("MissingPermission")
    fun run(onLevel: (Float) -> Unit, onSend: () -> Unit): String? {
        val minimum = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        require(minimum > 0)
        val source = if (handsFree) MediaRecorder.AudioSource.VOICE_RECOGNITION else MediaRecorder.AudioSource.MIC
        val recorder = AudioRecord(source, 16000, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum, 4096))
        val buffer = ByteArray(640)
        val pcm = ByteArrayOutputStream()
        var hasSignal = false
        val leadIn = ArrayDeque<ByteArray>()
        var voicedFrames = 0
        var sustainFrames = 0
        var quietBytes = 0
        var noiseRms = 80.0
        var speechRms = 0.0
        var speechPeak = 0.0
        var minPostSpeechRms = Double.MAX_VALUE
        var totalRead = 0
        var nextMeter = 0
        try {
            recorder.startRecording()
            while (!stop.get() && totalRead < 640000) {
                val count = recorder.read(buffer,0,minOf(buffer.size,640000-totalRead))
                check(count > 0)
                val samples = java.nio.ByteBuffer.wrap(buffer, 0, count)
                    .order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                var peak = 0
                var energy = 0.0
                val sampleCount = count / 2
                while (samples.hasRemaining()) {
                    val amplitude = samples.get().toInt()
                    peak = maxOf(peak, kotlin.math.abs(amplitude))
                    energy += amplitude.toDouble() * amplitude
                }
                val rms = if (sampleCount > 0) kotlin.math.sqrt(energy / sampleCount) else 0.0
                maxPeakSeen = maxOf(maxPeakSeen, peak)
                totalRead += count
                if (totalRead >= nextMeter) {
                    onLevel(kotlin.math.sqrt(peak / 32768f))
                    nextMeter = totalRead + 1920
                }
                if (handsFree) {
                    val thresholdRms = maxOf(170.0, noiseRms * 2.2, speechRms * 0.18)
                    val thresholdPeak = maxOf(550, (noiseRms * 4.0).toInt(), (speechPeak * 0.10).toInt())
                    val voiced = peak >= thresholdPeak && rms >= thresholdRms
                    if (!hasSignal) {
                        if (!voiced && rms > 1.0) {
                            noiseRms = (noiseRms * 0.88 + rms * 0.12).coerceIn(30.0, 500.0)
                        }
                        leadIn.addLast(buffer.copyOf(count))
                        if (leadIn.size > 10) leadIn.removeFirst()
                        voicedFrames = if (voiced) voicedFrames + 1 else 0
                        if (voicedFrames < 3) continue
                        hasSignal = true
                        speechRms = maxOf(rms, 400.0)
                        speechPeak = maxOf(peak.toDouble(), 1200.0)
                        sustainFrames = 3
                        leadIn.removeLast()
                        for (frame in leadIn) pcm.write(frame)
                    } else {
                        if (rms > 1.0) {
                            minPostSpeechRms = minOf(minPostSpeechRms, rms)
                            if (!voiced) noiseRms = (noiseRms * 0.85 + rms * 0.15).coerceIn(30.0, 500.0)
                        }
                        if (voiced) {
                            speechRms = maxOf(speechRms * 0.992, rms)
                            speechPeak = maxOf(speechPeak * 0.994, peak.toDouble())
                            sustainFrames++
                            if (sustainFrames >= 3) quietBytes = 0 else quietBytes += count
                        } else {
                            speechRms *= 0.992
                            speechPeak *= 0.994
                            sustainFrames = 0
                            quietBytes += count
                        }
                    }
                    if (quietBytes >= quietLimitBytes || pcm.size() >= 192000) break
                } else if (peak >= 100) hasSignal = true
                pcm.write(buffer,0,count)
            }
        } finally {
            if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
            recorder.release()
        }
        check(!cancelled)
        if (!hasSignal) return null
        if (handsFree && maxPeakSeen < 1400) return null
        val rawBytes = pcm.toByteArray()
        val trimBytes = if (handsFree && quietBytes > 5120) minOf(quietBytes - 5120, rawBytes.size - 4800).coerceAtLeast(0) else 0
        val payload = if (trimBytes > 0) rawBytes.copyOfRange(0, rawBytes.size - trimBytes) else rawBytes
        val minLogged = if (minPostSpeechRms == Double.MAX_VALUE) 0 else minPostSpeechRms.toInt()
        Log.i("SarthiVoice", "captured bytes=${payload.size} quietCut=$quietBytes noiseRms=${noiseRms.toInt()} speechRms=${speechRms.toInt()} minRms=$minLogged maxPeak=$maxPeakSeen")
        onSend()
        val request = Request.Builder().url(BASE+"transcribe?language="+language)
            .post(payload.toRequestBody("application/octet-stream".toMediaType())).build()
        val pending = speechHttp.newCall(request)
        call = pending
        if (cancelled) pending.cancel()
        return pending.execute().use {
            if (it.code == 422) return@use ""
            check(it.isSuccessful)
            JSONObject(it.body!!.string()).getString("text")
        }
    }
}

@Composable
internal fun VoiceInput(local: Context, language: String, label: Int = R.string.live_speak, transcript: (String) -> Unit) {
    var active by remember { mutableStateOf<Recording?>(null) }
    var sending by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0f) }
    var feedback by remember { mutableStateOf("") }
    val callback by rememberUpdatedState(transcript)
    val handler = remember { Handler(Looper.getMainLooper()) }
    fun cancel() { active?.cancel(); active = null; sending = false }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, language) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) cancel() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); cancel() }
    }
    fun start() {
        if (active != null) return
        val session = Recording(language)
        active = session; sending = false; feedback = ""; level = 0f
        Thread {
            val result = runCatching {
                session.run(
                    onLevel = { value -> handler.post { if (active === session) level = value } },
                    onSend = { handler.post { if (active === session) sending = true } }
                )
            }
            handler.post {
                if (active === session) {
                    active = null
                    sending = false
                    result.onSuccess { words ->
                        if (!words.isNullOrBlank()) callback(words)
                        else {
                            val emulatorSilence = words == null && android.os.Build.HARDWARE in setOf("ranchu", "goldfish")
                            feedback = local.getString(if (emulatorSilence) R.string.voice_emulator_input else R.string.voice_empty)
                        }
                    }.onFailure { feedback = local.getString(R.string.voice_failed) }
                }
            }
        }.start()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) start() else feedback = local.getString(R.string.voice_permission)
    }
    Button(enabled = !sending, onClick = {
        if (active != null) { active?.stop?.set(true); sending = true }
        else if (local.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }) { Text(local.getString(if (sending) R.string.voice_processing else if (active != null) R.string.voice_finish else label)) }
    if (active != null && !sending) {
        Text(local.getString(R.string.voice_listening))
        LinearProgressIndicator(progress = { level })
    }
    if (feedback.isNotEmpty()) Text(feedback)
}

internal class SpokenReply(private val completed: () -> Unit, private val unavailable: (String) -> Unit) {
    companion object {
        private val cache = object : android.util.LruCache<Triple<String, String, Boolean>, ByteArray>(24) {}
        private val inflight = java.util.Collections.synchronizedSet(mutableSetOf<Triple<String, String, Boolean>>())

        internal fun prefetch(text: String, language: String, slow: Boolean) {
            if (text.isBlank()) return
            val key = Triple(text, language, slow)
            synchronized(cache) { if (cache.get(key) != null) return }
            if (!inflight.add(key)) return
            val body = JSONObject().put("text", text).put("language", language).put("slow", slow).toString()
            speechHttp.newCall(
                Request.Builder().url(BASE + "speak")
                    .post(body.toRequestBody("application/json".toMediaType())).build(),
            ).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    inflight.remove(key)
                }
                override fun onResponse(call: Call, response: Response) {
                    try {
                        val bytes = response.use { if (it.isSuccessful) it.body?.bytes() else null }
                        if (bytes != null) synchronized(cache) { cache.put(key, bytes) }
                    } catch (_: IOException) {
                    } finally {
                        inflight.remove(key)
                    }
                }
            })
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var current: Call? = null
    private var activeToken = 0L
    private var player: MediaPlayer? = null
    fun stop() {
        activeToken++
        current?.cancel(); current = null
        player?.release(); player = null
    }

    private fun startPlayback(data: ByteArray, token: Long, text: String) {
        runCatching {
            val output = MediaPlayer()
            player = output
            output.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
            )
            output.setDataSource(object : MediaDataSource() {
                override fun getSize() = data.size.toLong()
                override fun close() {}
                override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                    if (position < 0 || position >= data.size) return -1
                    val count = minOf(size, data.size - position.toInt())
                    data.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
                    return count
                }
            })
            output.setOnPreparedListener { if (activeToken == token) it.start() }
            output.setOnCompletionListener {
                if (activeToken == token) {
                    Log.i("SarthiLive", "spoken_instruction_completed")
                    stop()
                    completed()
                }
            }
            output.setOnErrorListener { _, _, _ ->
                if (activeToken == token) {
                    stop()
                    unavailable(text)
                }
                true
            }
            output.prepareAsync()
        }.onFailure {
            stop()
            unavailable(text)
        }
    }

    fun play(text: String, language: String, slow: Boolean) {
        stop()
        val token = activeToken
        val key = Triple(text, language, slow)
        val cached = synchronized(cache) { cache.get(key) }
        if (cached != null) {
            startPlayback(cached, token, text)
            return
        }
        val body = JSONObject().put("text",text).put("language",language).put("slow",slow).toString()
        val call = speechHttp.newCall(Request.Builder().url(BASE+"speak")
            .post(body.toRequestBody("application/json".toMediaType())).build())
        current = call
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { if (current === call) unavailable(text) } }
            override fun onResponse(call: Call, response: Response) {
                val data = try { response.use { if (it.isSuccessful) it.body?.bytes() else null } } catch (_: IOException) { null }
                if (data != null) synchronized(cache) { cache.put(key, data) }
                main.post {
                    if (current !== call || activeToken != token) return@post
                    if (data == null) { unavailable(text); return@post }
                    startPlayback(data, token, text)
                }
            }
        })
    }
}
