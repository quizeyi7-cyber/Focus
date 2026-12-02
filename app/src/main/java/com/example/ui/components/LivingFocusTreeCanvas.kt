package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TreeGrowthStage(
    val stageNumber: Int,
    val title: String,
    val subtitle: String
) {
    SEED(1, "Seed", "Rooting in deep focus"),
    SPROUT(2, "Sprout", "First emerald leaves emerging"),
    SAPLING(3, "Sapling", "Young trunk & branches forming"),
    YOUNG_TREE(4, "Young Tree", "Canopy expanding in deep work"),
    FULLY_GROWN(5, "Fully Grown Tree", "Majestic emerald sanctuary tree")
}

fun treeStageForElapsedFraction(elapsedFraction: Float): TreeGrowthStage {
    val clamped = elapsedFraction.coerceIn(0f, 1f)
    return when {
        clamped < 0.15f -> TreeGrowthStage.SEED
        clamped < 0.35f -> TreeGrowthStage.SPROUT
        clamped < 0.60f -> TreeGrowthStage.SAPLING
        clamped < 0.85f -> TreeGrowthStage.YOUNG_TREE
        else -> TreeGrowthStage.FULLY_GROWN
    }
}

private val AmoledSanctuaryCore = Color(0xFF030706)
private val DeepForestShadow = Color(0xFF061510)
private val SanctuaryBreakTop = Color(0xFF0A221B)
private val SanctuaryFocusTop = Color(0xFF071C15)
private val EmeraldPrimary = Color(0xFF10B981)
private val EmeraldDeep = Color(0xFF047857)
private val EmeraldDarkCanopy = Color(0xFF064E3B)
private val EmeraldDarkCanopyAlpha = EmeraldDarkCanopy.copy(alpha = 0.88f)
private val MintHighlight = Color(0xFF6EE7B7)
private val MintSoftGlow = Color(0xFFA7F3D0)
private val SubtleGold = Color(0xFFF5C451)
private val WarmGoldCore = Color(0xFFFDE68A)
private val BarkDark = Color(0xFF1F1916)
private val BarkMid = Color(0xFF3A2D25)
private val BarkRimGold = Color(0xFF8C7355)
private val MoonCutoutDark = Color(0xFF082019)

// Pre-tinted tick colors (eliminates 60 Color allocations per frame)
private val TickLitCardinal = SubtleGold.copy(alpha = 0.85f)
private val TickLitMajor = MintHighlight.copy(alpha = 0.68f)
private val TickLitMinor = EmeraldPrimary.copy(alpha = 0.36f)
private val TickDimCardinal = SubtleGold.copy(alpha = 0.28f)
private val TickDimMajor = Color.White.copy(alpha = 0.16f)
private val TickDimMinor = Color.White.copy(alpha = 0.06f)
private val TrackArcColor = EmeraldPrimary.copy(alpha = 0.14f)

// Precomputed 60-tick unit circle tables (eliminates 120 trig calls per frame)
private val TICK_COS = FloatArray(60) { i ->
    cos(Math.toRadians((i * 6.0) - 90.0)).toFloat()
}
private val TICK_SIN = FloatArray(60) { i ->
    sin(Math.toRadians((i * 6.0) - 90.0)).toFloat()
}

private data class BranchSpec(
    val heightFraction: Float,
    val dirX: Float,
    val reachFraction: Float,
    val riseFraction: Float,
    val scale: Float
)

private val BRANCH_SPECS = arrayOf(
    BranchSpec(0.50f, -1f, 0.36f, 0.24f, 0.76f),
    BranchSpec(0.54f, 1f, 0.36f, 0.25f, 0.78f),
    BranchSpec(0.68f, -1f, 0.31f, 0.30f, 0.84f),
    BranchSpec(0.71f, 1f, 0.31f, 0.31f, 0.84f),
    BranchSpec(0.84f, -0.78f, 0.23f, 0.29f, 0.90f),
    BranchSpec(0.86f, 0.78f, 0.23f, 0.29f, 0.90f),
    BranchSpec(0.95f, -0.42f, 0.15f, 0.25f, 0.95f),
    BranchSpec(0.96f, 0.42f, 0.15f, 0.25f, 0.95f)
)

private data class PineSpec(
    val offsetXRatio: Float,
    val baseRatioY: Float,
    val widthRatio: Float,
    val heightRatio: Float,
    val color: Color
)

private val PINE_SPECS = arrayOf(
    PineSpec(-0.42f, 0.54f, 0.28f, 0.52f, Color(0xFF0A3326)),
    PineSpec(0.38f, 0.56f, 0.30f, 0.56f, Color(0xFF0A3326)),
    PineSpec(-0.18f, 0.58f, 0.34f, 0.68f, Color(0xFF064E3B)),
    PineSpec(0.16f, 0.60f, 0.32f, 0.64f, Color(0xFF047857)),
    PineSpec(0.0f, 0.64f, 0.38f, 0.82f, EmeraldPrimary.copy(alpha = 0.85f))
)

