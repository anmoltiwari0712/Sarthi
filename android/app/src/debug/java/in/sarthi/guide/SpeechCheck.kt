package `in`.sarthi.guide

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log

/** A user-triggered stock phrase per locale. No microphone or personal input is used. */
internal class SpeechCheck(private val context: Context, private val show: (String) -> Unit) {
    private val phrases = mapOf("en-IN" to "Tap the highlighted button.", "hi-IN" to "दिखाए गए बटन पर टैप करें।",
        "ta-IN" to "காட்டப்பட்ட பொத்தானைத் தட்டவும்.")
    private val recognition = mutableMapOf<String, String>()
    private val speech = mutableMapOf<String, String>()
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private var closed = false
    private fun update() {
        if (!closed) show(phrases.keys.joinToString("\n") { "$it · input: ${recognition[it] ?: "checking"} · voice: ${speech[it] ?: "checking"}" })
    }
    private fun voiceResult(tag: String, value: String) {
        main.post {
            if (!closed) {
                speech[tag] = value
                Log.i("SarthiTrial", "tts tag=$tag result=$value")
                update()
            }
        }
    }
    fun run() {
        val offline = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        if (!offline || Build.VERSION.SDK_INT < 33) {
            for (tag in phrases.keys) recognition[tag] = if (offline) "unverified" else "no offline engine"
        } else {
            runCatching {
                val engine = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                recognizer = engine
                for (tag in phrases.keys) {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    engine.checkRecognitionSupport(intent, context.mainExecutor, object : RecognitionSupportCallback {
                        override fun onSupportResult(support: RecognitionSupport) {
                            val lang = tag.substringBefore('-')
                            recognition[tag] = if (support.installedOnDeviceLanguages.any { it.substringBefore('-').equals(lang, true) })
                                "installed" else "no installed match"
                            update()
                        }
                        override fun onError(error: Int) { recognition[tag] = "Android error $error"; update() }
                    })
                }
            }.onFailure { for (tag in phrases.keys) recognition[tag] = "unavailable" }
        }
        update()
        tts = TextToSpeech(context) { result ->
            if (closed) return@TextToSpeech
            val engine = tts
            if (engine == null || result != TextToSpeech.SUCCESS) {
                for (tag in phrases.keys) voiceResult(tag, "no engine")
                return@TextToSpeech
            }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String) = voiceResult(id, "completed")
                @Deprecated("Android TTS callback")
                override fun onError(id: String) = voiceResult(id, "synthesis failed")
            })
            for ((tag, phrase) in phrases) {
                val voice = engine.voices.orEmpty().firstOrNull {
                    it.locale.language == tag.substringBefore('-') && !it.isNetworkConnectionRequired &&
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
                }
                if (voice == null || engine.setVoice(voice) != TextToSpeech.SUCCESS) voiceResult(tag, "no installed voice")
                else if (engine.speak(phrase, TextToSpeech.QUEUE_ADD, null, tag) != TextToSpeech.SUCCESS)
                    voiceResult(tag, "synthesis failed")
            }
        }
    }
    fun close() {
        closed = true
        recognizer?.destroy(); tts?.stop(); tts?.shutdown()
    }
}
