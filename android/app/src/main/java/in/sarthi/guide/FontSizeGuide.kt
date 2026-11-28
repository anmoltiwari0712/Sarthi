package `in`.sarthi.guide

/** One bounded system-settings capability. The general planner handles other goals. */
internal class FontSizeGuide(var baseline: Float, val settingsPackage: String) {
    companion object {
        private val subject = Regex(
            "(?i)\\b(font|text|letters|lettering|writing|akshar|likhawat|likhai|shabd)\\b|फ़ॉन्ट|फॉन्ट|फोंट|फांट|फाउंट|फवंट|फोंड|फ़ॉन|(?:फ़ोन|फोन|फोंन)\\s*(?:साइज|साईज|साईज़|size)|अक्षर|अख्शर|अक्शर|लिखावट|लिखावध|लिखाई|टेक्स्ट|टेक्सट|शब्द|எழுத்த",
        )
        private val increase = Regex(
            "(?i)\\b(increase|increasing|enlarge|bigger|larger|bada|bade|badi|badha|badhana|badhao|zyada|jyada)\\b|बड़ा|बड़े|बड़ी|बड़ाना|बढ़ा|बढ़ाओ|बड़ाओ|बडा|बडे|बडी|बदाना|बढ़ा|ज्यादा|ज़्यादा|अधिक|பெரி",
        )
        private val conflicting = Regex(
            "(?i)\\b(not|don't|never|smaller|decrease|reduce|color|colour|chhota|chota|kam)\\b|नहीं|मत|कम कर|घटा|छोटा कर|छोटे कर|छोटी कर|रंग|कलर|குறை",
        )
        fun matches(goal: String): Boolean {
            if (conflicting.containsMatchIn(goal)) return false
            if (subject.containsMatchIn(goal) && increase.containsMatchIn(goal)) return true
            if (VoiceSimilarityMatrix.containsSimilarWord(goal, VoiceSimilarityMatrix.fontConflicts, minThreshold = 0.83)) {
                return false
            }
            return VoiceSimilarityMatrix.containsSimilarWord(goal, VoiceSimilarityMatrix.fontSubjects, minThreshold = 0.68) &&
                VoiceSimilarityMatrix.containsSimilarWord(goal, VoiceSimilarityMatrix.fontIncreases, minThreshold = 0.75)
        }

        private val settingsLabels = setOf(
            "settings", "सेटिंग्स", "सेटिंग", "अமைப்பு", "அமைப்பு", "அமைப்புகள்",
        )

        private val settingsRootScrollScreens = setOf(
            "network & internet", "connected devices", "apps", "notifications",
            "sound & vibration", "modes", "battery", "storage",
            "passwords, passkeys & accounts", "safety & emergency",
            "नेटवर्क और इंटरनेट", "कनेक्टेड डिवाइस", "ऐप्स", "सूचनाएं", "ध्वनि और कंपन", "बैटरी", "स्टोरेज",
        )

        private val displayScrollScreens = setOf(
            "brightness", "brightness level", "adaptive brightness", "lock screen",
            "screen timeout", "dark theme", "auto-rotate screen", "night light", "colors",
            "ब्राइटनेस", "डार्क थीम", "लॉक स्क्रीन", "स्क्रीन टाइमआउट",
        )

        private val navigateUpLabels = setOf(
            "navigate up", "back", "ऊपर जाएं", "ऊपर नेविगेट करें", "वापस", "पीछे", "பின்செல்",
        )
    }

    data class Hint(val message: Int, val target: TrialControl? = null)

    fun hint(
        app: String,
        screen: TrialScreen,
        launcherPackage: String? = null,
        reachedSettings: Boolean = (launcherPackage == null),
    ): Hint {
        if (launcherPackage != null && app == launcherPackage) {
            val settingsIcon = screen.controls.firstOrNull { control ->
                control.clickable && control.label.trim().lowercase() in settingsLabels
            }
            return if (settingsIcon != null) {
                Hint(R.string.font_tap_settings, settingsIcon)
            } else {
                Hint(R.string.font_swipe_apps)
            }
        }
        if (app != settingsPackage) {
            return if (launcherPackage != null && (!reachedSettings || app != launcherPackage)) {
                Hint(R.string.font_wrong_app)
            } else {
                Hint(R.string.font_return)
            }
        }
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
        if (screen.controls.any { it.label.trim().lowercase() in displayScrollScreens }) {
            return Hint(R.string.font_scroll_display)
        }
        val navigateUp = screen.controls.firstOrNull { control ->
            control.clickable && control.label.trim().lowercase() in navigateUpLabels
        }
        if (navigateUp != null) {
            return Hint(R.string.font_wrong_submenu, navigateUp)
        }
        if (screen.controls.any { it.label.trim().lowercase() in settingsRootScrollScreens }) {
            return Hint(R.string.font_scroll_settings)
        }
        if (screen.controls.any { it.scrollable }) {
            return Hint(R.string.font_scroll)
        }
        return Hint(R.string.font_recover)
    }
}
