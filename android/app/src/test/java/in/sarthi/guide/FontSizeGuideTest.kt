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
            "मुझे अपनी font size बढ़ाना है",
            "मुछे अपनी फांट साईज बदाना है",
            "मुछे अपनी फोंन साईज बदाना है",
            "मुझे अपनी फार्ट साईस बड़ाना है",
            "मुछी फांट का आकार बदाना है",
            "अख्शर बड़े करनी है",
            "लिखावध बड़ी कर दो",
            "मुझे अक्षर बड़े करने हैं",
            "எழுத்தை பெரிதாக்க வேண்டும்",
        )) assertTrue(goal, FontSizeGuide.matches(goal))
        for (goal in listOf(
            "increase the volume",
            "मुझे अपना वालिम बड़ाना है",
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
        assertEquals(R.string.font_scroll_settings, guide.hint("com.android.settings", unscrolledSettings).message)

        val unscrolledDisplay = TrialScreen(
            controls = listOf(
                TrialControl("n0", "Navigate up", "button", Rect(0, 0, 120, 120), "button", editable = false, scrollable = false, clickable = true),
                TrialControl("n3", "Brightness level", "row", Rect(0, 200, 500, 320), "button", editable = false, scrollable = false, clickable = true),
            ),
            nodes = 2,
            sensitive = false,
        )
        assertEquals(R.string.font_scroll_display, guide.hint("com.android.settings", unscrolledDisplay).message)
    }

    @Test fun guidesFromHomeAndRecoversFromWrongClicks() {
        val guide = FontSizeGuide(1.0f, "com.android.settings")
        val launcherPkg = "com.google.android.apps.nexuslauncher"

        val homeTop = TrialScreen(
            controls = listOf(TrialControl("c1", "Phone", "icon", Rect(10, 10, 100, 100), "button", editable = false, scrollable = false, clickable = true)),
            nodes = 1,
            sensitive = false,
        )
        val swipeHint = guide.hint(launcherPkg, homeTop, launcherPackage = launcherPkg, reachedSettings = false)
        assertEquals(R.string.font_swipe_apps, swipeHint.message)
        assertNull(swipeHint.target)

        val appDrawer = TrialScreen(
            controls = listOf(TrialControl("c2", "Settings", "icon", Rect(200, 400, 340, 540), "button", editable = false, scrollable = false, clickable = true)),
            nodes = 1,
            sensitive = false,
        )
        val settingsHint = guide.hint(launcherPkg, appDrawer, launcherPackage = launcherPkg, reachedSettings = false)
        assertEquals(R.string.font_tap_settings, settingsHint.message)
        assertEquals("Settings", settingsHint.target?.label)

        val wrongApp = guide.hint("com.android.chrome", homeTop, launcherPackage = launcherPkg, reachedSettings = false)
        assertEquals(R.string.font_wrong_app, wrongApp.message)

        val wrongSubmenu = TrialScreen(
            controls = listOf(
                TrialControl("b1", "Navigate up", "button", Rect(0, 50, 120, 160), "button", editable = false, scrollable = false, clickable = true),
                TrialControl("b2", "Default apps", "row", Rect(0, 220, 500, 320), "button", editable = false, scrollable = false, clickable = true),
            ),
            nodes = 2,
            sensitive = false,
        )
        val submenuHint = guide.hint("com.android.settings", wrongSubmenu, launcherPackage = launcherPkg, reachedSettings = true)
        assertEquals(R.string.font_wrong_submenu, submenuHint.message)
        assertEquals("Navigate up", submenuHint.target?.label)
    }
}
