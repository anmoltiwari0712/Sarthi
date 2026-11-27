package `in`.sarthi.guide

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import android.speech.RecognizerIntent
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

@Composable
internal fun LiveSetup(language: String) {
    val activity = LocalActivity.current ?: return
    val ctx = LocalContext.current
    fun label(id: Int) = ctx.getString(id)
    var show by remember { mutableStateOf(false) }
    var goal by remember { mutableStateOf("") }
    var issue by remember { mutableStateOf("") }
    var practiced by remember { mutableStateOf(false) }
    val tag = "$language-IN"
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { goal = it.take(500) }
        }
    }
    fun start(home: Boolean) {
        val service = LiveGuide.instance
        if (service == null) {
            activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (!service.begin(goal, tag, home)) { issue = label(R.string.live_private); return }
        show = false
        activity.startActivity(if (home) Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            else Intent(Settings.ACTION_SETTINGS))
        goal = ""
    }
    Button(onClick = { show = true; LiveGuide.instance?.stopGuide() }, modifier = Modifier.fillMaxWidth()) {
        Text(label(R.string.live_setup))
    }
    if (show) AlertDialog(onDismissRequest = { show = false }, title = { Text(label(R.string.live_title)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label(R.string.live_disclosure))
            OutlinedButton(onClick = { practiced = true }) {
                Text(label(if (practiced) R.string.live_practiced else R.string.live_practice))
            }
            OutlinedTextField(value = goal, onValueChange = { goal = it.take(500); issue = "" },
                label = { Text(label(R.string.live_goal)) }, singleLine = true)
            TextButton(onClick = {
                runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)) }
                    .onFailure { issue = label(R.string.live_no_voice) }
            }) { Text(label(R.string.live_speak)) }
            if (LiveGuide.instance == null) OutlinedButton(onClick = { activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text(label(R.string.live_enable))
            }
            if (issue.isNotBlank()) Text(issue)
            Button(onClick = { start(true) }, enabled = goal.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(label(R.string.live_home))
            }
            OutlinedButton(onClick = { start(false) }, enabled = goal.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(label(R.string.live_settings))
            }
        } }, confirmButton = { TextButton(onClick = { show = false }) { Text(label(R.string.close)) } })
}
