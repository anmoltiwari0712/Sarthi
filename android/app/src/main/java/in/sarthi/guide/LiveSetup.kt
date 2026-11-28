package `in`.sarthi.guide

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal class LiveGuidanceLauncher(
    private val launch: (goal: String, home: Boolean, onSuccess: () -> Unit, onIssue: (String) -> Unit) -> Unit,
    private val launchTryOut: (onSuccess: () -> Unit, onIssue: (String) -> Unit) -> Unit = { _, _ -> },
) {
    fun start(goal: String, home: Boolean, onSuccess: () -> Unit = {}, onIssue: (String) -> Unit) {
        launch(goal, home, onSuccess, onIssue)
    }

    fun startTryOut(onSuccess: () -> Unit = {}, onIssue: (String) -> Unit) {
        launchTryOut(onSuccess, onIssue)
    }
}

@Composable
internal fun rememberLiveGuidanceLauncher(language: String): LiveGuidanceLauncher {
    val activity = LocalActivity.current
    val ctx = LocalContext.current
    val tag = "$language-IN"

    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun ensureAccessibilityAndRun(action: () -> Unit) {
        val currentActivity = activity ?: return
        if (LiveGuide.instance == null) {
            currentActivity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        action()
    }

    fun executeGoalStart(goal: String, home: Boolean, onSuccess: () -> Unit, onIssue: (String) -> Unit) {
        val currentActivity = activity ?: return
        ensureAccessibilityAndRun {
            val service = LiveGuide.instance ?: return@ensureAccessibilityAndRun
            if (!service.begin(goal, tag, home)) {
                onIssue(ctx.getString(R.string.live_private))
                return@ensureAccessibilityAndRun
            }
            onSuccess()
            currentActivity.startActivity(
                if (home) Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                else Intent(Settings.ACTION_SETTINGS),
            )
        }
    }

    fun executeTryOutStart(onSuccess: () -> Unit, onIssue: (String) -> Unit) {
        val currentActivity = activity ?: return
        ensureAccessibilityAndRun {
            val service = LiveGuide.instance ?: return@ensureAccessibilityAndRun
            if (!service.beginOpenEnded(tag)) {
                onIssue(ctx.getString(R.string.live_setup))
                return@ensureAccessibilityAndRun
            }
            onSuccess()
            currentActivity.startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            )
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        val pending = pendingAction
        pendingAction = null
        pending?.invoke()
    }

    fun runWithPermissions(action: () -> Unit) {
        val currentActivity = activity ?: return
        if (LiveGuide.instance != null &&
            currentActivity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingAction = action
            permission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            action()
        }
    }

    return remember(activity, ctx, tag) {
        LiveGuidanceLauncher(
            launch = { goal, home, onSuccess, onIssue ->
                runWithPermissions { executeGoalStart(goal, home, onSuccess, onIssue) }
            },
            launchTryOut = { onSuccess, onIssue ->
                runWithPermissions { executeTryOutStart(onSuccess, onIssue) }
            },
        )
    }
}

@Composable
internal fun LiveSetup(language: String, close: () -> Unit) {
    val activity = LocalActivity.current ?: return
    val ctx = LocalContext.current
    fun label(id: Int) = ctx.getString(id)
    var goal by remember { mutableStateOf("") }
    var issue by remember { mutableStateOf("") }
    var practiced by remember { mutableStateOf(false) }
    val tag = "$language-IN"
    val launcher = rememberLiveGuidanceLauncher(language)

    AlertDialog(
        onDismissRequest = close,
        title = { Text(label(R.string.live_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label(R.string.live_disclosure))
                OutlinedButton(onClick = { practiced = true }) {
                    Text(label(if (practiced) R.string.live_practiced else R.string.live_practice))
                }
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it.take(500); issue = "" },
                    label = { Text(label(R.string.live_goal)) },
                    singleLine = true,
                )
                VoiceInput(ctx, tag) { goal = it; issue = "" }
                if (LiveGuide.instance == null) {
                    OutlinedButton(onClick = { activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                        Text(label(R.string.live_enable))
                    }
                }
                if (issue.isNotBlank()) Text(issue)
                Button(
                    onClick = {
                        launcher.start(goal, home = true, onSuccess = { close(); goal = "" }) { issue = it }
                    },
                    enabled = goal.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(label(R.string.live_home))
                }
                OutlinedButton(
                    onClick = {
                        launcher.start(goal, home = false, onSuccess = { close(); goal = "" }) { issue = it }
                    },
                    enabled = goal.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(label(R.string.live_settings))
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(label(R.string.close)) } },
    )
}
