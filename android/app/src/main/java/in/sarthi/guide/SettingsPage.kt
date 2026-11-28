package `in`.sarthi.guide

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

private val healthHttp = OkHttpClient.Builder().callTimeout(4, TimeUnit.SECONDS).build()

@Composable
internal fun SettingsPage(
    language: String,
    selectLanguage: (String) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val configuration = LocalConfiguration.current
    val largeType = configuration.fontScale >= 1.5f
    fun label(id: Int) = context.getString(id)

    var micGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var brainState by remember { mutableStateOf<String?>(null) }
    var checkingBrain by remember { mutableStateOf(false) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                micGranted =
                    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
    }

    fun checkBrain() {
        if (checkingBrain) return
        checkingBrain = true
        val handler = Handler(Looper.getMainLooper())
        Thread {
            val ok = runCatching {
                healthHttp.newCall(Request.Builder().url("http://127.0.0.1:8080/healthz").build())
                    .execute().use { it.isSuccessful }
            }.getOrDefault(false)
            handler.post {
                checkingBrain = false
                brainState = if (ok) label(R.string.settings_brain_online) else label(R.string.settings_brain_offline)
            }
        }.start()
    }

    val serviceReady = LiveGuide.instance != null
    val fontScaleText = String.format(Locale.US, "%.2fx", configuration.fontScale)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Text(
            text = label(R.string.settings_title),
            fontFamily = FontFamily.Serif,
            fontSize = if (largeType) 28.sp else 34.sp,
            color = Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label(R.string.settings_subtitle),
            fontSize = 16.sp,
            lineHeight = 23.sp,
            color = MutedSage,
        )

        Spacer(Modifier.height(22.dp))

        SectionTitle(label(R.string.settings_language))
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            appLanguages.forEach { (code, name) ->
                val selected = code == language
                Surface(
                    color = if (selected) ActivePill else CardSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (selected) Ink else CardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.RadioButton) { selectLanguage(code) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = name,
                            fontSize = 17.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = Ink,
                            modifier = Modifier.weight(1f),
                        )
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = Ink),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        SectionTitle(label(R.string.settings_permissions))
        Spacer(Modifier.height(10.dp))
        Surface(
            color = CardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingActionRow(
                    title = label(R.string.settings_accessibility),
                    status = label(if (serviceReady) R.string.settings_enabled else R.string.settings_disabled),
                    active = serviceReady,
                    buttonLabel = label(R.string.settings_open_accessibility),
                    onClick = { activity?.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                )
                HorizontalDivider(color = CardBorder)
                SettingActionRow(
                    title = label(R.string.settings_microphone),
                    status = label(if (micGranted) R.string.settings_granted else R.string.settings_disabled),
                    active = micGranted,
                    buttonLabel = if (micGranted) null else label(R.string.settings_allow_mic),
                    onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        SectionTitle(label(R.string.settings_comfort))
        Spacer(Modifier.height(10.dp))
        Surface(
            color = CardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingActionRow(
                    title = label(R.string.settings_font_scale),
                    status = fontScaleText,
                    active = true,
                    buttonLabel = label(R.string.settings_open_display),
                    onClick = {
                        val currentActivity = activity ?: return@SettingActionRow
                        runCatching {
                            currentActivity.startActivity(Intent("android.settings.TEXT_READING_SETTINGS"))
                        }.onFailure {
                            currentActivity.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        SectionTitle(label(R.string.settings_brain))
        Spacer(Modifier.height(10.dp))
        Surface(
            color = CardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "http://127.0.0.1:8080",
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    fontSize = 15.sp,
                )
                if (brainState != null) {
                    StatusChip(
                        text = brainState.orEmpty(),
                        active = brainState == label(R.string.settings_brain_online),
                    )
                }
                OutlinedButton(
                    onClick = { checkBrain() },
                    enabled = !checkingBrain,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        text = label(if (checkingBrain) R.string.settings_brain_checking else R.string.settings_brain_check),
                        color = Ink,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontFamily = FontFamily.Serif,
        fontSize = 20.sp,
        color = Ink,
    )
}

@Composable
private fun SettingActionRow(
    title: String,
    status: String,
    active: Boolean,
    buttonLabel: String?,
    onClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            StatusChip(text = status, active = active)
        }
        if (buttonLabel != null) {
            OutlinedButton(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Ink.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(buttonLabel, color = Ink)
            }
        }
    }
}
