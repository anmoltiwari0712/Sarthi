package `in`.sarthi.guide

import java.util.Locale

/**
 * Lightweight on-device phonetic/typo word similarity matrix for voice prototype recovery.
 * Runs only as a fallback when exact/regex matching finds no match.
 */
internal object VoiceSimilarityMatrix {

    private val latinAcousticGroups = listOf(
        setOf('t', 'd', 'r'),
        setOf('p', 'b', 'f', 'v', 'w'),
        setOf('k', 'c', 'g', 'q'),
        setOf('s', 'z'),
        setOf('m', 'n'),
        setOf('a', 'e', 'i', 'o', 'u', 'y'),
    )

    private val devanagariAcousticGroups = listOf(
        setOf('त', 'थ', 'द', 'ध', 'ट', 'ठ', 'ड', 'ढ'),
        setOf('प', 'फ', 'ब', 'भ', 'व'),
        setOf('क', 'ख', 'ग', 'घ'),
        setOf('च', 'छ', 'ज', 'झ'),
        setOf('स', 'श', 'ष'),
        setOf('न', 'ण', 'म', 'ं'),
        setOf('र', 'ल', 'व'),
        setOf('ि', 'ी', 'इ', 'ई', 'े', 'ै'),
        setOf('ु', 'ू', 'उ', 'ऊ', 'ो', 'ौ'),
        setOf('अ', 'आ', 'ा', 'ॉ'),
    )

    private val lightModifiers = setOf('्', 'ं', 'ँ', 'ा', 'ि', 'ी', 'ु', 'ू', 'े', 'ै', 'ो', 'ौ', 'ॉ', 'h')

