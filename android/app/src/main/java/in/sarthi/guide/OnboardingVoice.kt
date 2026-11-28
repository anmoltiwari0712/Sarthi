package `in`.sarthi.guide

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

internal enum class VoiceOrbPhase {
    IDLE,
    SPEAKING,
    LISTENING,
    PROCESSING,
}

internal enum class VoiceStepIntent {
    REPEAT,
    SLOWER,
    SKIP,
    DONE,
}

internal fun detectVoiceIntent(raw: String): VoiceStepIntent? {
    val lower = raw.lowercase(Locale.ROOT).trim()
    if (lower.isEmpty()) return null
    if (Regex("\\b(repeat|pardon|say again|say that again|once more|one more time|what did you say|come again|didn't hear|did not hear|didn't catch|did not catch|hear again|tell me again)\\b|फिर से|फिर्से|दोबारा|दुबारा|एक बार और|एक बार फिर|क्या कहा|सुनाई नहीं|दोहरा|रिपीट|phir se|dobara|dubara|ek baar|மீண்டும்|திரும்ப|மறுபடியும்|கேட்கவில்லை").containsMatchIn(lower)) {
        return VoiceStepIntent.REPEAT
    }
    if (Regex("\\b(slower|slow down|too fast|speak slow|talk slow)\\b|धीरे|धिरे|धीमे|आराम से|dhire|dheere|மெதுவாக").containsMatchIn(lower)) {
        return VoiceStepIntent.SLOWER
    }
    if (Regex("\\b(skip|next|pass|move on|leave it|prefer not|don't want to|do not want to|never mind|forget it)\\b|छोड़|छोड|आगे बढ़|आगे चलो|अगला|स्किप|नहीं बताना|रहने दो|chhodo|chodo|தவிர்|தவிர்க்கவும்|அடுத்தது|வேண்டாம்").containsMatchIn(lower)) {
        return VoiceStepIntent.SKIP
    }
    if (Regex("\\b(all done|i'm done|im done|done|that's all|thats all|that's it|thats it|finished|finish|get started|let's start|lets start|start now|nothing else|no more)\\b|हो गया|बस इतना|पूरा|शुरू कर|सब हो गया|तैयार|ho gaya|shuru|முடிந்தது|போதும்|தொடங்கலாம்").containsMatchIn(lower)) {
        return VoiceStepIntent.DONE
    }
    return VoiceSimilarityMatrix.bestMatch(raw, VoiceSimilarityMatrix.intentMatrix, minThreshold = 0.78)
}

internal fun parseSpokenLanguage(raw: String): String? {
    val lower = raw.lowercase(Locale.ROOT)
    val exact = when {
        Regex("\\benglish\\b|\\benglis\\b|\\binglish\\b|इंग्लिश|अंग्रेजी|अंग्रेज़ी|ஆங்கிலம்").containsMatchIn(lower) -> "en"
        Regex("\\bhindi\\b|\\bhindee\\b|\\bindie\\b|हिन्दी|हिंदी|हिनदी|इंदी|இந்தி").containsMatchIn(lower) -> "hi"
        Regex("\\btamil\\b|\\btamizh\\b|தமிழ்|तमिल|थामिल").containsMatchIn(lower) -> "ta"
        else -> null
    }
    return exact ?: VoiceSimilarityMatrix.bestMatch(raw, VoiceSimilarityMatrix.languageMatrix, minThreshold = 0.74)
}

