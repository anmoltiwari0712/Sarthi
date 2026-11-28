package `in`.sarthi.guide

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun HomePage(
    language: String,
    selectLanguage: (String) -> Unit,
    onOpenMic: (prefillGoal: String?) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val largeType = LocalConfiguration.current.fontScale >= 1.5f
    fun message(id: Int) = context.getString(id)

    var showLanguages by rememberSaveable { mutableStateOf(false) }
    var preview by rememberSaveable { mutableStateOf(false) }
    val targetLabel = remember {
        context.assets.open("turn.json").bufferedReader().use { readTurn(it).targetLabel() }
    }
    val serviceReady = LiveGuide.instance != null
    val profile = remember(language) { loadUserProfile(context) }
    val quickPrompts = remember(profile.favorites, language) {
        val chosen = favoriteNavOptions
            .filter { it.id in profile.favorites }
            .take(3)
            .map { message(it.promptRes) }
        chosen.ifEmpty {
            listOf(message(R.string.home_quick_font), message(R.string.home_quick_display))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Lime),
                contentAlignment = Alignment.Center,
            ) {
                SarthiWave(Modifier.size(25.dp), Ink)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Sarthi",
                fontFamily = FontFamily.Serif,
                fontSize = 28.sp,
                color = Ink,
            )
            Spacer(Modifier.weight(1f))
            Box {
                OutlinedButton(
                    onClick = { showLanguages = true },
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(appLanguages.getValue(language), color = Ink, fontWeight = FontWeight.Medium)
                }
                DropdownMenu(expanded = showLanguages, onDismissRequest = { showLanguages = false }) {
                    appLanguages.forEach { (code, name) ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                selectLanguage(code)
                                showLanguages = false
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(if (largeType) 16.dp else 24.dp))

        StatusChip(
            text = message(if (serviceReady) R.string.home_status_ready else R.string.home_status_setup),
            active = serviceReady,
            modifier = if (serviceReady) {
                Modifier
            } else {
                Modifier.clip(RoundedCornerShape(99.dp)).clickable(role = Role.Button) {
                    activity?.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            },
        )

        Spacer(Modifier.height(18.dp))

        Text(
            text = if (profile.name.isNotBlank()) {
                context.getString(R.string.home_greeting, profile.name).uppercase()
            } else {
                message(R.string.guide).uppercase()
            },
            color = MutedSage,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message(R.string.question),
            fontFamily = FontFamily.Serif,
            fontSize = if (largeType) 30.sp else 40.sp,
            lineHeight = if (largeType) 38.sp else 46.sp,
            color = Ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = message(R.string.description),
            fontSize = 17.sp,
            lineHeight = 25.sp,
            color = MutedSage,
        )

        Spacer(Modifier.height(22.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Ink)
                .clickable(role = Role.Button) {
                    LiveGuide.instance?.stopGuide()
                    onOpenMic(null)
                }
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Lime.copy(alpha = .24f), style = Stroke(1.5.dp.toPx()))
                    drawCircle(
                        Lime.copy(alpha = .45f),
                        radius = size.minDimension * .39f,
                        style = Stroke(1.dp.toPx()),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Lime, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    SarthiWave(Modifier.size(30.dp), Ink)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = message(R.string.live_setup),
                color = Paper,
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                lineHeight = 32.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message(R.string.home_mic_sub),
                color = Lime.copy(alpha = 0.9f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = message(R.string.home_quick_title),
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            color = Ink,
        )
        Spacer(Modifier.height(10.dp))

        quickPrompts.forEachIndexed { index, prompt ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            QuickPromptCard(
                text = prompt,
                onClick = { onOpenMic(prompt) },
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = message(R.string.home_practice_title),
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            color = Ink,
        )
        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = { preview = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CardBorder),
        ) {
            Text(message(R.string.preview), fontSize = 16.sp, color = Ink)
        }

        TrialEntry(language)
        Spacer(Modifier.height(16.dp))
    }

    if (preview) {
        AlertDialog(
            onDismissRequest = { preview = false },
            title = { Text(message(R.string.preview_title)) },
            text = { Text(context.getString(R.string.sample, targetLabel), fontSize = 18.sp) },
            confirmButton = {
                TextButton(onClick = { preview = false }) { Text(message(R.string.close)) }
            },
        )
    }
}

@Composable
private fun QuickPromptCard(text: String, onClick: () -> Unit) {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "“$text”",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Ink,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "→",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
            )
        }
    }
}
