package `in`.sarthi.guide

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun LiveSetup(language: String, close: () -> Unit) {
    val activity = LocalActivity.current ?: return
    val ctx = LocalContext.current
    fun label(id: Int) = ctx.getString(id)
    var goal by remember { mutableStateOf("") }
    var issue by remember { mutableStateOf("") }
    var practiced by remember { mutableStateOf(false) }
    val tag = "$language-IN"
    fun start(home: Boolean) {
        val service = LiveGuide.instance
        if (service == null) {
            activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (!service.begin(goal, tag, home)) { issue = label(R.string.live_private); return }
        close()
        activity.startActivity(if (home) Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            else Intent(Settings.ACTION_SETTINGS))
        goal = ""
    }
    var pendingHome by remember { mutableStateOf<Boolean?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingHome?.let(::start)
        pendingHome = null
    }
    fun requestStart(home: Boolean) {
        if (LiveGuide.instance != null && activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingHome = home
            permission.launch(Manifest.permission.RECORD_AUDIO)
        } else start(home)
    }
    AlertDialog(onDismissRequest = close, title = { Text(label(R.string.live_title)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label(R.string.live_disclosure))
            OutlinedButton(onClick = { practiced = true }) {
                Text(label(if (practiced) R.string.live_practiced else R.string.live_practice))
            }
            OutlinedTextField(value = goal, onValueChange = { goal = it.take(500); issue = "" },
                label = { Text(label(R.string.live_goal)) }, singleLine = true)
            VoiceInput(ctx, tag) { goal = it; issue = "" }
            if (LiveGuide.instance == null) OutlinedButton(onClick = { activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text(label(R.string.live_enable))
            }
            if (issue.isNotBlank()) Text(issue)
            Button(onClick = { requestStart(true) }, enabled = goal.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(label(R.string.live_home))
            }
            OutlinedButton(onClick = { requestStart(false) }, enabled = goal.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(label(R.string.live_settings))
            }
        } }, confirmButton = { TextButton(onClick = close) { Text(label(R.string.close)) } })
}
