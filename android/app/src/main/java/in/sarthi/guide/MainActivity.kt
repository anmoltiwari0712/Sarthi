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
            var draftGoal by rememberSaveable { mutableStateOf("") }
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
                                    draftGoal = draftGoal,
                                    onDraftGoalChange = { draftGoal = it },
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
    draftGoal: String,
    onDraftGoalChange: (String) -> Unit,
    onReplaySplash: () -> Unit,
) {
    Scaffold(
        containerColor = Paper,
        bottomBar = {
            SarthiBottomBar(
                selectedTab = currentTab,
                onSelect = { target ->
                    if (target == AppTab.MIC) {
                        LiveGuide.instance?.stopGuide()
                    }
                    onSelectTab(target)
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
                AppTab.HOME -> HomePage(
                    language = language,
                    selectLanguage = selectLanguage,
                    onOpenMic = { prefill ->
                        if (prefill != null) onDraftGoalChange(prefill)
                        onSelectTab(AppTab.MIC)
                    },
                )
                AppTab.MIC -> MicPage(
                    language = language,
                    goal = draftGoal,
                    onGoalChange = onDraftGoalChange,
                    onGuidanceStarted = { onSelectTab(AppTab.HOME) },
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
}
