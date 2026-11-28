package `in`.sarthi.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingVoiceTest {
    @Test fun extractsSpokenNameFromNaturalIntro() {
        assertEquals("Asha", parseSpokenName("My name is Asha."))
        assertEquals("Ramesh Kumar", parseSpokenName("Hi, I'm Ramesh Kumar!"))
        assertEquals("Meena", parseSpokenName("Call me Meena"))
        assertEquals("Dada Ji", parseSpokenName("I'm setting it up for Dada ji"))
        assertEquals("अन्मोल", parseSpokenName("मेरा नाम अन्मोल है."))
        assertEquals("आशा", parseSpokenName("मेरा नाम आशा है"))
        assertTrue(isPlausibleSpokenName("My name is Asha", "Asha"))
        assertTrue(isPlausibleSpokenName("मेरा नाम आशा है", "आशा"))
    }

    @Test fun rejectsIrrelevantAndCommandPhrasesAsName() {
        val repeatPhrase = "Can you repeat it again?"
        assertEquals(VoiceStepIntent.REPEAT, detectVoiceIntent(repeatPhrase))
        assertFalse(isPlausibleSpokenName(repeatPhrase, parseSpokenName(repeatPhrase)))

        val irrelevantQuestion = "What is the weather outside today?"
        assertFalse(isPlausibleSpokenName(irrelevantQuestion, parseSpokenName(irrelevantQuestion)))

        val filler = "Yes"
        assertFalse(isPlausibleSpokenName(filler, parseSpokenName(filler)))
        assertFalse(isPlausibleSpokenName("हाँ", "हाँ"))
    }

    @Test fun detectsRepeatSlowerSkipAndDoneIntents() {
        assertEquals(VoiceStepIntent.REPEAT, detectVoiceIntent("Could you say that again please"))
        assertEquals(VoiceStepIntent.REPEAT, detectVoiceIntent("फिर से बोलिए"))
        assertEquals(VoiceStepIntent.SLOWER, detectVoiceIntent("Please speak slower"))
        assertEquals(VoiceStepIntent.SKIP, detectVoiceIntent("I prefer not to say, skip"))
        assertEquals(VoiceStepIntent.DONE, detectVoiceIntent("That's all, I'm done"))
        assertEquals(VoiceStepIntent.DONE, detectVoiceIntent("हो गया"))
    }

    @Test fun extractsSpokenAgeFromDigitsOrWords() {
        assertEquals("68", parseSpokenAge("I am 68 years old"))
        assertEquals("68", parseSpokenAge("sixty eight"))
        assertEquals("19", parseSpokenAge("nineteen"))
        assertEquals("65", parseSpokenAge("पैंसठ"))
        assertEquals("65", parseSpokenAge("पन्सेट"))
        assertEquals("60", parseSpokenAge("साठ"))
        assertEquals("35", parseSpokenAge("मैं 35 साल का हू"))
        assertEquals("20", parseSpokenAge("भीस"))
        assertNull(parseSpokenAge("I prefer not to say"))
    }

    @Test fun recognizesSpokenLanguageSelection() {
        assertEquals("en", parseSpokenLanguage("English please"))
        assertEquals("hi", parseSpokenLanguage("Speak in Hindi"))
        assertEquals("hi", parseSpokenLanguage("हिन्दी"))
        assertEquals("ta", parseSpokenLanguage("தமிழ்"))
        assertNull(parseSpokenLanguage("French"))
    }

    @Test fun extractsFavoritesAndSpeechPace() {
        val result = parseSpokenFavoritesAndPace("WhatsApp, phone calls, settings, and speak slower please")
        assertTrue("messages" in result.toggledFavorites)
        assertTrue("calls" in result.toggledFavorites)
        assertTrue("settings" in result.toggledFavorites)
        assertEquals("slow", result.speechPace)

        val hindiWhisper = parseSpokenFavoritesAndPace("वाट्सआप अर्खाल और धीरे")
        assertTrue("messages" in hindiWhisper.toggledFavorites)
        assertEquals("slow", hindiWhisper.speechPace)
    }
}
