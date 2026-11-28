package `in`.sarthi.guide

internal enum class ComfortAnswer { FINISH, CONTINUE }

internal fun comfortAnswer(reply: String): ComfortAnswer? {
    val words = reply.lowercase().replace(Regex("[\\p{P}]+"), " ").trim().replace(Regex("\\s+"), " ")
    return when (words) {
        "yes", "yeah", "yep", "ok", "okay", "sure", "yes finish", "yes please", "that s good", "it s comfortable",
        "yes it is", "yes that s good", "yes it s comfortable", "that works", "comfortable", "finish", "done",
        "हाँ", "हां", "हा", "ह", "हं", "हँ", "हम", "हूँ", "हूं", "है", "हैं", "हे", "हाय", "हाॅ", "आँ", "आं", "अहा", "आहा",
        "हाँ जी", "हांजी", "जी हाँ", "जी", "ठीक है", "टीक है", "तीक है", "हाँ ठीक है", "हा टीक है", "हा तीके",
        "हाँ ठीक", "अब ठीक है", "हाँ अब ठीक है", "बढ़िया", "बढ़िया है", "सही है", "अच्छा है", "हो गया", "हाँ हो गया",
        "haan", "haa", "ha", "haaa", "han", "hun", "hoon", "hain", "hai", "hmm", "hm", "aah", "ah",
        "hanji", "haanji", "haaji", "haa ji", "haan ji",
        "theek hai", "thik hai", "tik hai", "ho gaya", "ho gya", "achha", "accha", "sahi hai", "badhiya",
        "ஆமாம்", "ஆம்", "சரி" -> ComfortAnswer.FINISH

        "no", "nope", "na", "naa", "not yet", "keep guiding", "continue", "larger", "a little larger",
        "make it bigger", "no keep guiding", "no thanks keep guiding", "it s still too small",
        "still too small", "no it s too small",
        "नहीं", "नहि", "नही", "ना", "नाही", "जारी रखें", "और बड़ा", "और बड़ा करो", "नहीं और बड़ा", "नहीं और बड़ा करो",
        "नहीं और बड़ा करॉ", "और बढ़ाओ", "थोड़ा और", "थोड़ा और बड़ा", "अभी छोटा है", "अभी भी छोटा है",
        "नहीं अभी छोटा है", "nahi", "nahin", "nhi", "aur bada", "aur badhao", "jari rakhein",
        "இல்லை", "தொடரவும்" -> ComfortAnswer.CONTINUE

        else -> when {
            Regex("^(हाँ|हां|हा|जी|haan|haa|ha)\\s+(ठीक|टीक|तीक|बढ़िया|सही|अच्छा|आरामदायक|हो गया|theek|thik|ji|sahi|badhiya)").containsMatchIn(words) ->
                ComfortAnswer.FINISH
            Regex("^(नहीं|नहि|ना|nahi|na)?\\s*(और\\s*बड़ा|और\\s*बढ़ा|थोड़ा\\s*और|अभी\\s*(भी\\s*)?छोटा|aur\\s*bada)").containsMatchIn(words) ->
                ComfortAnswer.CONTINUE
            words.split(" ").size <= 5 ->
                VoiceSimilarityMatrix.bestMatch(
                    reply,
                    VoiceSimilarityMatrix.comfortMatrix,
                    minThreshold = 0.76,
                    minChars = 2,
                )
            else -> null
        }
    }
}
