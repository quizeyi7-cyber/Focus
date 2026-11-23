package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.DeepRoyalViolet
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GlassCardHighlight
import com.example.ui.theme.GoldArrow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder
import com.example.ui.theme.SpecularTopBorder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Refined Glass Obsidian ambient atmospheric canvas with subtle violet & coral radial depth.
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
                            (if (isLockedMode) CoralFocus else RoyalViolet).copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.10f),
                        radius = size.maxDimension * 0.62f
                    ),
                    radius = size.maxDimension * 0.62f,
                    center = Offset(size.width * 0.5f, size.height * 0.10f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isLockedMode) RoyalViolet else CoralFocus).copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.90f, size.height * 0.88f),
                        radius = size.maxDimension * 0.50f
                    ),
                    radius = size.maxDimension * 0.50f,
                    center = Offset(size.width * 0.90f, size.height * 0.88f)
                )
            }
    ) {
        content()
    }
}

/**
 * Reusable Refined Glass Obsidian card container with subtle vertical glass gradient
 * and crisp top-edge specular hairline border.
 */
@Composable
fun GlassObsidianCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentBorderColor: Color? = null,
    containerColor: Color = DeepIndigoSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentBorderColor != null) {
        Brush.verticalGradient(
            listOf(
                accentBorderColor.copy(alpha = 0.65f),
                accentBorderColor.copy(alpha = 0.22f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                SpecularTopBorder,
                SoftIndigoBorder.copy(alpha = 0.55f),
                SoftIndigoBorder.copy(alpha = 0.25f)
            )
        )
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        GlassCardHighlight.copy(alpha = 0.55f),
                        containerColor.copy(alpha = 0.92f)
                    )
                )
            )
            .border(1.dp, borderBrush, shape),
        content = content
    )
}

/**
 * Renders the custom Focus adaptive icon vector layers with a subtle obsidian glass bevel.
 */
@Composable
fun FocusBrandBadge(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.29f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f))),
                shape
            ),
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
 * Glowing circular Pomodoro / Focus countdown ring with smooth ambient pulse and orbital tip dot.
 */
@Composable
fun FocusProgressRing(
    progress: Float,
    isBreak: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 264.dp,
    centerContent: @Composable () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ring_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.50f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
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
            val strokePx = (this.size.minDimension * 0.052f).coerceIn(10.dp.toPx(), 15.dp.toPx())
            val inset = strokePx / 2f + 10.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val radius = arcSize.minDimension / 2f

            // Ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        startColor.copy(alpha = pulseAlpha * 0.34f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = this.size.minDimension * 0.54f
                ),
                radius = this.size.minDimension * 0.54f,
                center = center
            )

            // Recessed obsidian inner glass dial
            drawCircle(
                color = DeepIndigoSurface.copy(alpha = 0.72f),
                radius = (radius - strokePx * 0.85f).coerceAtLeast(10f),
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = (radius - strokePx * 0.85f).coerceAtLeast(10f),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Concentric track ring
            drawArc(
                color = Color.White.copy(alpha = 0.09f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active progress sweep
            val clamped = progress.coerceIn(0f, 1f)
            val sweep = clamped * 360f
            if (sweep > 0.5f) {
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

                // Luminous tip marker dot
                val tipAngleRad = (-90.0 + sweep) * PI / 180.0
                val tipX = center.x + (radius * cos(tipAngleRad)).toFloat()
                val tipY = center.y + (radius * sin(tipAngleRad)).toFloat()
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.28f,
                    center = Offset(tipX, tipY)
                )
            }
        }

        Box(
            modifier = Modifier.padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            centerContent()
        }
    }
}

/**
 * Display-Zoom & Large-Font-Scale resilient Hours / Minutes stepper card.
 * Always preserves 48dp minimum touch targets while scaling digits cleanly so nothing clips.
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
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale

    GlassObsidianCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        containerColor = ElevatedIndigoCard
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            val isCompactSlot = maxWidth < 168.dp || fontScale >= 1.35f
            val digitSize = when {
                fontScale >= 1.5f -> 24.sp
                isCompactSlot -> 26.sp
                else -> 32.sp
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.07f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDecrement()
                            }
                            .testTag(decrementTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease $label",
                            tint = PearlInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = String.format(java.util.Locale.US, "%02d", value),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = digitSize,
                        color = PearlInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(RoyalViolet.copy(alpha = 0.24f))
                            .border(1.dp, RoyalViolet.copy(alpha = 0.55f), CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onIncrement()
                            }
                            .testTag(incrementTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase $label",
                            tint = PearlInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tactile, zoom-safe 6-digit numeric keypad used during Emergency Unlock.
 */
@Composable
fun SixDigitKeypad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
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
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDigit(digit)
                        }
                    ) {
                        Text(
                            text = digit.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 22.sp,
                            color = PearlInk,
                            maxLines = 1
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
                containerColor = CoralFocus.copy(alpha = 0.16f),
                borderColor = CoralFocus.copy(alpha = 0.35f),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClear()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear digits",
                    tint = CoralFocus
                )
            }
            KeypadButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_digit_0"),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDigit('0')
                }
            ) {
                Text(
                    text = "0",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    color = PearlInk,
                    maxLines = 1
                )
            }
            KeypadButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_backspace"),
                containerColor = Color.White.copy(alpha = 0.07f),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBackspace()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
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
    borderColor: Color = SoftIndigoBorder.copy(alpha = 0.8f),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Primary Glass Obsidian gradient CTA button with specular border and zoom-safe height.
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
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    val brush = if (enabled) {
        Brush.horizontalGradient(accentGradient)
    } else {
        Brush.horizontalGradient(listOf(SoftIndigoBorder, SoftIndigoBorder))
    }

    Box(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(brush)
            .border(
                1.dp,
                if (enabled) Color.White.copy(alpha = 0.24f) else Color.Transparent,
                shape
            )
            .clickable(enabled = enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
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
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
