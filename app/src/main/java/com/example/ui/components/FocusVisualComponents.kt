package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Apple iOS-grade spring tactile press modifier:
 * - Animates scale smoothly using a high-response, critically-damped iOS spring (`StiffnessMediumLow`).
 * - Applies scale exclusively inside `Modifier.graphicsLayer { ... }` (GPU RenderNode transform)
 *   so pressing a card, pill, or button triggers ZERO layout/measure passes and ZERO lag on any CPU architecture.
 */
fun Modifier.iosSpringClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ios_spring_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Multi-theme ambient atmospheric glass canvas that adapts smoothly across all 5 Focus themes
 * (including Arctic Frost light glass). Uses drawWithCache so native RadialGradient shaders are
 * allocated once per layout/theme change instead of on every scroll frame.
 */
@Composable
fun FocusAtmosphereBackground(
    modifier: Modifier = Modifier,
    isLockedMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = LocalFocusPalette.current
    val topGlowAlpha = if (palette.isLight) 0.14f else 0.18f
    val bottomGlowAlpha = if (palette.isLight) 0.08f else 0.09f
    val topColor = (if (isLockedMode) palette.emerald else palette.accent).copy(alpha = topGlowAlpha)
    val bottomColor = (if (isLockedMode) palette.accent else palette.gold).copy(alpha = bottomGlowAlpha)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .drawWithCache {
                val topCenter = Offset(size.width * 0.5f, size.height * 0.08f)
                val topRadius = (size.maxDimension * 0.65f).coerceAtLeast(1f)
                val topBrush = Brush.radialGradient(
                    colors = listOf(topColor, Color.Transparent),
                    center = topCenter,
                    radius = topRadius
                )

                val bottomCenter = Offset(size.width * 0.88f, size.height * 0.88f)
                val bottomRadius = (size.maxDimension * 0.52f).coerceAtLeast(1f)
                val bottomBrush = Brush.radialGradient(
                    colors = listOf(bottomColor, Color.Transparent),
                    center = bottomCenter,
                    radius = bottomRadius
                )

                onDrawBehind {
                    drawCircle(
                        brush = topBrush,
                        radius = topRadius,
                        center = topCenter
                    )
                    drawCircle(
                        brush = bottomBrush,
                        radius = bottomRadius,
                        center = bottomCenter
                    )
                }
            }
    ) {
        content()
    }
}

/**
 * Theme-adaptive iOS Frosted Glass card container with subtle specular top edge and crisp depth.
 * Caches shape and gradient brushes via remember() for zero allocations during fast LazyColumn scrolling.
 */
@Composable
fun GlassObsidianCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentBorderColor: Color? = null,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalFocusPalette.current
    val baseColor = containerColor ?: palette.surface
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val borderBrush = remember(accentBorderColor, palette) {
        if (accentBorderColor != null) {
            Brush.verticalGradient(
                listOf(
                    accentBorderColor.copy(alpha = 0.50f),
                    accentBorderColor.copy(alpha = 0.14f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    palette.specularBorder.copy(alpha = if (palette.isLight) 0.85f else 0.26f),
                    palette.border.copy(alpha = if (palette.isLight) 0.72f else 0.42f),
                    palette.border.copy(alpha = if (palette.isLight) 0.36f else 0.16f)
                )
            )
        }
    }

    val fillBrush = remember(baseColor, palette) {
        if (palette.isLight) {
            Brush.verticalGradient(
                listOf(
                    baseColor.copy(alpha = 0.98f),
                    baseColor.copy(alpha = 0.90f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    palette.glassHighlight.copy(alpha = 0.38f),
                    baseColor.copy(alpha = 0.94f)
                )
            )
        }
    }

    Column(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val r = cornerRadius.toPx()
                val cr = CornerRadius(r, r)
                val strokeWidth = 1.dp.toPx()
                onDrawBehind {
                    drawRoundRect(
                        brush = fillBrush,
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        brush = borderBrush,
                        cornerRadius = cr,
                        style = Stroke(width = strokeWidth)
                    )
                }
            },
        content = content
    )
}

/**
 * Renders the custom Focus adaptive icon vector layers with a sleek iOS squircle bevel.
 */
