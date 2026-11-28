package `in`.sarthi.guide

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
internal fun ProfilePage(
    language: String,
    selectLanguage: (String) -> Unit,
    onReplaySplash: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val largeType = configuration.fontScale >= 1.5f
    fun label(id: Int) = context.getString(id)

    var savedProfile by remember { mutableStateOf(loadUserProfile(context)) }
    var draftName by remember(savedProfile.name) { mutableStateOf(savedProfile.name) }
    var draftAge by remember(savedProfile.age) { mutableStateOf(savedProfile.age) }
    var draftPace by remember(savedProfile.speechPace) { mutableStateOf(savedProfile.speechPace) }
    var draftFavorites by remember(savedProfile.favorites) { mutableStateOf(savedProfile.favorites) }
    var savedBadge by remember { mutableStateOf(false) }

    val defaultName = label(R.string.profile_default_name)
    val displayName = savedProfile.name.ifBlank { defaultName }
    val fontScaleText = String.format(Locale.US, "%.2fx", configuration.fontScale)
    val paceSummary = label(if (savedProfile.speechPace == "slow") R.string.pace_slow else R.string.pace_normal)
    val agePart = if (savedProfile.age.isNotBlank()) " · " + context.getString(R.string.profile_age_years, savedProfile.age) else ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Text(
            text = label(R.string.profile_title),
            fontFamily = FontFamily.Serif,
            fontSize = if (largeType) 28.sp else 34.sp,
            color = Ink,
        )

        Spacer(Modifier.height(18.dp))

        Surface(
            color = Ink,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Lime),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProfileIcon(Modifier.size(30.dp), Ink)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            fontFamily = FontFamily.Serif,
                            fontSize = 24.sp,
                            color = Paper,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${appLanguages.getValue(language)}$agePart · $paceSummary · $fontScaleText",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Lime,
                        )
                    }
                }

                val favLabels = favoriteNavOptions
                    .filter { it.id in savedProfile.favorites }
                    .map { label(it.labelRes) }
                if (favLabels.isNotEmpty()) {
                    Text(
                        text = label(R.string.tile5_fav_label) + ": " + favLabels.joinToString(", "),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Paper.copy(alpha = 0.88f),
                    )
                }

                Text(
                    text = label(R.string.splash_tagline),
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = Paper.copy(alpha = 0.9f),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = label(R.string.profile_details_title),
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            color = Ink,
        )
        Spacer(Modifier.height(10.dp))

        Surface(
            color = CardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = {
                        draftName = it.take(40)
                        savedBadge = false
                    },
                    label = { Text(label(R.string.profile_name_label)) },
                    placeholder = { Text(defaultName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )

                OutlinedTextField(
                    value = draftAge,
                    onValueChange = { raw ->
                        draftAge = raw.filter(Char::isDigit).take(3)
                        savedBadge = false
                    },
                    label = { Text(label(R.string.tile4_age_label)) },
                    placeholder = { Text(label(R.string.tile4_age_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )

                Text(
                    text = label(R.string.tile4_lang_label),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    appLanguages.forEach { (code, name) ->
                        val selected = code == language
                        Surface(
                            color = if (selected) Ink else Paper,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) Ink else CardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) { selectLanguage(code) },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Lime else Ink,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = label(R.string.tile5_pace_label),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("normal" to R.string.pace_normal, "slow" to R.string.pace_slow).forEach { (paceId, titleRes) ->
                        val selected = draftPace == paceId
                        Surface(
                            color = if (selected) Ink else Paper,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) Ink else CardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) {
                                    draftPace = paceId
                                    savedBadge = false
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = label(titleRes),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Lime else Ink,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = label(R.string.tile5_fav_label),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    favoriteNavOptions.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { option ->
                                val selected = option.id in draftFavorites
                                Surface(
                                    color = if (selected) ActivePill else Paper,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.2.dp, if (selected) Ink else CardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .heightIn(min = 50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Checkbox) {
                                            draftFavorites = if (selected) draftFavorites - option.id
                                            else draftFavorites + option.id
                                            savedBadge = false
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = (if (selected) "✓ " else "") + label(option.labelRes),
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = Ink,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        val updated = UserProfile(
                            name = draftName.trim(),
                            age = draftAge.filter(Char::isDigit).take(3),
                            speechPace = draftPace,
                            favorites = draftFavorites,
                        )
                        saveUserProfile(context, updated)
                        savedProfile = updated
                        savedBadge = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(label(if (savedBadge) R.string.profile_saved else R.string.profile_save))
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = label(R.string.profile_promise_title),
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            color = Ink,
        )
        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PromiseCard(
                title = label(R.string.profile_rule_control_title),
                body = label(R.string.profile_rule_control_desc),
            )
            PromiseCard(
                title = label(R.string.profile_rule_privacy_title),
                body = label(R.string.profile_rule_privacy_desc),
            )
            PromiseCard(
                title = label(R.string.profile_rule_voice_title),
                body = label(R.string.profile_rule_voice_desc),
            )
        }

        Spacer(Modifier.height(18.dp))

        OutlinedButton(
            onClick = onReplaySplash,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) {
            Text(label(R.string.profile_replay_splash), color = Ink, fontSize = 15.sp)
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PromiseCard(title: String, body: String) {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
            )
            Text(
                text = body,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = MutedSage,
            )
        }
    }
}