internal fun parseSpokenName(raw: String): String {
    var cleaned = raw.trim()
    val prefixes = listOf(
        Regex("^(hi|hello|namaste|hey|well|actually|sure|okay|ok|जी|हाँ|हां)[,\\s]+", RegexOption.IGNORE_CASE),
        Regex("^(i'm setting it up for|setting it up for|this phone is for|my name is|his name is|her name is|their name is|you can call me|they call me|people call me|call me|this is for|this is|name is|i am|i'm|it is|it's|for my|for|mera naam|mera name|naam hai|main)\\s+", RegexOption.IGNORE_CASE),
        Regex("^(मेरा नाम|मेरा|मैं|यह फ़ोन|इनका नाम|उनका नाम|नाम)\\s+"),
        Regex("^(என் பெயர்|நான்|அவர் பெயர்)\\s+"),
    )
    var changed = true
    while (changed) {
        changed = false
        for (prefix in prefixes) {
            val next = prefix.replaceFirst(cleaned, "").trim()
            if (next != cleaned) {
                cleaned = next
                changed = true
            }
        }
    }
    cleaned = cleaned.replace(Regex("[.!?।,]+$"), "").trim()
    cleaned = cleaned.replace(Regex("\\s+(है|हूँ|हूं|हू|बोलते हैं|कहते हैं|hai|hu|hoon)$", RegexOption.IGNORE_CASE), "").trim()
    if (cleaned.isEmpty()) return ""
    return cleaned.split(Regex("\\s+")).joinToString(" ") { word ->
        word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString() }
    }.take(40)
}

private val nonNameWords = setOf(
    "yes", "no", "yeah", "yep", "nope", "ok", "okay", "sure", "fine", "good", "great",
    "hello", "hi", "hey", "namaste", "thanks", "thank you", "nothing", "nobody", "none",
    "someone", "anyone", "idk", "test", "testing", "mic", "microphone", "audio", "sarthi",
    "english", "hindi", "tamil", "whatsapp", "youtube", "settings", "camera", "clock",
    "phone", "please", "sorry", "what", "why", "how", "when", "where", "who", "help",
    "blue", "red", "green", "today", "tomorrow", "yesterday",
    "हाँ", "हां", "हा", "नहीं", "नहि", "ठीक", "ठीक है", "टीक है", "नमस्ते", "क्या", "कैसे", "कुछ नहीं",
    "ஆம்", "இல்லை", "சரி", "வணக்கம்",
)

internal fun isPlausibleSpokenName(raw: String, extracted: String): Boolean {
    if (extracted.isBlank()) return false
    if (detectVoiceIntent(raw) != null) return false
    if (extracted.none { it.isLetter() }) return false
    val words = extracted.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty() || words.size > 4) return false
    val extLower = extracted.lowercase(Locale.ROOT)
    if (extLower in nonNameWords) return false
    if (Regex("^(what|how|why|when|where|who|can|could|would|should|will|do|does|did|is|are|open|increase|change|tell|help|please|i don't|i do not|i want|not sure)\\b|^(क्या|कैसे|क्यों|कब|कहाँ|बताओ|खोलो|मुझे नहीं पता)").containsMatchIn(extLower)) {
        return false
    }
    return true
}

private val onesWords = mapOf(
    "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
    "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
    "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
    "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
)

private val tensWords = mapOf(
    "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
    "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
)

