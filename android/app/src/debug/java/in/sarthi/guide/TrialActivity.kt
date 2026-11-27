package `in`.sarthi.guide

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class TrialActivity : ComponentActivity() {
    private var check: SpeechCheck? = null
    private var result by mutableStateOf("")
    private var connected by mutableStateOf(false)
    private var hasMic by mutableStateOf(false)
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { hasMic = it }
    override fun onResume() {
        super.onResume()
        connected = TrialService.current != null
        hasMic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lang = intent.getStringExtra("language") ?: "en"
        val local = createConfigurationContext(Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) })
        val ink = Color(0xFF233E2C)
        setContent {
            var agreed by rememberSaveable { mutableStateOf(false) }
            var issue by rememberSaveable { mutableStateOf("") }
            MaterialTheme(colorScheme = lightColorScheme(primary = ink, surface = Color(0xFFFAF8F2))) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).safeDrawingPadding()
                    .verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TextButton(onClick = { finish() }) { Text(local.getString(R.string.trial_back)) }
                    Text(local.getString(R.string.trial_open), fontSize = 34.sp, lineHeight = 40.sp, fontFamily = FontFamily.Serif)
                    Text(local.getString(R.string.trial_disclosure), fontSize = 17.sp, lineHeight = 25.sp)
                    if (!agreed) Button(onClick = { agreed = true }) { Text(local.getString(R.string.trial_agree)) }
                    else {
                        if (!connected) Button(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                            Text(local.getString(R.string.trial_enable))
                        }
                        OutlinedButton(onClick = {
                            check?.close()
                            check = SpeechCheck(this@TrialActivity) { result = it }.also { it.run() }
                        }) { Text(local.getString(R.string.trial_speech_check)) }
                        if (result.isNotBlank()) Text(result)
                        if (!hasMic) OutlinedButton(onClick = { micPermission.launch(Manifest.permission.RECORD_AUDIO) }) {
                            Text(local.getString(R.string.trial_mic))
                        }
                        for ((label, pkg) in listOf(R.string.trial_settings to "com.android.settings", R.string.trial_clock to "com.android.deskclock")) {
                            Button(enabled = connected, onClick = {
                                val trial = TrialService.current
                                val launch = if (pkg == "com.android.settings") Intent(Settings.ACTION_SETTINGS).setPackage(pkg)
                                    else packageManager.getLaunchIntentForPackage(pkg)
                                if (launch == null || trial == null) issue = local.getString(R.string.trial_unavailable)
                                else runCatching {
                                    check?.close(); check = null
                                    trial.begin(pkg, lang)
                                    if (hasMic) startForegroundService(Intent(this@TrialActivity, TrialMic::class.java))
                                    startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                                }.onFailure { trial.finishTrial(); issue = local.getString(R.string.trial_unavailable) }
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(local.getString(label)) }
                        }
                        if (issue.isNotEmpty()) Text(issue)
                    }
                }
            }
        }
    }
    override fun onDestroy() { check?.close(); super.onDestroy() }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) connected = TrialService.current != null
    }
}
