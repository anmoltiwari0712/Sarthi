package `in`.sarthi.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceAnswerTest {
    @Test fun confirmsOnlyClearReplies() {
        for (words in listOf("Yes.", "Yes, finish!", "हाँ।", "हाँ ठीक है", "हा टीक है", "हा तीके", "haan", "haa", "haa ji", "ha", "haaa", "हूँ", "हैं", "है", "हाय", "जी", "बढ़िया है", "अच्छा", "ஆம்"))
            assertEquals(words, ComfortAnswer.FINISH, comfortAnswer(words))
        for (words in listOf("No.", "Keep guiding", "नहीं", "ना", "नहीं और बड़ा करो", "और बढ़ाओ", "nahi", "naa", "இல்லை"))
            assertEquals(words, ComfortAnswer.CONTINUE, comfortAnswer(words))
        for (words in listOf("", "yesterday", "I said yes but it is still small"))
            assertNull(comfortAnswer(words))
    }
}
