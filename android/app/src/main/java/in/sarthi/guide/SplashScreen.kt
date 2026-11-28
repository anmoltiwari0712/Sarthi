package `in`.sarthi.guide

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun SplashScreen(
    autoAdvance: Boolean = true,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val largeType = LocalConfiguration.current.fontScale >= 1.5f
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }

    var entered by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(autoAdvance) {
        entered = true
        if (!autoAdvance) return@LaunchedEffect
        delay(2600L)
        onFinish()
    }

    val entryAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 550, easing = FastOutSlowInEasing),
        label = "splashAlpha",
    )
    val entryScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.94f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 550, easing = FastOutSlowInEasing),
        label = "splashScale",
    )

    val pulse = if (reducedMotion) {
        1f
    } else {
        val infinite = rememberInfiniteTransition(label = "logoPulse")
        val value by infinite.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ringScale",
        )
        value
    }

    val skipLabel = context.getString(R.string.splash_continue)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .safeDrawingPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = skipLabel,
                onClick = onFinish,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 28.dp, vertical = 28.dp)
                .alpha(entryAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(if (largeType) 8.dp else 28.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(entryScale),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SarthiLogoMark(
                    pulse = pulse,
                    compact = largeType,
                    description = context.getString(R.string.app_logo_desc),
                )

                Spacer(Modifier.height(if (largeType) 18.dp else 28.dp))

                Text(
                    text = "Sarthi",
                    fontFamily = FontFamily.Serif,
                    fontSize = if (largeType) 38.sp else 48.sp,
                    letterSpacing = (-1.2).sp,
                    color = Ink,
                )

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Lime),
                )

                Spacer(Modifier.height(if (largeType) 18.dp else 24.dp))

                Surface(
                    color = Color(0xFFF3F5E9),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0xFFD5DCCB)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = context.getString(R.string.splash_tagline),
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontSize = if (largeType) 19.sp else 21.sp,
                        lineHeight = if (largeType) 27.sp else 30.sp,
                        color = Ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OutlinedButton(
                    onClick = onFinish,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, Color(0xFFBAC4AE)),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = skipLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Ink,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SarthiLogoMark(pulse: Float, compact: Boolean, description: String) {
    val outerSize = if (compact) 118.dp else 152.dp
    val coreSize = if (compact) 74.dp else 94.dp
    val waveSize = if (compact) 38.dp else 48.dp

    Box(
        modifier = Modifier
            .size(outerSize)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .scale(pulse),
        ) {
            drawCircle(
                color = Ink.copy(alpha = 0.08f),
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFF9AAF7A).copy(alpha = 0.55f),
                radius = size.minDimension * 0.40f,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        Box(
            modifier = Modifier
                .size(coreSize)
                .clip(RoundedCornerShape(28.dp))
                .background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(coreSize - 14.dp)
                    .clip(CircleShape)
                    .background(Lime),
                contentAlignment = Alignment.Center,
            ) {
                SarthiWave(Modifier.size(waveSize), Ink)
            }
        }
    }
}
