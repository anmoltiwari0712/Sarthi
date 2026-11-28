package `in`.sarthi.guide

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

private fun detectMicPageAction(raw: String): String? {
    val lower = raw.lowercase().trim()
    val exact = when {
        Regex("\\b(clear|reset|change goal|new goal)\\b|साफ़|साफ|हटा|मिटा|बदल|नया लक्ष्य|दूसरा लक्ष्य|தெளிவாக்கு|மாற்று").containsMatchIn(lower) -> "clear"
        Regex("\\b(start from home|from home|open home)\\b|होम से|होम स्क्रीन|घर से|முகப்பிலிருந்து").containsMatchIn(lower) -> "home"
        Regex("\\b(start in settings|open settings|start guidance|begin now|let's start|lets start|start now)\\b|सेटिंग्स से|सेटिंग्स खोल|सेटिंग से|सेटिंग खोल|शुरू कर|शुरू कीजिए|प्रारंभ|चलो शुरू|haan shuru|shuru kar|अமைப்பிலிருந்து").containsMatchIn(lower) -> "settings"
        else -> null
    }
    return exact ?: VoiceSimilarityMatrix.bestMatch(raw, VoiceSimilarityMatrix.micActionMatrix, minThreshold = 0.78)
}

@Composable
internal fun MicPage(
    language: String,
    goal: String,
    onGoalChange: (String) -> Unit,
    onGuidanceStarted: () -> Unit,
) {
    val ctx = LocalContext.current
    val activity = LocalActivity.current
    val largeType = LocalConfiguration.current.fontScale >= 1.5f
    fun label(id: Int) = ctx.getString(id)

    var issue by remember { mutableStateOf("") }
    var practiced by remember { mutableStateOf(false) }
    val launcher = rememberLiveGuidanceLauncher(language)
    val serviceReady = LiveGuide.instance != null
    val profile = remember(language) { loadUserProfile(ctx) }
    val slowSpeech = profile.speechPace == "slow"

    val voice = remember(ctx.applicationContext) { OnboardingVoiceController(ctx.applicationContext) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, voice) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) voice.stopAll()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            voice.release()
        }
    }

    val latestGoal by rememberUpdatedState(goal)
    val latestLanguage by rememberUpdatedState(language)
    val latestSlow by rememberUpdatedState(slowSpeech)

    val askPrompt = if (goal.isBlank()) label(R.string.mic_speak_ask_goal)
    else ctx.getString(R.string.mic_speak_prefill_ready, goal)

    fun startGuidedSession(fromHome: Boolean, spokenGoal: String = latestGoal) {
        voice.stopAll()
        launcher.start(
            goal = spokenGoal,
            home = fromHome,
            onSuccess = {
                onGoalChange("")
                onGuidanceStarted()
            },
        ) { issue = it }
    }

    lateinit var onSpokenGoal: (String) -> Unit
    onSpokenGoal = { spoken ->
        val currentGoal = latestGoal
        val lang = latestLanguage
        val slow = latestSlow
        val intent = detectVoiceIntent(spoken)
        val action = detectMicPageAction(spoken)
        when {
            intent == VoiceStepIntent.REPEAT -> {
                val promptNow = if (currentGoal.isBlank()) ctx.getString(R.string.mic_speak_ask_goal)
                else ctx.getString(R.string.mic_speak_prefill_ready, currentGoal)
                voice.speakAndListen(ctx.getString(R.string.speak_repeat_prefix, promptNow), lang, slow, onTranscript = onSpokenGoal)
            }
            intent == VoiceStepIntent.SLOWER -> {
                val promptNow = if (currentGoal.isBlank()) ctx.getString(R.string.mic_speak_ask_goal)
                else ctx.getString(R.string.mic_speak_prefill_ready, currentGoal)
                voice.speakAndListen(ctx.getString(R.string.speak_slower_prefix, promptNow), lang, slow = true, onTranscript = onSpokenGoal)
            }
            currentGoal.isNotBlank() && action == "clear" -> {
                onGoalChange("")
                issue = ""
                voice.speakAndListen(ctx.getString(R.string.mic_speak_ask_goal), lang, slow, onTranscript = onSpokenGoal)
            }
            currentGoal.isNotBlank() && (action == "settings" || action == "home") -> {
                startGuidedSession(fromHome = action == "home", spokenGoal = currentGoal)
            }
            Regex("password|passcode|\\botp\\b|\\bpin\\b|payment|\\bupi\\b|banking|cvv|पासवर्ड|ओटीपी|கடவுச்சொல்|[@]|\\d{4,}", RegexOption.IGNORE_CASE).containsMatchIn(spoken) -> {
                val warn = ctx.getString(R.string.live_private)
                issue = warn
                voice.speakAndListen(warn, lang, slow, feedbackHint = warn, onTranscript = onSpokenGoal)
            }
            cleanLabel(spoken.take(64)).isBlank() -> {
                val msg = ctx.getString(R.string.mic_speak_goal_unclear, spoken)
                voice.speakAndListen(msg, lang, slow, feedbackHint = msg, onTranscript = onSpokenGoal)
            }
            else -> {
                val cleanGoal = spoken.trim().take(500)
                onGoalChange(cleanGoal)
                issue = ""
                val confirm = ctx.getString(R.string.mic_speak_goal_ready, cleanGoal)
                voice.speakAndListen(confirm, lang, slow, onTranscript = onSpokenGoal)
            }
        }
    }

    var askedPermission by remember { mutableStateOf(false) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && voice.phase != VoiceOrbPhase.SPEAKING) {
            voice.startListening(latestLanguage, onSpokenGoal)
        }
    }

    LaunchedEffect(language) {
        voice.resetStep()
        if (!askedPermission && ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            askedPermission = true
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
        delay(160L)
        voice.speakAndListen(
            prompt = if (latestGoal.isBlank()) ctx.getString(R.string.mic_speak_ask_goal)
            else ctx.getString(R.string.mic_speak_prefill_ready, latestGoal),
            languageCode = language,
            slow = slowSpeech,
            autoListen = true,
            onTranscript = onSpokenGoal,
        )
        listOf(
            R.string.font_scroll,
            R.string.font_increase,
            R.string.font_success,
            R.string.voice_confirm_hint,
            R.string.voice_finished,
        ).forEach { id -> voice.prefetch(ctx.getString(id), language, slowSpeech) }
        voice.prefetch(ctx.getString(R.string.font_open, "Display & touch"), language, slowSpeech)
        voice.prefetch(ctx.getString(R.string.font_open, "Display size and text"), language, slowSpeech)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label(R.string.live_title),
                fontFamily = FontFamily.Serif,
                fontSize = if (largeType) 28.sp else 34.sp,
                color = Ink,
                modifier = Modifier.weight(1f),
            )
            Surface(
                color = ActivePill,
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, Color(0xFF9AAF7A)),
            ) {
                Text(
                    text = appLanguages.getValue(language),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = label(R.string.mic_subtitle),
            fontSize = 16.sp,
            lineHeight = 23.sp,
            color = MutedSage,
        )

        Spacer(Modifier.height(18.dp))

        if (!serviceReady) {
            Surface(
                color = WarnSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, WarnBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = label(R.string.home_status_setup),
                        color = WarnInk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    Button(
                        onClick = {
                            voice.stopAll()
                            activity?.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(label(R.string.live_enable))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        SiriVoiceOrb(
            controller = voice,
            languageCode = language,
            promptToSpeak = askPrompt,
            slowSpeech = slowSpeech,
            onTranscript = onSpokenGoal,
        )

        Spacer(Modifier.height(16.dp))

        Surface(
            color = CardSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = goal,
                    onValueChange = {
                        onGoalChange(it.take(500))
                        issue = ""
                    },
                    label = { Text(label(R.string.live_goal)) },
                    placeholder = { Text(label(R.string.mic_goal_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                )

                if (goal.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = {
                                onGoalChange("")
                                issue = ""
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(label(R.string.mic_clear), color = MutedSage)
                        }
                    }
                }

                if (issue.isNotBlank()) {
                    Surface(
                        color = WarnSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WarnBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = issue,
                            color = WarnInk,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Button(
                    onClick = { startGuidedSession(fromHome = true) },
                    enabled = goal.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(label(R.string.live_home), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { startGuidedSession(fromHome = false) },
                    enabled = goal.isNotBlank(),
                    border = BorderStroke(1.dp, Ink.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(label(R.string.live_settings), fontSize = 16.sp, color = Ink)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        OutlinedButton(
            onClick = { practiced = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (practiced) Color(0xFF3E7B42) else CardBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (practiced) ActivePill else Color.Transparent,
            ),
        ) {
            Text(
                text = label(if (practiced) R.string.live_practiced else R.string.live_practice),
                color = Ink,
                fontSize = 15.sp,
            )
        }

        Spacer(Modifier.height(16.dp))

        Surface(
            color = CardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = label(R.string.mic_disclosure_title),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Ink,
                )
                Text(
                    text = label(R.string.live_disclosure),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MutedSage,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
