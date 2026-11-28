package `in`.sarthi.guide

import android.Manifest
import android.content.res.Configuration
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class OnboardingTile(
    val badge: Int,
    val title: Int,
    val desc: Int,
    val perk1: Int,
    val perk2: Int,
    val kind: Int,
)

private val introTiles = listOf(
    OnboardingTile(R.string.tile1_badge, R.string.tile1_title, R.string.tile1_desc, R.string.tile1_perk1, R.string.tile1_perk2, 0),
    OnboardingTile(R.string.tile2_badge, R.string.tile2_title, R.string.tile2_desc, R.string.tile2_perk1, R.string.tile2_perk2, 1),
    OnboardingTile(R.string.tile3_badge, R.string.tile3_title, R.string.tile3_desc, R.string.tile3_perk1, R.string.tile3_perk2, 2),
)

private const val TOTAL_PAGES = 7

@Composable
internal fun OnboardingScreen(
    language: String,
    selectLanguage: (String) -> Unit,
    onComplete: () -> Unit,
) {
    val context = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val largeType = baseConfig.fontScale >= 1.5f
    fun label(id: Int) = context.getString(id)

    var profile by remember { mutableStateOf(loadUserProfile(context)) }
    fun updateProfile(next: UserProfile) {
        profile = next
        saveUserProfile(context, next)
    }

    val appContext = context.applicationContext
    val voice = remember(appContext) { OnboardingVoiceController(appContext) }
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

    val pagerState = rememberPagerState(pageCount = { TOTAL_PAGES })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == TOTAL_PAGES - 1
    val slowSpeech = profile.speechPace == "slow"

    fun localizedLabel(lang: String, id: Int, vararg args: Any): String {
        val config = Configuration(baseConfig)
        config.setLocale(Locale.forLanguageTag(lang))
        val targetContext = context.createConfigurationContext(config)
        return if (args.isEmpty()) targetContext.getString(id) else targetContext.getString(id, *args)
    }

    fun spokenPromptFor(page: Int, lang: String, currentProfile: UserProfile): String? = when (page) {
        3 -> localizedLabel(lang, R.string.speak_ask_language)
        4 -> localizedLabel(lang, R.string.speak_ask_name)
        5 -> if (currentProfile.name.isNotBlank()) {
            localizedLabel(lang, R.string.speak_ask_age_named, currentProfile.name)
        } else {
            localizedLabel(lang, R.string.speak_ask_age_self)
        }
        6 -> if (currentProfile.name.isNotBlank()) {
            localizedLabel(lang, R.string.speak_ask_favorites_named, currentProfile.name)
        } else {
            localizedLabel(lang, R.string.speak_ask_favorites_self)
        }
        else -> null
    }

    val latestProfile by rememberUpdatedState(profile)
    val latestLanguage by rememberUpdatedState(language)
    val latestSlowSpeech by rememberUpdatedState(slowSpeech)
    val latestPage by rememberUpdatedState(pagerState.currentPage)
    var unclearAttempts by remember { mutableIntStateOf(0) }
    var askedMicPermission by remember { mutableStateOf(false) }

    fun advanceTo(targetPage: Int) {
        scope.launch {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    lateinit var onSpokenTranscript: (String) -> Unit
    onSpokenTranscript = { spoken ->
        val page = latestPage
        val lang = latestLanguage
        val current = latestProfile
        val slow = latestSlowSpeech

        fun handleCommonIntent(intent: VoiceStepIntent): Boolean {
            return when (intent) {
                VoiceStepIntent.REPEAT -> {
                    val ask = spokenPromptFor(page, lang, current).orEmpty()
                    val msg = localizedLabel(lang, R.string.speak_repeat_prefix, ask)
                    voice.speakAndListen(msg, lang, slow, onTranscript = onSpokenTranscript)
                    true
                }
                VoiceStepIntent.SLOWER -> {
                    val updated = current.copy(speechPace = "slow")
                    updateProfile(updated)
                    val ask = spokenPromptFor(page, lang, updated).orEmpty()
                    val msg = localizedLabel(lang, R.string.speak_slower_prefix, ask)
                    voice.speakAndListen(msg, lang, slow = true, onTranscript = onSpokenTranscript)
                    true
                }
                VoiceStepIntent.SKIP -> {
                    val msg = localizedLabel(lang, R.string.speak_skip_ack)
                    voice.speakThen(msg, lang, slow) {
                        if (page < TOTAL_PAGES - 1) advanceTo(page + 1) else onComplete()
                    }
                    true
                }
                VoiceStepIntent.DONE -> false
            }
        }

        when (page) {
            3 -> {
                val chosen = parseSpokenLanguage(spoken)
                if (chosen != null) {
                    selectLanguage(chosen)
                    val confirm = localizedLabel(chosen, R.string.speak_confirm_language)
                    voice.speakThen(confirm, chosen, slow) { advanceTo(4) }
                } else {
                    val intent = detectVoiceIntent(spoken)
                    if (intent != null && handleCommonIntent(intent)) {
                        // handled
                    } else {
                        unclearAttempts++
                        val msg = if (unclearAttempts <= 1) {
                            localizedLabel(lang, R.string.fallback_lang_1, spoken)
                        } else {
                            localizedLabel(lang, R.string.fallback_lang_2)
                        }
                        voice.speakAndListen(msg, lang, slow, feedbackHint = msg, onTranscript = onSpokenTranscript)
                    }
                }
            }
            4 -> {
                val intent = detectVoiceIntent(spoken)
                if (intent != null && handleCommonIntent(intent)) {
                    // handled
                } else {
                    val extracted = parseSpokenName(spoken)
                    if (isPlausibleSpokenName(spoken, extracted)) {
                        updateProfile(current.copy(name = extracted))
                        val confirm = localizedLabel(lang, R.string.speak_confirm_name, extracted)
                        voice.speakThen(confirm, lang, slow) { advanceTo(5) }
                    } else {
                        unclearAttempts++
                        val msg = if (unclearAttempts <= 1) {
                            localizedLabel(lang, R.string.fallback_name_1, spoken)
                        } else {
                            localizedLabel(lang, R.string.fallback_name_2)
                        }
                        voice.speakAndListen(msg, lang, slow, feedbackHint = msg, onTranscript = onSpokenTranscript)
                    }
                }
            }
            5 -> {
                val intent = detectVoiceIntent(spoken)
                if (intent != null && handleCommonIntent(intent)) {
                    // handled
                } else {
                    val parsedAge = parseSpokenAge(spoken)
                    if (parsedAge != null) {
                        updateProfile(current.copy(age = parsedAge))
                        val confirm = localizedLabel(lang, R.string.speak_confirm_age, parsedAge)
                        voice.speakThen(confirm, lang, slow) { advanceTo(6) }
                    } else {
                        unclearAttempts++
                        val msg = if (unclearAttempts <= 1) {
                            localizedLabel(lang, R.string.fallback_age_1, spoken)
                        } else {
                            localizedLabel(lang, R.string.fallback_age_2)
                        }
                        voice.speakAndListen(msg, lang, slow, feedbackHint = msg, onTranscript = onSpokenTranscript)
                    }
                }
            }
            6 -> {
                val parsed = parseSpokenFavoritesAndPace(spoken)
                val intent = detectVoiceIntent(spoken)
                if (parsed.toggledFavorites.isNotEmpty() || parsed.speechPace != null) {
                    val updatedPace = parsed.speechPace ?: current.speechPace
                    val nextSlow = updatedPace == "slow"
                    updateProfile(
                        current.copy(
                            favorites = current.favorites + parsed.toggledFavorites,
                            speechPace = updatedPace,
                        ),
                    )
                    if (intent == VoiceStepIntent.DONE) {
                        val msg = localizedLabel(lang, R.string.speak_confirm_done)
                        voice.speakThen(msg, lang, nextSlow) { onComplete() }
                    } else if (parsed.toggledFavorites.isNotEmpty()) {
                        val names = parsed.toggledFavorites.mapNotNull { id ->
                            favoriteNavOptions.find { it.id == id }?.let { localizedLabel(lang, it.labelRes) }
                        }.joinToString(", ")
                        val msg = localizedLabel(lang, R.string.speak_confirm_favorites, names)
                        voice.speakAndListen(msg, lang, nextSlow, onTranscript = onSpokenTranscript)
                    } else {
                        val msg = localizedLabel(lang, R.string.speak_confirm_pace_only)
                        voice.speakAndListen(msg, lang, nextSlow, onTranscript = onSpokenTranscript)
                    }
                } else if (intent == VoiceStepIntent.DONE || intent == VoiceStepIntent.SKIP) {
                    val msg = localizedLabel(lang, R.string.speak_confirm_done)
                    voice.speakThen(msg, lang, slow) { onComplete() }
                } else if (intent != null && handleCommonIntent(intent)) {
                    // handled
                } else {
                    unclearAttempts++
                    val msg = if (unclearAttempts <= 1) {
                        localizedLabel(lang, R.string.fallback_fav_1, spoken)
                    } else {
                        localizedLabel(lang, R.string.fallback_fav_2)
                    }
                    voice.speakAndListen(msg, lang, slow, feedbackHint = msg, onTranscript = onSpokenTranscript)
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && latestPage >= 3 && voice.phase != VoiceOrbPhase.SPEAKING) {
            voice.startListening(latestLanguage, onSpokenTranscript)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        unclearAttempts = 0
        voice.resetStep()
        val page = pagerState.currentPage
        val prompt = spokenPromptFor(page, latestLanguage, latestProfile)
        if (prompt != null) {
            if (!askedMicPermission && context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                askedMicPermission = true
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            delay(260L)
            voice.speakAndListen(
                prompt = prompt,
                languageCode = latestLanguage,
                slow = latestSlowSpeech,
                autoListen = true,
                onTranscript = onSpokenTranscript,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .safeDrawingPadding()
            .padding(horizontal = 22.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Lime),
                contentAlignment = Alignment.Center,
            ) {
                SarthiWave(Modifier.size(21.dp), Ink)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Sarthi · ${pagerState.currentPage + 1}/$TOTAL_PAGES",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MutedSage,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    voice.stopAll()
                    saveUserProfile(context, profile)
                    onComplete()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = label(R.string.onboarding_skip),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { index ->
            when (index) {
                0, 1, 2 -> IntroTileContent(
                    tile = introTiles[index],
                    compact = largeType,
                    label = ::label,
                )
                3 -> VoiceLanguageTile(
                    voice = voice,
                    language = language,
                    selectLanguage = selectLanguage,
                    slowSpeech = slowSpeech,
                    compact = largeType,
                    prompt = spokenPromptFor(3, language, profile).orEmpty(),
                    onTranscript = onSpokenTranscript,
                    label = ::label,
                )
                4 -> VoiceNameTile(
                    voice = voice,
                    language = language,
                    profile = profile,
                    onProfileChange = ::updateProfile,
                    slowSpeech = slowSpeech,
                    compact = largeType,
                    prompt = spokenPromptFor(4, language, profile).orEmpty(),
                    onTranscript = onSpokenTranscript,
                    label = ::label,
                )
                5 -> VoiceAgeTile(
                    voice = voice,
                    language = language,
                    profile = profile,
                    onProfileChange = ::updateProfile,
                    slowSpeech = slowSpeech,
                    compact = largeType,
                    prompt = spokenPromptFor(5, language, profile).orEmpty(),
                    onTranscript = onSpokenTranscript,
                    label = ::label,
                )
                else -> VoiceFavoritesTile(
                    voice = voice,
                    language = language,
                    profile = profile,
                    onProfileChange = ::updateProfile,
                    slowSpeech = slowSpeech,
                    compact = largeType,
                    prompt = spokenPromptFor(6, language, profile).orEmpty(),
                    onTranscript = onSpokenTranscript,
                    label = ::label,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(TOTAL_PAGES) { index ->
                val selected = pagerState.currentPage == index
                val width by animateDpAsState(if (selected) 20.dp else 7.dp, label = "dotW")
                val color by animateColorAsState(if (selected) Ink else CardBorder, label = "dotC")
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(7.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pagerState.currentPage > 0) {
                OutlinedButton(
                    onClick = {
                        voice.stopAll()
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.heightIn(min = 52.dp),
                ) {
                    Text(label(R.string.onboarding_back), color = Ink, fontSize = 16.sp)
                }
            }
            Button(
                onClick = {
                    voice.stopAll()
                    saveUserProfile(context, profile)
                    if (isLast) {
                        onComplete()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
            ) {
                Text(
                    text = label(if (isLast) R.string.onboarding_start else R.string.onboarding_next) + " →",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun IntroTileContent(
    tile: OnboardingTile,
    compact: Boolean,
    label: (Int) -> String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            color = if (tile.kind == 1) Ink else CardSurface,
            shape = RoundedCornerShape(24.dp),
            border = if (tile.kind == 1) null else BorderStroke(1.dp, CardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 136.dp else 186.dp),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (tile.kind) {
                    0 -> GuidanceTileGraphic()
                    1 -> PrivacyTileGraphic()
                    else -> LanguagesTileGraphic()
                }
            }
        }

        TileBadge(label(tile.badge))

        Text(
            text = label(tile.title),
            fontFamily = FontFamily.Serif,
            fontSize = if (compact) 26.sp else 32.sp,
            lineHeight = if (compact) 32.sp else 38.sp,
            color = Ink,
        )

        Text(
            text = label(tile.desc),
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = MutedSage,
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PerkRow(label(tile.perk1))
            PerkRow(label(tile.perk2))
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun VoiceLanguageTile(
    voice: OnboardingVoiceController,
    language: String,
    selectLanguage: (String) -> Unit,
    slowSpeech: Boolean,
    compact: Boolean,
    prompt: String,
    onTranscript: (String) -> Unit,
    label: (Int) -> String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TileBadge(label(R.string.tile_lang_badge))

        Text(
            text = label(R.string.tile_lang_title),
            fontFamily = FontFamily.Serif,
            fontSize = if (compact) 25.sp else 31.sp,
            lineHeight = if (compact) 31.sp else 37.sp,
            color = Ink,
        )

        Text(
            text = label(R.string.tile_lang_desc),
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = MutedSage,
        )

        SiriVoiceOrb(
            controller = voice,
            languageCode = language,
            promptToSpeak = prompt,
            slowSpeech = slowSpeech,
            onTranscript = onTranscript,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            appLanguages.forEach { (code, name) ->
                val selected = code == language
                Surface(
                    color = if (selected) ActivePill else CardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, if (selected) Ink else CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.RadioButton) { selectLanguage(code) },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = name,
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = Ink,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun VoiceNameTile(
    voice: OnboardingVoiceController,
    language: String,
    profile: UserProfile,
    onProfileChange: (UserProfile) -> Unit,
    slowSpeech: Boolean,
    compact: Boolean,
    prompt: String,
    onTranscript: (String) -> Unit,
    label: (Int) -> String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TileBadge(label(R.string.tile_name_badge))

        Text(
            text = label(R.string.tile_name_title),
            fontFamily = FontFamily.Serif,
            fontSize = if (compact) 25.sp else 31.sp,
            lineHeight = if (compact) 31.sp else 37.sp,
            color = Ink,
        )

        Text(
            text = label(R.string.tile_name_desc),
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = MutedSage,
        )

        SiriVoiceOrb(
            controller = voice,
            languageCode = language,
            promptToSpeak = prompt,
            slowSpeech = slowSpeech,
            onTranscript = onTranscript,
        )

        OutlinedTextField(
            value = profile.name,
            onValueChange = { onProfileChange(profile.copy(name = it.take(40))) },
            label = { Text(label(R.string.profile_name_label)) },
            placeholder = { Text(label(R.string.tile4_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun VoiceAgeTile(
    voice: OnboardingVoiceController,
    language: String,
    profile: UserProfile,
    onProfileChange: (UserProfile) -> Unit,
    slowSpeech: Boolean,
    compact: Boolean,
    prompt: String,
    onTranscript: (String) -> Unit,
    label: (Int) -> String,
) {
    val context = LocalContext.current
    val titleText = if (profile.name.isNotBlank()) {
        context.getString(R.string.tile_age_title_named, profile.name)
    } else {
        label(R.string.tile_age_title)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TileBadge(label(R.string.tile_age_badge))

        Text(
            text = titleText,
            fontFamily = FontFamily.Serif,
            fontSize = if (compact) 25.sp else 31.sp,
            lineHeight = if (compact) 31.sp else 37.sp,
            color = Ink,
        )

        Text(
            text = label(R.string.tile_age_desc),
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = MutedSage,
        )

        SiriVoiceOrb(
            controller = voice,
            languageCode = language,
            promptToSpeak = prompt,
            slowSpeech = slowSpeech,
            onTranscript = onTranscript,
        )

        OutlinedTextField(
            value = profile.age,
            onValueChange = { raw ->
                onProfileChange(profile.copy(age = raw.filter(Char::isDigit).take(3)))
            },
            label = { Text(label(R.string.tile4_age_label)) },
            placeholder = { Text(label(R.string.tile4_age_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun VoiceFavoritesTile(
    voice: OnboardingVoiceController,
    language: String,
    profile: UserProfile,
    onProfileChange: (UserProfile) -> Unit,
    slowSpeech: Boolean,
    compact: Boolean,
    prompt: String,
    onTranscript: (String) -> Unit,
    label: (Int) -> String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TileBadge(label(R.string.tile_fav_badge))

        Text(
            text = label(R.string.tile5_title),
            fontFamily = FontFamily.Serif,
            fontSize = if (compact) 25.sp else 31.sp,
            lineHeight = if (compact) 31.sp else 37.sp,
            color = Ink,
        )

        Text(
            text = label(R.string.tile5_desc),
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = MutedSage,
        )

        SiriVoiceOrb(
            controller = voice,
            languageCode = language,
            promptToSpeak = prompt,
            slowSpeech = slowSpeech,
            onTranscript = onTranscript,
        )

        Text(
            text = label(R.string.tile5_fav_label),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Ink,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            favoriteNavOptions.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pair.forEach { option ->
                        val selected = option.id in profile.favorites
                        Surface(
                            color = if (selected) ActivePill else CardSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, if (selected) Ink else CardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Checkbox) {
                                    val updated = if (selected) profile.favorites - option.id
                                    else profile.favorites + option.id
                                    onProfileChange(profile.copy(favorites = updated))
                                },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = (if (selected) "✓ " else "") + label(option.labelRes),
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = Ink,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = label(R.string.tile5_pace_label),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Ink,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("normal" to R.string.pace_normal, "slow" to R.string.pace_slow).forEach { (paceId, titleRes) ->
                val selected = profile.speechPace == paceId
                Surface(
                    color = if (selected) Ink else CardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (selected) Ink else CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.RadioButton) {
                            onProfileChange(profile.copy(speechPace = paceId))
                        },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = label(titleRes),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Lime else Ink,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun TileBadge(text: String) {
    Surface(
        color = ActivePill,
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, Color(0xFF9AAF7A)),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            color = Ink,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun PerkRow(text: String) {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Lime),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(12.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.18f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.76f)
                        lineTo(size.width * 0.84f, size.height * 0.24f)
                    }
                    drawPath(
                        path = path,
                        color = Ink,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Medium,
                color = Ink,
            )
        }
    }
}

@Composable
private fun GuidanceTileGraphic() {
    Canvas(Modifier.size(width = 180.dp, height = 136.dp)) {
        val phoneW = size.width * 0.48f
        val phoneH = size.height * 0.88f
        val left = (size.width - phoneW) / 2
        val top = (size.height - phoneH) / 2
        drawRoundRect(
            color = Paper,
            topLeft = Offset(left, top),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
        )
        drawRoundRect(
            color = Ink,
            topLeft = Offset(left, top),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
            style = Stroke(width = 2.5.dp.toPx()),
        )
        val itemLeft = left + 10.dp.toPx()
        val itemW = phoneW - 20.dp.toPx()
        drawRoundRect(
            color = CardBorder,
            topLeft = Offset(itemLeft, top + 18.dp.toPx()),
            size = Size(itemW, 14.dp.toPx()),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        )
        drawRoundRect(
            color = ActivePill,
            topLeft = Offset(itemLeft, top + 40.dp.toPx()),
            size = Size(itemW, 20.dp.toPx()),
            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
        )
        drawRoundRect(
            color = Ink,
            topLeft = Offset(itemLeft, top + 40.dp.toPx()),
            size = Size(itemW, 20.dp.toPx()),
            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
            style = Stroke(width = 2.5.dp.toPx()),
        )
        drawRoundRect(
            color = CardBorder,
            topLeft = Offset(itemLeft, top + 68.dp.toPx()),
            size = Size(itemW, 14.dp.toPx()),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        )
    }
}

@Composable
private fun PrivacyTileGraphic() {
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(120.dp)) {
            drawCircle(Lime.copy(alpha = 0.18f), style = Stroke(1.5.dp.toPx()))
            drawCircle(Lime.copy(alpha = 0.35f), radius = size.minDimension * 0.39f, style = Stroke(1.2.dp.toPx()))
        }
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(Lime),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(34.dp)) {
                val w = size.width
                val h = size.height
                val shield = Path().apply {
                    moveTo(w * 0.50f, h * 0.10f)
                    lineTo(w * 0.84f, h * 0.24f)
                    lineTo(w * 0.84f, h * 0.52f)
                    cubicTo(w * 0.84f, h * 0.74f, w * 0.64f, h * 0.86f, w * 0.50f, h * 0.92f)
                    cubicTo(w * 0.36f, h * 0.86f, w * 0.16f, h * 0.74f, w * 0.16f, h * 0.52f)
                    lineTo(w * 0.16f, h * 0.24f)
                    close()
                }
                drawPath(
                    shield,
                    color = Ink,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val check = Path().apply {
                    moveTo(w * 0.35f, h * 0.52f)
                    lineTo(w * 0.46f, h * 0.64f)
                    lineTo(w * 0.66f, h * 0.40f)
                }
                drawPath(
                    check,
                    color = Ink,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

@Composable
private fun LanguagesTileGraphic() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            SarthiWave(Modifier.size(34.dp), Lime)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("English", "हिन्दी", "தமிழ்").forEach { lang ->
                Surface(
                    color = Paper,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Text(
                        text = lang,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
