package `in`.sarthi.guide

import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

internal val Paper = Color(0xFFFAF8F2)
internal val Ink = Color(0xFF233E2C)
internal val Lime = Color(0xFFD3ED95)
private val languages = linkedMapOf("en" to "English", "hi" to "हिन्दी", "ta" to "தமிழ்")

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
            var showSplash by rememberSaveable { mutableStateOf(true) }
            var language by rememberSaveable { mutableStateOf(prefs.getString("language", "en") ?: "en") }
            val localized = remember(language) {
                val config = Configuration(resources.configuration)
                config.setLocale(Locale.forLanguageTag(language))
                createConfigurationContext(config)
            }
            CompositionLocalProvider(LocalContext provides localized, androidx.activity.compose.LocalActivityResultRegistryOwner provides this@MainActivity, androidx.activity.compose.LocalActivity provides this@MainActivity) {
                MaterialTheme(colorScheme = lightColorScheme(primary = Ink, surface = Paper, onSurface = Ink)) {
                    Crossfade(
                        targetState = showSplash,
                        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 380),
                        label = "launchTransition",
                    ) { splash ->
                        if (splash) {
                            SplashScreen { showSplash = false }
                        } else {
                            Home(language) {
                                language = it
                                prefs.edit().putString("language", it).apply()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Home(language: String, selectLanguage: (String) -> Unit) {
    val context = LocalContext.current
    val largeType = androidx.compose.ui.platform.LocalConfiguration.current.fontScale >= 1.5f
    fun message(id: Int) = context.getString(id)
    var showLanguages by rememberSaveable { mutableStateOf(false) }
    var preview by rememberSaveable { mutableStateOf(false) }
    var liveSetup by rememberSaveable { mutableStateOf(false) }
    val targetLabel = remember {
        context.assets.open("turn.json").bufferedReader().use { readTurn(it).targetLabel() }
    }
    Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
        .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Lime), contentAlignment = Alignment.Center) {
                SarthiWave(Modifier.size(25.dp), Ink)
            }
            Spacer(Modifier.width(10.dp))
            Text("Sarthi", fontFamily = FontFamily.Serif, fontSize = 30.sp, color = Ink)
            Spacer(Modifier.weight(1f))
            Box {
                OutlinedButton(onClick = { showLanguages = true }) { Text(languages.getValue(language)) }
                DropdownMenu(expanded = showLanguages, onDismissRequest = { showLanguages = false }) {
                    languages.forEach { (code, name) ->
                        DropdownMenuItem(text = { Text(name) }, onClick = { selectLanguage(code); showLanguages = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(if (largeType) 20.dp else 48.dp))
        Text(message(R.string.guide), color = Ink, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(12.dp))
        Text(message(R.string.question), fontFamily = FontFamily.Serif,
            fontSize = if (largeType) 32.sp else 46.sp, lineHeight = if (largeType) 40.sp else 52.sp, color = Ink)
        Spacer(Modifier.height(14.dp))
        Text(message(R.string.description), fontSize = 18.sp, lineHeight = 26.sp, color = Color(0xFF50614F))
        Spacer(Modifier.height(28.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Ink)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                LiveGuide.instance?.stopGuide()
                liveSetup = true
            }.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Lime.copy(alpha = .24f), style = Stroke(1.5.dp.toPx()))
                    drawCircle(Lime.copy(alpha = .45f), radius = size.minDimension * .39f, style = Stroke(1.dp.toPx()))
                }
                Box(Modifier.size(59.dp).background(Lime, CircleShape), contentAlignment = Alignment.Center) {
                    SarthiWave(Modifier.size(31.dp), Ink)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(message(R.string.live_setup), color = Paper, fontFamily = FontFamily.Serif, fontSize = 26.sp, lineHeight = 34.sp)
        }
        Spacer(Modifier.height(18.dp))
        if (liveSetup) LiveSetup(language) { liveSetup = false }
        OutlinedButton(onClick = { preview = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp)) { Text(message(R.string.preview), fontSize = 17.sp) }
        TrialEntry(language)
    }
    if (preview) AlertDialog(onDismissRequest = { preview = false },
        title = { Text(message(R.string.preview_title)) },
        text = { Text(context.getString(R.string.sample, targetLabel), fontSize = 18.sp) },
        confirmButton = { TextButton(onClick = { preview = false }) { Text(message(R.string.close)) } })
}

@Composable
internal fun SarthiWave(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        listOf(.3f, .63f, .94f, .63f, .3f).forEachIndexed { index, fraction ->
            val x = size.width * (.12f + .19f * index)
            val half = size.height * fraction / 2
            drawLine(color, Offset(x, center.y - half), Offset(x, center.y + half),
                strokeWidth = size.width * .095f, cap = StrokeCap.Round)
        }
    }
}
