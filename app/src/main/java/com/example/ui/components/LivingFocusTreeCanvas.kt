package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private val EmeraldPrimary = Color(0xFF10B981)
private val EmeraldDeep = Color(0xFF047857)
private val EmeraldDarkCanopy = Color(0xFF064E3B)
private val MintHighlight = Color(0xFF6EE7B7)
private val MintSoftGlow = Color(0xFFA7F3D0)
private val SubtleGold = Color(0xFFF5C451)
private val WarmGoldCore = Color(0xFFFDE68A)
private val BarkDark = Color(0xFF1F1916)
private val BarkMid = Color(0xFF3A2D25)
private val BarkRimGold = Color(0xFF8C7355)

/**
 * Premium 3D-shaded Living Focus Tree & Peaceful Forest Break dial surrounded by a glowing
 * emerald-mint-gold circular progress ring. Supports interactive circular touch/drag duration
 * scrubbing when [interactiveRing] is true.
 */
@Composable
fun LivingFocusTreeDial(
    elapsedFraction: Float,
    ringProgress: Float,
    isBreak: Boolean,
    cycleNumber: Int,
    dialSize: Dp,
    modifier: Modifier = Modifier,
    animateAmbience: Boolean = true,
    interactiveRing: Boolean = false,
    onRingDurationMinutesChanged: ((Int) -> Unit)? = null,
    onRingDragStateChanged: ((Boolean) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val currentOnDurationChanged by rememberUpdatedState(onRingDurationMinutesChanged)
    val currentOnDragStateChanged by rememberUpdatedState(onRingDragStateChanged)
    var isDraggingRing by remember { mutableStateOf(false) }
    var lastSnappedMinutes by remember { mutableIntStateOf(-1) }

    val smoothGrowth by animateFloatAsState(
        targetValue = elapsedFraction.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = if (isDraggingRing) 90 else 480,
            easing = FastOutSlowInEasing
        ),
        label = "tree_growth"
    )
    val smoothRing by animateFloatAsState(
        targetValue = ringProgress.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = if (isDraggingRing) 65 else 380,
            easing = FastOutSlowInEasing
        ),
        label = "ring_progress"
    )

    val windPhase: Float
    val auraPulse: Float
    if (animateAmbience) {
        val infiniteTransition = rememberInfiniteTransition(label = "living_tree_ambience")
        val animWind by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wind_phase"
        )
        val animAura by infiniteTransition.animateFloat(
            initialValue = 0.78f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aura_pulse"
        )
        windPhase = animWind
        auraPulse = animAura
    } else {
        windPhase = 0.45f
        auraPulse = if (isDraggingRing) 1.0f else 0.90f
    }

    val ringGestureModifier = if (interactiveRing) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                val minDim = min(w, h)
                val center = Offset(w / 2f, h / 2f)
                val distFromCenter = hypot(down.position.x - center.x, down.position.y - center.y)

                // Accept touches on or near the circular ring & sanctuary perimeter
                if (distFromCenter >= minDim * 0.16f && distFromCenter <= minDim * 0.56f) {
                    isDraggingRing = true
                    currentOnDragStateChanged?.invoke(true)
                    try {
                        fun emitMinutesForOffset(pos: Offset) {
                            val rawDeg = Math.toDegrees(
                                atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble())
                            ).toFloat()
                            val clockwiseDeg = (rawDeg + 90f + 360f) % 360f
                            // Map 0..360 degrees to 5..180 minutes in 5-minute steps
                            val stepIndex = ((clockwiseDeg / 360f) * 35f).roundToInt().coerceIn(0, 35)
                            val snappedMinutes = (stepIndex + 1) * 5
                            if (snappedMinutes != lastSnappedMinutes) {
                                lastSnappedMinutes = snappedMinutes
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
                        isDraggingRing = false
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
            .then(ringGestureModifier)
            .testTag("living_focus_tree_dial"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = min(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerStroke = (minDim * 0.046f).coerceIn(7.5.dp.toPx(), 13.5.dp.toPx())
            val ringRadius = (minDim - outerStroke * 2.6f) / 2f
            val innerSanctuaryRadius = ringRadius - outerStroke * 1.15f

            // 1. Deep AMOLED Obsidian & Emerald Bioluminescent Sanctuary Dome
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isBreak) Color(0xFF0A221B) else Color(0xFF071C15),
                        DeepForestShadow,
                        AmoledSanctuaryCore
                    ),
                    center = Offset(center.x, center.y - innerSanctuaryRadius * 0.12f),
                    radius = innerSanctuaryRadius * 1.06f
                ),
                radius = innerSanctuaryRadius,
                center = center
            )

            // Subtle inner glass rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        MintHighlight.copy(alpha = 0.24f * auraPulse),
                        EmeraldPrimary.copy(alpha = 0.09f),
                        SubtleGold.copy(alpha = 0.18f)
                    ),
                    start = Offset(center.x - innerSanctuaryRadius, center.y - innerSanctuaryRadius),
                    end = Offset(center.x + innerSanctuaryRadius, center.y + innerSanctuaryRadius)
                ),
                radius = innerSanctuaryRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            // 2. Centerpiece Artwork: Peaceful Forest Break OR 3D Living Focus Tree
            if (isBreak) {
                drawPeacefulBreakForestScene(
                    center = center,
                    radius = innerSanctuaryRadius,
                    windPhase = windPhase,
                    auraPulse = auraPulse
                )
            } else {
                drawLivingFocusTree3D(
                    center = center,
                    radius = innerSanctuaryRadius,
                    growth = smoothGrowth,
                    windPhase = windPhase,
                    auraPulse = auraPulse
                )
            }

            // 3. Precision 60-tick chronological scale inside the ring
            val tickOuter = ringRadius - outerStroke * 0.72f
            for (i in 0 until 60) {
                val isCardinal = i % 15 == 0
                val isMajor = i % 5 == 0
                val angleRad = Math.toRadians((i * 6.0) - 90.0)
                val tickFraction = i / 60f
                val isLit = tickFraction <= smoothRing
                val innerR = when {
                    isCardinal -> tickOuter - 7.5.dp.toPx()
                    isMajor -> tickOuter - 5.5.dp.toPx()
                    else -> tickOuter - 2.8.dp.toPx()
                }
                val startPos = Offset(
                    x = center.x + (innerR * cos(angleRad)).toFloat(),
                    y = center.y + (innerR * sin(angleRad)).toFloat()
                )
                val endPos = Offset(
                    x = center.x + (tickOuter * cos(angleRad)).toFloat(),
                    y = center.y + (tickOuter * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = when {
                        isLit && isCardinal -> SubtleGold.copy(alpha = 0.85f)
                        isLit && isMajor -> MintHighlight.copy(alpha = 0.68f)
                        isLit -> EmeraldPrimary.copy(alpha = 0.36f)
                        isCardinal -> SubtleGold.copy(alpha = 0.28f)
                        isMajor -> Color.White.copy(alpha = 0.16f)
                        else -> Color.White.copy(alpha = 0.06f)
                    },
                    start = startPos,
                    end = endPos,
                    strokeWidth = when {
                        isCardinal -> 2.0.dp.toPx()
                        isMajor -> 1.5.dp.toPx()
                        else -> 1.dp.toPx()
                    },
                    cap = StrokeCap.Round
                )
            }

            // 4. Outer Circular Track & Glowing Emerald Progress Ring
            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

            drawArc(
                color = EmeraldPrimary.copy(alpha = 0.14f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )

            val sweepAngle = (360f * smoothRing).coerceIn(2f, 360f)

            // Soft emerald bloom halo around active arc
            drawArc(
                color = EmeraldPrimary.copy(alpha = (if (isDraggingRing) 0.34f else 0.24f) * auraPulse),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = outerStroke * 1.9f, cap = StrokeCap.Round)
            )

            // Main Emerald → Mint → Gold gradient progress arc
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to EmeraldDeep,
                    0.45f to EmeraldPrimary,
                    0.82f to MintHighlight,
                    1.0f to SubtleGold,
                    center = center
                ),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )

            // Luminous Gold & Mint orbital tip jewel / Interactive Chronometer Handle
            val tipAngleRad = Math.toRadians((sweepAngle - 90f).toDouble())
            val tipOffset = Offset(
                x = center.x + (ringRadius * cos(tipAngleRad)).toFloat(),
                y = center.y + (ringRadius * sin(tipAngleRad)).toFloat()
            )
            if (interactiveRing) {
                val handleScale = if (isDraggingRing) 1.18f else 1.0f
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
                    radius = outerStroke * 1.35f,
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
}

