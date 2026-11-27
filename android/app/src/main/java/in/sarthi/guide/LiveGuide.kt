package `in`.sarthi.guide

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class LiveGuide : AccessibilityService() {
    companion object { internal var instance by androidx.compose.runtime.mutableStateOf<LiveGuide?>(null); private set }
    private val handler = Handler(Looper.getMainLooper())
    private var overlay: TrialOverlay? = null
    private var connection: BrainConnection? = null
    private var voice: TextToSpeech? = null
    private var canSpeak = false
    private var goal = ""
    private var language = ""
    private var local: Context = this
    private var caption = ""
    private var started = 0L
    private var lastChange = 0L
    private var retryAt = 0L
    private var retryDelay = 1000L
    private var ready = false
    private var pending = false
    private var confirming = false
    private var controls = emptyList<TrialControl>()
    private var pkg = ""
    private var ime = false
    private var snapshot = 0L
    private var sent = -1L
    private var step: JSONObject? = null
    private var gesture: JSONObject? = null
    private var launcher: String? = null
    private var entered = false
    private val tick = object : Runnable {
        override fun run() { if (goal.isNotEmpty()) { sample(); if (goal.isNotEmpty()) handler.postDelayed(this, 250) } }
    }
    override fun onServiceConnected() { instance = this }
    internal fun begin(input: String, tag: String, fromHome: Boolean): Boolean {
        stopGuide()
        if (input.isBlank() || cleanLabel(input.take(64)).isBlank() ||
            Regex("password|passcode|\\botp\\b|\\bpin\\b|payment|\\bupi\\b|banking|cvv|ओटीपी|கடவுச்சொல்|[@]|\\d{4,}", RegexOption.IGNORE_CASE).containsMatchIn(input)) return false
        goal = input.trim().take(500)
        launcher = if (fromHome) packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName else null
        language = tag
        val locale = Locale.forLanguageTag(tag)
        local = createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
        started = SystemClock.elapsedRealtime()
        retryDelay = 1000
        panel()
        val generation = started
        voice = TextToSpeech(this) { code ->
            if (generation == started && goal.isNotEmpty() && code == TextToSpeech.SUCCESS) {
                val selected = voice?.voices?.firstOrNull { !it.isNetworkConnectionRequired && it.locale.language == locale.language }
                canSpeak = selected != null && voice?.setVoice(selected) == TextToSpeech.SUCCESS
                if (canSpeak && step != null) speak()
            }
        }
        connect()
        handler.post(tick)
        return true
    }
    private fun panel() {
        overlay?.close()
        fun action(id: Int, call: () -> Unit) = local.getString(id) to call
        val buttons = if (confirming) listOf(action(R.string.live_yes, ::stopGuide), action(R.string.live_continue) {
            confirming = false; step = null; sent = -1; panel()
        }) else listOf(action(R.string.live_repeat, ::speak), action(R.string.live_slower) { voice?.setSpeechRate(.72f); speak() },
            action(R.string.live_back) { caption = local.getString(R.string.live_back_hint); speak(); render() },
            action(R.string.live_done, ::confirm), action(R.string.live_stop, ::stopGuide))
        overlay = TrialOverlay(this, buttons)
    }
    private fun confirm() {
        confirming = true
        caption = local.getString(R.string.live_confirm)
        panel(); render(); speak()
    }
    private fun speak() {
        if (canSpeak && caption.isNotBlank()) voice?.speak(caption, TextToSpeech.QUEUE_FLUSH, null, "guide")
    }
    private fun connect() {
        connection?.close()
        ready = false; pending = false; sent = -1; step = null; gesture = null
        caption = local.getString(R.string.live_connect)
        connection = BrainConnection(::receive).also { it.connect() }
        retryAt = Long.MAX_VALUE
    }
    private fun receive(type: String, data: JSONObject) {
        when (type) {
            "offline", "error" -> {
                connection?.close(); ready = false; pending = false; step = null
                retryAt = SystemClock.elapsedRealtime() + retryDelay
                retryDelay = minOf(8000L, retryDelay * 2)
                caption = local.getString(R.string.live_connect)
            }
            "session.start" -> { ready = true; retryDelay = 1000L }
            "step" -> {
                pending = false
                Log.i("SarthiLive", "reply verdict=" + data.optString("verdict","initial") + " source=" + data.optString("provider","waiting"))
                val next = data.optJSONObject("step")
                if (next == null) {
                    if (step?.optString("snapshot_id") != snapshot.toString()) step = null
                    return
                }
                if (next.optString("snapshot_id") != snapshot.toString() || confirming) { step = null; sent = -1; return }
                step = next
                caption = next.getString("caption")
                if (next.optString("kind") == "CHECK_SUCCESS") confirm() else { render(); speak() }
            }
        }
    }
    private fun sample() {
        val now = SystemClock.elapsedRealtime()
        if (now - started > 30 * 60_000 || getSystemService(KeyguardManager::class.java).isKeyguardLocked) { stopGuide(); return }
        val root = rootInActiveWindow
        val app = root?.packageName?.toString().orEmpty()
        if (root == null || app.isBlank() || app == packageName) {
            overlay?.close()
            if (entered && app == packageName) stopGuide()
            return
        }
        entered = true
        if (app == launcher) {
            if (!confirming && caption != local.getString(R.string.live_pick_app)) {
                caption = local.getString(R.string.live_pick_app); speak()
            }
            overlay?.show(null, caption)
            return
        }
        launcher = null
        val fresh = readTrialScreen(root, live = true)
        if (fresh.sensitive || Regex("bank|wallet|payment|password|authenticator", RegexOption.IGNORE_CASE).containsMatchIn(app)) {
            Toast.makeText(this, local.getString(R.string.live_private), Toast.LENGTH_LONG).show()
            stopGuide(); return
        }
        val visible = fresh.controls.filter { it.label.isNotBlank() }
        val keyboard = overlay?.imeVisible == true
        if (app != pkg || controls != visible || ime != keyboard) {
            snapshot++; controls = visible; pkg = app; ime = keyboard; lastChange = now
            voice?.stop()
            if (!confirming) caption = local.getString(R.string.live_wait)
        }
        if (!ready && now >= retryAt) connect()
        render()
        if (!ready || pending || confirming || now - lastChange < 450) return
        if (step == null || sent != snapshot || gesture != null) {
            val screen = currentScreen()
            val previous = step
            val data = if (previous == null) JSONObject().put("goal", goal).put("screen", screen)
                .put("mode","ollama").put("language",language)
            else JSONObject().put("after_step",previous.getString("step_id")).put("screen",screen).apply {
                gesture?.let { put("user_action", it) }
            }
            sent = snapshot; pending = true; gesture = null
            connection?.send(if (previous == null) "turn" else "observation", data)
        }
    }
    private fun currentScreen(): JSONObject {
        val elements = JSONArray()
        for (e in controls) elements.put(JSONObject().put("id",e.id).put("label",e.label).put("role",e.role)
            .put("clickable",e.clickable).put("editable",e.editable).put("scrollable",e.scrollable)
            .put("bounds",JSONArray(listOf(e.box.left,e.box.top,e.box.right,e.box.bottom))))
        return JSONObject().put("schema","sarthi.screen/v1").put("snapshot_id",snapshot.toString())
            .put("package",pkg).put("ime_visible",ime).put("elements",elements)
    }
    private fun render() {
        if (!entered) return
        val target = step?.takeIf { !confirming && it.optString("snapshot_id") == snapshot.toString() }?.optString("target")
        overlay?.show(controls.firstOrNull { it.id == target }?.box, caption)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (goal.isEmpty() || event == null || event.packageName?.toString() != pkg) return
        val kind = when(event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> "click"
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> "scroll"
            else -> return
        }
        if (pending || step?.optString("snapshot_id") != snapshot.toString()) return
        // Android also emits scroll callbacks when a new page lays out.
        if (kind == "scroll" && step?.optString("kind") != "GUIDE_SCROLL") return
        val bounds = Rect()
        event.source?.getBoundsInScreen(bounds)
        val item = controls.singleOrNull { it.box == bounds && (kind != "click" || it.clickable) }
        gesture = JSONObject().put("type",kind).apply { item?.let { put("element_id",it.id) } }
        lastChange = SystemClock.elapsedRealtime()
        overlay?.hideRing()
    }
    internal fun stopGuide() {
        handler.removeCallbacks(tick); connection?.close(); connection = null
        overlay?.close(); overlay = null; voice?.stop(); voice?.shutdown(); voice = null
        goal = ""; caption = ""; controls = emptyList(); pkg = ""; step = null; gesture = null
        entered = false; confirming = false; ready = false; pending = false; canSpeak = false
    }
    override fun onInterrupt() { stopGuide() }
    override fun onDestroy() { stopGuide(); instance = null; super.onDestroy() }
}
