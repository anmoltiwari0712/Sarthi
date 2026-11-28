package `in`.sarthi.guide

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

internal data class SarthiPermissionState(
    val hasMic: Boolean,
    val hasAccessibility: Boolean,
) {
    val allGranted: Boolean get() = hasMic && hasAccessibility
}

private fun isLiveGuideEnabled(context: Context): Boolean {
    if (LiveGuide.instance != null) return true
    val am = context.getSystemService(AccessibilityManager::class.java)
    val enabledByManager = am
        ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        ?.any { info ->
            val si = info.resolveInfo?.serviceInfo
            si?.packageName == context.packageName && si.name == LiveGuide::class.java.name
        } == true
    if (enabledByManager) return true
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val full = "${context.packageName}/${LiveGuide::class.java.name}"
    val short = "${context.packageName}/.${LiveGuide::class.java.simpleName}"
    return enabled.split(':').any { it.equals(full, ignoreCase = true) || it.equals(short, ignoreCase = true) }
}

internal fun readSarthiPermissions(context: Context): SarthiPermissionState {
    val mic = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val accessibility = isLiveGuideEnabled(context)
    return SarthiPermissionState(hasMic = mic, hasAccessibility = accessibility)
}

@Composable
internal fun rememberSarthiPermissionState(): SarthiPermissionState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tick by remember { mutableIntStateOf(0) }
    val liveService = LiveGuide.instance

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    return remember(tick, liveService) { readSarthiPermissions(context) }
}

private fun runtimePermissionsToRequest(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    } else {
        arrayOf(Manifest.permission.RECORD_AUDIO)
    }

@Composable
internal fun LaunchPermissionsPopup(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val state = rememberSarthiPermissionState()
    fun label(id: Int) = context.getString(id)

    LaunchedEffect(state.allGranted) {
        if (state.allGranted) onDismiss()
    }

    var continueToAccessibility by remember { mutableStateOf(false) }
    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val updated = readSarthiPermissions(context)
        if (updated.allGranted) {
            onDismiss()
        } else if (continueToAccessibility && !updated.hasAccessibility) {
            continueToAccessibility = false
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
    ) {
        Surface(
            color = Paper,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Lime),
                        contentAlignment = Alignment.Center,
                    ) {
                        SarthiWave(Modifier.size(22.dp), Ink)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = label(R.string.perm_popup_title),
                        fontFamily = FontFamily.Serif,
                        fontSize = 22.sp,
                        color = Ink,
                    )
                }

                Text(
                    text = label(R.string.perm_popup_desc),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MutedSage,
                )

                PermissionStatusRow(
                    title = label(R.string.settings_microphone),
                    subtitle = label(R.string.perm_mic_why),
                    granted = state.hasMic,
                    actionLabel = label(R.string.settings_allow_mic),
                    onClick = {
                        continueToAccessibility = false
                        runtimeLauncher.launch(runtimePermissionsToRequest())
                    },
                )

                PermissionStatusRow(
                    title = label(R.string.settings_accessibility),
                    subtitle = label(R.string.perm_access_why),
                    granted = state.hasAccessibility,
                    actionLabel = label(R.string.settings_open_accessibility),
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                )

                Button(
                    onClick = {
                        if (!state.hasMic) {
                            continueToAccessibility = true
                            runtimeLauncher.launch(runtimePermissionsToRequest())
                        } else if (!state.hasAccessibility) {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } else {
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                ) {
                    Text(label(R.string.perm_approve_all), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 44.dp),
                ) {
                    Text(label(R.string.perm_later), color = MutedSage, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
internal fun PermissionsGateScreen(
    onReady: () -> Unit,
) {
    val context = LocalContext.current
    val state = rememberSarthiPermissionState()
    fun label(id: Int) = context.getString(id)

    LaunchedEffect(state.allGranted) {
        if (state.allGranted) onReady()
    }

    var continueToAccessibility by remember { mutableStateOf(false) }
    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val updated = readSarthiPermissions(context)
        if (updated.allGranted) {
            onReady()
        } else if (continueToAccessibility && !updated.hasAccessibility) {
            continueToAccessibility = false
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Lime),
            contentAlignment = Alignment.Center,
        ) {
            SarthiWave(Modifier.size(34.dp), Ink)
        }

        Text(
            text = label(R.string.perm_gate_title),
            fontFamily = FontFamily.Serif,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            color = Ink,
        )

        Text(
            text = label(R.string.perm_gate_desc),
            fontSize = 16.sp,
            lineHeight = 23.sp,
            color = MutedSage,
        )

        PermissionStatusRow(
            title = label(R.string.settings_microphone),
            subtitle = label(R.string.perm_mic_why),
            granted = state.hasMic,
            actionLabel = label(R.string.settings_allow_mic),
            onClick = {
                continueToAccessibility = false
                runtimeLauncher.launch(runtimePermissionsToRequest())
            },
        )

        PermissionStatusRow(
            title = label(R.string.settings_accessibility),
            subtitle = label(R.string.perm_access_why),
            granted = state.hasAccessibility,
            actionLabel = label(R.string.settings_open_accessibility),
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        )

        Spacer(Modifier.weight(1f, fill = false))

        Button(
            onClick = {
                if (!state.hasMic) {
                    continueToAccessibility = true
                    runtimeLauncher.launch(runtimePermissionsToRequest())
                } else if (!state.hasAccessibility) {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                } else {
                    onReady()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp),
        ) {
            Text(
                text = label(
                    if (state.allGranted) R.string.perm_continue_home else R.string.perm_approve_all,
                ),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
) {
    Surface(
        color = if (granted) ActivePill else CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (granted) Color(0xFF9AAF7A) else CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !granted, role = Role.Button, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = if (granted) Ink else WarnSurface,
                    shape = RoundedCornerShape(99.dp),
                ) {
                    Text(
                        text = if (granted) "✓ " + LocalContext.current.getString(R.string.perm_ready)
                        else LocalContext.current.getString(R.string.perm_needed),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (granted) Lime else WarnInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = subtitle,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MutedSage,
            )
            if (!granted) {
                Text(
                    text = "$actionLabel →",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                )
            }
        }
    }
}
