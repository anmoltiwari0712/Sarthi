package `in`.sarthi.guide

/** One bounded system-settings capability. The general planner handles other goals. */
internal class FontSizeGuide(var baseline: Float, val settingsPackage: String) {
    companion object {
        private val subject = Regex(
            "(?i)\\b(font|text|letters|lettering|writing|akshar|likhawat|likhai|shabd)\\b|फ़ॉन्ट|फॉन्ट|फोंट|फांट|फाउंट|फवंट|फोंड|अक्षर|अख्शर|अक्शर|लिखावट|लिखावध|लिखाई|टेक्स्ट|टेक्सट|शब्द|எழுத்த",
        )
        private val increase = Regex(
            "(?i)\\b(increase|increasing|enlarge|bigger|larger|bada|bade|badi|badha|badhana|badhao|zyada|jyada)\\b|बड़ा|बड़े|बड़ी|बड़ाना|बढ़ा|बढ़ाओ|बड़ाओ|बडा|बडे|बडी|बदाना|बढ़ा|ज्यादा|ज़्यादा|अधिक|பெரி",
        )
        private val conflicting = Regex(
            "(?i)\\b(not|don't|never|smaller|decrease|reduce|color|colour|chhota|chota|kam)\\b|नहीं|मत|कम कर|घटा|छोटा कर|छोटे कर|छोटी कर|रंग|कलर|குறை",
        )
        fun matches(goal: String) = subject.containsMatchIn(goal) && increase.containsMatchIn(goal) &&
            !conflicting.containsMatchIn(goal)

        private val scrollScreens = setOf(
            "network & internet", "connected devices", "apps", "notifications", "sound & vibration", "modes",
            "brightness", "brightness level", "lock screen", "screen timeout", "dark theme",
            "नेटवर्क और इंटरनेट", "ऐप्स", "सूचनाएं", "ध्वनि और कंपन", "ब्राइटनेस", "डार्क थीम",
        )
    }

    data class Hint(val message: Int, val target: TrialControl? = null)

    fun hint(app: String, screen: TrialScreen): Hint {
        if (app != settingsPackage) return Hint(R.string.font_return)
        if (screen.fontSlider != null) {
            if (screen.fontAtMaximum) return Hint(R.string.font_limit)
            val target = screen.controls.singleOrNull { control ->
                control.clickable && control.resource.substringAfterLast('/') == "icon_end_frame" &&
                    control.box.centerY() in screen.fontSlider.top until screen.fontSlider.bottom
            }
            return if (target != null) Hint(R.string.font_increase, target) else Hint(R.string.font_slider)
        }
        val destinations = listOf(
            "display size and text", "डिस्प्ले का आकार और टेक्स्ट", "डिस्प्ले साइज़ और टेक्स्ट",
            "font size", "फ़ॉन्ट का आकार", "फॉन्ट का आकार", "फ़ॉन्ट आकार",
            "display & touch", "डिस्प्ले और टच",
            "display", "डिस्प्ले", "डिसप्ले",
            "accessibility", "सुलभता",
        )
        for (name in destinations) {
            val row = screen.controls.firstOrNull { it.clickable && it.label.equals(name, ignoreCase = true) }
            if (row != null) return Hint(R.string.font_open, row)
        }
        val needsScroll = screen.controls.any { it.scrollable } ||
            screen.controls.any { it.label.lowercase() in scrollScreens }
        if (needsScroll) return Hint(R.string.font_scroll)
        return Hint(R.string.font_recover)
    }
}