@Composable
fun FocusBrandBadge(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f))),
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
    val palette = LocalFocusPalette.current
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "ring_smooth_progress"
    )
    val pulseAlpha = 0.34f

    val startColor = if (isBreak) palette.emerald else palette.accent
    val endColor = if (isBreak) palette.accent else palette.coral

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer()
            .drawWithCache {
                val strokePx = (this.size.minDimension * 0.052f).coerceIn(10.dp.toPx(), 15.dp.toPx())
                val inset = strokePx / 2f + 10.dp.toPx()
                val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
                val topLeft = Offset(inset, inset)
                val radius = arcSize.minDimension / 2f
                val innerCircleRadius = (radius - strokePx * 0.85f).coerceAtLeast(10f)
                val glowRadius = this.size.minDimension * 0.54f
                val ringCenter = Offset(this.size.width / 2f, this.size.height / 2f)

                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        startColor.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = ringCenter,
                    radius = glowRadius.coerceAtLeast(1f)
                )
                val arcSweepBrush = Brush.sweepGradient(
                    0.0f to startColor,
                    0.5f to endColor,
                    0.85f to palette.gold,
                    1.0f to startColor
                )
                val innerFillColor = palette.surface.copy(alpha = if (palette.isLight) 0.92f else 0.74f)
                val innerBorderColor = palette.border.copy(alpha = 0.50f)
                val trackColor = palette.border.copy(alpha = 0.35f)
                val innerStroke = Stroke(width = 1.dp.toPx())
                val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)

                onDrawBehind {
                    drawCircle(
                        brush = glowBrush,
                        radius = glowRadius,
                        center = center,
                        alpha = pulseAlpha
                    )
                    drawCircle(
                        color = innerFillColor,
                        radius = innerCircleRadius,
                        center = center
                    )
                    drawCircle(
                        color = innerBorderColor,
                        radius = innerCircleRadius,
                        center = center,
                        style = innerStroke
                    )
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = arcStroke
                    )

                    val clamped = smoothProgress.coerceIn(0f, 1f)
                    val sweep = clamped * 360f
                    if (sweep > 0.5f) {
                        drawArc(
                            brush = arcSweepBrush,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = arcStroke
                        )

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
            },
        contentAlignment = Alignment.Center
    ) {

        Box(
            modifier = Modifier.padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            centerContent()
        }
    }
}

/**
 * Display-Zoom & Small-Screen resilient Hours / Minutes stepper card with direct numeric
 * keyboard input and tactile +/- buttons (minimum 48dp accessible touch targets).
 */