private val hindiAgeWords = mapOf(
    "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पाँच" to 5, "पांच" to 5,
    "छह" to 6, "छे" to 6, "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10,
    "ग्यारह" to 11, "बारह" to 12, "तेरह" to 13, "चौदह" to 14, "पंद्रह" to 15,
    "सोलह" to 16, "सत्रह" to 17, "अठारह" to 18, "उन्नीस" to 19,
    "बीस" to 20, "भीस" to 20, "bees" to 20,
    "इक्कीस" to 21, "बाईस" to 22, "तेईस" to 23, "चौबीस" to 24, "पच्चीस" to 25, "pachees" to 25,
    "छब्बीस" to 26, "सत्ताईस" to 27, "अट्ठाईस" to 28, "उनतीस" to 29,
    "तीस" to 30, "tees" to 30,
    "इकतीस" to 31, "बत्तीस" to 32, "तैंतीस" to 33, "चौंतीस" to 34, "पैंतीस" to 35, "paintees" to 35,
    "छत्तीस" to 36, "सैंतीस" to 37, "अड़तीस" to 38, "उनतालीस" to 39,
    "चालीस" to 40, "chalis" to 40,
    "इकतालीस" to 41, "बयालीस" to 42, "तैंतालीस" to 43, "चवालीस" to 44, "पैंतालीस" to 45,
    "छियालीस" to 46, "सैंतालीस" to 47, "अड़तालीस" to 48, "उनचास" to 49,
    "पचास" to 50, "pachas" to 50,
    "इक्यावन" to 51, "बावन" to 52, "तिरपन" to 53, "चौवन" to 54, "पचपन" to 55, "pachpan" to 55,
    "छप्पन" to 56, "सत्तावन" to 57, "अट्ठावन" to 58, "उनसठ" to 59,
    "साठ" to 60, "साट" to 60, "साथ" to 60, "saath" to 60,
    "इकसठ" to 61, "बासठ" to 62, "तिरसठ" to 63, "चौंसठ" to 64,
    "पैंसठ" to 65, "पन्सेट" to 65, "पैंसेट" to 65, "बआन्सेट" to 65, "painsath" to 65,
    "छियासठ" to 66, "सड़सठ" to 67, "अड़सठ" to 68, "अडसठ" to 68, "उनहत्तर" to 69,
    "सत्तर" to 70, "sattar" to 70,
    "इकहत्तर" to 71, "बहत्तर" to 72, "तिहत्तर" to 73, "चौहत्तर" to 74, "पचहत्तर" to 75,
    "छिहत्तर" to 76, "सतहत्तर" to 77, "अठहत्तर" to 78, "उनासी" to 79,
    "अस्सी" to 80, "assi" to 80,
    "इक्यासी" to 81, "बयासी" to 82, "तिरासी" to 83, "चौरासी" to 84, "पचासी" to 85,
    "छियासी" to 86, "सत्तासी" to 87, "अट्ठासी" to 88, "नवासी" to 89,
    "नब्बे" to 90, "nabbe" to 90,
    "इक्यानबे" to 91, "बानवे" to 92, "तिरानवे" to 93, "चौरानवे" to 94, "पचानवे" to 95,
    "छियानवे" to 96, "सत्तानवे" to 97, "अट्ठानवे" to 98, "निन्यानवे" to 99,
    "सौ" to 100, "sau" to 100,
)

private fun normalizeDigits(raw: String): String = raw.map { ch ->
    if (ch in '\u0966'..'\u096F') ('0' + (ch - '\u0966')) else ch
}.joinToString("")

internal fun parseSpokenAge(raw: String): String? {
    val normalized = normalizeDigits(raw)
    val digitMatch = Regex("\\b(\\d{1,3})\\b").find(normalized)
    if (digitMatch != null) {
        val value = digitMatch.groupValues[1].toIntOrNull()
        if (value != null && value in 1..120) return value.toString()
    }
    val cleanWords = normalized.lowercase(Locale.ROOT).replace(Regex("[.,!?।]+"), " ")
        .split(Regex("\\s+")).filter { it.isNotBlank() }
    for (word in cleanWords) {
        val hiVal = hindiAgeWords[word]
        if (hiVal != null && hiVal in 1..120) return hiVal.toString()
    }
    val tokens = normalized.lowercase(Locale.ROOT).split(Regex("[^a-z]+")).filter { it.isNotBlank() }
    if ("hundred" in tokens) return "100"
    for (i in tokens.indices) {
        val ten = tensWords[tokens[i]]
        if (ten != null) {
            val one = tokens.getOrNull(i + 1)?.let { onesWords[it] }?.takeIf { it in 1..9 } ?: 0
            val combined = ten + one
            if (combined in 1..120) return combined.toString()
        }
        val single = onesWords[tokens[i]]
        if (single != null && single in 1..19) return single.toString()
    }
    return VoiceSimilarityMatrix.bestMatch(normalized, VoiceSimilarityMatrix.ageWordsMatrix, minThreshold = 0.78)
}

