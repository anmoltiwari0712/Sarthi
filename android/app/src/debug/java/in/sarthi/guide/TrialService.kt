package `in`.sarthi.guide

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.*
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.google.gson.Gson
import java.io.File
import java.util.Locale

class TrialService : AccessibilityService() {
    companion object { internal var current: TrialService? = null; private set }
    private val handler = Handler(Looper.getMainLooper())
    private var targetPackage = ""
    internal val active get() = targetPackage.isNotEmpty()
    private var language = Locale.ENGLISH
    private var screen = TrialScreen(emptyList(), 0, false)
    private var selected: Pair<String, String>? = null
    private var first = true
    private var entered = false
    private var started = 0L
    private var changedAt = 0L
    private var clicks = 0
    private var scrolls = 0
    private var lastShape = emptyList<Pair<String, String>>()
    private var status = ""
    private var overlay: TrialOverlay? = null
    private var tts: TextToSpeech? = null
    private var voiceReady = false
    private var voiceEpoch = 0
    private val poll = object : Runnable {
        override fun run() {
            if (!active) return
            refresh()
            if (active) handler.postDelayed(this, 350)
        }
    }
    override fun onServiceConnected() { current = this }
    internal fun begin(pkg: String, tag: String) {
        require(pkg in setOf("com.android.settings", "com.android.deskclock"))
        finishTrial()
        targetPackage = pkg
        language = Locale.forLanguageTag(tag)
        started = SystemClock.elapsedRealtime()
        first = true; entered = false; clicks = 0; scrolls = 0; status = ""; lastShape = emptyList()
        overlay = TrialOverlay(this, listOf("Next" to ::next, "Mic" to ::mic, "Hear" to ::hear,
            "Save" to ::saveFixture, "Stop" to ::finishTrial))
        val epoch = ++voiceEpoch
        tts = TextToSpeech(this) { code ->
            if (epoch == voiceEpoch && active && code == TextToSpeech.SUCCESS) {
                val voices = tts?.voices.orEmpty().filter { !it.isNetworkConnectionRequired }
                for (lang in listOf("en", "hi", "ta")) {
                    Log.i("SarthiTrial", "tts_language=$lang local_voices=" + voices.count { it.locale.language == lang })
                }
                val voice = voices.firstOrNull { it.locale.language == language.language }
                voiceReady = voice != null && tts?.setVoice(voice) == TextToSpeech.SUCCESS
            } else if (epoch == voiceEpoch) Log.i("SarthiTrial", "tts_engine_unavailable")
        }
        handler.post(poll)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!active || event?.packageName?.toString() != targetPackage) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                clicks++
                val clicked = Rect()
                event.source?.getBoundsInScreen(clicked)
                val hit = target()?.box?.let { Rect.intersects(it, clicked) } ?: false
                Log.i("SarthiTrial", "underlying_click=$clicks target_overlap=$hit")
                status = if (hit) "Highlighted control tapped" else "Another control tapped"
                changedAt = SystemClock.elapsedRealtime()
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                scrolls++
                overlay?.hideRing()
                changedAt = SystemClock.elapsedRealtime()
                Log.i("SarthiTrial", "scroll_observed=$scrolls")
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> { overlay?.hideRing() }
            else -> Unit
        }
    }
    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - started > 300_000) { finishTrial(); return }
        val root = rootInActiveWindow
        if (root == null || root.packageName?.toString() != targetPackage) {
            overlay?.close()
            if ((entered && root != null) || now - started > 10_000) finishTrial()
            return
        }
        entered = true
        val fresh = readTrialScreen(root)
        if (fresh.sensitive) { finishTrial(); return }
        screen = fresh
        val shape = screen.controls.map { it.identity }
        if (shape != lastShape) {
            Log.i("SarthiTrial", "screen_changed nodes=${screen.nodes} clickable=${shape.size} labelled=${shape.count { it.second.isNotEmpty() }} elapsed_since_action_ms=" +
                (if (changedAt > 0) now - changedAt else -1))
            lastShape = shape
        }
        if (first && candidates().isNotEmpty()) { selected = candidates().first().identity; first = false }
        if (selected != null && target() == null) { selected = null; status = "Screen changed · choose Next" }
        render()
    }
    private fun candidates() = screen.controls.filter { it.label.isNotBlank() }
        .groupBy { it.identity }.values.filter { it.size == 1 }.map { it.single() }
        .sortedWith(compareBy({ it.box.top }, { it.box.left }))
    private fun target() = screen.controls.singleOrNull { it.identity == selected }
    private fun next() {
        val choices = candidates()
        if (choices.isEmpty()) { status = "No labelled controls here"; render(); return }
        val index = choices.indexOfFirst { it.identity == selected }
        selected = choices[(index + 1) % choices.size].identity
        status = ""; render()
    }
    private fun render() {
        val control = target()
        val caption = status.ifBlank { control?.let { "Try tapping “${it.label}”" } ?: "Choose a control with Next" }
        overlay?.show(control?.box, caption)
    }
    private fun mic() {
        tts?.stop()
        val engine = TrialMic.current
        if (engine == null) { status = "Enable the mic before starting the trial."; render(); return }
        engine.listen(language.toLanguageTag()) { if (active) { status = it; render() } }
    }
    private fun hear() {
        if (TrialMic.current?.listening == true) return
        val item = target()
        status = if (!voiceReady || item == null) "No local voice or selected control."
            else if (tts?.speak(item.label, TextToSpeech.QUEUE_FLUSH, null, "trial") == TextToSpeech.SUCCESS)
                "Reading “${item.label}”" else "Speech output unavailable."
        render()
    }
    private fun saveFixture() {
        refresh()
        if (!active || rootInActiveWindow?.packageName?.toString() != targetPackage) return
        // The small export vocabulary is for reviewed test evidence only. It never selects a target.
        val approved = setOf("Search settings", "Network & internet", "Connected devices", "Apps",
            "Notifications", "Battery", "Storage", "Sound & vibration", "Display", "Accessibility",
            "Search Settings", "Alarm", "Clock", "Timer", "Stopwatch", "Bedtime", "Add alarm", "More options", "Start")
        val safe = screen.controls.map { item -> mapOf("id" to item.id,
            "label" to item.label.takeIf { it in approved }.orEmpty(), "role" to item.role,
            "bounds" to listOf(item.box.left, item.box.top, item.box.right, item.box.bottom),
            "clickable" to true, "editable" to item.editable, "scrollable" to item.scrollable) }
        val fixture = mapOf("schema" to "sarthi.screen/v1", "snapshot_id" to "m1-" + SystemClock.elapsedRealtime(),
            "package" to targetPackage, "ime_visible" to (overlay?.imeVisible == true), "elements" to safe)
        val file = File(noBackupFilesDir, "trial-" + targetPackage.substringAfterLast('.') + ".json")
        runCatching { file.writeText(Gson().toJson(fixture)) }
            .onSuccess { status = "Redacted sample saved" }.onFailure { status = "Could not save sample" }
        render()
    }
    internal fun finishTrial() {
        val wasActive = active
        targetPackage = ""; handler.removeCallbacks(poll)
        overlay?.close(); overlay = null; selected = null
        screen = TrialScreen(emptyList(), 0, false); status = ""; lastShape = emptyList()
        voiceEpoch++; voiceReady = false; tts?.stop(); tts?.shutdown(); tts = null
        if (wasActive) { stopService(Intent(this, TrialMic::class.java)); Log.i("SarthiTrial", "trial_stopped") }
    }
    override fun onInterrupt() { finishTrial() }
    override fun onDestroy() { finishTrial(); current = null; super.onDestroy() }
}
