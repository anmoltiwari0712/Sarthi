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
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.content.pm.PackageManager
import android.Manifest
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
    private var slowSpeech = false
    private var lastSpoken = ""
    private var micReady = false
    private var micFailed = false
    private var recorder: Recording? = null
    private var speaking = false
    private var finishing = false
    private var hearAfter = 0L
    private var utterance = 0L
    private var micStatus = 0
    private val speechQueue = SpeechTurnQueue()
    private val finishTimeout = Runnable { if (finishing) stopGuide() }
    private val speaker = SpokenReply(::speechEnded) { text ->
        if (!canSpeak || voice?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utterance.toString()) != TextToSpeech.SUCCESS) {
            speechEnded()
            lastSpoken = ""
            Toast.makeText(this, local.getString(R.string.voice_output_failed), Toast.LENGTH_LONG).show()
        }
    }
    private var goal = ""
    private var awaitingGoal = false
    private var tryoutPrompted = false
    private var reachedSettings = false
    private var currentTargetBox: Rect? = null
    private var pendingWrongTapAt = 0L
    private var lastHintKey = ""
    private var hintOverrideText = ""
    private var hintOverrideUntil = 0L
    private var lastFontScale = 1f
    private var language = ""
    private var local: Context = this
    private var caption = ""
    private var fontGuide: FontSizeGuide? = null
    private val fontCommands = listOf(R.string.live_repeat, R.string.live_slower, R.string.live_stop)
    private fun fontScale() = Settings.System.getFloat(contentResolver, Settings.System.FONT_SCALE, 1f)

    private fun openTextSettings() {
        val pkg = fontGuide?.settingsPackage ?: return
        val shortcut = Intent("android.settings.TEXT_READING_SETTINGS").setPackage(pkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(shortcut)
        } catch (_: android.content.ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Toast.makeText(this, local.getString(R.string.font_manual), Toast.LENGTH_LONG).show()
        }
    }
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
    private val reminders = Reminders()
    private var dialogWindow: Int? = null
    private var dialog = false
    internal var awaitingReply: String? = null
        private set
    private var returnFromReply = false
    private var replyText = ""
    private var replyIndex: Int? = null
    private var replyStep = ""
    private var entered = false
    private val tick = object : Runnable {
        override fun run() {
            if (goal.isNotEmpty() || awaitingGoal) {
                sample()
                if (goal.isNotEmpty() || awaitingGoal) handler.postDelayed(this, 250)
            }
        }
    }
    override fun onServiceConnected() { instance = this }
    private fun privateGoal(input: String) = input.isBlank() || cleanLabel(input.take(64)).isBlank() ||
            Regex("password|passcode|\\botp\\b|\\bpin\\b|payment|\\bupi\\b|banking|cvv|ओटीपी|கடவுச்சொல்|[@]|\\d{4,}", RegexOption.IGNORE_CASE).containsMatchIn(input)

    private fun defaultLauncherPackage(): String? =
        packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName

    internal fun begin(input: String, tag: String, fromHome: Boolean): Boolean {
        stopGuide()
        if (privateGoal(input)) return false
        goal = input.trim().take(500)
        awaitingGoal = false
        initSession(tag = tag, fromHome = fromHome, connectBrainIfNeeded = true)
        return true
    }

    internal fun beginOpenEnded(tag: String): Boolean {
        stopGuide()
        goal = ""
        awaitingGoal = true
        initSession(tag = tag, fromHome = true, connectBrainIfNeeded = false)
        return true
    }

    private fun initSession(tag: String, fromHome: Boolean, connectBrainIfNeeded: Boolean) {
        launcher = if (fromHome) defaultLauncherPackage() else null
        reachedSettings = false
        lastFontScale = fontScale()
        language = tag
        val locale = Locale.forLanguageTag(tag)
        local = createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
        started = SystemClock.elapsedRealtime()
        if (!awaitingGoal && FontSizeGuide.matches(goal)) {
            val pkg = Intent(Settings.ACTION_SETTINGS).resolveActivity(packageManager)?.packageName
            if (pkg != null) fontGuide = FontSizeGuide(fontScale(), pkg)
        }
        retryDelay = 1000
        slowSpeech = getSharedPreferences("guide", MODE_PRIVATE).getString("speech_pace", "normal") == "slow"
        if (fontGuide != null || awaitingGoal) {
            prefetchFontGuideSpeech()
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            runCatching { startForegroundService(Intent(this, SessionMicrophone::class.java)) }
                .onFailure { micFailed = true }
        }
        panel()
        val generation = started
        voice = TextToSpeech(this) { code ->
            if (generation == started && (goal.isNotEmpty() || awaitingGoal) && code == TextToSpeech.SUCCESS) {
                voice?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) = ended(id)
                    @Deprecated("Android callback")
                    override fun onError(id: String?) = ended(id)
                    private fun ended(id: String?) {
                        handler.post { if (started == generation && id == utterance.toString()) speechEnded() }
                    }
                })
                val selected = voice?.voices?.firstOrNull { !it.isNetworkConnectionRequired && it.locale.language == locale.language }
                canSpeak = selected != null && voice?.setVoice(selected) == TextToSpeech.SUCCESS
                if (canSpeak && slowSpeech) voice?.setSpeechRate(.72f)
            }
        }
        if (connectBrainIfNeeded && fontGuide == null && !awaitingGoal) connect()
        handler.post(tick)
    }

    private fun prefetchFontGuideSpeech() {
        listOf(
            local.getString(R.string.live_tryout_prompt),
            local.getString(R.string.font_swipe_apps),
            local.getString(R.string.font_tap_settings),
            local.getString(R.string.font_scroll_settings),
            local.getString(R.string.font_scroll_display),
            local.getString(R.string.font_scroll),
            local.getString(R.string.font_increase),
            local.getString(R.string.font_tapped_smaller),
            local.getString(R.string.font_wrong_app),
            local.getString(R.string.font_wrong_submenu),
            local.getString(R.string.font_wrong_tap),
            local.getString(R.string.font_limit),
            local.getString(R.string.font_open, "Display & touch"),
            local.getString(R.string.font_open, "Display size and text"),
            "${local.getString(R.string.font_success)} ${local.getString(R.string.voice_confirm_hint)}",
            local.getString(R.string.voice_finished),
        ).forEach { SpokenReply.prefetch(it, language, slowSpeech) }
    }
    private fun panel() {
        overlay?.close()
        fun action(id: Int, call: () -> Unit) = local.getString(id) to call
        val buttons = if (confirming) listOf(action(R.string.live_yes, ::finishByVoice),
            action(R.string.live_continue, ::continueGuidance)) else if (awaitingGoal) listOf(
            action(R.string.live_repeat) { speak(interrupt = true) },
            action(R.string.live_slower) { slowSpeech = true; voice?.setSpeechRate(.72f); speak(interrupt = true) },
            action(R.string.live_stop, ::stopGuide),
        ) else if (fontGuide != null) listOf(action(R.string.live_repeat) { speak(interrupt = true) },
            action(R.string.live_slower) { slowSpeech = true; voice?.setSpeechRate(.72f); speak(interrupt = true) },
            action(R.string.font_shortcut, ::openTextSettings), action(R.string.live_reply, ::openReply),
            action(R.string.live_stop, ::stopGuide))
        else if (choices().isNotEmpty() || step?.optString("kind") == "ASK_CLARIFY") {
            choices().indices.map { index -> (index + 1).toString() to { select(index) } } +
                listOf(action(R.string.live_reply, ::openReply), action(R.string.live_stop, ::stopGuide))
        } else listOf(action(R.string.live_repeat) { speak(interrupt = true) }, action(R.string.live_slower) { slowSpeech = true; voice?.setSpeechRate(.72f); speak(interrupt = true) },
            action(R.string.live_back) { caption = local.getString(R.string.live_back_hint); speak(); render() },
            action(R.string.live_done, ::confirm), action(R.string.live_stop, ::stopGuide)) +
            if (step != null) listOf(action(R.string.live_reply, ::openReply)) else emptyList()
        val retry = if (micFailed && micReady) listOf(action(R.string.voice_retry) {
            micFailed = false; panel(); speak(interrupt = true)
        }) else emptyList()
        overlay = TrialOverlay(
            context = this,
            callbacks = buttons + retry,
            compact = true,
            initialExpanded = awaitingGoal || fontGuide != null,
            labels = local,
        )
        overlay?.voiceStatus(micStatus)
    }
    private fun continueGuidance() {
        cancelCapture()
        confirming = false
        fontGuide?.baseline = fontScale()
        val current = step
        if (current?.optString("kind") == "CHECK_SUCCESS" && current.optString("snapshot_id") == snapshot.toString()) {
            pending = true
            connection?.send("command", JSONObject().put("command", "continue").put("step_id", current.getString("step_id")))
        } else { step = null; sent = -1 }
        panel()
    }
    internal fun enableSessionMic(): Boolean {
        if (goal.isEmpty() && !awaitingGoal) return false
        micReady = true
        return true
    }
    internal fun disableSessionMic() { micReady = false; cancelCapture() }
    private fun status(value: Int) {
        micStatus = value
        overlay?.voiceStatus(value)
    }
    private fun cancelCapture() {
        recorder?.cancel()
        recorder = null
        status(0)
    }
    private fun speechEnded() {
        val next = speechQueue.onFinished()
        if (next != null) {
            playNow(next, interrupt = false)
            return
        }
        speaking = false
        hearAfter = SystemClock.elapsedRealtime() + 120
        if (finishing) stopGuide() else handler.postDelayed({ listen() }, 130)
    }
    private fun finishByVoice() {
        if (finishing) return
        finishing = true
        play(local.getString(R.string.voice_finished))
        handler.removeCallbacks(finishTimeout)
        handler.postDelayed(finishTimeout, 20000)
    }
    private fun listen() {
        if (!micReady || micFailed || speaking || finishing || recorder != null ||
            SystemClock.elapsedRealtime() < hearAfter || caption.isBlank()) return
        val session = Recording(language, handsFree = true, quietLimitBytes = if (confirming) 20800 else 16000)
        val turn = step?.optString("step_id")
        val question = confirming
        recorder = session
        status(R.string.voice_hearing)
        Thread {
            val result = runCatching { session.run({}, {
                handler.post { if (recorder === session) status(R.string.voice_processing) }
            }) }
            handler.post {
                if (recorder !== session) return@post
                recorder = null
                status(0)
                if (turn != step?.optString("step_id") || question != confirming) return@post
                result.onSuccess { words ->
                    if (!words.isNullOrBlank()) handleVoice(words)
                }.onFailure {
                    micFailed = true
                    panel()
                    play(local.getString(R.string.voice_touch_fallback))
                }
            }
        }.start()
    }
    private fun handleVoice(words: String) {
        Log.i("SarthiLive", "voice_heard=$words confirming=$confirming awaitingGoal=$awaitingGoal")
        when (localCommand(local, words)) {
            R.string.live_stop -> { finishByVoice(); return }
            R.string.live_repeat -> { speak(interrupt = true); return }
            R.string.live_slower -> { slowSpeech = true; voice?.setSpeechRate(.72f); speak(interrupt = true); return }
            R.string.live_back -> { play(local.getString(R.string.live_back_hint)); return }
        }
        if (awaitingGoal) {
            if (privateGoal(words)) {
                stopGuide()
                return
            }
            if (FontSizeGuide.matches(words)) {
                goal = words.trim().take(500)
                awaitingGoal = false
                val settingsPkg = Intent(Settings.ACTION_SETTINGS).resolveActivity(packageManager)?.packageName
                if (settingsPkg != null) {
                    fontGuide = FontSizeGuide(fontScale(), settingsPkg)
                } else {
                    connect()
                }
                caption = ""
                lastHintKey = ""
                panel()
                sample()
            } else {
                val fallback = local.getString(R.string.live_tryout_fallback, words)
                caption = fallback
                overlay?.show(null, caption)
                play(fallback)
            }
            return
        }
        if (confirming) {
            when (comfortAnswer(words)) {
                ComfortAnswer.FINISH -> finishByVoice()
                ComfortAnswer.CONTINUE -> continueGuidance()
                null -> play(local.getString(R.string.voice_confirm_hint))
            }
            return
        }
        if (isFontShortcutCommand(local, words) && fontGuide != null) {
            openTextSettings(); return
        }
        val current = step ?: return
        if (pending || current.optString("snapshot_id") != snapshot.toString()) return
        val options = choices()
        if (options.isNotEmpty()) {
            val labels = options.map { id -> controls.find { it.id == id }?.label.orEmpty() }
            val index = choiceIndex(words, labels)
            if (index != null) select(index) else play(local.getString(R.string.live_number))
        } else if (current.optString("kind") == "ASK_CLARIFY" && words.isNotBlank()) {
            if (privateGoal(words)) { stopGuide(); return }
            goal = (goal + " — " + words).take(500)
            step = null; sent = -1
            panel()
        }
    }
    private fun choices(): List<String> {
        val ids = step?.optJSONArray("choices") ?: return emptyList()
        return (0 until ids.length()).map { ids.getString(it) }
    }
    private fun select(index: Int) {
        val current = step ?: return
        val selected = choices().getOrNull(index) ?: return
        if (pending || !ready || current.optString("snapshot_id") != snapshot.toString()) return
        pending = true
        connection?.send("choice", JSONObject().put("step_id",current.getString("step_id"))
            .put("snapshot_id", snapshot.toString()).put("selected_id", selected))
    }
    private fun openReply() {
        val labels: List<String>
        if (fontGuide != null) {
            labels = fontCommands.map { local.getString(it) }
            awaitingReply = "font-$started"
        } else {
            val current = step ?: return
            if (pending || current.optString("snapshot_id") != snapshot.toString()) return
            awaitingReply = current.getString("step_id")
            labels = choices().map { id -> controls.first { it.id == id }.label }
        }
        silence(); overlay?.close()
        val prompt = if (fontGuide == null) caption else labels.joinToString(" · ")
        startActivity(Intent(this, GuideReply::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("step", awaitingReply).putExtra("language",language).putExtra("caption",prompt)
            .putStringArrayListExtra("labels",ArrayList(labels)))
    }
    internal fun reply(id: String, text: String, index: Int?) {
        if (awaitingReply != id) return
        if (index == null && privateGoal(text)) {
            Toast.makeText(this, local.getString(R.string.live_private), Toast.LENGTH_LONG).show()
            stopGuide(); return
        }
        replyStep = id; replyText = text; replyIndex = index
    }
    internal fun closeReply(id: String) {
        if (awaitingReply == id) { awaitingReply = null; returnFromReply = true }
    }
    private fun confirm() {
        confirming = true
        caption = local.getString(R.string.live_confirm)
        panel(); render(); speak()
    }
    private fun speak(interrupt: Boolean = false) {
        if (caption.isBlank()) return
        val words = spokenCaption()
        play(if (confirming && micReady && !micFailed) "$words ${local.getString(R.string.voice_confirm_hint)}" else words, interrupt)
    }
    private fun spokenCaption(): String {
        val current = step ?: return caption
        return if (caption == current.optString("caption")) current.optString("say", caption) else caption
    }
    private fun silence() {
        cancelCapture()
        utterance++
        speaking = false
        speechQueue.clear()
        speaker.stop()
        voice?.stop()
        lastSpoken = ""
    }
    private fun play(words: String, interrupt: Boolean = false) {
        val toSpeak = speechQueue.enqueue(words, interrupt) ?: return
        playNow(toSpeak, interrupt)
    }
    private fun playNow(words: String, interrupt: Boolean) {
        cancelCapture()
        utterance++
        speaking = true
        lastSpoken = words
        if (interrupt) {
            speaker.stop()
            voice?.stop()
        }
        speaker.play(words, language, slowSpeech)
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
                    if (data.optString("verdict") == "TAPPED_TARGET_PENDING") caption = local.getString(R.string.live_pending)
                    if (step?.optString("snapshot_id") != snapshot.toString()) step = null
                    return
                }
                if (next.optString("snapshot_id") != snapshot.toString() || confirming) { step = null; sent = -1; return }
                step = next
                reminders.reset(SystemClock.elapsedRealtime())
                panel()
                caption = next.getString("caption")
                if (next.optString("kind") == "CHECK_SUCCESS") confirm() else {
                    render()
                    val words = spokenCaption()
                    if (speechQueue.latestStatement != words) play(words)
                }
            }
        }
    }
    private fun sample() {
        val now = SystemClock.elapsedRealtime()
        if (now - started > 30 * 60_000 || getSystemService(KeyguardManager::class.java).isKeyguardLocked) { stopGuide(); return }
        if (awaitingReply != null) return
        val root = rootInActiveWindow
        val app = root?.packageName?.toString().orEmpty()
        if (entered && root == null) {
            cancelCapture()
            step = null; sent = -1
            overlay?.show(null, local.getString(R.string.live_blank))
            return
        }
        if (root == null || app.isBlank() || app == packageName) {
            cancelCapture()
            overlay?.close()
            if (entered && app == packageName && !returnFromReply) stopGuide()
            return
        }
        entered = true
        if (awaitingGoal) {
            if (!tryoutPrompted) {
                tryoutPrompted = true
                caption = local.getString(R.string.live_tryout_prompt)
                speak()
            }
            overlay?.show(null, caption)
            if (!finishing) listen()
            return
        }
        if (fontGuide == null && app == launcher) {
            if (!confirming && caption != local.getString(R.string.live_pick_app)) {
                caption = local.getString(R.string.live_pick_app); speak()
            }
            overlay?.show(null, caption)
            if (!finishing) listen()
            return
        }
        if (fontGuide == null) launcher = null
        val fresh = readTrialScreen(root, live = true)
        if (fresh.sensitive || Regex("bank|wallet|payment|password|authenticator", RegexOption.IGNORE_CASE).containsMatchIn(app)) {
            Toast.makeText(this, local.getString(R.string.live_private), Toast.LENGTH_LONG).show()
            stopGuide(); return
        }
        if (finishing) return
        fontGuide?.let { guide ->
            pkg = app
            if (app == guide.settingsPackage) reachedSettings = true
            if (returnFromReply) {
                returnFromReply = false
                val command = replyIndex?.let(fontCommands::getOrNull) ?: localCommand(local, replyText)
                replyIndex = null; replyText = ""; replyStep = ""
                when (command) {
                    R.string.live_stop -> { stopGuide(); return }
                    R.string.live_back -> play(local.getString(R.string.live_back_hint))
                    R.string.live_slower -> { slowSpeech = true; voice?.setSpeechRate(.72f); speak() }
                    R.string.live_repeat -> speak()
                }
            }
            if (confirming) {
                overlay?.show(null, caption)
                listen()
                return
            }
            val currentScale = fontScale()
            if (app == guide.settingsPackage && currentScale > guide.baseline) {
                confirming = true
                currentTargetBox = null
                pendingWrongTapAt = 0L
                caption = local.getString(R.string.font_success)
                panel(); overlay?.show(null, caption); speak()
                return
            }
            val hint = guide.hint(
                app = app,
                screen = fresh,
                launcherPackage = launcher,
                reachedSettings = reachedSettings,
            )
            val dialogOpen = root.windowId == dialogWindow
            val targetBox = if (dialogOpen) null else hint.target?.box
            val hintKey = "${hint.message}:${hint.target?.label.orEmpty()}:$dialogOpen:$app"
            if (hintKey != lastHintKey) {
                lastHintKey = hintKey
                pendingWrongTapAt = 0L
                val onSliderPrompt = app == guide.settingsPackage && !dialogOpen &&
                    (hint.message == R.string.font_increase || hint.message == R.string.font_slider)
                if (!onSliderPrompt) {
                    hintOverrideUntil = 0L
                    hintOverrideText = ""
                }
            }
            val baseText = if (dialogOpen) local.getString(R.string.font_dialog)
            else local.getString(hint.message, hint.target?.label.orEmpty())

            if (app == guide.settingsPackage && currentScale > lastFontScale) {
                hintOverrideUntil = 0L
                hintOverrideText = ""
            }

            if (app == guide.settingsPackage && currentScale < lastFontScale) {
                pendingWrongTapAt = 0L
                val warn = local.getString(R.string.font_tapped_smaller)
                hintOverrideText = warn
                hintOverrideUntil = now + 4500L
                caption = warn
                speak()
            } else if (pendingWrongTapAt > 0L && now >= pendingWrongTapAt && currentTargetBox != null && targetBox == currentTargetBox && !dialogOpen) {
                pendingWrongTapAt = 0L
                val warn = local.getString(R.string.font_wrong_tap)
                hintOverrideText = warn
                hintOverrideUntil = now + 3500L
                caption = warn
                speak()
            }

            lastFontScale = currentScale
            currentTargetBox = targetBox
            val displayedText = if (now < hintOverrideUntil && hintOverrideText.isNotEmpty()) hintOverrideText else baseText
            overlay?.show(targetBox, displayedText)
            if (now >= hintOverrideUntil && caption != baseText) {
                hintOverrideText = ""
                caption = baseText
                speak()
            } else {
                listen()
            }
            return
        }
        val visible = fresh.controls.filter { it.label.isNotBlank() }
        val keyboard = overlay?.imeVisible == true
        val hasDialog = root.windowId == dialogWindow || app.endsWith(".permissioncontroller")
        if (app != pkg || controls != visible || ime != keyboard || dialog != hasDialog) {
            cancelCapture()
            dialog = hasDialog; reminders.reset(now)
            snapshot++; controls = visible; pkg = app; ime = keyboard; lastChange = now
            if (!confirming) caption = local.getString(R.string.live_wait)
        }
        if (returnFromReply) {
            returnFromReply = false
            if (replyStep.isNotEmpty() && step?.optString("step_id") == replyStep &&
                step?.optString("snapshot_id") == snapshot.toString()) {
                val index = replyIndex
                val command = localCommand(local, replyText)
                when {
                    index != null -> select(index)
                    command == R.string.live_stop -> { stopGuide(); return }
                    command == R.string.live_repeat -> speak()
                    command == R.string.live_slower -> { slowSpeech = true; voice?.setSpeechRate(.72f); speak() }
                    command == R.string.live_back -> { caption = local.getString(R.string.live_back_hint); speak() }
                    else -> { goal = replyText; step = null; sent = -1; panel() }
                }
            }
            replyText = ""; replyStep = ""; replyIndex = null
        }
        if (!ready && now >= retryAt) connect()
        render()
        if (ready && !pending && (confirming || step != null)) listen()
        if (!ready || pending || confirming || now - lastChange < 450) return
        if (sent == snapshot && gesture == null && step?.optString("kind")?.startsWith("GUIDE_") == true &&
            caption != local.getString(R.string.live_pending)) {
            val reminder = reminders.next(now)
            if (reminder > 0) {
                val hint = local.getString(if (reminder == 1) R.string.live_remind_one else R.string.live_remind_two)
                caption = hint + " " + step!!.getString("caption")
                play(hint + " " + step!!.optString("say", step!!.getString("caption"))); render()
            }
        }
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
            .put("package",pkg).put("dialog",dialog).put("ime_visible",ime).put("elements",elements)
    }
    private fun render() {
        if (!entered) return
        val target = step?.takeIf { !confirming && it.optString("snapshot_id") == snapshot.toString() }?.optString("target")
        val badges = if (!confirming && step?.optString("snapshot_id") == snapshot.toString())
            choices().mapNotNull { id -> controls.find { it.id == id }?.box } else emptyList()
        val displayed = if (pending && ready && !confirming) local.getString(R.string.live_thinking) else caption
        overlay?.show(controls.firstOrNull { it.id == target }?.box, displayed, badges)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if ((goal.isEmpty() && !awaitingGoal) || event == null || awaitingReply != null) return
        val eventPkg = event.packageName?.toString()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && eventPkg != packageName)
            dialogWindow = event.windowId.takeIf { event.className?.toString()?.contains("Dialog", ignoreCase = true) == true }
        val guide = fontGuide
        if (guide != null) {
            if (!confirming && event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED &&
                (eventPkg == guide.settingsPackage || eventPkg == launcher)
            ) {
                val box = currentTargetBox
                if (box != null) {
                    val bounds = Rect()
                    event.source?.getBoundsInScreen(bounds)
                    if (!bounds.isEmpty && !Rect.intersects(bounds, box)) {
                        pendingWrongTapAt = SystemClock.elapsedRealtime() + 450L
                    }
                }
            }
            return
        }
        if (eventPkg != pkg) return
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
        finishing = false
        handler.removeCallbacks(finishTimeout)
        disableSessionMic()
        stopService(Intent(this, SessionMicrophone::class.java))
        micFailed = false
        fontGuide = null
        awaitingGoal = false
        tryoutPrompted = false
        reachedSettings = false
        currentTargetBox = null
        pendingWrongTapAt = 0L
        lastHintKey = ""
        hintOverrideText = ""
        hintOverrideUntil = 0L
        lastFontScale = 1f
        handler.removeCallbacks(tick); connection?.close(); connection = null
        overlay?.close(); overlay = null; silence(); voice?.shutdown(); voice = null
        awaitingReply = null; returnFromReply = false; replyText = ""; replyIndex = null; replyStep = ""; dialogWindow = null; dialog = false
        goal = ""; caption = ""; controls = emptyList(); pkg = ""; step = null; gesture = null
        entered = false; confirming = false; ready = false; pending = false; canSpeak = false
    }
    override fun onInterrupt() { stopGuide() }
    override fun onDestroy() { stopGuide(); instance = null; super.onDestroy() }
}
