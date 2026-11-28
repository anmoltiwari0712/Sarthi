package `in`.sarthi.guide

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val Paper = Color(0xFFFAF8F2)
internal val Ink = Color(0xFF233E2C)
internal val Lime = Color(0xFFD3ED95)
internal val MutedSage = Color(0xFF50614F)
internal val CardSurface = Color(0xFFF3F5E9)
internal val CardBorder = Color(0xFFD5DCCB)
internal val ActivePill = Color(0xFFE5F2C6)
internal val WarnSurface = Color(0xFFFCF4E3)
internal val WarnBorder = Color(0xFFDDC595)
internal val WarnInk = Color(0xFF5D4214)

internal val appLanguages = linkedMapOf("en" to "English", "hi" to "हिन्दी", "ta" to "தமிழ்")

internal enum class AppTab {
    HOME,
    MIC,
    SETTINGS,
    PROFILE,
}

@Composable
internal fun SarthiWave(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        listOf(.3f, .63f, .94f, .63f, .3f).forEachIndexed { index, fraction ->
            val x = size.width * (.12f + .19f * index)
            val half = size.height * fraction / 2
            drawLine(
                color = color,
                start = Offset(x, center.y - half),
                end = Offset(x, center.y + half),
                strokeWidth = size.width * .095f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun HomeIcon(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val stroke = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.46f)
            lineTo(size.width * 0.50f, size.height * 0.16f)
            lineTo(size.width * 0.84f, size.height * 0.46f)
            moveTo(size.width * 0.25f, size.height * 0.42f)
            lineTo(size.width * 0.25f, size.height * 0.84f)
            lineTo(size.width * 0.75f, size.height * 0.84f)
            lineTo(size.width * 0.75f, size.height * 0.42f)
        }
        drawPath(path, color = color, style = stroke)
    }
}

@Composable
internal fun MicIcon(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = size.minDimension * 0.1f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.36f, h * 0.14f),
            size = Size(w * 0.28f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.24f, h * 0.30f),
            size = Size(w * 0.52f, h * 0.40f),
            style = stroke,
        )
        drawLine(color, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.86f), strokeWidth, StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.86f), Offset(w * 0.66f, h * 0.86f), strokeWidth, StrokeCap.Round)
    }
}

@Composable
internal fun SettingsIcon(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = size.minDimension * 0.1f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        val radius = size.minDimension * 0.27f
        drawCircle(color = color, radius = size.minDimension * 0.11f, style = stroke)
        drawCircle(color = color, radius = radius, style = stroke)
        for (i in 0 until 8) {
            val angle = (i * 45.0) * PI / 180.0
            val inner = radius * 1.05f
            val outer = size.minDimension * 0.41f
            drawLine(
                color = color,
                start = Offset(center.x + (cos(angle) * inner).toFloat(), center.y + (sin(angle) * inner).toFloat()),
                end = Offset(center.x + (cos(angle) * outer).toFloat(), center.y + (sin(angle) * outer).toFloat()),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun ProfileIcon(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = size.minDimension * 0.1f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
            color = color,
            radius = size.minDimension * 0.17f,
            center = Offset(w * 0.50f, h * 0.32f),
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.20f, h * 0.56f),
            size = Size(w * 0.60f, h * 0.52f),
            style = stroke,
        )
    }
}

@Composable
internal fun SarthiBottomBar(
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    val context = LocalContext.current
    val largeType = LocalConfiguration.current.fontScale >= 1.5f
    val labelSize = if (largeType) 11.sp else 12.sp
    val micSelected = selectedTab == AppTab.MIC
    val micLabel = context.getString(R.string.nav_mic)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Surface(
            color = Paper,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
                .align(Alignment.BottomCenter),
        ) {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 1.dp, color = CardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        BottomTabButton(
                            label = context.getString(R.string.nav_home),
                            isSelected = selectedTab == AppTab.HOME,
                            fontSize = labelSize,
                            onClick = { onSelect(AppTab.HOME) },
                            icon = { tint -> HomeIcon(Modifier.size(22.dp), tint) },
                        )
                    }

                    Column(
                        modifier = Modifier
                            .width(84.dp)
                            .heightIn(min = 54.dp)
                            .semantics { selected = micSelected }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClickLabel = micLabel,
                                onClick = { onSelect(AppTab.MIC) },
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Spacer(Modifier.height(35.dp))
                        Text(
                            text = micLabel,
                            fontSize = labelSize,
                            fontWeight = if (micSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (micSelected) Ink else MutedSage,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomTabButton(
                            label = context.getString(R.string.nav_settings),
                            isSelected = selectedTab == AppTab.SETTINGS,
                            fontSize = labelSize,
                            onClick = { onSelect(AppTab.SETTINGS) },
                            modifier = Modifier.weight(1f),
                            icon = { tint -> SettingsIcon(Modifier.size(22.dp), tint) },
                        )
                        BottomTabButton(
                            label = context.getString(R.string.nav_profile),
                            isSelected = selectedTab == AppTab.PROFILE,
                            fontSize = labelSize,
                            onClick = { onSelect(AppTab.PROFILE) },
                            modifier = Modifier.weight(1f),
                            icon = { tint -> ProfileIcon(Modifier.size(22.dp), tint) },
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(62.dp)
                .shadow(elevation = 6.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(if (micSelected) Lime else Ink)
                .border(
                    width = if (micSelected) 2.5.dp else 3.dp,
                    color = if (micSelected) Ink else Paper,
                    shape = CircleShape,
                )
                .semantics { selected = micSelected }
                .clickable(
                    role = Role.Tab,
                    onClickLabel = micLabel,
                    onClick = { onSelect(AppTab.MIC) },
                ),
            contentAlignment = Alignment.Center,
        ) {
            MicIcon(
                modifier = Modifier.size(28.dp),
                color = if (micSelected) Ink else Lime,
            )
        }
    }
}

@Composable
private fun BottomTabButton(
    label: String,
    isSelected: Boolean,
    fontSize: androidx.compose.ui.unit.TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
) {
    Column(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(if (isSelected) ActivePill else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            icon(if (isSelected) Ink else MutedSage)
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = fontSize,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) Ink else MutedSage,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun StatusChip(text: String, active: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = if (active) ActivePill else WarnSurface,
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, if (active) Color(0xFF9AAF7A) else WarnBorder),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (active) Color(0xFF3E7B42) else WarnInk),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (active) Ink else WarnInk,
            )
        }
    }
}
