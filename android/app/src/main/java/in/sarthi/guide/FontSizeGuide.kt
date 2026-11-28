package `in`.sarthi.guide

/** One bounded system-settings capability. The general planner handles other goals. */
internal class FontSizeGuide(var baseline: Float, val settingsPackage: String) {
    companion object {
        private val subject = Regex("(?i)\\b(font|text|letters|lettering|writing)\\b|फ़ॉन्ट|फॉन्ट|अक्षर|எழுத்த")
        private val increase = Regex("(?i)\\b(increase|increasing|enlarge|bigger|larger)\\b|बड़ा|बड़े|बढ़ा|பெரி")
        private val conflicting = Regex("(?i)\\b(not|don't|never|smaller|decrease|reduce|color|colour)\\b|नहीं|छोटा|குறை")
        fun matches(goal: String) = subject.containsMatchIn(goal) && increase.containsMatchIn(goal) &&
            !conflicting.containsMatchIn(goal)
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
        val destinations = listOf("display size and text", "font size", "display", "accessibility")
        for (name in destinations) {
            val row = screen.controls.singleOrNull { it.clickable && it.label.equals(name, ignoreCase = true) }
            if (row != null) return Hint(R.string.font_open, row)
        }
        return Hint(R.string.font_recover)
    }
}