/**
 * Reusable geometry buffers that eliminate per-frame Path and List allocations during Canvas draw.
 */
private class TreeDrawScratch {
    val trunkPath = Path()
    val branchPath = Path()
    val leafPath = Path()
    val tierPath = Path()
    val anchorX = FloatArray(10)
    val anchorY = FloatArray(10)
    val anchorScale = FloatArray(10)
}

/**
 * Hardware-accelerated, zero-idle-redraw 3D-shaded Living Focus Tree & Peaceful Forest Break dial.
 *
 * Performance architecture:
 * - Zero continuous 60fps `rememberInfiniteTransition` loop (eliminates constant GPU/CPU wakeups and scroll lag).
 * - Redraws ONLY when `elapsedFraction`, `ringProgress`, or user ring-drag state actually changes.
 * - Uses hardware layer compositing (`Modifier.graphicsLayer()`) and cached Skia shaders (`drawWithCache`).
 */
@Composable
fun LivingFocusTreeDial(
    elapsedFraction: Float,
    ringProgress: Float,
    isBreak: Boolean,
    cycleNumber: Int,
    dialSize: Dp,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") animateAmbience: Boolean = false,
    interactiveRing: Boolean = false,
    onRingDurationMinutesChanged: ((Int) -> Unit)? = null,
    onRingDragStateChanged: ((Boolean) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val currentOnDurationChanged by rememberUpdatedState(onRingDurationMinutesChanged)
    val currentOnDragStateChanged by rememberUpdatedState(onRingDragStateChanged)
    val isDraggingRingState = remember { mutableStateOf(false) }
    val lastSnappedMinutes = remember { mutableIntStateOf(-1) }
    val scratch = remember { TreeDrawScratch() }

    val smoothGrowthState: State<Float> = animateFloatAsState(
        targetValue = elapsedFraction.coerceIn(0f, 1f),
        animationSpec = if (isDraggingRingState.value) {
            tween(durationMillis = 55, easing = FastOutSlowInEasing)
        } else {
            androidx.compose.animation.core.spring(
                dampingRatio = 0.82f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
            )
        },
        label = "tree_growth"
    )
    val smoothRingState: State<Float> = animateFloatAsState(
        targetValue = ringProgress.coerceIn(0f, 1f),
        animationSpec = if (isDraggingRingState.value) {
            tween(durationMillis = 45, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 480, easing = FastOutSlowInEasing)
        },
        label = "ring_progress"
    )

    val ringGestureModifier = if (interactiveRing) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                val minDim = min(w, h)
                val center = Offset(w / 2f, h / 2f)
                val distFromCenter = hypot(down.position.x - center.x, down.position.y - center.y)

                if (distFromCenter >= minDim * 0.16f && distFromCenter <= minDim * 0.56f) {
                    isDraggingRingState.value = true
                    currentOnDragStateChanged?.invoke(true)
                    try {
                        fun emitMinutesForOffset(pos: Offset) {
                            val rawDeg = Math.toDegrees(
                                atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble())
                            ).toFloat()
                            val clockwiseDeg = (rawDeg + 90f + 360f) % 360f
                            val stepIndex = ((clockwiseDeg / 360f) * 35f).roundToInt().coerceIn(0, 35)
                            val snappedMinutes = (stepIndex + 1) * 5
                            if (snappedMinutes != lastSnappedMinutes.intValue) {
                                lastSnappedMinutes.intValue = snappedMinutes
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnDurationChanged?.invoke(snappedMinutes)
                            }
                        }

                        down.consume()
                        emitMinutesForOffset(down.position)

                        var activePointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val dragChange = event.changes.firstOrNull { it.id == activePointerId }
                                ?: event.changes.firstOrNull()
                            if (dragChange == null || !dragChange.pressed) {
                                break
                            }
                            activePointerId = dragChange.id
                            dragChange.consume()
                            emitMinutesForOffset(dragChange.position)
                        }
                    } finally {
                        isDraggingRingState.value = false
                        currentOnDragStateChanged?.invoke(false)
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(dialSize)
            .graphicsLayer()
            .then(ringGestureModifier)
            .drawWithCache {
                val minDim = min(size.width, size.height).coerceAtLeast(1f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerStroke = (minDim * 0.046f).coerceIn(7.5.dp.toPx(), 13.5.dp.toPx())
                val ringRadius = (minDim - outerStroke * 2.6f) / 2f
                val innerSanctuaryRadius = (ringRadius - outerStroke * 1.15f).coerceAtLeast(1f)
                val baseY = center.y + innerSanctuaryRadius * 0.62f

                // Static cached Skia shaders (created once per size or mode change, never per frame)
                val domeBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isBreak) SanctuaryBreakTop else SanctuaryFocusTop,
                        DeepForestShadow,
                        AmoledSanctuaryCore
                    ),
                    center = Offset(center.x, center.y - innerSanctuaryRadius * 0.12f),
                    radius = (innerSanctuaryRadius * 1.06f).coerceAtLeast(1f)
                )
                val innerRimBrush = Brush.linearGradient(
                    colors = listOf(
                        MintHighlight.copy(alpha = 0.24f),
                        EmeraldPrimary.copy(alpha = 0.09f),
                        SubtleGold.copy(alpha = 0.18f)
                    ),
                    start = Offset(center.x - innerSanctuaryRadius, center.y - innerSanctuaryRadius),
                    end = Offset(center.x + innerSanctuaryRadius, center.y + innerSanctuaryRadius)
                )
                val ringSweepBrush = Brush.sweepGradient(
                    0.0f to EmeraldDeep,
                    0.45f to EmeraldPrimary,
                    0.82f to MintHighlight,
                    1.0f to SubtleGold,
                    center = center
                )

                val moundWidth = innerSanctuaryRadius * 0.96f
                val moundHeight = innerSanctuaryRadius * 0.24f
                val moundTopLeft = Offset(center.x - moundWidth / 2f, baseY - moundHeight * 0.42f)
                val moundSize = Size(moundWidth, moundHeight)
                val moundFillBrush = Brush.verticalGradient(
                    colors = listOf(EmeraldDarkCanopy, Color(0xFF041F17), AmoledSanctuaryCore),
                    startY = baseY - moundHeight * 0.5f,
                    endY = baseY + moundHeight * 0.6f
                )
                val moundRimBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        MintHighlight.copy(alpha = 0.45f),
                        SubtleGold.copy(alpha = 0.32f),
                        Color.Transparent
                    ),
                    startX = center.x - moundWidth * 0.45f,
                    endX = center.x + moundWidth * 0.45f
                )
                val auraCenter = Offset(center.x, baseY - innerSanctuaryRadius * 0.18f)
                val baseAuraRadius = (innerSanctuaryRadius * 0.78f).coerceAtLeast(1f)
                val baseAuraBrush = Brush.radialGradient(
                    colors = listOf(
                        EmeraldPrimary.copy(alpha = 0.30f),
                        SubtleGold.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = auraCenter,
                    radius = baseAuraRadius
                )
                val trunkBarkBrush = Brush.horizontalGradient(
                    colors = listOf(
                        BarkDark,
                        BarkMid,
                        BarkRimGold,
                        MintHighlight.copy(alpha = 0.52f)
                    ),
                    startX = center.x - innerSanctuaryRadius * 0.16f,
                    endX = center.x + innerSanctuaryRadius * 0.16f
                )

                // Break scene cached brushes
                val moonCenter = Offset(
                    center.x + innerSanctuaryRadius * 0.28f,
                    center.y - innerSanctuaryRadius * 0.36f
                )
                val moonRadius = innerSanctuaryRadius * 0.16f
                val moonGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        WarmGoldCore.copy(alpha = 0.46f),
                        MintHighlight.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = moonCenter,
                    radius = (moonRadius * 3.0f).coerceAtLeast(1f)
                )
                val forestMistBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        MintHighlight.copy(alpha = 0.15f),
                        AmoledSanctuaryCore.copy(alpha = 0.88f)
                    ),
                    startY = center.y + innerSanctuaryRadius * 0.15f,
                    endY = center.y + innerSanctuaryRadius * 0.72f
                )

                // Cached Stroke objects & tick dimensions
                val innerRimStroke = Stroke(width = 1.4.dp.toPx())
                val moundRimStroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                val ringStroke = Stroke(width = outerStroke, cap = StrokeCap.Round)
                val haloStroke = Stroke(width = outerStroke * 1.85f, cap = StrokeCap.Round)
                val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

                val tickOuter = ringRadius - outerStroke * 0.72f
                val tickInnerCardinal = tickOuter - 7.5.dp.toPx()
                val tickInnerMajor = tickOuter - 5.5.dp.toPx()
                val tickInnerMinor = tickOuter - 2.8.dp.toPx()
                val tickStrokeCardinal = 2.0.dp.toPx()
                val tickStrokeMajor = 1.5.dp.toPx()
                val tickStrokeMinor = 1.0.dp.toPx()
                val minBranchStroke = 2.dp.toPx()
                val densityPx = 1.dp.toPx()

                onDrawBehind {
                    val smoothGrowth = smoothGrowthState.value
                    val smoothRing = smoothRingState.value
                    val dragging = isDraggingRingState.value
                    // Derive gentle organic breeze phase from progress state (smoothly advances on every 1s countdown tick, zero idle 60fps loop)
                    val windPhase = 0.42f + (smoothRing * 4f * PI.toFloat()) + (smoothGrowth * 6f * PI.toFloat()) + (cycleNumber * 0.35f)
                    val auraPulse = if (dragging) 1.0f else (0.88f + 0.12f * sin((smoothGrowth + smoothRing) * PI.toFloat() * 3f))

                    // 1. Deep AMOLED Sanctuary Dome + Inner Glass Rim
                    drawCircle(
                        brush = domeBrush,
                        radius = innerSanctuaryRadius,
                        center = center
                    )
                    drawCircle(
                        brush = innerRimBrush,
                        radius = innerSanctuaryRadius,
                        center = center,
                        alpha = auraPulse,
                        style = innerRimStroke
                    )

                    // 2. Centerpiece Artwork: Peaceful Forest Break OR 3D Living Focus Tree
                    if (isBreak) {
                        drawPeacefulBreakForestSceneCached(
                            center = center,
                            radius = innerSanctuaryRadius,
                            windPhase = windPhase,
                            auraPulse = auraPulse,
                            moonCenter = moonCenter,
                            moonRadius = moonRadius,
                            moonGlowBrush = moonGlowBrush,
                            forestMistBrush = forestMistBrush,
                            densityPx = densityPx,
                            scratch = scratch
                        )
                    } else {
                        drawLivingFocusTree3DCached(
                            center = center,
                            radius = innerSanctuaryRadius,
                            baseY = baseY,
                            growth = smoothGrowth,
                            windPhase = windPhase,
                            auraPulse = auraPulse,
                            auraCenter = auraCenter,
                            baseAuraRadius = baseAuraRadius,
                            baseAuraBrush = baseAuraBrush,
                            moundTopLeft = moundTopLeft,
                            moundSize = moundSize,
                            moundFillBrush = moundFillBrush,
                            moundRimBrush = moundRimBrush,
                            moundRimStroke = moundRimStroke,
                            trunkBarkBrush = trunkBarkBrush,
                            minBranchStroke = minBranchStroke,
                            densityPx = densityPx,
                            scratch = scratch
                        )
                    }

                    // 3. Precision 60-tick chronological scale (zero trig / zero Color allocations)
                    for (i in 0 until 60) {
                        val isCardinal = i % 15 == 0
                        val isMajor = i % 5 == 0
                        val c = TICK_COS[i]
                        val s = TICK_SIN[i]
                        val isLit = (i / 60f) <= smoothRing
                        val innerR = when {
                            isCardinal -> tickInnerCardinal
                            isMajor -> tickInnerMajor
                            else -> tickInnerMinor
                        }
                        drawLine(
                            color = when {
                                isLit && isCardinal -> TickLitCardinal
                                isLit && isMajor -> TickLitMajor
                                isLit -> TickLitMinor
                                isCardinal -> TickDimCardinal
                                isMajor -> TickDimMajor
                                else -> TickDimMinor
                            },
                            start = Offset(center.x + innerR * c, center.y + innerR * s),
                            end = Offset(center.x + tickOuter * c, center.y + tickOuter * s),
                            strokeWidth = when {
                                isCardinal -> tickStrokeCardinal
                                isMajor -> tickStrokeMajor
                                else -> tickStrokeMinor
                            },
                            cap = StrokeCap.Round
                        )
                    }

                    // 4. Outer Circular Track & Glowing Emerald Progress Ring
                    drawArc(
                        color = TrackArcColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = ringStroke
                    )

                    val sweepAngle = (360f * smoothRing).coerceIn(2f, 360f)

                    drawArc(
                        color = EmeraldPrimary.copy(alpha = (if (dragging) 0.34f else 0.22f) * auraPulse),
                        startAngle = -90f,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = haloStroke
                    )

                    drawArc(
                        brush = ringSweepBrush,
                        startAngle = -90f,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = ringStroke
                    )

                    // Luminous Gold & Mint orbital tip jewel
                    val tipAngleRad = Math.toRadians((sweepAngle - 90f).toDouble())
                    val tipOffset = Offset(
                        x = center.x + (ringRadius * cos(tipAngleRad)).toFloat(),
                        y = center.y + (ringRadius * sin(tipAngleRad)).toFloat()
                    )
                    if (interactiveRing) {
                        val handleScale = if (dragging) 1.18f else 1.0f
                        drawCircle(
                            color = SubtleGold.copy(alpha = 0.32f * handleScale),
                            radius = outerStroke * 1.65f * handleScale,
                            center = tipOffset
                        )
                        drawCircle(
                            color = SubtleGold,
                            radius = outerStroke * 0.92f * handleScale,
                            center = tipOffset
                        )
                        drawCircle(
                            color = AmoledSanctuaryCore,
                            radius = outerStroke * 0.56f * handleScale,
                            center = tipOffset
                        )
                        drawCircle(
                            color = MintHighlight,
                            radius = outerStroke * 0.30f * handleScale,
                            center = tipOffset
                        )
                    } else {
                        drawCircle(
                            color = SubtleGold.copy(alpha = 0.35f * auraPulse),
                            radius = outerStroke * 1.32f,
                            center = tipOffset
                        )
                        drawCircle(
                            color = WarmGoldCore,
                            radius = outerStroke * 0.48f,
                            center = tipOffset
                        )
                    }
                }
            }
            .testTag("living_focus_tree_dial"),
        contentAlignment = Alignment.Center
    ) {}
}

