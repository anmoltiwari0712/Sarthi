package `in`.sarthi.guide

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Aggressively exercises bilingual English + Hindi/Hinglish transcripts captured
 * from Whisper ASR roundtrips as well as deliberate wrong-task recovery paths.
 */
class FontSizeBilingualAuditTest {
    private fun control(
        id: String,
        label: String,
        left: Int = 0,
        top: Int = 0,
        right: Int = 500,
        bottom: Int = 120,
        scrollable: Boolean = false,
        clickable: Boolean = true,
    ) = TrialControl(
        id = id,
        label = label,
        resource = "res",
        box = Rect(left, top, right, bottom),
        role = "button",
        editable = false,
        scrollable = scrollable,
        clickable = clickable,
    )

    @Test fun acceptsProbedEnglishAndHindiWhisperTranscriptions() {
        val validTranscripts = listOf(
            // Real English TTS -> Whisper ASR captures
            "I want to increase the font size.",
            "I want to increase the fun size. I want to increase the fun size.",
            "increase the font size.",
            "Increase the onde size. Increase the front size. Increase the fine size.",
            "Leave the text bigger.",
            "Meet words larger on my phone.",
            "Make words 'lager' on my phone.",
            "The letters are too small, please enlars them.",
            "The lettuce are too small please, and large them.",
            "How do i increase text size?",
            "Zoom in the letters.",
            "My eyes hurt meek writing larger.",
            "My eyes hurt make the writing larger.",
            // Real Hindi/Hinglish TTS -> Whisper ASR captures (Edge-TTS + Piper)
            "मुई apni phone size badhana hai.",
            "मुझे अपनी फार्ट साईस बड़ाना है",
            "phone size badhana hai.",
            "फार्ट साईस बड़ाना है",
            "Akshar bade karni hai.",
            "अख्षर बड़ी कनी है",
            "अख्षर बड़ी करनी है",
            "Likhawat bade karni hai.",
            "लिख्ववत बड़ी करनी है",
            "screen ke akshar bahat chote hai bade kar do.",
            "शक्रीन के अख्षर बहुत चोटे है बड़े कर दो",
            "Phont ke akshar badhana hai.",
            "फाँँट का आख्षर बड़ाओ",
            "Takes to size badhana hai.",
            "टेएक्स ट साईज बड़ाना है",
            "Akshar thode bade kar dijé.",
            "अख्षर थोडे बड़े कर दीजे",
            "Pani mein dikkath hai shabd bade karni hai.",
        )

        val failures = validTranscripts.filterNot { FontSizeGuide.matches(it) }
        val diag = failures.joinToString(" | ") { sample ->
            val conflictHit = VoiceSimilarityMatrix.candidateSpans(sample).flatMap { span ->
                VoiceSimilarityMatrix.fontConflicts.mapNotNull { c ->
                    val s = VoiceSimilarityMatrix.weightedSimilarity(span, c)
                    if (s >= 0.70) "$span~$c=${"%.2f".format(s)}" else null
                }
            }
            val subj = VoiceSimilarityMatrix.containsSimilarWord(sample, VoiceSimilarityMatrix.fontSubjects, 0.68)
            val inc = VoiceSimilarityMatrix.containsSimilarWord(sample, VoiceSimilarityMatrix.fontIncreases, 0.75)
            "$sample [subj=$subj inc=$inc conflicts=$conflictHit]"
        }
        assertTrue("Missed valid font-size transcripts: $diag", failures.isEmpty())
    }

    @Test fun rejectsNegativeControlsAndConflictTranscriptions() {
        val conflicts = listOf(
            "increase the volume.",
            ".midatex smaller.",
            "decrease font size.",
            "Change the font color.",
            "Change the font colour.",
            "Increase screen brightness.",
            "Akshar chhoti karni hai.",
            "Avaas badhao.",
            "Chamaak badhao.",
            "अक्षर छोटे करने हैं",
            "आवाज़ बढ़ाओ",
            "चमक बढ़ा दो",
            "open whatsapp",
            "मुझे अपना वालिम बड़ाना है",
        )

        val leaked = conflicts.filter { FontSizeGuide.matches(it) }
        assertTrue("Conflict transcripts wrongly matched FontSizeGuide: $leaked", leaked.isEmpty())
    }

