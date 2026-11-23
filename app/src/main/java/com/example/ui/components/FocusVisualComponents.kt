package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.DeepRoyalViolet
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GoldArrow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder

/**
 * Ambient atmospheric midnight gradient canvas with subtle violet & coral radial aura
 * inspired directly by the Focus SVG launcher icon.
 */
@Composable
fun FocusAtmosphereBackground(
    modifier: Modifier = Modifier,
    isLockedMode: Boolean = false,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isLockedMode) CoralFocus else RoyalViolet).copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.14f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.5f, size.height * 0.14f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isLockedMode) RoyalViolet else CoralFocus).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.86f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.88f, size.height * 0.86f)
                )
            }
    ) {
        content()
    }
}

/**
 * Renders the user's Focus custom adaptive icon vector layers cleanly inside the UI.
 */
@Composable
fun FocusBrandBadge(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = "Focus app icon",
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Glowing circular Pomodoro / Focus countdown ring with smooth ambient pulse.
 */
@Composable
fun FocusProgressRing(
    progress: Float,
    isBreak: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 270.dp,
    centerContent: @Composable () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ring_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val startColor = if (isBreak) EmeraldShield else RoyalViolet
    val endColor = if (isBreak) RoyalViolet else CoralFocus

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f + 10.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Outer ambient glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        startColor.copy(alpha = pulseAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = this.size.minDimension * 0.55f
                ),
                radius = this.size.minDimension * 0.55f,
                center = center
            )

            // Subtle concentric track ring
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Inner decorative hairline circle
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = (this.size.minDimension / 2f) - inset - 16.dp.toPx(),
                style = Stroke(width = 1.dp.toPx())
            )

            // Active progress arc
            val sweep = (progress.coerceIn(0f, 1f)) * 360f
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to startColor,
                    0.5f to endColor,
                    0.85f to GoldArrow,
                    1.0f to startColor
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        centerContent()
    }
}

/**
 * Tactile Hours / Minutes stepper card for selecting focus duration cleanly.
 */
@Composable
fun DurationStepperUnit(
    value: Int,
    label: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decrementTag: String,
    incrementTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = ElevatedIndigoCard.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, SoftIndigoBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.4.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable(onClick = onDecrement)
                        .testTag(decrementTag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Decrease $label",
                        tint = PearlInk,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = String.format(java.util.Locale.US, "%02d", value),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    color = PearlInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(56.dp)
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(RoyalViolet.copy(alpha = 0.22f))
                        .border(1.dp, RoyalViolet.copy(alpha = 0.45f), CircleShape)
                        .clickable(onClick = onIncrement)
                        .testTag(incrementTag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Increase $label",
                        tint = PearlInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Custom tactile 6-digit numeric keypad used during Emergency Unlock.
 */
@Composable
fun SixDigitKeypad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9')
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { digit ->
                    KeypadButton(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_digit_$digit"),
                        onClick = { onDigit(digit) }
                    ) {
                        Text(
                            text = digit.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 22.sp,
                            color = PearlInk
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KeypadButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_clear"),
                containerColor = CoralFocus.copy(alpha = 0.14f),
                onClick = onClear
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Clear digits",
                    tint = CoralFocus
                )
            }
            KeypadButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_digit_0"),
                onClick = { onDigit('0') }
            ) {
                Text(
                    text = "0",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    color = PearlInk
                )
            }
            KeypadButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_backspace"),
                containerColor = Color.White.copy(alpha = 0.06f),
                onClick = onBackspace
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = PearlInk
                )
            }
        }
    }
}

@Composable
private fun KeypadButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ElevatedIndigoCard,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, SoftIndigoBorder.copy(alpha = 0.7f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/**
 * Primary vibrant violet gradient CTA button matching the Focus icon aesthetic.
 */
@Composable
fun FocusGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentGradient: List<Color> = listOf(RoyalViolet, DeepRoyalViolet),
    leadingIcon: @Composable (() -> Unit)? = null
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(accentGradient)
    } else {
        Brush.horizontalGradient(listOf(SoftIndigoBorder, SoftIndigoBorder))
    }

    Box(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.45f)
            )
        }
    }
}