/**
 * Compact 3D emerald tree badge used in the Main Sanctuary & Personal Forest gallery.
 * Uses drawWithCache + reusable paths for zero scroll allocations.
 */
@Composable
fun MiniSanctuaryTreeIcon(
    growth: Float = 1f,
    modifier: Modifier = Modifier
) {
    val clampedGrowth = growth.coerceIn(0.25f, 1f)
    val scratch = remember { TreeDrawScratch() }

    Box(
        modifier = modifier.drawWithCache {
            val minDim = min(size.width, size.height).coerceAtLeast(1f)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minDim * 0.46f).coerceAtLeast(1f)
            val baseY = center.y + radius * 0.62f

            val bgBrush = Brush.radialGradient(
                colors = listOf(Color(0xFF0B291F), AmoledSanctuaryCore),
                center = center,
                radius = radius
            )
            val moundWidth = radius * 0.96f
            val moundHeight = radius * 0.24f
            val moundTopLeft = Offset(center.x - moundWidth / 2f, baseY - moundHeight * 0.42f)
            val moundSize = Size(moundWidth, moundHeight)
            val moundFillBrush = Brush.verticalGradient(
                colors = listOf(EmeraldDarkCanopy, Color(0xFF041F17), AmoledSanctuaryCore),
                startY = baseY - moundHeight * 0.5f,
                endY = baseY + moundHeight * 0.6f
            )
            val moundRimBrush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    MintHighlight.copy(alpha = 0.45f),
                    SubtleGold.copy(alpha = 0.32f),
                    Color.Transparent
                ),
                startX = center.x - moundWidth * 0.45f,
                endX = center.x + moundWidth * 0.45f
            )
            val auraCenter = Offset(center.x, baseY - radius * 0.18f)
            val baseAuraRadius = (radius * 0.78f).coerceAtLeast(1f)
            val baseAuraBrush = Brush.radialGradient(
                colors = listOf(
                    EmeraldPrimary.copy(alpha = 0.28f),
                    SubtleGold.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = auraCenter,
                radius = baseAuraRadius
            )
            val trunkBarkBrush = Brush.horizontalGradient(
                colors = listOf(BarkDark, BarkMid, BarkRimGold, MintHighlight.copy(alpha = 0.52f)),
                startX = center.x - radius * 0.16f,
                endX = center.x + radius * 0.16f
            )
            val moundRimStroke = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            val minBranchStroke = 1.2.dp.toPx()
            val densityPx = 1.dp.toPx()

            onDrawBehind {
                drawCircle(
                    brush = bgBrush,
                    radius = radius,
                    center = center
                )
                drawLivingFocusTree3DCached(
                    center = center,
                    radius = radius,
                    baseY = baseY,
                    growth = clampedGrowth,
                    windPhase = 0.4f,
                    auraPulse = 0.9f,
                    auraCenter = auraCenter,
                    baseAuraRadius = baseAuraRadius,
                    baseAuraBrush = baseAuraBrush,
                    moundTopLeft = moundTopLeft,
                    moundSize = moundSize,
                    moundFillBrush = moundFillBrush,
                    moundRimBrush = moundRimBrush,
                    moundRimStroke = moundRimStroke,
                    trunkBarkBrush = trunkBarkBrush,
                    minBranchStroke = minBranchStroke,
                    densityPx = densityPx,
                    scratch = scratch,
                    drawParticles = false
                )
            }
        }
    )
}

