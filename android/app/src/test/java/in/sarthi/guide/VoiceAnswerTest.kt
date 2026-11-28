package `in`.sarthi.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceAnswerTest {
    @Test fun confirmsOnlyClearReplies() {
        for (words in listOf("Yes.", "Yes, finish!", "हाँ।", "हाँ ठीक है", "हा टीक है", "हा तीके", "haan", "ஆம்"))
            assertEquals(ComfortAnswer.FINISH, comfortAnswer(words))
        for (words in listOf("No.", "Keep guiding", "नहीं", "नहीं और बड़ा करो", "और बढ़ाओ", "nahi", "இல்லை"))
            assertEquals(ComfortAnswer.CONTINUE, comfortAnswer(words))
        for (words in listOf("", "yesterday", "I said yes but it is still small"))
            assertNull(comfortAnswer(words))
    }
}
