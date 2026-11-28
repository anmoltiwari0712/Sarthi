package `in`.sarthi.guide

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
            Surface {
                Column(Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(intent.getStringExtra("caption").orEmpty(), style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(text, { text = it.take(500) }, label = { Text(local.getString(R.string.live_reply)) })
                    VoiceInput(local, lang, R.string.voice_reply) { text = it; error = "" }
                    if (error.isNotEmpty()) Text(error)
                    Button(enabled = text.isNotBlank(), onClick = {
                        val index = if (labels.isEmpty()) null else choiceIndex(text, labels)
                        if (labels.isNotEmpty() && index == null && localCommand(local, text) == null) error = local.getString(R.string.live_number)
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

internal fun localCommand(context: android.content.Context, reply: String): Int? {
    val words = reply.trim().trimEnd('.', '?', '!', '।')
    val exact = listOf(R.string.live_repeat, R.string.live_slower, R.string.live_back, R.string.live_stop)
        .firstOrNull { words.equals(context.getString(it), ignoreCase = true) }
    if (exact != null) return exact
    val lower = words.lowercase()
    return when {
        Regex("\\b(repeat|again)\\b|दोहरा|फिर से|फिर्से|दोबारा|दुबारा|एक बार और|phir se|dobara").containsMatchIn(lower) -> R.string.live_repeat
        Regex("\\b(slower|slow)\\b|धीरे|धिरे|धीमे|आराम से|dhire|dheere").containsMatchIn(lower) -> R.string.live_slower
        Regex("\\b(go back|back)\\b|पीछे|वापस|piche|wapas").containsMatchIn(lower) -> R.string.live_back
        Regex("\\b(stop|cancel|exit)\\b|रोकें|रोको|रोक दो|बंद कर|समाप्त|roko|band kar").containsMatchIn(lower) -> R.string.live_stop
        else -> VoiceSimilarityMatrix.bestMatch(reply, VoiceSimilarityMatrix.liveCommandMatrix, minThreshold = 0.78)
    }
}

internal fun isFontShortcutCommand(context: android.content.Context, reply: String): Boolean {
    val words = reply.trim().trimEnd('.', '!', '?', '।')
    if (words.equals(context.getString(R.string.font_shortcut), ignoreCase = true)) return true
    if (Regex("(?i)\\b(text settings|font settings)\\b|टेक्स्ट सेटिंग|टेक्सट सेटिंग|फ़ॉन्ट सेटिंग|फॉन्ट सेटिंग|फोंट सेटिंग|सीधे खोल").containsMatchIn(words)) {
        return true
    }
    return VoiceSimilarityMatrix.containsSimilarWord(words, VoiceSimilarityMatrix.fontShortcutWords, minThreshold = 0.78)
}

internal fun choiceIndex(reply: String, labels: List<String>): Int? {
    val words = reply.trim().lowercase().trimEnd('.', '?', '।', '!', ',').trimEnd()
    val ordinals = listOf(setOf("1","one","first","१","एक","पहला","पहली","ஒன்று","முதல்","முதலாவது"),
        setOf("2","two","second","२","दो","दूसरा","दूसरी","இரண்டு","இரண்டாவது"),
        setOf("3","three","third","३","तीन","तीसरा","तीसरी","மூன்று","மூன்றாவது"))
    val ordinal = words.removePrefix("the ").removePrefix("number ").removePrefix("नंबर ").removePrefix("எண் ")
        .removeSuffix(" one").removeSuffix(" वाला").removeSuffix(" विकल्प")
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
