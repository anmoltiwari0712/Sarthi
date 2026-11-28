package `in`.sarthi.guide

internal enum class ComfortAnswer { FINISH, CONTINUE }

internal fun comfortAnswer(reply: String): ComfortAnswer? {
    val words = reply.lowercase().replace(Regex("[\\p{P}]+"), " ").trim().replace(Regex("\\s+"), " ")
    return when (words) {
        "yes", "yeah", "yep", "yes finish", "yes please", "that s good", "it s comfortable",
        "yes it is", "yes that s good", "yes it s comfortable", "that works", "comfortable", "finish", "done", "हाँ", "हां", "ठीक है", "ஆமாம்", "ஆம்", "சரி" -> ComfortAnswer.FINISH
        "no", "nope", "not yet", "keep guiding", "continue", "larger", "a little larger",
        "make it bigger", "no keep guiding", "no thanks keep guiding", "it s still too small", "still too small", "no it s too small", "नहीं", "जारी रखें", "இல்லை", "தொடரவும்" -> ComfortAnswer.CONTINUE
        else -> null
    }
}