internal data class ParsedPreferences(
    val toggledFavorites: Set<String>,
    val speechPace: String?,
)

internal fun parseSpokenFavoritesAndPace(raw: String): ParsedPreferences {
    val lower = raw.lowercase(Locale.ROOT)
    val matched = mutableSetOf<String>()
    if (Regex("call|phone|contact|dial|कॉल|काल|कौल|कोल|कुल|अर्खाल|संपर्क|फ़ोन|फोन|அழை").containsMatchIn(lower)) matched += "calls"
    if (Regex("message|whatsapp|chat|sms|text|texting|संदेश|मैसेज|व्हाट्स|वाट्स|वॉट्स|செய்தி|வாட்ஸ்அப்").containsMatchIn(lower)) matched += "messages"
    if (Regex("setting|font|display|bigger|text size|brightness|volume|सेटिंग|फ़ॉन्ट|फॉन्ट|फोंट|फांट|फवंट|अक्षर|அமைப்பு|எழுத்து").containsMatchIn(lower)) matched += "settings"
    if (Regex("clock|alarm|timer|time|घड़ी|घडी|अलार्म|अलाआम|टाइमर|கடிகாரம்|அலாரம்").containsMatchIn(lower)) matched += "clock"
    if (Regex("camera|photo|picture|gallery|selfie|कैमरा|केमरा|फ़ोटो|फोटो|तस्वीर|கேமரா|புகைப்பட").containsMatchIn(lower)) matched += "camera"
    if (Regex("youtube|video|watch|music|song|movie|reel|यूट्यूब|युट्युब|वीडियो|गाना|गाने|காணொளி|யூடியூப்").containsMatchIn(lower)) matched += "youtube"

    matched += VoiceSimilarityMatrix.matchedKeys(raw, VoiceSimilarityMatrix.favoritesMatrix, minThreshold = 0.76)

    val pace = when {
        Regex("slow|slower|clear|clearer|gentle|धीरे|धिरे|धीमे|आराम से|dhire|dheere|மெதுவாக").containsMatchIn(lower) -> "slow"
        Regex("normal|regular|standard|fast|faster|सामान्य|तेज़|तेज|இயல்பு").containsMatchIn(lower) -> "normal"
        else -> VoiceSimilarityMatrix.bestMatch(raw, VoiceSimilarityMatrix.paceMatrix, minThreshold = 0.78)
    }
    return ParsedPreferences(matched, pace)
}

