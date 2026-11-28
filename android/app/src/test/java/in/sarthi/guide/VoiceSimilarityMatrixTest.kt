package `in`.sarthi.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSimilarityMatrixTest {
    @Test fun rescuesWhisperLanguageTyposIncludingHinti() {
        assertEquals("hi", parseSpokenLanguage("हिन्टी"))
        assertEquals("hi", parseSpokenLanguage("HINTI"))
        assertEquals("hi", parseSpokenLanguage("मैं हिन्टी में बात करूँगा"))
        assertEquals("en", parseSpokenLanguage("इंगलिस"))
        assertEquals("ta", parseSpokenLanguage("तामिल्"))
        assertNull(parseSpokenLanguage("French"))
        assertNull(parseSpokenLanguage("मुझे रंग बदलना है"))
    }

    @Test fun rescuesWhisperFontSizeTyposWithoutFalsePositives() {
        assertTrue(FontSizeGuide.matches("मुझे फोंड को बडाना है"))
        assertTrue(FontSizeGuide.matches("अकशर मोंटा कर दो"))
        assertTrue(FontSizeGuide.matches("लिकावत ज़यादा करो"))
        assertTrue(FontSizeGuide.matches("Please make the fond largr"))
        assertFalse(FontSizeGuide.matches("Please make the volume higher"))
        assertFalse(FontSizeGuide.matches("लिकावत छोटा कर दो"))
    }

    @Test fun rescuesCommandsComfortRepliesAndHindiAgesViaSimilarity() {
        assertEquals(VoiceStepIntent.REPEAT, detectVoiceIntent("कृपया दोहरएं"))
        assertEquals(VoiceStepIntent.SKIP, detectVoiceIntent("आग बड़ो"))
        assertEquals(ComfortAnswer.FINISH, comfortAnswer("हाँ बड़िया है"))
        assertEquals(ComfortAnswer.CONTINUE, comfortAnswer("और बडाओ"))
        assertEquals("65", parseSpokenAge("बआन्सेट"))
        assertEquals("50", parseSpokenAge("पचांस"))
        assertNull(parseSpokenAge("पचस"))
        assertEquals("60", parseSpokenAge("साट"))

        val favs = parseSpokenFavoritesAndPace("वाद्सब और कैमरा")
        assertTrue("messages" in favs.toggledFavorites)
        assertTrue("camera" in favs.toggledFavorites)
    }
}