/**
 * Compact 3D emerald tree badge used in the Main Sanctuary & Personal Forest gallery.
 */
@Composable
fun MiniSanctuaryTreeIcon(
    growth: Float = 1f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val minDim = min(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minDim * 0.46f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0B291F), AmoledSanctuaryCore),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        drawLivingFocusTree3D(
            center = center,
            radius = radius,
            growth = growth.coerceIn(0.25f, 1f),
            windPhase = 0.4f,
            auraPulse = 0.9f
        )
    }
}

private fun DrawScope.drawLivingFocusTree3D(
    center: Offset,
    radius: Float,
    growth: Float,
    windPhase: Float,
    auraPulse: Float
) {
    val sway = sin(windPhase) * radius * 0.022f * growth
    val baseY = center.y + radius * 0.62f

    // 1. Subterranean golden-emerald life energy & terraced sanctuary mound
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                EmeraldPrimary.copy(alpha = (0.20f + 0.14f * growth) * auraPulse),
                SubtleGold.copy(alpha = 0.08f * auraPulse),
                Color.Transparent
            ),
            center = Offset(center.x, baseY - radius * 0.18f),
            radius = radius * (0.48f + 0.35f * growth)
        ),
        radius = radius * (0.48f + 0.35f * growth),
        center = Offset(center.x, baseY - radius * 0.18f)
    )

    // Layered moss & obsidian earth mound at the base
    val moundWidth = radius * 0.96f
    val moundHeight = radius * 0.24f
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                EmeraldDarkCanopy,
                Color(0xFF041F17),
                AmoledSanctuaryCore
            ),
            startY = baseY - moundHeight * 0.5f,
            endY = baseY + moundHeight * 0.6f
        ),
        topLeft = Offset(center.x - moundWidth / 2f, baseY - moundHeight * 0.42f),
        size = Size(moundWidth, moundHeight)
    )
    // Rim highlight on the sanctuary mound
    drawArc(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                MintHighlight.copy(alpha = 0.45f),
                SubtleGold.copy(alpha = 0.32f),
                Color.Transparent
            ),
            startX = center.x - moundWidth * 0.45f,
            endX = center.x + moundWidth * 0.45f
        ),
        startAngle = 185f,
        sweepAngle = 170f,
        useCenter = false,
        topLeft = Offset(center.x - moundWidth / 2f, baseY - moundHeight * 0.42f),
        size = Size(moundWidth, moundHeight),
        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
    )

    // 2. Stage 1 (Seed: 0.00..0.15) glowing golden-emerald seed core at the soil line
    if (growth < 0.22f) {
        val seedFade = ((0.22f - growth) / 0.22f).coerceIn(0f, 1f)
        val seedRadius = radius * (0.065f + 0.025f * sin(windPhase * 2f))
        val seedCenter = Offset(center.x, baseY - radius * 0.03f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    WarmGoldCore.copy(alpha = 0.9f * seedFade),
                    EmeraldPrimary.copy(alpha = 0.55f * seedFade),
                    Color.Transparent
                ),
                center = seedCenter,
                radius = seedRadius * 3.2f
            ),
            radius = seedRadius * 3.2f,
            center = seedCenter
        )
        drawOval(
            brush = Brush.linearGradient(
                colors = listOf(WarmGoldCore, SubtleGold, EmeraldPrimary),
                start = Offset(seedCenter.x - seedRadius, seedCenter.y - seedRadius),
                end = Offset(seedCenter.x + seedRadius, seedCenter.y + seedRadius)
            ),
            topLeft = Offset(seedCenter.x - seedRadius * 0.85f, seedCenter.y - seedRadius * 1.1f),
            size = Size(seedRadius * 1.7f, seedRadius * 2.2f),
            alpha = seedFade
        )
    }

    // 3. Progressive Stem / Trunk / Root Flares (starts emerging at growth > 0.05)
    val trunkFactor = ((growth - 0.04f) / 0.96f).coerceIn(0f, 1f)
    if (trunkFactor > 0f) {
        val trunkHeight = radius * (0.16f + 0.64f * trunkFactor)
        val baseHalfWidth = radius * (0.022f + 0.075f * trunkFactor)
        val topHalfWidth = baseHalfWidth * 0.36f
        val topX = center.x + sway * 0.45f
        val topY = baseY - trunkHeight

        // Sculpted 3D trunk path with flared roots
        val trunkPath = Path().apply {
            moveTo(center.x - baseHalfWidth * 1.45f, baseY + radius * 0.02f)
            quadraticTo(
                center.x - baseHalfWidth * 0.72f,
                baseY - trunkHeight * 0.45f,
                topX - topHalfWidth,
                topY
            )
            lineTo(topX + topHalfWidth, topY)
            quadraticTo(
                center.x + baseHalfWidth * 0.72f,
                baseY - trunkHeight * 0.45f,
                center.x + baseHalfWidth * 1.45f,
                baseY + radius * 0.02f
            )
            close()
        }

        // 3D cylindrical bark shading (deep shadow left → warm timber center → golden-mint rim light right)
        drawPath(
            path = trunkPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    BarkDark,
                    BarkMid,
                    BarkRimGold,
                    MintHighlight.copy(alpha = 0.55f)
                ),
                startX = center.x - baseHalfWidth * 1.45f,
                endX = center.x + baseHalfWidth * 1.45f
            )
        )

        // Sprout cotyledon leaves for early stages (0.08..0.48)
        if (growth in 0.08f..0.52f) {
            val sproutScale = when {
                growth < 0.28f -> ((growth - 0.08f) / 0.20f).coerceIn(0f, 1f)
                else -> ((0.52f - growth) / 0.24f).coerceIn(0f, 1f)
            }
            val leafSpan = radius * 0.17f * sproutScale
            drawSculptedLeaf(
                origin = Offset(topX, topY + radius * 0.02f),
                tip = Offset(topX - leafSpan, topY - leafSpan * 0.55f),
                controlOffset = Offset(-leafSpan * 0.25f, -leafSpan * 0.85f),
                alpha = sproutScale
            )
            drawSculptedLeaf(
                origin = Offset(topX, topY + radius * 0.02f),
                tip = Offset(topX + leafSpan, topY - leafSpan * 0.65f),
                controlOffset = Offset(leafSpan * 0.25f, -leafSpan * 0.9f),
                alpha = sproutScale
            )
        }

        // 4. Primary & Secondary Structural Branches (Sapling -> Fully Grown: growth > 0.30)
        val branchProgress = ((growth - 0.28f) / 0.72f).coerceIn(0f, 1f)
        val canopyAnchors = mutableListOf<Pair<Offset, Float>>()

        if (branchProgress > 0f) {
            val branchSpecs = listOf(
                // (heightFraction, dirX, reachFraction, riseFraction, scale)
                BranchSpec(0.56f, -1f, 0.34f, 0.26f, 0.78f),
                BranchSpec(0.60f, 1f, 0.35f, 0.28f, 0.80f),
                BranchSpec(0.76f, -1f, 0.28f, 0.32f, 0.86f),
                BranchSpec(0.78f, 1f, 0.28f, 0.33f, 0.86f),
                BranchSpec(0.95f, -0.45f, 0.16f, 0.26f, 0.94f),
                BranchSpec(0.96f, 0.45f, 0.16f, 0.26f, 0.94f)
            )

            for (spec in branchSpecs) {
                val startY = baseY - trunkHeight * spec.heightFraction
                val startX = center.x + (topX - center.x) * spec.heightFraction
                val endX = startX + spec.dirX * radius * spec.reachFraction * branchProgress + sway * 0.85f
                val endY = startY - radius * spec.riseFraction * branchProgress
                val ctrlX = startX + spec.dirX * radius * (spec.reachFraction * 0.45f) * branchProgress
                val ctrlY = startY - radius * (spec.riseFraction * 0.25f) * branchProgress

                val branchStroke = max(2.dp.toPx(), baseHalfWidth * 0.58f * spec.scale * branchProgress)
                val branchPath = Path().apply {
                    moveTo(startX, startY)
                    quadraticTo(ctrlX, ctrlY, endX, endY)
                }
                drawPath(
                    path = branchPath,
                    brush = Brush.linearGradient(
                        colors = listOf(BarkMid, BarkRimGold, MintHighlight.copy(alpha = 0.45f)),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY)
                    ),
                    style = Stroke(width = branchStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                canopyAnchors.add(Offset(endX, endY) to spec.scale)
            }
        }

        // Always anchor a central crown cluster from Sapling onwards
        if (growth >= 0.26f) {
            val crownScale = ((growth - 0.25f) / 0.75f).coerceIn(0.25f, 1.12f)
            canopyAnchors.add(
                Offset(topX + sway * 0.4f, topY - radius * 0.12f * branchProgress) to crownScale
            )
        }

        // 5. Volumetric 3D Botanical Canopy (Shadow layer -> Emerald mid-tone -> Mint & Gold specular crown)
        if (canopyAnchors.isNotEmpty()) {
            val canopyMaturity = ((growth - 0.26f) / 0.74f).coerceIn(0f, 1f)
            val clusterBaseRadius = radius * (0.11f + 0.15f * canopyMaturity)

            // Back shadow pass for realistic 3D depth occlusion
            for ((anchor, scale) in canopyAnchors) {
                val r = clusterBaseRadius * scale
                drawCircle(
                    color = EmeraldDarkCanopy.copy(alpha = 0.88f),
                    radius = r * 1.05f,
                    center = Offset(anchor.x - r * 0.12f, anchor.y + r * 0.16f)
                )
            }

            // Mid-tone 3D spherical foliage clusters with radial lighting
            for ((anchor, scale) in canopyAnchors) {
                val r = clusterBaseRadius * scale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MintHighlight.copy(alpha = 0.92f),
                            EmeraldPrimary.copy(alpha = 0.95f),
                            EmeraldDeep.copy(alpha = 0.96f),
                            EmeraldDarkCanopy
                        ),
                        center = Offset(anchor.x - r * 0.24f, anchor.y - r * 0.28f),
                        radius = r * 1.25f
                    ),
                    radius = r,
                    center = anchor
                )
            }

            // Specular mint & subtle gold bioluminescent crown highlights (Young Tree -> Fully Grown)
            if (growth > 0.55f) {
                val crownGlowAlpha = ((growth - 0.55f) / 0.45f).coerceIn(0f, 1f)
                for ((index, pair) in canopyAnchors.withIndex()) {
                    val (anchor, scale) = pair
                    val r = clusterBaseRadius * scale * 0.55f
                    val highlightCenter = Offset(anchor.x - r * 0.25f, anchor.y - r * 0.35f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (index % 2 == 0) MintSoftGlow.copy(alpha = 0.55f * crownGlowAlpha)
                                else WarmGoldCore.copy(alpha = 0.42f * crownGlowAlpha),
                                Color.Transparent
                            ),
                            center = highlightCenter,
                            radius = r
                        ),
                        radius = r,
                        center = highlightCenter
                    )
                }
            }
        }
    }

    // 6. Floating Golden & Mint Bioluminescent Sanctuary Spores
    val particleCount = 7
    for (i in 0 until particleCount) {
        val phase = windPhase + i * 0.92f
        val orbitX = center.x + cos(phase * 0.8f + i) * radius * (0.24f + (i % 3) * 0.16f)
        val orbitY = center.y + sin(phase + i * 0.6f) * radius * 0.36f - radius * 0.08f
        val moteRadius = (1.5f + (i % 3) * 0.9f).dp.toPx()
        val moteColor = if (i % 2 == 0) SubtleGold else MintHighlight

        drawCircle(
            color = moteColor.copy(alpha = 0.25f * auraPulse),
            radius = moteRadius * 2.4f,
            center = Offset(orbitX, orbitY)
        )
        drawCircle(
            color = WarmGoldCore.copy(alpha = 0.85f * auraPulse),
            radius = moteRadius * 0.75f,
            center = Offset(orbitX, orbitY)
        )
    }
}

