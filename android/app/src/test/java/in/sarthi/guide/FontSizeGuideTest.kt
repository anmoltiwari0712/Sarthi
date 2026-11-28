package `in`.sarthi.guide

import android.graphics.Rect
import org.junit.Assert.*
import org.junit.Test

class FontSizeGuideTest {
    @Test fun recognizesLargerTextRequestsWithoutClaimingOtherTasks() {
        for (goal in listOf(
            "I want to increase the font size.",
            "Can I make the letters bigger?",
            "फ़ॉन्ट का आकार बढ़ाना है",
            "मुछी फांट का आकार बदाना है",
            "अख्शर बड़े करनी है",
            "लिखावध बड़ी कर दो",
            "मुझे अक्षर बड़े करने हैं",
            "எழுத்தை பெரிதாக்க வேண்டும்",
        )) assertTrue(goal, FontSizeGuide.matches(goal))
        for (goal in listOf(
            "increase the volume",
            "make the text smaller",
            "don't increase font size",
            "change the font colour",
            "अक्षर छोटे करने हैं",
        )) assertFalse(goal, FontSizeGuide.matches(goal))
    }

    @Test fun highlightsPixelDisplayAndTouchAndHindiLabels() {
        val guide = FontSizeGuide(1.0f, "com.android.settings")
        val pixelSettings = TrialScreen(
            controls = listOf(TrialControl("n1", "Display & touch", "row", Rect(0, 100, 500, 200), "button", editable = false, scrollable = false, clickable = true)),
            nodes = 1,
            sensitive = false,
        )
        val hint = guide.hint("com.android.settings", pixelSettings)
        assertEquals(R.string.font_open, hint.message)
        assertEquals("Display & touch", hint.target?.label)

        val unscrolledSettings = TrialScreen(
            controls = listOf(TrialControl("n2", "Network & internet", "row", Rect(0, 100, 500, 200), "button", editable = false, scrollable = true, clickable = true)),
            nodes = 1,
            sensitive = false,
        )
        assertEquals(R.string.font_scroll, guide.hint("com.android.settings", unscrolledSettings).message)
    }
}