    @Test fun classifiesProbedBilingualComfortReplies() {
        val yesReplies = listOf(
            "Yes.",
            "Yes. Yes. Yes. Yes. Yes. Yes. Yes. Yes. Yes. Yes.",
            "here is? >> It's. There's soup. There's. >> Yes. >> Yes. Use.",
            "Yes, finish! Yes, finish! Yes, finish!",
            "Ye finish",
            "yes finished",
            "is finish",
            "just finish",
            "Finnish",
            "\"Yass it is good now.\"",
            "Looks good, thank you.",
            "Much better now",
            "done.",
            "ok fine.",
            "Ha.",
            "Ha. Ap thik hai.",
            "Jee ha padh pah rahi hu.",
            "Hóge ha.",
            "Thik hai. Ap sahi dikh raha hai.",
            "Akshar hai ap.",
        )
        val noReplies = listOf(
            "NO! NO! NO!",
            "Not yet still small.",
            "Make it a little bigger.",
            "Nahi.",
            "Abhi bhi chhota hai.",
            "Aar bada karo.",
            "Thona aur badhana.",
        )

        val missedYes = yesReplies.filter { comfortAnswer(it) != ComfortAnswer.FINISH }
        val missedNo = noReplies.filter { comfortAnswer(it) != ComfortAnswer.CONTINUE }
        assertTrue("Missed FINISH replies: $missedYes", missedYes.isEmpty())
        assertTrue("Missed CONTINUE replies: $missedNo", missedNo.isEmpty())
        assertFalse("I said yes but it is still small".let { comfortAnswer(it) == ComfortAnswer.FINISH })
    }

    @Test fun matchesProbedBilingualLiveCommands() {
        val expectedCommands = listOf(
            "repeat." to R.string.live_repeat,
            "Do harai." to R.string.live_repeat,
            "Phrise bolo." to R.string.live_repeat,
            "slor. slor." to R.string.live_slower,
            "Dhi re bolo." to R.string.live_slower,
            "Go back." to R.string.live_back,
            "Vapas jao." to R.string.live_back,
            "stop stop" to R.string.live_stop,
            "Rok do." to R.string.live_stop,
        )

        val failures = expectedCommands.mapNotNull { (spoken, expectedId) ->
            val matched = VoiceSimilarityMatrix.bestMatch(spoken, VoiceSimilarityMatrix.liveCommandMatrix, minThreshold = 0.78)
            if (matched != expectedId) "$spoken -> got $matched expected $expectedId" else null
        }
        assertTrue("Missed live command transcripts: $failures", failures.isEmpty())
    }