private data class BranchSpec(
    val heightFraction: Float,
    val dirX: Float,
    val reachFraction: Float,
    val riseFraction: Float,
    val scale: Float
)

private fun DrawScope.drawSculptedLeaf(
    origin: Offset,
    tip: Offset,
    controlOffset: Offset,
    alpha: Float
) {
    val leafPath = Path().apply {
        moveTo(origin.x, origin.y)
        quadraticTo(
            origin.x + controlOffset.x,
            origin.y + controlOffset.y,
            tip.x,
            tip.y
        )
        quadraticTo(
            tip.x - controlOffset.x * 0.5f,
            origin.y + controlOffset.y * 0.18f,
            origin.x,
            origin.y
        )
        close()
    }
    drawPath(
        path = leafPath,
        brush = Brush.linearGradient(
            colors = listOf(MintHighlight, EmeraldPrimary, SubtleGold),
            start = origin,
            end = tip
        ),
        alpha = alpha
    )
}

/**
 * Peaceful Forest Break Environment: Moonlit emerald pines, atmospheric mist, and drifting golden fireflies.
 */
private fun DrawScope.drawPeacefulBreakForestScene(
    center: Offset,
    radius: Float,
    windPhase: Float,
    auraPulse: Float
) {
    // 1. Warm Golden-Mint Crescent Moon Glow in the Upper Sanctuary Sky
    val moonCenter = Offset(center.x + radius * 0.28f, center.y - radius * 0.36f)
    val moonRadius = radius * 0.16f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                WarmGoldCore.copy(alpha = 0.48f * auraPulse),
                MintHighlight.copy(alpha = 0.18f * auraPulse),
                Color.Transparent
            ),
            center = moonCenter,
            radius = moonRadius * 3.1f
        ),
        radius = moonRadius * 3.1f,
        center = moonCenter
    )
    drawCircle(
        color = WarmGoldCore.copy(alpha = 0.92f),
        radius = moonRadius,
        center = moonCenter
    )
    // Crescent shadow cutout
    drawCircle(
        color = Color(0xFF082019),
        radius = moonRadius * 0.88f,
        center = Offset(moonCenter.x - moonRadius * 0.34f, moonCenter.y - moonRadius * 0.18f)
    )

    // 2. Layered Pine Silhouette Range (Back -> Mid -> Foreground)
    val pineSpecs = listOf(
        // (offsetXRatio, baseRatioY, widthRatio, heightRatio, color)
        PineSpec(-0.42f, 0.54f, 0.28f, 0.52f, Color(0xFF0A3326)),
        PineSpec(0.38f, 0.56f, 0.30f, 0.56f, Color(0xFF0A3326)),
        PineSpec(-0.18f, 0.58f, 0.34f, 0.68f, Color(0xFF064E3B)),
        PineSpec(0.16f, 0.60f, 0.32f, 0.64f, Color(0xFF047857)),
        PineSpec(0.0f, 0.64f, 0.38f, 0.82f, EmeraldPrimary.copy(alpha = 0.85f))
    )

    for ((idx, spec) in pineSpecs.withIndex()) {
        val treeX = center.x + radius * spec.offsetXRatio + sin(windPhase + idx) * radius * 0.01f
        val treeBaseY = center.y + radius * spec.baseRatioY
        val treeW = radius * spec.widthRatio
        val treeH = radius * spec.heightRatio
        drawLayeredPineTree(
            centerX = treeX,
            baseY = treeBaseY,
            width = treeW,
            height = treeH,
            baseColor = spec.color
        )
    }

    // 3. Soft Emerald Sanctuary Mist Band across the forest floor
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                MintHighlight.copy(alpha = 0.15f * auraPulse),
                AmoledSanctuaryCore.copy(alpha = 0.88f)
            ),
            startY = center.y + radius * 0.15f,
            endY = center.y + radius * 0.72f
        ),
        topLeft = Offset(center.x - radius * 0.78f, center.y + radius * 0.15f),
        size = Size(radius * 1.56f, radius * 0.55f),
        cornerRadius = CornerRadius(radius * 0.3f, radius * 0.3f)
    )

    // 4. Drifting Golden Fireflies
    for (i in 0 until 9) {
        val angle = windPhase + i * 0.75f
        val fx = center.x + cos(angle * 0.9f + i) * radius * (0.18f + (i % 4) * 0.14f)
        val fy = center.y + sin(angle * 1.1f + i * 0.5f) * radius * 0.38f
        val fireflyRadius = (1.8f + (i % 3) * 0.8f).dp.toPx()

        drawCircle(
            color = SubtleGold.copy(alpha = 0.36f * auraPulse),
            radius = fireflyRadius * 2.6f,
            center = Offset(fx, fy)
        )
        drawCircle(
            color = WarmGoldCore,
            radius = fireflyRadius * 0.85f,
            center = Offset(fx, fy)
        )
    }
}

