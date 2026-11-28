package `in`.sarthi.guide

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun HomePage(
    language: String,
    selectLanguage: (String) -> Unit,
    onOpenMic: (prefillGoal: String?) -> Unit,
) {
    val context = LocalContext.current
    val largeType = LocalConfiguration.current.fontScale >= 1.5f
    fun message(id: Int) = context.getString(id)

    var showLanguages by rememberSaveable { mutableStateOf(false) }
    var showPermsPopup by rememberSaveable { mutableStateOf(false) }
    var pendingTryOut by rememberSaveable { mutableStateOf(false) }
    var issue by remember { mutableStateOf("") }

    val permState = rememberSarthiPermissionState()
    val launcher = rememberLiveGuidanceLauncher(language)
    val profile = remember(language) { loadUserProfile(context) }

    fun launchTryOut() {
        issue = ""
        launcher.startTryOut(
            onSuccess = { issue = "" },
            onIssue = { issue = it },
        )
    }

    LaunchedEffect(permState.allGranted, pendingTryOut) {
        if (permState.allGranted && pendingTryOut) {
            pendingTryOut = false
            showPermsPopup = false
            launchTryOut()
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

        Spacer(Modifier.height(if (largeType) 12.dp else 16.dp))

        StatusChip(
            text = message(
                if (permState.allGranted) R.string.home_status_ready else R.string.home_status_setup,
            ),
            active = permState.allGranted,
            modifier = if (permState.allGranted) {
                Modifier
            } else {
                Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .clickable(role = Role.Button) { showPermsPopup = true }
            },
        )

        Spacer(Modifier.height(12.dp))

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

        Spacer(Modifier.weight(0.25f, fill = true))
        Spacer(Modifier.height(14.dp))

        Surface(
            color = Ink,
            shape = RoundedCornerShape(30.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = Lime.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, Lime.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = message(R.string.home_tryout_badge),
                        color = Lime,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .size(108.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            if (permState.allGranted) {
                                launchTryOut()
                            } else {
                                pendingTryOut = true
                                showPermsPopup = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Lime.copy(alpha = 0.22f), style = Stroke(2.dp.toPx()))
                        drawCircle(
                            Lime.copy(alpha = 0.45f),
                            radius = size.minDimension * 0.40f,
                            style = Stroke(1.5.dp.toPx()),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .background(Lime, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        SarthiWave(Modifier.size(36.dp), Ink)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = message(R.string.home_tryout_title),
                    color = Paper,
                    fontFamily = FontFamily.Serif,
                    fontSize = if (largeType) 24.sp else 28.sp,
                    lineHeight = if (largeType) 30.sp else 35.sp,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = message(R.string.home_tryout_desc),
                    color = Paper.copy(alpha = 0.86f),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(14.dp))

                Surface(
                    color = Paper.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Lime.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = message(R.string.home_tryout_sample),
                        color = Lime,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 23.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        if (permState.allGranted) {
                            launchTryOut()
                        } else {
                            pendingTryOut = true
                            showPermsPopup = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Ink),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        text = message(R.string.home_tryout_cta),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (issue.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = WarnSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, WarnBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = issue,
                    color = WarnInk,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        TextButton(
            onClick = {
                LiveGuide.instance?.stopGuide()
                onOpenMic(null)
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                text = message(R.string.live_setup) + " →",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MutedSage,
            )
        }

        Spacer(Modifier.weight(0.4f, fill = true))
    }

    if (showPermsPopup) {
        LaunchPermissionsPopup(
            onDismiss = {
                showPermsPopup = false
                pendingTryOut = false
            },
        )
    }
}