internal class OnboardingVoiceController(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var utteranceId = 0L
    private var activeUtteranceId = 0L
    private var pendingAfterSpeech: (() -> Unit)? = null
    private var activeRecording: Recording? = null
    private var activeListenLang: String = "en"
    private var activeOnTranscript: ((String) -> Unit)? = null
    private var consecutiveEmptyCount = 0
    private var disposed = false

    var phase by mutableStateOf(VoiceOrbPhase.IDLE)
        private set
    var micLevel by mutableFloatStateOf(0f)
        private set
    var feedback by mutableStateOf("")
        private set
    var heardText by mutableStateOf("")
        private set
    var pausedByUser by mutableStateOf(false)
        private set

    private val speaker = SpokenReply(
        completed = {
            finishUtterance(activeUtteranceId)
        },
        unavailable = { text ->
            if (!disposed) speakOfflineFallback(text, activeUtteranceId)
        },
    )

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (!disposed && status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) = finished(id)
                    @Deprecated("Android callback")
                    override fun onError(id: String?) = finished(id)
                    private fun finished(id: String?) {
                        main.post {
                            val parsed = id?.toLongOrNull() ?: return@post
                            finishUtterance(parsed)
                        }
                    }
                })
            }
        }
    }

    private var currentTag = "en-IN"
    private var currentSlow = false

    private fun finishUtterance(expectedId: Long) {
        if (disposed || expectedId != utteranceId) return
        val next = pendingAfterSpeech
        pendingAfterSpeech = null
        if (phase == VoiceOrbPhase.SPEAKING) phase = VoiceOrbPhase.IDLE
        if (next != null) {
            main.postDelayed({
                if (!disposed && expectedId == utteranceId) {
                    next()
                }
            }, 120L)
        }
    }

    fun prefetch(text: String, languageCode: String, slow: Boolean) {
        if (!disposed && text.isNotBlank()) {
            SpokenReply.prefetch(text, "$languageCode-IN", slow)
        }
    }

    private fun startUtterance(
        prompt: String,
        languageCode: String,
        slow: Boolean,
        afterSpeech: (() -> Unit)?,
    ) {
        currentTag = "$languageCode-IN"
        currentSlow = slow
        utteranceId++
        val expectedId = utteranceId
        activeUtteranceId = expectedId
        pendingAfterSpeech = afterSpeech
        phase = VoiceOrbPhase.SPEAKING
        speaker.play(prompt, currentTag, slow)
    }

    fun speak(prompt: String, languageCode: String, slow: Boolean) {
        if (disposed || prompt.isBlank()) return
        stopRecording()
        stopSpeaking()
        feedback = ""
        startUtterance(prompt, languageCode, slow, afterSpeech = null)
    }

    fun speakAndListen(
        prompt: String,
        languageCode: String,
        slow: Boolean,
        autoListen: Boolean = true,
        feedbackHint: String = "",
        onTranscript: (String) -> Unit,
    ) {
        if (disposed || prompt.isBlank()) return
        stopRecording()
        stopSpeaking()
        pausedByUser = false
        feedback = feedbackHint
        activeListenLang = languageCode
        activeOnTranscript = onTranscript
        startUtterance(prompt, languageCode, slow) {
            if (autoListen && !pausedByUser) {
                startListening(languageCode, onTranscript)
            }
        }
    }

    fun speakThen(
        prompt: String,
        languageCode: String,
        slow: Boolean,
        onAfterSpeech: () -> Unit,
    ) {
        if (disposed) return
        if (prompt.isBlank()) {
            onAfterSpeech()
            return
        }
        stopRecording()
        stopSpeaking()
        pausedByUser = false
        feedback = ""
        startUtterance(prompt, languageCode, slow, afterSpeech = onAfterSpeech)
    }

    private fun speakOfflineFallback(text: String, expectedId: Long) {
        if (disposed || expectedId != utteranceId) return
        val engine = tts
        val locale = Locale.forLanguageTag(currentTag)
        val selected = if (ttsReady) {
            engine?.voices
                ?.filter { !it.isNetworkConnectionRequired && it.locale.language == locale.language }
                ?.maxByOrNull { it.quality }
        } else null
        if (selected != null && engine != null) {
            engine.setVoice(selected)
            engine.setSpeechRate(if (currentSlow) 0.72f else 0.9f)
            if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, expectedId.toString()) == TextToSpeech.SUCCESS) {
                return
            }
        }
        finishUtterance(expectedId)
    }

    private fun localizedContext(languageCode: String): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale.forLanguageTag(languageCode))
        return context.createConfigurationContext(config)
    }

    fun startListening(languageCode: String, onTranscript: (String) -> Unit) {
        if (disposed) return
        activeListenLang = languageCode
        activeOnTranscript = onTranscript
        val localized = localizedContext(languageCode)
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pausedByUser = true
            phase = VoiceOrbPhase.IDLE
            feedback = localized.getString(R.string.voice_permission)
            return
        }
        stopSpeaking()
        stopRecording()
        pausedByUser = false
        micLevel = 0f
        val session = Recording("$languageCode-IN", handsFree = true, quietLimitBytes = 14400)
        activeRecording = session
        phase = VoiceOrbPhase.LISTENING
        Thread {
            val result = runCatching {
                session.run(
                    onLevel = { value -> main.post { if (activeRecording === session && !disposed) micLevel = value } },
                    onSend = { main.post { if (activeRecording === session && !disposed) phase = VoiceOrbPhase.PROCESSING } },
                )
            }
            main.post {
                if (activeRecording === session) {
                    activeRecording = null
                    micLevel = 0f
                    if (!disposed && !session.cancelled) {
                        phase = VoiceOrbPhase.IDLE
                        val currentLocalized = localizedContext(languageCode)
                        result.onSuccess { words ->
                            when {
                                !words.isNullOrBlank() -> {
                                    consecutiveEmptyCount = 0
                                    heardText = words
                                    feedback = ""
                                    onTranscript(words)
                                }
                                words != null -> {
                                    consecutiveEmptyCount++
                                    if (consecutiveEmptyCount == 1) {
                                        val msg = currentLocalized.getString(R.string.speak_did_not_catch)
                                        speakAndListen(
                                            prompt = msg,
                                            languageCode = languageCode,
                                            slow = currentSlow,
                                            autoListen = true,
                                            feedbackHint = msg,
                                            onTranscript = onTranscript,
                                        )
                                    } else {
                                        feedback = currentLocalized.getString(R.string.voice_empty)
                                        if (!pausedByUser) startListening(languageCode, onTranscript)
                                    }
                                }
                                else -> {
                                    val emulatorSilence = session.maxPeakSeen < 20 && Build.HARDWARE in setOf("ranchu", "goldfish")
                                    if (emulatorSilence) {
                                        pausedByUser = true
                                        feedback = currentLocalized.getString(R.string.voice_emulator_input)
                                    } else if (!pausedByUser) {
                                        startListening(languageCode, onTranscript)
                                    }
                                }
                            }
                        }.onFailure {
                            pausedByUser = true
                            feedback = currentLocalized.getString(R.string.voice_failed)
                        }
                    }
                }
            }
        }.start()
    }

    fun onOrbTap(languageCode: String, onTranscript: (String) -> Unit) {
        if (disposed) return
        when (phase) {
            VoiceOrbPhase.SPEAKING -> {
                stopSpeaking()
                startListening(languageCode, onTranscript)
            }
            VoiceOrbPhase.LISTENING -> {
                pausedByUser = true
                stopRecording()
            }
            VoiceOrbPhase.IDLE -> {
                feedback = ""
                startListening(languageCode, onTranscript)
            }
            VoiceOrbPhase.PROCESSING -> Unit
        }
    }

    fun resumeListeningIfNeeded(languageCode: String, onTranscript: (String) -> Unit) {
        if (disposed || pausedByUser) return
        if (phase == VoiceOrbPhase.IDLE && activeRecording == null) {
            startListening(languageCode, onTranscript)
        }
    }

    fun resetStep() {
        consecutiveEmptyCount = 0
        pausedByUser = false
        stopAll()
    }

    fun stopSpeaking() {
        utteranceId++
        pendingAfterSpeech = null
        speaker.stop()
        tts?.stop()
        if (phase == VoiceOrbPhase.SPEAKING) phase = VoiceOrbPhase.IDLE
    }

    fun stopRecording() {
        activeRecording?.cancel()
        activeRecording = null
        micLevel = 0f
        if (phase == VoiceOrbPhase.LISTENING || phase == VoiceOrbPhase.PROCESSING) {
            phase = VoiceOrbPhase.IDLE
        }
    }

    fun stopAll() {
        stopRecording()
        stopSpeaking()
        feedback = ""
        heardText = ""
    }

    fun release() {
        disposed = true
        stopAll()
        tts?.shutdown()
        tts = null
    }
}