    @Test fun verifiesWrongAppWrongSubmenuAndLimitFallbacksInHindiAndEnglish() {
        val guide = FontSizeGuide(1.0f, "com.android.settings")
        val launcher = "com.google.android.apps.nexuslauncher"

        // Wrong app opened instead of Settings
        val wrongApp = guide.hint(
            app = "com.android.chrome",
            screen = TrialScreen(controls = listOf(control("c1", "Search or type web address")), nodes = 1, sensitive = false),
            launcherPackage = launcher,
            reachedSettings = false,
        )
        assertEquals(R.string.font_wrong_app, wrongApp.message)

        // Returned out of Settings into another app after starting inside Settings
        val leftSettings = guide.hint(
            app = "com.google.android.youtube",
            screen = TrialScreen(controls = emptyList(), nodes = 0, sensitive = false),
            launcherPackage = launcher,
            reachedSettings = true,
        )
        assertEquals(R.string.font_wrong_app, leftSettings.message)

        // Wrong submenu in English (Battery) with Navigate up button
        val wrongSubmenuEn = guide.hint(
            app = "com.android.settings",
            screen = TrialScreen(
                controls = listOf(
                    control("u1", "Navigate up", 0, 80, 120, 200),
                    control("b1", "Battery usage", 0, 240, 1080, 360),
                ),
                nodes = 2,
                sensitive = false,
            ),
            launcherPackage = launcher,
            reachedSettings = true,
        )
        assertEquals(R.string.font_wrong_submenu, wrongSubmenuEn.message)
        assertNotNull(wrongSubmenuEn.target)
        assertEquals("Navigate up", wrongSubmenuEn.target?.label)

        // Wrong submenu in Hindi (ऐप्स details) with ऊपर जाएं button
        val wrongSubmenuHi = guide.hint(
            app = "com.android.settings",
            screen = TrialScreen(
                controls = listOf(
                    control("u2", "ऊपर जाएं", 0, 80, 120, 200),
                    control("a1", "सभी ऐप्स", 0, 240, 1080, 360),
                ),
                nodes = 2,
                sensitive = false,
            ),
            launcherPackage = launcher,
            reachedSettings = true,
        )
        assertEquals(R.string.font_wrong_submenu, wrongSubmenuHi.message)
        assertEquals("ऊपर जाएं", wrongSubmenuHi.target?.label)

        // Display scroll fallback when Display options exist but Font size is below the fold
        val scrollDisplayHi = guide.hint(
            app = "com.android.settings",
            screen = TrialScreen(
                controls = listOf(
                    control("d1", "ब्राइटनेस", 0, 240, 1080, 360),
                    control("d2", "डार्क थीम", 0, 360, 1080, 480),
                ),
                nodes = 2,
                sensitive = false,
            ),
            launcherPackage = launcher,
            reachedSettings = true,
        )
        assertEquals(R.string.font_scroll_display, scrollDisplayHi.message)

        // Font already at maximum step
        val atMax = guide.hint(
            app = "com.android.settings",
            screen = TrialScreen(
                controls = emptyList(),
                nodes = 1,
                sensitive = false,
                fontSlider = Rect(100, 500, 980, 620),
                fontAtMaximum = true,
            ),
            launcherPackage = launcher,
            reachedSettings = true,
        )
        assertEquals(R.string.font_limit, atMax.message)
    }

    @Test fun queuesSubsequentStatementsUntilCurrentStatementCompletes() {
        val queue = SpeechTurnQueue()

        // Statement 1 begins immediately
        assertEquals("Tap Settings", queue.enqueue("Tap Settings"))
        assertTrue(queue.isSpeaking)

        // Screen transitions twice before Statement 1 completes: never interrupts active speech,
        // and coalesces to the latest pending statement.
        assertEquals(null, queue.enqueue("Tap Display & touch"))
        assertEquals(null, queue.enqueue("Tap Display size and text"))
        assertEquals("Tap Settings", queue.active)
        assertEquals("Tap Display size and text", queue.pending)

        // Statement 1 finishes -> Statement 2 starts immediately
        assertEquals("Tap Display size and text", queue.onFinished())
        assertTrue(queue.isSpeaking)
        assertEquals(null, queue.pending)

        // User says Yes, finish while Statement 2 is still speaking -> queued cleanly after Statement 2
        assertEquals(null, queue.enqueue("All done. I'll stop guiding now."))
        assertEquals("All done. I'll stop guiding now.", queue.onFinished())
        assertEquals(null, queue.onFinished())
        assertFalse(queue.isSpeaking)

        // Explicit user interrupt (Repeat/Slower/Stop) replaces immediately
        assertEquals("Step A", queue.enqueue("Step A"))
        assertEquals("Step A", queue.enqueue("Step A", interrupt = true))
        queue.clear()
        assertFalse(queue.isSpeaking)
    }
}
