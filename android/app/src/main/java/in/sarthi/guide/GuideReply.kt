package `in`.sarthi.guide

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import java.util.Locale

class GuideReply : ComponentActivity() {
    private val stepId get() = intent.getStringExtra("step").orEmpty()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LiveGuide.instance?.awaitingReply != stepId) { finish(); return }
        val lang = intent.getStringExtra("language").orEmpty()
        val labels = intent.getStringArrayListExtra("labels").orEmpty()
        val local = createConfigurationContext(Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) })
        setContent {
            var text by rememberSaveable { mutableStateOf("") }
            var error by rememberSaveable { mutableStateOf("") }
            val mic = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == Activity.RESULT_OK) text = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty().take(500)
            }
            Surface {
                Column(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(intent.getStringExtra("caption").orEmpty(), style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(text, { text = it.take(500) }, label = { Text(local.getString(R.string.live_reply)) })
                    TextButton(onClick = { runCatching { mic.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)) }
                        .onFailure { error = local.getString(R.string.live_no_voice) } }) { Text(local.getString(R.string.live_speak)) }
                    if (error.isNotEmpty()) Text(error)
                    Button(enabled = text.isNotBlank(), onClick = {
                        val index = if (labels.isEmpty()) null else choiceIndex(text, labels)
                        if (labels.isNotEmpty() && index == null) error = local.getString(R.string.live_number)
                        else { LiveGuide.instance?.reply(stepId, text, index); finish() }
                    }) { Text(local.getString(R.string.live_continue)) }
                    TextButton(onClick = { finish() }) { Text(local.getString(R.string.close)) }
                }
            }
        }
    }
    override fun onDestroy() {
        if (isFinishing) LiveGuide.instance?.closeReply(stepId)
        super.onDestroy()
    }
}

internal fun choiceIndex(reply: String, labels: List<String>): Int? {
    val words = reply.trim().lowercase().trimEnd('.', '?')
    val ordinals = listOf(setOf("1","one","first","पहला","ஒன்று"),setOf("2","two","second","दूसरा","இரண்டு"),
        setOf("3","three","third","तीसरा","மூன்று"))
    val ordinal = words.removePrefix("the ").removePrefix("number ").removeSuffix(" one")
    return labels.indices.singleOrNull { words == labels[it].lowercase() }
        ?: labels.indices.firstOrNull { ordinal in ordinals[it] }
}

internal class Reminders {
    private var start = 0L
    private var count = 0
    fun reset(now: Long) { start = now; count = 0 }
    fun next(now: Long): Int {
        if (count >= 2 || now - start < (if (count == 0) 30_000L else 75_000L)) return 0
        return ++count
    }
}