private fun DrawScope.drawLivingFocusTree3DCached(
    center: Offset,
    radius: Float,
    baseY: Float,
    growth: Float,
    windPhase: Float,
    auraPulse: Float,
    auraCenter: Offset,
    baseAuraRadius: Float,
    baseAuraBrush: Brush,
    moundTopLeft: Offset,
    moundSize: Size,
    moundFillBrush: Brush,
    moundRimBrush: Brush,
    moundRimStroke: Stroke,
    trunkBarkBrush: Brush,
    minBranchStroke: Float,
    densityPx: Float,
    scratch: TreeDrawScratch,
    drawParticles: Boolean = true
) {
    val sway = sin(windPhase) * radius * 0.020f * growth

    // 1. Subterranean golden-emerald life energy & terraced sanctuary mound
    drawCircle(
        brush = baseAuraBrush,
        radius = baseAuraRadius * (0.68f + 0.34f * growth),
        center = auraCenter,
        alpha = (0.72f + 0.28f * growth) * auraPulse
    )

    drawOval(
        brush = moundFillBrush,
        topLeft = moundTopLeft,
        size = moundSize
    )
    drawArc(
        brush = moundRimBrush,
        startAngle = 185f,
        sweepAngle = 170f,
        useCenter = false,
        topLeft = moundTopLeft,
        size = moundSize,
        style = moundRimStroke
    )

    // 2. Stage 1 (Seed: 0.00..0.15) glowing golden-emerald seed core at the soil line
    if (growth < 0.22f) {
        val seedFade = ((0.22f - growth) / 0.22f).coerceIn(0f, 1f)
        val seedRadius = radius * (0.065f + 0.020f * sin(windPhase * 2f))
        val seedCenter = Offset(center.x, baseY - radius * 0.03f)

        drawCircle(
            color = EmeraldPrimary.copy(alpha = 0.22f * seedFade),
            radius = seedRadius * 2.8f,
            center = seedCenter
        )
        drawCircle(
            color = SubtleGold.copy(alpha = 0.35f * seedFade),
            radius = seedRadius * 1.85f,
            center = seedCenter
        )
        drawOval(
            color = SubtleGold.copy(alpha = seedFade),
            topLeft = Offset(seedCenter.x - seedRadius * 0.85f, seedCenter.y - seedRadius * 1.1f),
            size = Size(seedRadius * 1.7f, seedRadius * 2.2f)
        )
        drawOval(
            color = WarmGoldCore.copy(alpha = 0.85f * seedFade),
            topLeft = Offset(seedCenter.x - seedRadius * 0.50f, seedCenter.y - seedRadius * 0.78f),
            size = Size(seedRadius * 0.78f, seedRadius * 1.15f)
        )
    }

    // 3. Progressive Stem / Trunk / Root Flares (starts emerging at growth > 0.04)
    val trunkFactor = ((growth - 0.04f) / 0.96f).coerceIn(0f, 1f)
    if (trunkFactor > 0f) {
        val trunkHeight = radius * (0.16f + 0.64f * trunkFactor)
        val baseHalfWidth = radius * (0.022f + 0.075f * trunkFactor)
        val topHalfWidth = baseHalfWidth * 0.36f
        val topX = center.x + sway * 0.45f
        val topY = baseY - trunkHeight

        val trunkPath = scratch.trunkPath
        trunkPath.reset()
        trunkPath.moveTo(center.x - baseHalfWidth * 1.45f, baseY + radius * 0.02f)
        trunkPath.quadraticTo(
            center.x - baseHalfWidth * 0.72f,
            baseY - trunkHeight * 0.45f,
            topX - topHalfWidth,
            topY
        )
        trunkPath.lineTo(topX + topHalfWidth, topY)
        trunkPath.quadraticTo(
            center.x + baseHalfWidth * 0.72f,
            baseY - trunkHeight * 0.45f,
            center.x + baseHalfWidth * 1.45f,
            baseY + radius * 0.02f
        )
        trunkPath.close()

        drawPath(
            path = trunkPath,
            brush = trunkBarkBrush
        )

        // Sprout cotyledon leaves for early stages (0.08..0.52)
        if (growth in 0.08f..0.52f) {
            val sproutScale = when {
                growth < 0.28f -> ((growth - 0.08f) / 0.20f).coerceIn(0f, 1f)
                else -> ((0.52f - growth) / 0.24f).coerceIn(0f, 1f)
            }
            val leafSpan = radius * 0.17f * sproutScale
            drawSculptedLeafCached(
                path = scratch.leafPath,
                origin = Offset(topX, topY + radius * 0.02f),
                tip = Offset(topX - leafSpan, topY - leafSpan * 0.55f),
                controlOffset = Offset(-leafSpan * 0.25f, -leafSpan * 0.85f),
                alpha = sproutScale
            )
            drawSculptedLeafCached(
                path = scratch.leafPath,
                origin = Offset(topX, topY + radius * 0.02f),
                tip = Offset(topX + leafSpan, topY - leafSpan * 0.65f),
                controlOffset = Offset(leafSpan * 0.25f, -leafSpan * 0.9f),
                alpha = sproutScale
            )
        }

        // 4. Primary & Secondary Structural Branches (Sapling -> Fully Grown)
        val branchProgress = ((growth - 0.28f) / 0.72f).coerceIn(0f, 1f)
        var anchorCount = 0

        if (branchProgress > 0f) {
            val branchPath = scratch.branchPath
            for (i in BRANCH_SPECS.indices) {
                val spec = BRANCH_SPECS[i]
                val startY = baseY - trunkHeight * spec.heightFraction
                val startX = center.x + (topX - center.x) * spec.heightFraction
                val endX = startX + spec.dirX * radius * spec.reachFraction * branchProgress + sway * 0.85f
                val endY = startY - radius * spec.riseFraction * branchProgress
                val ctrlX = startX + spec.dirX * radius * (spec.reachFraction * 0.45f) * branchProgress
                val ctrlY = startY - radius * (spec.riseFraction * 0.25f) * branchProgress

                val branchStrokeWidth = max(minBranchStroke, baseHalfWidth * 0.58f * spec.scale * branchProgress)
                branchPath.reset()
                branchPath.moveTo(startX, startY)
                branchPath.quadraticTo(ctrlX, ctrlY, endX, endY)
                drawPath(
                    path = branchPath,
                    color = BarkRimGold,
                    style = Stroke(width = branchStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                scratch.anchorX[anchorCount] = endX
                scratch.anchorY[anchorCount] = endY
                scratch.anchorScale[anchorCount] = spec.scale
                anchorCount++
            }
        }

        // Central crown cluster from Sapling onwards
        if (growth >= 0.26f) {
            val crownScale = ((growth - 0.25f) / 0.75f).coerceIn(0.25f, 1.12f)
            scratch.anchorX[anchorCount] = topX + sway * 0.4f
            scratch.anchorY[anchorCount] = topY - radius * 0.12f * branchProgress
            scratch.anchorScale[anchorCount] = crownScale
            anchorCount++
        }

        // 5. Volumetric 3D Botanical Canopy (Layered depth spheres: zero per-frame Shader allocations!)
        if (anchorCount > 0) {
            val canopyMaturity = ((growth - 0.26f) / 0.74f).coerceIn(0f, 1f)
            val clusterBaseRadius = radius * (0.11f + 0.15f * canopyMaturity)

            // Pass 1: Back occlusion shadow
            for (i in 0 until anchorCount) {
                val r = clusterBaseRadius * scratch.anchorScale[i]
                drawCircle(
                    color = EmeraldDarkCanopyAlpha,
                    radius = r * 1.05f,
                    center = Offset(scratch.anchorX[i] - r * 0.12f, scratch.anchorY[i] + r * 0.16f)
                )
            }

            // Pass 2: Deep emerald core volume
            for (i in 0 until anchorCount) {
                val r = clusterBaseRadius * scratch.anchorScale[i]
                drawCircle(
                    color = EmeraldDeep,
                    radius = r,
                    center = Offset(scratch.anchorX[i], scratch.anchorY[i])
                )
            }

            // Pass 3: Mid-lit vibrant emerald dome shifted toward key light
            for (i in 0 until anchorCount) {
                val r = clusterBaseRadius * scratch.anchorScale[i]
                drawCircle(
                    color = EmeraldPrimary,
                    radius = r * 0.78f,
                    center = Offset(scratch.anchorX[i] - r * 0.14f, scratch.anchorY[i] - r * 0.16f)
                )
            }

            // Pass 4: Specular mint & subtle gold crown rim highlights + Stage 4-5 Sanctuary Blossoms
            val highlightAlpha = 0.50f + 0.38f * ((growth - 0.42f) / 0.58f).coerceIn(0f, 1f)
            for (i in 0 until anchorCount) {
                val r = clusterBaseRadius * scratch.anchorScale[i]
                val hlCenter = Offset(scratch.anchorX[i] - r * 0.25f, scratch.anchorY[i] - r * 0.28f)
                drawCircle(
                    color = MintHighlight.copy(alpha = 0.58f * highlightAlpha),
                    radius = r * 0.46f,
                    center = hlCenter
                )
                if (growth > 0.52f) {
                    val crownGlowAlpha = ((growth - 0.52f) / 0.48f).coerceIn(0f, 1f)
                    drawCircle(
                        color = if (i % 2 == 0) {
                            MintSoftGlow.copy(alpha = 0.52f * crownGlowAlpha)
                        } else {
                            WarmGoldCore.copy(alpha = 0.44f * crownGlowAlpha)
                        },
                        radius = r * 0.28f,
                        center = Offset(hlCenter.x - r * 0.05f, hlCenter.y - r * 0.05f)
                    )
                }
                // Stage 5 Fully Grown Luminous Golden-Emerald Crown Jewels
                if (growth > 0.78f && (i % 2 == 0 || i == anchorCount - 1)) {
                    val blossomAlpha = ((growth - 0.78f) / 0.22f).coerceIn(0f, 1f)
                    val blossomCenter = Offset(
                        scratch.anchorX[i] + (if (i % 3 == 0) r * 0.22f else -r * 0.18f),
                        scratch.anchorY[i] - r * 0.12f
                    )
                    drawCircle(
                        color = SubtleGold.copy(alpha = 0.36f * blossomAlpha),
                        radius = r * 0.24f,
                        center = blossomCenter
                    )
                    drawCircle(
                        color = WarmGoldCore.copy(alpha = 0.92f * blossomAlpha),
                        radius = r * 0.10f,
                        center = blossomCenter
                    )
                }
            }
        }
    }

    // 6. Floating Golden & Mint Bioluminescent Sanctuary Spores
    if (drawParticles) {
        val particleCount = 6
        for (i in 0 until particleCount) {
            val phase = windPhase + i * 1.04f
            val orbitX = center.x + cos(phase * 0.8f + i) * radius * (0.24f + (i % 3) * 0.16f)
            val orbitY = center.y + sin(phase + i * 0.6f) * radius * 0.36f - radius * 0.08f
            val moteRadius = (1.5f + (i % 3) * 0.85f) * densityPx
            val moteCenter = Offset(orbitX, orbitY)
            val moteColor = if (i % 2 == 0) SubtleGold else MintHighlight

            drawCircle(
                color = moteColor.copy(alpha = 0.24f * auraPulse),
                radius = moteRadius * 2.3f,
                center = moteCenter
            )
            drawCircle(
                color = WarmGoldCore.copy(alpha = 0.85f * auraPulse),
                radius = moteRadius * 0.72f,
                center = moteCenter
            )
        }
    }
}

private fun DrawScope.drawSculptedLeafCached(
    path: Path,
    origin: Offset,
    tip: Offset,
    controlOffset: Offset,
    alpha: Float
) {
    path.reset()
    path.moveTo(origin.x, origin.y)
    path.quadraticTo(
        origin.x + controlOffset.x,
        origin.y + controlOffset.y,
        tip.x,
        tip.y
    )
    path.quadraticTo(
        tip.x - controlOffset.x * 0.5f,
        origin.y + controlOffset.y * 0.18f,
        origin.x,
        origin.y
    )
    path.close()
    drawPath(
        path = path,
        color = EmeraldPrimary,
        alpha = alpha
    )
    drawCircle(
        color = MintHighlight.copy(alpha = 0.70f * alpha),
        radius = hypot(tip.x - origin.x, tip.y - origin.y) * 0.18f,
        center = Offset((origin.x + tip.x) * 0.5f, (origin.y + tip.y) * 0.5f)
    )
}

/**
 * Peaceful Forest Break Environment: Moonlit emerald pines, atmospheric mist, and drifting golden fireflies.
 */
private fun DrawScope.drawPeacefulBreakForestSceneCached(
    center: Offset,
    radius: Float,
    windPhase: Float,
    auraPulse: Float,
    moonCenter: Offset,
    moonRadius: Float,
    moonGlowBrush: Brush,
    forestMistBrush: Brush,
    densityPx: Float,
    scratch: TreeDrawScratch
) {
    // 1. Warm Golden-Mint Crescent Moon Glow
    drawCircle(
        brush = moonGlowBrush,
        radius = moonRadius * 3.0f,
        center = moonCenter,
        alpha = auraPulse
    )
    drawCircle(
        color = WarmGoldCore.copy(alpha = 0.92f),
        radius = moonRadius,
        center = moonCenter
    )
    drawCircle(
        color = MoonCutoutDark,
        radius = moonRadius * 0.88f,
        center = Offset(moonCenter.x - moonRadius * 0.34f, moonCenter.y - moonRadius * 0.18f)
    )

    // 2. Layered Pine Silhouette Range
    val tierPath = scratch.tierPath
    for (idx in PINE_SPECS.indices) {
        val spec = PINE_SPECS[idx]
        val treeX = center.x + radius * spec.offsetXRatio + sin(windPhase + idx) * radius * 0.01f
        val treeBaseY = center.y + radius * spec.baseRatioY
        val treeW = radius * spec.widthRatio
        val treeH = radius * spec.heightRatio
        drawLayeredPineTreeCached(
            tierPath = tierPath,
            centerX = treeX,
            baseY = treeBaseY,
            width = treeW,
            height = treeH,
            baseColor = spec.color
        )
    }

    // 3. Soft Emerald Sanctuary Mist Band
    drawRoundRect(
        brush = forestMistBrush,
        topLeft = Offset(center.x - radius * 0.78f, center.y + radius * 0.15f),
        size = Size(radius * 1.56f, radius * 0.55f),
        cornerRadius = CornerRadius(radius * 0.3f, radius * 0.3f),
        alpha = auraPulse
    )

    // 4. Drifting Golden Fireflies
    for (i in 0 until 7) {
        val angle = windPhase + i * 0.88f
        val fx = center.x + cos(angle * 0.9f + i) * radius * (0.18f + (i % 4) * 0.14f)
        val fy = center.y + sin(angle * 1.1f + i * 0.5f) * radius * 0.38f
        val fireflyRadius = (1.8f + (i % 3) * 0.75f) * densityPx
        val pos = Offset(fx, fy)

        drawCircle(
            color = SubtleGold.copy(alpha = 0.34f * auraPulse),
            radius = fireflyRadius * 2.5f,
            center = pos
        )
        drawCircle(
            color = WarmGoldCore,
            radius = fireflyRadius * 0.82f,
            center = pos
        )
    }
}

private fun DrawScope.drawLayeredPineTreeCached(
    tierPath: Path,
    centerX: Float,
    baseY: Float,
    width: Float,
    height: Float,
    baseColor: Color
) {
    val trunkW = width * 0.14f
    val trunkH = height * 0.22f
    drawRoundRect(
        color = BarkDark,
        topLeft = Offset(centerX - trunkW / 2f, baseY - trunkH),
        size = Size(trunkW, trunkH),
        cornerRadius = CornerRadius(trunkW * 0.3f, trunkW * 0.3f)
    )

    val tiers = 3
    for (t in 0 until tiers) {
        val tierFraction = t / tiers.toFloat()
        val tierBottomY = baseY - trunkH * 0.65f - height * (0.22f * t)
        val tierTopY = tierBottomY - height * (0.42f - 0.06f * t)
        val tierHalfW = (width * 0.5f) * (1f - tierFraction * 0.24f)

        tierPath.reset()
        tierPath.moveTo(centerX, tierTopY)
        tierPath.lineTo(centerX - tierHalfW, tierBottomY)
        tierPath.quadraticTo(centerX, tierBottomY + height * 0.04f, centerX + tierHalfW, tierBottomY)
        tierPath.close()
        drawPath(path = tierPath, color = baseColor)
    }
}