@Composable
fun DurationStepperUnit(
    value: Int,
    maxValue: Int,
    label: String,
    onValueCommit: (Int) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decrementTag: String,
    incrementTag: String,
    inputTag: String,
    minValue: Int = 0,
    decrementEnabled: Boolean = true,
    incrementEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val fontScale = LocalDensity.current.fontScale
    val focusRequester = remember { FocusRequester() }

    var isFocused by remember { mutableStateOf(false) }
    var replaceOnFirstType by remember { mutableStateOf(false) }
    var textFieldValue by remember {
        val initial = String.format(Locale.US, "%02d", value)
        mutableStateOf(TextFieldValue(text = initial, selection = TextRange(initial.length)))
    }

    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            val formatted = String.format(Locale.US, "%02d", value)
            if (textFieldValue.text != formatted) {
                textFieldValue = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
            }
        }
    }

    GlassObsidianCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        containerColor = palette.elevated,
        accentBorderColor = if (isFocused) palette.emerald else null
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            val isVeryCompact = maxWidth < 146.dp || fontScale >= 1.35f
            val isCompactSlot = maxWidth < 175.dp || fontScale >= 1.2f
            val buttonWidth = when {
                isVeryCompact -> 36.dp
                isCompactSlot -> 38.dp
                else -> 44.dp
            }
            val buttonHeight = 44.dp
            val buttonShape = RoundedCornerShape(13.dp)
            val iconSize = if (isVeryCompact) 17.dp else 19.dp
            val digitSize = when {
                fontScale >= 1.45f -> 19.sp
                isVeryCompact -> 21.sp
                isCompactSlot -> 23.sp
                else -> 26.sp
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFocused) palette.emerald else palette.inkSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Minus button
                    Box(
                        modifier = Modifier
                            .size(width = buttonWidth, height = buttonHeight)
                            .clip(buttonShape)
                            .background(
                                if (decrementEnabled) {
                                    palette.surface.copy(alpha = 0.92f)
                                } else {
                                    palette.surface.copy(alpha = 0.35f)
                                }
                            )
                            .border(
                                1.dp,
                                if (decrementEnabled) palette.border else palette.border.copy(alpha = 0.35f),
                                buttonShape
                            )
                            .iosSpringClick(enabled = decrementEnabled) {
                                if (isFocused) {
                                    focusManager.clearFocus()
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDecrement()
                            }
                            .testTag(decrementTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease $label",
                            tint = if (decrementEnabled) {
                                palette.inkPrimary
                            } else {
                                palette.inkSecondary.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(iconSize)
                        )
                    }

                    // Direct numeric keyboard input box
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(buttonHeight)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (isFocused) {
                                    palette.emeraldContainer.copy(alpha = 0.55f)
                                } else {
                                    palette.surface.copy(alpha = 0.55f)
                                }
                            )
                            .border(
                                width = if (isFocused) 1.5.dp else 1.dp,
                                color = if (isFocused) {
                                    palette.emerald.copy(alpha = 0.85f)
                                } else {
                                    palette.border.copy(alpha = 0.55f)
                                },
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                focusRequester.requestFocus()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val maxDigits = if (maxValue >= 100) 3 else 2
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { incoming ->
                                val rawDigits = incoming.text.filter { it.isDigit() }
                                val digits = if (replaceOnFirstType && rawDigits.isNotEmpty()) {
                                    replaceOnFirstType = false
                                    if (rawDigits.length > textFieldValue.text.length) {
                                        rawDigits.last().toString()
                                    } else {
                                        rawDigits.take(maxDigits)
                                    }
                                } else {
                                    replaceOnFirstType = false
                                    rawDigits.take(maxDigits)
                                }
                                textFieldValue = TextFieldValue(
                                    text = digits,
                                    selection = TextRange(digits.length)
                                )
                                if (digits.length >= maxDigits) {
                                    val parsed = (digits.toIntOrNull() ?: minValue).coerceIn(minValue, maxValue)
                                    onValueCommit(parsed)
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = digitSize,
                                color = palette.inkPrimary,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(palette.emerald),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val parsed = (textFieldValue.text.toIntOrNull() ?: minValue).coerceIn(minValue, maxValue)
                                    onValueCommit(parsed)
                                    val formatted = String.format(Locale.US, "%02d", parsed)
                                    textFieldValue = TextFieldValue(formatted, TextRange(formatted.length))
                                    focusManager.clearFocus()
                                }
                            ),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    innerTextField()
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .focusRequester(focusRequester)
                                .onFocusChanged { focusState ->
                                    val nowFocused = focusState.isFocused
                                    if (nowFocused && !isFocused) {
                                        replaceOnFirstType = true
                                        val currentText = textFieldValue.text
                                        textFieldValue = textFieldValue.copy(
                                            selection = TextRange(0, currentText.length)
                                        )
                                    } else if (!nowFocused && isFocused) {
                                        replaceOnFirstType = false
                                        val parsed = (textFieldValue.text.toIntOrNull() ?: minValue).coerceIn(minValue, maxValue)
                                        onValueCommit(parsed)
                                        val formatted = String.format(Locale.US, "%02d", parsed)
                                        textFieldValue = TextFieldValue(formatted, TextRange(formatted.length))
                                    }
                                    isFocused = nowFocused
                                }
                                .testTag(inputTag)
                        )
                    }

                    // Plus button
                    Box(
                        modifier = Modifier
                            .size(width = buttonWidth, height = buttonHeight)
                            .clip(buttonShape)
                            .background(
                                if (incrementEnabled) {
                                    palette.emeraldContainer.copy(alpha = 0.85f)
                                } else {
                                    palette.surface.copy(alpha = 0.35f)
                                }
                            )
                            .border(
                                1.dp,
                                if (incrementEnabled) {
                                    palette.emerald.copy(alpha = 0.65f)
                                } else {
                                    palette.border.copy(alpha = 0.35f)
                                },
                                buttonShape
                            )
                            .iosSpringClick(enabled = incrementEnabled) {
                                if (isFocused) {
                                    focusManager.clearFocus()
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onIncrement()
                            }
                            .testTag(incrementTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase $label",
                            tint = if (incrementEnabled) {
                                palette.emerald
                            } else {
                                palette.inkSecondary.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(iconSize)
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
    val palette = LocalFocusPalette.current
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
                            color = palette.inkPrimary,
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
                containerColor = palette.coral.copy(alpha = 0.16f),
                borderColor = palette.coral.copy(alpha = 0.35f),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClear()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear digits",
                    tint = palette.coral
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
                    color = palette.inkPrimary,
                    maxLines = 1
                )
            }
            KeypadButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_backspace"),
                containerColor = palette.surface.copy(alpha = 0.85f),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBackspace()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Backspace",
                    tint = palette.inkPrimary
                )
            }
        }
    }
}

@Composable
private fun KeypadButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalFocusPalette.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(containerColor ?: palette.elevated)
            .border(1.dp, borderColor ?: palette.border.copy(alpha = 0.85f), shape)
            .iosSpringClick(pressedScale = 0.94f, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Primary iOS-tactile gradient CTA button with spring bounce, specular border, and theme support.
 */
@Composable
fun FocusGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentGradient: List<Color>? = null,
    leadingIcon: @Composable (() -> Unit)? = null
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    val resolvedGradient = accentGradient ?: listOf(palette.accent, palette.accentDeep)
    val brush = if (enabled) {
        Brush.horizontalGradient(resolvedGradient)
    } else {
        Brush.horizontalGradient(listOf(palette.border, palette.border))
    }

    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(brush)
            .border(
                width = 1.dp,
                brush = if (enabled) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.06f)
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                },
                shape = shape
            )
            .iosSpringClick(enabled = enabled, pressedScale = 0.97f) {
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
                color = if (enabled) Color.White else palette.inkSecondary.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
