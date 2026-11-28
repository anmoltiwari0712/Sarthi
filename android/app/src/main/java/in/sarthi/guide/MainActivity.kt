package `in`.sarthi.guide

import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private enum class LaunchStage {
    SPLASH,
    ONBOARDING,
    PERMISSIONS,
    MAIN,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("guide", MODE_PRIVATE)
        val reducedMotion = Settings.Global.getFloat(
            contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
        setContent {
            var launchStage by rememberSaveable { mutableStateOf(LaunchStage.SPLASH) }
            var launchPopupDismissed by rememberSaveable { mutableStateOf(false) }
            var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
            var language by rememberSaveable { mutableStateOf(prefs.getString("language", "en") ?: "en") }
            val localized = remember(language) {
                val config = Configuration(resources.configuration)
                config.setLocale(Locale.forLanguageTag(language))
                createConfigurationContext(config)
            }
            CompositionLocalProvider(
                LocalContext provides localized,
                androidx.activity.compose.LocalActivityResultRegistryOwner provides this@MainActivity,
                androidx.activity.compose.LocalActivity provides this@MainActivity,
            ) {
                val permState = rememberSarthiPermissionState()
                val showLaunchPopup =
                    launchStage == LaunchStage.SPLASH && !launchPopupDismissed && !permState.allGranted
                MaterialTheme(
                    colorScheme = lightColorScheme(
                        primary = Ink,
                        surface = Paper,
                        background = Paper,
                        onSurface = Ink,
                    ),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Crossfade(
                            targetState = launchStage,
                            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 380),
                            label = "launchTransition",
                        ) { stage ->
                            when (stage) {
                                LaunchStage.SPLASH -> SplashScreen(autoAdvance = !showLaunchPopup) {
                                    launchStage = LaunchStage.ONBOARDING
                                }
                                LaunchStage.ONBOARDING -> OnboardingScreen(
                                    language = language,
                                    selectLanguage = {
                                        language = it
                                        prefs.edit().putString("language", it).apply()
                                    },
                                    onComplete = {
                                        val allReady = readSarthiPermissions(this@MainActivity).allGranted
                                        launchStage = if (allReady) LaunchStage.MAIN else LaunchStage.PERMISSIONS
                                    },
                                )
                                LaunchStage.PERMISSIONS -> PermissionsGateScreen(
                                    onReady = { launchStage = LaunchStage.MAIN },
                                )
                                LaunchStage.MAIN -> MainShell(
                                    currentTab = currentTab,
                                    onSelectTab = { currentTab = it },
                                    language = language,
                                    selectLanguage = {
                                        language = it
                                        prefs.edit().putString("language", it).apply()
                                    },
                                    onReplaySplash = { launchStage = LaunchStage.SPLASH },
                                )
                            }
                        }
                        if (showLaunchPopup) {
                            LaunchPermissionsPopup(
                                onDismiss = { launchPopupDismissed = true },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    language: String,
    selectLanguage: (String) -> Unit,
    onReplaySplash: () -> Unit,
) {
    var showPermsPopup by rememberSaveable { mutableStateOf(false) }
    var pendingTryOut by rememberSaveable { mutableStateOf(false) }
    var issue by remember { mutableStateOf("") }

    val permState = rememberSarthiPermissionState()
    val launcher = rememberLiveGuidanceLauncher(language)

    fun launchTryOut() {
        issue = ""
        launcher.startTryOut(
            onSuccess = { issue = "" },
            onIssue = { issue = it },
        )
    }

    fun startVoiceGuideFromHome() {
        if (permState.allGranted) {
            launchTryOut()
        } else {
            pendingTryOut = true
            showPermsPopup = true
        }
    }

    LaunchedEffect(permState.allGranted, pendingTryOut) {
        if (permState.allGranted && pendingTryOut) {
            pendingTryOut = false
            showPermsPopup = false
            launchTryOut()
        }
    }

    Scaffold(
        containerColor = Paper,
        bottomBar = {
            SarthiBottomBar(
                selectedTab = currentTab,
                onSelect = { target ->
                    if (target == AppTab.MIC) {
                        startVoiceGuideFromHome()
                    } else {
                        onSelectTab(target)
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (currentTab) {
                AppTab.HOME, AppTab.MIC -> HomePage(
                    language = language,
                    selectLanguage = selectLanguage,
                    issue = issue,
                    onStartTryOut = ::startVoiceGuideFromHome,
                    onOpenPermissions = { showPermsPopup = true },
                )
                AppTab.SETTINGS -> SettingsPage(
                    language = language,
                    selectLanguage = selectLanguage,
                )
                AppTab.PROFILE -> ProfilePage(
                    language = language,
                    selectLanguage = selectLanguage,
                    onReplaySplash = {
                        onSelectTab(AppTab.HOME)
                        onReplaySplash()
                    },
                )
            }
        }
    }

    if (showPermsPopup) {
        LaunchPermissionsPopup(
            onDismiss = {
                showPermsPopup = false
                pendingTryOut = false
            },
        )
    }
}