    internal fun normalizeForSimilarity(input: String): String {
        var s = input.lowercase(Locale.ROOT)
            .replace(Regex("[\\p{P}|।]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        // Remove Devanagari nukta dot (फ़->फ, ड़->ड, ज़->ज) and fold nasalizations.
        s = s.replace("\u093C", "")
            .replace('ँ', 'ं')
            .replace("क्ष", "कश")
            .replace(Regex("([क-ह])(?:न्|म्|ण्)(?=[क-ह])"), "$1ं")
        // Fold common Latin phonetic digraphs and double letters.
        s = s.replace("ph", "f")
            .replace("sh", "s")
            .replace("th", "t")
            .replace("dh", "d")
            .replace("bh", "b")
            .replace("kh", "k")
            .replace("gh", "g")
            .replace(Regex("([a-z])\\1+"), "$1")
        return s.trim()
    }

    private fun isLightChar(ch: Char): Boolean = ch in lightModifiers || ch in setOf('a', 'e', 'i', 'o', 'u')

    private fun substitutionCost(a: Char, b: Char): Double {
        if (a == b) return 0.0
        for (group in devanagariAcousticGroups) {
            if (a in group && b in group) return 0.25
        }
        for (group in latinAcousticGroups) {
            if (a in group && b in group) return 0.25
        }
        return 1.0
    }

    internal fun weightedSimilarity(rawA: String, rawB: String): Double {
        val a = normalizeForSimilarity(rawA).replace(" ", "")
        val b = normalizeForSimilarity(rawB).replace(" ", "")
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val n = a.length
        val m = b.length
        var prev = DoubleArray(m + 1)
        for (j in 1..m) {
            prev[j] = prev[j - 1] + if (isLightChar(b[j - 1])) 0.45 else 1.0
        }
        for (i in 1..n) {
            val curr = DoubleArray(m + 1)
            val ca = a[i - 1]
            curr[0] = prev[0] + if (isLightChar(ca)) 0.45 else 1.0
            for (j in 1..m) {
                val cb = b[j - 1]
                val del = prev[j] + if (isLightChar(ca)) 0.45 else 1.0
                val ins = curr[j - 1] + if (isLightChar(cb)) 0.45 else 1.0
                val sub = prev[j - 1] + substitutionCost(ca, cb)
                curr[j] = minOf(del, ins, sub)
            }
            prev = curr
        }
        val dist = prev[m]
        val maxLen = maxOf(n, m).toDouble()
        return (1.0 - (dist / maxLen)).coerceIn(0.0, 1.0)
    }

    internal fun candidateSpans(raw: String, minChars: Int = 3): List<String> {
        val words = normalizeForSimilarity(raw).split(" ").filter { it.isNotBlank() }
        val candidates = mutableListOf<String>()
        for (i in words.indices) {
            if (words[i].length >= minChars) candidates += words[i]
            if (i + 1 < words.size) {
                val spaced = "${words[i]} ${words[i + 1]}"
                val joined = "${words[i]}${words[i + 1]}"
                if (joined.length >= minChars) {
                    candidates += spaced
                    candidates += joined
                }
            }
        }
        val fullJoined = words.joinToString("")
        if (words.size in 2..3 && fullJoined.length >= minChars) {
            candidates += fullJoined
        }
        return candidates.distinct()
    }

    internal fun <T> bestMatch(
        raw: String,
        matrix: Map<T, List<String>>,
        minThreshold: Double = 0.75,
        minChars: Int = 3,
        ambiguityMargin: Double = 0.05,
    ): T? {
        val spans = candidateSpans(raw, minChars)
        if (spans.isEmpty()) return null
        val scoresByKey = matrix.mapValues { (_, synonyms) ->
            var best = 0.0
            for (span in spans) {
                for (synonym in synonyms) {
                    val normSyn = normalizeForSimilarity(synonym)
                    if (normSyn.replace(" ", "").length < minChars) continue
                    val score = weightedSimilarity(span, normSyn)
                    if (score > best) best = score
                }
            }
            best
        }
        val ranked = scoresByKey.entries.sortedByDescending { it.value }
        val top = ranked.firstOrNull() ?: return null
        if (top.value < minThreshold) return null
        val second = ranked.getOrNull(1)
        if (second != null && (top.value - second.value) < ambiguityMargin) return null
        return top.key
    }

    internal fun <T> matchedKeys(
        raw: String,
        matrix: Map<T, List<String>>,
        minThreshold: Double = 0.78,
        minChars: Int = 3,
    ): Set<T> {
        val spans = candidateSpans(raw, minChars)
        if (spans.isEmpty()) return emptySet()
        val matched = mutableSetOf<T>()
        for (span in spans) {
            var bestKey: T? = null
            var bestScore = 0.0
            var secondScore = 0.0
            for ((key, synonyms) in matrix) {
                val keyBest = synonyms.maxOfOrNull { weightedSimilarity(span, it) } ?: 0.0
                if (keyBest > bestScore) {
                    secondScore = bestScore
                    bestScore = keyBest
                    bestKey = key
                } else if (keyBest > secondScore) {
                    secondScore = keyBest
                }
            }
            if (bestKey != null && bestScore >= minThreshold && (bestScore - secondScore) >= 0.04) {
                matched += bestKey
            }
        }
        return matched
    }

    internal fun containsSimilarWord(
        raw: String,
        words: List<String>,
        minThreshold: Double = 0.78,
        minChars: Int = 3,
    ): Boolean {
        val spans = candidateSpans(raw, minChars)
        return spans.any { span ->
            words.any { target -> weightedSimilarity(span, target) >= minThreshold }
        }
    }

    // ---- Curated Prototype Word Matrices ----

    val languageMatrix: Map<String, List<String>> = mapOf(
        "en" to listOf("english", "eng", "inglish", "इंग्लिश", "इंगलिश", "अंग्रेजी", "अंग्रेज़ी", "angreji", "ஆங்கிலம்"),
        "hi" to listOf("hindi", "hinti", "hinde", "hindee", "hindustani", "हिन्दी", "हिंदी", "हिन्दि", "हिंदि", "हिंटी", "हिन्टि", "हिनदी", "हिन्दुस्तानी", "இந்தி"),
        "ta" to listOf("tamil", "tamizh", "thamil", "तमिल", "तमिळ", "तामिल", "தமிழ்"),
    )

    val intentMatrix: Map<VoiceStepIntent, List<String>> = mapOf(
        VoiceStepIntent.REPEAT to listOf(
            "repeat", "pardon", "again", "once more", "say again",
            "दोबारा", "दुबारा", "दोहराएं", "दोहराओ", "फिर से", "फिर्से", "फिर से बोलो", "एक बार और", "समझ नहीं आया", "बताओ",
            "dobara", "dubara", "phir se", "fir se", "ek baar aur", "मीண்டும்", "திரும்ப",
        ),
        VoiceStepIntent.SLOWER to listOf(
            "slower", "slowly", "slow down", "gentle",
            "धीरे", "धीरे बोलो", "धीमे", "आराम से", "आहिस्ता", "थोड़ा धीरे", "dhire", "dheere", "dheeme", "aaram se", "மெதுவாக",
        ),
        VoiceStepIntent.SKIP to listOf(
            "skip", "pass", "next", "move on",
            "छोड़ो", "छोड़ दो", "छोड़िए", "रहने दो", "आगे बढ़ो", "आगे बढ़िए", "आगे चलो", "अगला",
            "chhodo", "chodo", "aage", "agla", "தவிர்", "அடுத்தது",
        ),
        VoiceStepIntent.DONE to listOf(
            "done", "all done", "finished", "finish", "complete", "ready",
            "हो गया", "पूरा हुआ", "शुरू करें", "शुरू करो", "तैयार", "चलो शुरू करें",
            "ho gaya", "ho gya", "shuru", "முடிந்தது", "தொடங்கலாம்",
        ),
    )

    val favoritesMatrix: Map<String, List<String>> = mapOf(
        "calls" to listOf("calls", "calling", "phone", "contacts", "dialer", "कॉल", "कॉलिंग", "संपर्क", "फ़ोन", "फोन"),
        "messages" to listOf("messages", "whatsapp", "chatting", "texting", "व्हाट्सऐप", "वॉट्सऐप", "वाट्सऐप", "वाट्सप", "संदेश", "मैसेज", "चैट"),
        "settings" to listOf("settings", "font", "display", "brightness", "volume", "सेटिंग्स", "सेटिंग", "फ़ॉन्ट", "डिस्प्ले"),
        "clock" to listOf("clock", "alarm", "alarms", "timer", "घड़ी", "अलार्म", "टाइमर", "समय"),
        "camera" to listOf("camera", "photos", "pictures", "gallery", "selfie", "कैमरा", "फ़ोटो", "फोटो", "तस्वीर", "गैलरी"),
        "youtube" to listOf("youtube", "videos", "music", "songs", "movies", "यूट्यूब", "वीडियो", "गाना", "गाने"),
    )

    val paceMatrix: Map<String, List<String>> = mapOf(
        "slow" to listOf("slow", "slower", "clearer", "gentle", "धीरे", "धीमे", "आराम से", "dhire", "மெதுவாக"),
        "normal" to listOf("normal", "regular", "standard", "faster", "सामान्य", "तेज़", "இயல்பு"),
    )

    val fontSubjects: List<String> = listOf(
        "font", "font size", "fun size", "phone size", "phont", "text", "text size", "letters", "lettering", "writing", "words", "reading",
        "lettuce", // Whisper ASR mis-hearing of "letters"
        "फ़ॉन्ट", "फॉन्ट", "फोंट", "फांट", "फाउंट", "फवंट", "फोंड", "फ़ॉन", "फंट", "फ़ॉन्ट साइज", "फांट साइज", "फोंट साइज",
        "फार्ट साईस", "फार्ट साइज", "फोन साइज", "फ़ोन साइज", "फोंन साईज", "फ़ॉन साइज", "टेएक्स ट साईज",
        "अक्षर", "अख्शर", "अक्शर", "अख्षर", "आख्षर", "अछर", "अच्छर", "लिखावट", "लिखावध", "लिखाई", "टेक्स्ट", "टेक्सट", "शब्द",
        "akshar", "likhawat", "likhai", "shabd", "எழுத்து",
    )

    val fontIncreases: List<String> = listOf(
        "increase", "increasing", "enlarge", "and large", "bigger", "larger", "zoom",
        "बढ़ाना", "बढ़ानी", "बढ़ाओ", "बड़ा", "बड़े", "बड़ी", "बड़ाना", "बदाना", "बदाओ", "बढाना", "बढाओ", "बड़वाओ",
        "ज़्यादा", "ज्यादा", "अधिक", "मोटा",
        "badhana", "badhao", "bada", "bade", "badi", "badao", "badana", "zyada", "jyada", "பெரிதாக்கு",
    )

    val fontConflicts: List<String> = listOf(
        "smaller", "decrease", "reduce", "shrink", "color", "colour", "volume", "brightness",
        "कम करना", "घटाना", "छोटा करना", "छोटे करने", "रंग", "कलर",
        "वॉल्यूम", "वाल्यूम", "वालिम", "आवाज", "आवाज़", "ब्राइटनेस", "चमक", "குறை",
    )

    val comfortMatrix: Map<ComfortAnswer, List<String>> = mapOf(
        ComfortAnswer.FINISH to listOf(
            "yes", "yeah", "yep", "yass", "ok", "okay", "ok fine", "fine", "sure", "comfortable",
            "finish", "finished", "finnish", "yes finish", "yes finished", "yeah finish", "ye finish",
            "is finish", "just finish", "perfect", "done", "good", "better", "much better", "looks good",
            "हाँ", "हां", "हा", "हाँ जी", "हां जी", "जी", "जी हाँ", "जी हां", "हूँ", "हूं", "हैं", "हाय", "हं", "हँ", "अहा", "आहा",
            "यस", "येस", "येज़", "येज", "येष", "यास", "ओके", "डन", "फिनिश",
            "ठीक है", "टीक है", "तीक है", "तीके", "ठीक", "हाँ ठीक है", "अब ठीक है",
            "बढ़िया", "बढ़िया है", "आरामदायक", "हो गया", "अच्छा", "अच्छा है", "सही", "सही है",
            "बिलकुल", "काफी है", "काफ़ी है", "चलता है", "चलेगा",
            "ha", "haa", "haaa", "haan", "han", "hun", "hoon", "hain", "haan ji", "haa ji", "haanji", "haaji", "hanji",
            "ji", "jee ha", "ji haan", "theek", "thik", "theek hai", "thik hai", "badhiya", "badiya",
            "accha", "achha", "sahi", "sahi hai", "bilkul", "chalega", "ho gaya", "ho gya", "hoge ha",
            "ஆமாம்", "ஆம்", "சரி",
        ),
        ComfortAnswer.CONTINUE to listOf(
            "no", "nope", "na", "naa", "nah", "nahi", "nahin", "nhi", "mat", "continue", "larger", "bigger", "still small",
            "नहीं", "नहि", "नही", "नइ", "नई", "ना", "नाही", "मत", "अभी नहीं",
            "जारी रखें", "और बड़ा", "और बढ़ा", "और बढ़ाओ", "थोड़ा और", "अभी छोटा", "छोटा है", "छोटा",
            "aur bada", "aar bada", "aur badha", "aur badhao", "thoda aur", "thona aur", "abhi nahi", "chota", "chhota", "chhota hai",
            "இல்லை", "தொடரவும்",
        ),
    )

    val liveCommandMatrix: Map<Int, List<String>> = mapOf(
        R.string.live_repeat to listOf("repeat", "again", "say again", "say that again", "pardon", "दोहराएं", "दोहराओ", "do harai", "फिर से", "फिर से बताओ", "phirse", "phrise", "दोबारा", "दुबारा", "dobara", "dubara", "phir se"),
        R.string.live_slower to listOf("slower", "slow", "slor", "slora", "slow down", "धीरे", "धीमे", "आराम से", "आहिस्ता", "dhire", "dhi re", "dheere", "dheeme"),
        R.string.live_back to listOf("back", "go back", "previous", "पीछे", "पीछे जाओ", "पीछे चलो", "वापस", "वापस जाओ", "लौटो", "piche", "wapas", "vapas"),
        R.string.live_stop to listOf("stop", "cancel", "close", "रोकें", "रोको", "रोक दो", "रुक जाओ", "बंद करो", "बस करो", "खत्म करो", "roko", "ruko", "band karo", "rok do"),
    )

    val fontShortcutWords: List<String> = listOf(
        "text settings", "font settings", "टेक्स्ट सेटिंग्स", "फ़ॉन्ट सेटिंग्स", "फॉन्ट सेटिंग्स", "सीधे खोलो",
    )

    val micActionMatrix: Map<String, List<String>> = mapOf(
        "clear" to listOf("clear", "reset", "change goal", "new goal", "साफ़", "मिटाओ", "बदलो", "नया लक्ष्य", "हटाओ"),
        "home" to listOf("from home", "home screen", "होम से", "होम स्क्रीन", "मुख्य स्क्रीन"),
        "settings" to listOf("in settings", "open settings", "start settings", "start guidance", "सेटिंग्स से", "सेटिंग्स खोलो", "शुरू करो", "शुरू करें", "प्रारंभ करें"),
    )

    val ageWordsMatrix: Map<String, List<String>> = mapOf(
        "20" to listOf("twenty", "बीस", "भीस", "bees"),
        "25" to listOf("twenty five", "पच्चीस", "पचीस", "pachees"),
        "30" to listOf("thirty", "तीस", "tees"),
        "35" to listOf("thirty five", "पैंतीस", "पैतीस", "paintees"),
        "40" to listOf("forty", "चालीस", "chalis"),
        "45" to listOf("forty five", "पैंतालीस", "पैतालीस"),
        "50" to listOf("fifty", "पचास", "pachas"),
        "55" to listOf("fifty five", "पचपन", "pachpan"),
        "60" to listOf("sixty", "साठ", "saath"),
        "65" to listOf("sixty five", "पैंसठ", "पन्सेट", "पैंसेट", "painsath"),
        "68" to listOf("sixty eight", "अड़सठ", "अडसठ"),
        "70" to listOf("seventy", "सत्तर", "सतर", "sattar"),
        "75" to listOf("seventy five", "पचहत्तर", "पचहतर"),
        "80" to listOf("eighty", "अस्सी", "असी", "assi"),
        "85" to listOf("eighty five", "पचासी"),
        "90" to listOf("ninety", "नब्बे", "नबे", "nabbe"),
        "100" to listOf("hundred", "सौ"),
    )
}
