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
) {
    fun start(goal: String, home: Boolean, onSuccess: () -> Unit = {}, onIssue: (String) -> Unit) {
        launch(goal, home, onSuccess, onIssue)
    }
}

@Composable
internal fun rememberLiveGuidanceLauncher(language: String): LiveGuidanceLauncher {
    val activity = LocalActivity.current
    val ctx = LocalContext.current
    val tag = "$language-IN"

    var pendingRequest by remember {
        mutableStateOf<Triple<String, Boolean, Pair<() -> Unit, (String) -> Unit>>?>(null)
    }

    fun executeStart(goal: String, home: Boolean, onSuccess: () -> Unit, onIssue: (String) -> Unit) {
        val currentActivity = activity ?: return
        val service = LiveGuide.instance
        if (service == null) {
            currentActivity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (!service.begin(goal, tag, home)) {
            onIssue(ctx.getString(R.string.live_private))
            return
        }
        onSuccess()
        currentActivity.startActivity(
            if (home) Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            else Intent(Settings.ACTION_SETTINGS),
        )
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        val pending = pendingRequest
        pendingRequest = null
        if (pending != null) {
            executeStart(pending.first, pending.second, pending.third.first, pending.third.second)
        }
    }

    return remember(activity, ctx, tag) {
        LiveGuidanceLauncher { goal, home, onSuccess, onIssue ->
            val currentActivity = activity ?: return@LiveGuidanceLauncher
            if (LiveGuide.instance != null &&
                currentActivity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
            ) {
                pendingRequest = Triple(goal, home, onSuccess to onIssue)
                permission.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                executeStart(goal, home, onSuccess, onIssue)
            }
        }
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