private data class PineSpec(
    val offsetXRatio: Float,
    val baseRatioY: Float,
    val widthRatio: Float,
    val heightRatio: Float,
    val color: Color
)

private fun DrawScope.drawLayeredPineTree(
    centerX: Float,
    baseY: Float,
    width: Float,
    height: Float,
    baseColor: Color
) {
    // Trunk
    val trunkW = width * 0.14f
    val trunkH = height * 0.22f
    drawRoundRect(
        color = BarkDark,
        topLeft = Offset(centerX - trunkW / 2f, baseY - trunkH),
        size = Size(trunkW, trunkH),
        cornerRadius = CornerRadius(trunkW * 0.3f, trunkW * 0.3f)
    )

    // 3 tiered canopy tiers with 3D rim gradient
    val tiers = 3
    for (t in 0 until tiers) {
        val tierFraction = t / tiers.toFloat()
        val tierBottomY = baseY - trunkH * 0.65f - height * (0.22f * t)
        val tierTopY = tierBottomY - height * (0.42f - 0.06f * t)
        val tierHalfW = (width * 0.5f) * (1f - tierFraction * 0.24f)

        val tierPath = Path().apply {
            moveTo(centerX, tierTopY)
            lineTo(centerX - tierHalfW, tierBottomY)
            quadraticTo(centerX, tierBottomY + height * 0.04f, centerX + tierHalfW, tierBottomY)
            close()
        }
        drawPath(
            path = tierPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    EmeraldDarkCanopy,
                    baseColor,
                    MintHighlight.copy(alpha = 0.68f)
                ),
                startX = centerX - tierHalfW,
                endX = centerX + tierHalfW
            )
        )
    }
}