@Composable
internal fun SiriVoiceOrb(
    controller: OnboardingVoiceController,
    languageCode: String,
    promptToSpeak: String,
    slowSpeech: Boolean,
    onTranscript: (String) -> Unit,
) {
    val context = LocalContext.current
    fun label(id: Int) = context.getString(id)

    val phase = controller.phase
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) controller.startListening(languageCode, onTranscript)
    }

    val infinite = rememberInfiniteTransition(label = "orbPulse")
    val ambientScale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ambient",
    )
    val levelScale by animateFloatAsState(
        targetValue = when (phase) {
            VoiceOrbPhase.LISTENING -> 1f + (controller.micLevel * 0.42f).coerceIn(0f, 0.42f)
            VoiceOrbPhase.SPEAKING -> ambientScale
            VoiceOrbPhase.PROCESSING -> 1.03f
            VoiceOrbPhase.IDLE -> 1f
        },
        animationSpec = tween(durationMillis = 140),
        label = "orbScale",
    )

    val statusText = when (phase) {
        VoiceOrbPhase.SPEAKING -> label(R.string.voice_orb_speaking)
        VoiceOrbPhase.LISTENING -> label(R.string.voice_orb_listening)
        VoiceOrbPhase.PROCESSING -> label(R.string.voice_processing)
        VoiceOrbPhase.IDLE -> label(R.string.voice_orb_tap)
    }

    Surface(
        color = Ink,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .semantics { contentDescription = statusText },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(levelScale),
                ) {
                    val outerAlpha = if (phase == VoiceOrbPhase.LISTENING || phase == VoiceOrbPhase.SPEAKING) 0.36f else 0.16f
                    val innerAlpha = if (phase == VoiceOrbPhase.LISTENING || phase == VoiceOrbPhase.SPEAKING) 0.68f else 0.34f
                    drawCircle(color = Lime.copy(alpha = outerAlpha), style = Stroke(2.dp.toPx()))
                    drawCircle(
                        color = Lime.copy(alpha = innerAlpha),
                        radius = size.minDimension * 0.40f,
                        style = Stroke(2.dp.toPx()),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(if (phase == VoiceOrbPhase.LISTENING) Lime else Paper)
                        .border(
                            width = 3.dp,
                            color = if (phase == VoiceOrbPhase.LISTENING) Paper else Lime,
                            shape = CircleShape,
                        )
                        .clickable(
                            enabled = phase != VoiceOrbPhase.PROCESSING,
                            role = Role.Button,
                            onClickLabel = statusText,
                        ) {
                            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                controller.onOrbTap(languageCode, onTranscript)
                            } else {
                                controller.stopSpeaking()
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (phase == VoiceOrbPhase.SPEAKING) {
                        SarthiWave(Modifier.size(34.dp), Ink)
                    } else {
                        MicIcon(Modifier.size(34.dp), Ink)
                    }
                }
            }

            Text(
                text = statusText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (phase == VoiceOrbPhase.LISTENING) Lime else Paper,
                textAlign = TextAlign.Center,
            )

            if (phase == VoiceOrbPhase.LISTENING) {
                Text(
                    text = label(R.string.voice_orb_pause_hint),
                    fontSize = 12.sp,
                    color = Paper.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                )
            }

            if (controller.heardText.isNotBlank()) {
                Surface(
                    color = Paper.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, Lime.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = context.getString(R.string.voice_heard, controller.heardText),
                        fontSize = 13.sp,
                        color = Lime,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (controller.feedback.isNotBlank()) {
                Text(
                    text = controller.feedback,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Color(0xFFFFE0A3),
                    textAlign = TextAlign.Center,
                )
            }

            OutlinedButton(
                onClick = {
                    controller.speakAndListen(
                        prompt = promptToSpeak,
                        languageCode = languageCode,
                        slow = slowSpeech,
                        autoListen = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                        onTranscript = onTranscript,
                    )
                },
                border = BorderStroke(1.dp, Lime.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = label(R.string.voice_orb_hear_again),
                    fontSize = 14.sp,
                    color = Lime,
                )
            }
        }
    }
}
