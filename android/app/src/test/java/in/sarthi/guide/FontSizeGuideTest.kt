package `in`.sarthi.guide

import org.junit.Assert.*
import org.junit.Test

class FontSizeGuideTest {
    @Test fun recognizesLargerTextRequestsWithoutClaimingOtherTasks() {
        for (goal in listOf("I want to increase the font size.", "Can I make the letters bigger?",
            "फ़ॉन्ट का आकार बढ़ाना है", "எழுத்தை பெரிதாக்க வேண்டும்")) assertTrue(goal, FontSizeGuide.matches(goal))
        for (goal in listOf("increase the volume", "make the text smaller", "don't increase font size",
            "change the font colour")) assertFalse(goal, FontSizeGuide.matches(goal))
    }
}
