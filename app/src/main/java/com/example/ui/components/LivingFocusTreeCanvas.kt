package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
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
import androidx.compose.ui.graphics.drawscope.withTransform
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
    SPROUT(2, "Sprout", "First leaves emerging"),
    SAPLING(3, "Sapling", "Young trunk & branches forming"),
    YOUNG_TREE(4, "Young Tree", "Canopy expanding in deep work"),
    FULLY_GROWN(5, "Fully Grown Tree", "Majestic sanctuary tree")
}

/**
 * Handcrafted 3D Botanical Tree Species for Focus Sanctuary customization.
 */
enum class FocusTreeSpecies(
    val id: String,
    val displayName: String,
    val shortName: String,
    val tagline: String,
    val badgeAccent: Color
) {
    EMERALD_OAK(
        id = "emerald_oak",
        displayName = "Emerald Oak",
        shortName = "Emerald",
        tagline = "Lush jade crown & golden fireflies",
        badgeAccent = Color(0xFF10B981)
    ),
    SAKURA_BLOSSOM(
        id = "sakura_blossom",
        displayName = "Sakura Blossom",
        shortName = "Sakura",
        tagline = "Rose cherry blooms & drifting petals",
        badgeAccent = Color(0xFFF472B6)
    ),
    GOLDEN_GINKGO(
        id = "golden_ginkgo",
        displayName = "Golden Ginkgo",
        shortName = "Ginkgo",
        tagline = "Radiant amber fan leaves & sun motes",
        badgeAccent = Color(0xFFF59E0B)
    ),
    MYSTIC_PINE(
        id = "mystic_pine",
        displayName = "Mystic Pine",
        shortName = "Pine",
        tagline = "Layered alpine evergreen & starlight",
        badgeAccent = Color(0xFF2DD4BF)
    ),
    SPIRIT_WILLOW(
        id = "spirit_willow",
        displayName = "Spirit Willow",
        shortName = "Willow",
        tagline = "Bioluminescent cyan vines & wisps",
        badgeAccent = Color(0xFF38BDF8)
    ),
    ROYAL_JACARANDA(
        id = "royal_jacaranda",
        displayName = "Royal Jacaranda",
        shortName = "Jacaranda",
        tagline = "Amethyst-violet canopy & blossoms",
        badgeAccent = Color(0xFFA78BFA)
    );

    companion object {
        fun fromId(id: String?): FocusTreeSpecies {
            return entries.firstOrNull { it.id == id } ?: EMERALD_OAK
        }
    }
}

private data class TreeSpeciesPalette(
    val domeTop: Color,
    val canopyShadow: Color,
    val canopyDeep: Color,
    val canopyPrimary: Color,
    val canopyHighlight: Color,
    val canopySoftGlow: Color,
    val blossomOuter: Color,
    val blossomCore: Color,
    val barkDark: Color,
    val barkMid: Color,
    val barkRim: Color,
    val sporePrimary: Color,
    val sporeSecondary: Color
)

private fun FocusTreeSpecies.palette(): TreeSpeciesPalette = when (this) {
    FocusTreeSpecies.EMERALD_OAK -> TreeSpeciesPalette(
        domeTop = Color(0xFF071C15),
        canopyShadow = Color(0xFF064E3B).copy(alpha = 0.88f),
        canopyDeep = Color(0xFF047857),
        canopyPrimary = Color(0xFF10B981),
        canopyHighlight = Color(0xFF6EE7B7),
        canopySoftGlow = Color(0xFFA7F3D0),
        blossomOuter = Color(0xFFF5C451),
        blossomCore = Color(0xFFFDE68A),
        barkDark = Color(0xFF1F1916),
        barkMid = Color(0xFF3A2D25),
        barkRim = Color(0xFF8C7355),
        sporePrimary = Color(0xFFF5C451),
        sporeSecondary = Color(0xFF6EE7B7)
    )

    FocusTreeSpecies.SAKURA_BLOSSOM -> TreeSpeciesPalette(
        domeTop = Color(0xFF1D0D18),
        canopyShadow = Color(0xFF701A46).copy(alpha = 0.88f),
        canopyDeep = Color(0xFFBE185D),
        canopyPrimary = Color(0xFFF472B6),
        canopyHighlight = Color(0xFFFBCFE8),
        canopySoftGlow = Color(0xFFFDF2F8),
        blossomOuter = Color(0xFFF9A8D4),
        blossomCore = Color(0xFFFFF1F2),
        barkDark = Color(0xFF23161B),
        barkMid = Color(0xFF422A33),
        barkRim = Color(0xFF9F7182),
        sporePrimary = Color(0xFFF9A8D4),
        sporeSecondary = Color(0xFFFDE68A)
    )

    FocusTreeSpecies.GOLDEN_GINKGO -> TreeSpeciesPalette(
        domeTop = Color(0xFF1E1607),
        canopyShadow = Color(0xFF78350F).copy(alpha = 0.88f),
        canopyDeep = Color(0xFFB45309),
        canopyPrimary = Color(0xFFF59E0B),
        canopyHighlight = Color(0xFFFCD34D),
        canopySoftGlow = Color(0xFFFEF3C7),
        blossomOuter = Color(0xFFFBBF24),
        blossomCore = Color(0xFFFFFBEB),
        barkDark = Color(0xFF211A12),
        barkMid = Color(0xFF443321),
        barkRim = Color(0xFFA38252),
        sporePrimary = Color(0xFFFCD34D),
        sporeSecondary = Color(0xFFF59E0B)
    )

    FocusTreeSpecies.MYSTIC_PINE -> TreeSpeciesPalette(
        domeTop = Color(0xFF071D20),
        canopyShadow = Color(0xFF0F3D3E).copy(alpha = 0.90f),
        canopyDeep = Color(0xFF0F766E),
        canopyPrimary = Color(0xFF14B8A6),
        canopyHighlight = Color(0xFF5EEAD4),
        canopySoftGlow = Color(0xFFCCFBF1),
        blossomOuter = Color(0xFF99F6E4),
        blossomCore = Color(0xFFF0FDFA),
        barkDark = Color(0xFF1B1917),
        barkMid = Color(0xFF362E29),
        barkRim = Color(0xFF7E7267),
        sporePrimary = Color(0xFF5EEAD4),
        sporeSecondary = Color(0xFFFDE68A)
    )

    FocusTreeSpecies.SPIRIT_WILLOW -> TreeSpeciesPalette(
        domeTop = Color(0xFF071927),
        canopyShadow = Color(0xFF0C4A6E).copy(alpha = 0.88f),
        canopyDeep = Color(0xFF0284C7),
        canopyPrimary = Color(0xFF22D3EE),
        canopyHighlight = Color(0xFF7DD3FC),
        canopySoftGlow = Color(0xFFE0F2FE),
        blossomOuter = Color(0xFF67E8F9),
        blossomCore = Color(0xFFF0F9FF),
        barkDark = Color(0xFF141B24),
        barkMid = Color(0xFF263547),
        barkRim = Color(0xFF5D87A8),
        sporePrimary = Color(0xFF67E8F9),
        sporeSecondary = Color(0xFFA5F3FC)
    )

    FocusTreeSpecies.ROYAL_JACARANDA -> TreeSpeciesPalette(
        domeTop = Color(0xFF160E26),
        canopyShadow = Color(0xFF4C1D95).copy(alpha = 0.88f),
        canopyDeep = Color(0xFF6D28D9),
        canopyPrimary = Color(0xFF8B5CF6),
        canopyHighlight = Color(0xFFC4B5FD),
        canopySoftGlow = Color(0xFFEDE9FE),
        blossomOuter = Color(0xFFD8B4FE),
        blossomCore = Color(0xFFFAF5FF),
        barkDark = Color(0xFF1E1826),
        barkMid = Color(0xFF392E47),
        barkRim = Color(0xFF8B7AA3),
        sporePrimary = Color(0xFFC4B5FD),
        sporeSecondary = Color(0xFFFDE68A)
    )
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
private val EmeraldPrimary = Color(0xFF10B981)
private val EmeraldDarkCanopy = Color(0xFF064E3B)
private val MintHighlight = Color(0xFF6EE7B7)
private val SubtleGold = Color(0xFFF5C451)
private val WarmGoldCore = Color(0xFFFDE68A)
private val BarkDark = Color(0xFF1F1916)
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

private val PETAL_COS = FloatArray(5) { i ->
    cos(Math.toRadians(i * 72.0 - 18.0)).toFloat()
}
private val PETAL_SIN = FloatArray(5) { i ->
    sin(Math.toRadians(i * 72.0 - 18.0)).toFloat()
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
 */
@Composable
fun LivingFocusTreeDial(
    elapsedFraction: Float,
    ringProgress: Float,
    isBreak: Boolean,
    cycleNumber: Int,
    dialSize: Dp,
    modifier: Modifier = Modifier,
    species: FocusTreeSpecies = FocusTreeSpecies.EMERALD_OAK,
    animateAmbience: Boolean = true,
    interactiveRing: Boolean = false,
    allowFiveTapTimberCycle: Boolean = false,
    onRingDurationMinutesChanged: ((Int) -> Unit)? = null,
    onRingDragStateChanged: ((Boolean) -> Unit)? = null,
    onTreeTapped: (() -> Unit)? = null,
    onTreeTimberRebirth: (() -> Unit)? = null,
    onTreeLongPressed: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnDurationChanged by rememberUpdatedState(onRingDurationMinutesChanged)
    val currentOnDragStateChanged by rememberUpdatedState(onRingDragStateChanged)
    val currentOnTreeTapped by rememberUpdatedState(onTreeTapped)
    val currentOnTreeTimberRebirth by rememberUpdatedState(onTreeTimberRebirth)
    val currentOnTreeLongPressed by rememberUpdatedState(onTreeLongPressed)
    val isDraggingRingState = remember { mutableStateOf(false) }
    val lastSnappedMinutes = remember { mutableIntStateOf(-1) }
    val consecutiveTapCount = remember { mutableIntStateOf(0) }
    val tapBurstAnim = remember { Animatable(0f) }
    val timberRebirthAnim = remember { Animatable(0f) }
    val longPressHarvestAnim = remember { Animatable(0f) }
    val scratch = remember { TreeDrawScratch() }

    val ambientBreezePhase = if (animateAmbience) {
        val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "tree_ambient_breeze")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Restart
            ),
            label = "breeze_phase"
        )
        phase
    } else {
        0f
    }

    val triggerTreeTapReaction: () -> Unit = remember(haptics, scope, allowFiveTapTimberCycle) {
        {
            val newCount = consecutiveTapCount.intValue + 1
            if (allowFiveTapTimberCycle && newCount > 5) {
                // Tapped more than 5 times on Main Focus page -> Tree falls & a fresh tree regrows!
                consecutiveTapCount.intValue = 0
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnTreeTimberRebirth?.invoke()
                scope.launch {
                    timberRebirthAnim.snapTo(0.01f)
                    timberRebirthAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 1950,
                            easing = FastOutSlowInEasing
                        )
                    )
                    timberRebirthAnim.snapTo(0f)
                }
            } else {
                consecutiveTapCount.intValue = newCount
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnTreeTapped?.invoke()
                scope.launch {
                    tapBurstAnim.snapTo(0.01f)
                    tapBurstAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 920,
                            easing = FastOutSlowInEasing
                        )
                    )
                    tapBurstAnim.snapTo(0f)
                }
            }
        }
    }

    val triggerTreeLongPressHarvest: () -> Unit = remember(haptics, scope) {
        {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            currentOnTreeLongPressed?.invoke()
            scope.launch {
                longPressHarvestAnim.snapTo(0.01f)
                longPressHarvestAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 1650,
                        easing = FastOutSlowInEasing
                    )
                )
                longPressHarvestAnim.snapTo(0f)
            }
        }
    }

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
                } else if (distFromCenter < minDim * 0.34f) {
                    down.consume()
                    triggerTreeTapReaction()
                }
            }
        }
    } else {
        Modifier.pointerInput(allowFiveTapTimberCycle) {
            detectTapGestures(
                onTap = {
                    triggerTreeTapReaction()
                },
                onLongPress = {
                    triggerTreeLongPressHarvest()
                }
            )
        }
    }

    Box(
        modifier = modifier
            .size(dialSize)
            .graphicsLayer {
                val tapP = tapBurstAnim.value
                val harvestP = longPressHarvestAnim.value
                val activeP = max(tapP, harvestP)
                if (activeP > 0f) {
                    val bounce = 1f + 0.036f * sin(activeP * PI.toFloat()) * (1f - activeP)
                    scaleX = bounce
                    scaleY = bounce
                } else {
                    scaleX = 1f
                    scaleY = 1f
                }
            }
            .then(ringGestureModifier)
            .drawWithCache {
                val sp = species.palette()
                val minDim = min(size.width, size.height).coerceAtLeast(1f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerStroke = (minDim * 0.046f).coerceIn(7.5.dp.toPx(), 13.5.dp.toPx())
                val ringRadius = (minDim - outerStroke * 2.6f) / 2f
                val innerSanctuaryRadius = (ringRadius - outerStroke * 1.15f).coerceAtLeast(1f)
                val baseY = center.y + innerSanctuaryRadius * 0.62f

                // Static cached Skia shaders (created once per size, species, or mode change)
                val domeBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isBreak) SanctuaryBreakTop else sp.domeTop,
                        DeepForestShadow,
                        AmoledSanctuaryCore
                    ),
                    center = Offset(center.x, center.y - innerSanctuaryRadius * 0.12f),
                    radius = (innerSanctuaryRadius * 1.06f).coerceAtLeast(1f)
                )
                val innerRimBrush = Brush.linearGradient(
                    colors = listOf(
                        sp.canopyHighlight.copy(alpha = 0.26f),
                        sp.canopyPrimary.copy(alpha = 0.10f),
                        SubtleGold.copy(alpha = 0.18f)
                    ),
                    start = Offset(center.x - innerSanctuaryRadius, center.y - innerSanctuaryRadius),
                    end = Offset(center.x + innerSanctuaryRadius, center.y + innerSanctuaryRadius)
                )
                val ringSweepBrush = Brush.sweepGradient(
                    0.0f to sp.canopyDeep,
                    0.45f to sp.canopyPrimary,
                    0.82f to sp.canopyHighlight,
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
                        sp.canopyHighlight.copy(alpha = 0.48f),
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
                        sp.canopyPrimary.copy(alpha = 0.30f),
                        SubtleGold.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = auraCenter,
                    radius = baseAuraRadius
                )
                val trunkBarkBrush = Brush.horizontalGradient(
                    colors = listOf(
                        sp.barkDark,
                        sp.barkMid,
                        sp.barkRim,
                        sp.canopyHighlight.copy(alpha = 0.52f)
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
                val tickLitMajorSpecies = sp.canopyHighlight.copy(alpha = 0.72f)
                val tickLitMinorSpecies = sp.canopyPrimary.copy(alpha = 0.40f)

                onDrawBehind {
                    val smoothGrowth = smoothGrowthState.value
                    val smoothRing = smoothRingState.value
                    val dragging = isDraggingRingState.value
                    val tapBurst = tapBurstAnim.value
                    val timberP = timberRebirthAnim.value
                    val harvestP = longPressHarvestAnim.value
                    val windPhase = 0.42f + ambientBreezePhase + (smoothRing * 4f * PI.toFloat()) + (smoothGrowth * 6f * PI.toFloat()) + (cycleNumber * 0.35f)
                    val basePulse = if (dragging) 1.0f else (0.88f + 0.12f * sin(ambientBreezePhase + (smoothGrowth + smoothRing) * PI.toFloat() * 3f))
                    val auraPulse = (basePulse + 0.22f * sin(max(tapBurst, harvestP) * PI.toFloat())).coerceAtMost(1.25f)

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
                        alpha = auraPulse.coerceIn(0f, 1f),
                        style = innerRimStroke
                    )

                    // 2. Centerpiece Artwork: Peaceful Forest Break OR 3D Living Focus Tree
                    if (isBreak) {
                        drawPeacefulBreakForestSceneCached(
                            center = center,
                            radius = innerSanctuaryRadius,
                            windPhase = windPhase + (tapBurst + harvestP) * 2.6f,
                            auraPulse = auraPulse.coerceIn(0f, 1f),
                            moonCenter = moonCenter,
                            moonRadius = moonRadius,
                            moonGlowBrush = moonGlowBrush,
                            forestMistBrush = forestMistBrush,
                            densityPx = densityPx,
                            scratch = scratch
                        )
                    } else {
                        drawLivingFocusTree3DCached(
                            species = species,
                            sp = sp,
                            center = center,
                            radius = innerSanctuaryRadius,
                            baseY = baseY,
                            growth = smoothGrowth,
                            windPhase = windPhase,
                            auraPulse = auraPulse.coerceIn(0f, 1f),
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
                            tapBurstProgress = tapBurst,
                            timberRebirthProgress = timberP,
                            longPressHarvestProgress = harvestP
                        )
                    }

                    // 3. Precision 60-tick chronological scale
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
                                isLit && isMajor -> tickLitMajorSpecies
                                isLit -> tickLitMinorSpecies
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

                    // 4. Outer Circular Track & Glowing Progress Ring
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
                        color = sp.canopyPrimary.copy(alpha = (if (dragging) 0.34f else 0.22f) * auraPulse),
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

                    // Luminous Gold & Species-Tinted orbital tip jewel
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
                            color = sp.canopyHighlight,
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
 * Compact 3D tree badge used in the Main Sanctuary, Tree Species Selector & Personal Forest gallery.
 * Uses drawWithCache + reusable paths for zero scroll allocations.
 */
@Composable
fun MiniSanctuaryTreeIcon(
    growth: Float = 1f,
    species: FocusTreeSpecies = FocusTreeSpecies.EMERALD_OAK,
    modifier: Modifier = Modifier
) {
    val clampedGrowth = growth.coerceIn(0.25f, 1f)
    val scratch = remember { TreeDrawScratch() }

    Box(
        modifier = modifier.drawWithCache {
            val sp = species.palette()
            val minDim = min(size.width, size.height).coerceAtLeast(1f)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minDim * 0.46f).coerceAtLeast(1f)
            val baseY = center.y + radius * 0.62f

            val bgBrush = Brush.radialGradient(
                colors = listOf(sp.domeTop, AmoledSanctuaryCore),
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
                    sp.canopyHighlight.copy(alpha = 0.45f),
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
                    sp.canopyPrimary.copy(alpha = 0.28f),
                    SubtleGold.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = auraCenter,
                radius = baseAuraRadius
            )
            val trunkBarkBrush = Brush.horizontalGradient(
                colors = listOf(sp.barkDark, sp.barkMid, sp.barkRim, sp.canopyHighlight.copy(alpha = 0.52f)),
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
                    species = species,
                    sp = sp,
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
    species: FocusTreeSpecies,
    sp: TreeSpeciesPalette,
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
    drawParticles: Boolean = true,
    tapBurstProgress: Float = 0f,
    timberRebirthProgress: Float = 0f,
    longPressHarvestProgress: Float = 0f
) {
    // When 5-tap Timber Fall & Rebirth is active:
    // Phase 1 (0.00..0.44): tree tilts 0° -> 76° as it falls; Phase 2 (0.44..1.00): fresh new tree sprouts 0.04f -> growth
    val effectiveGrowth = when {
        timberRebirthProgress <= 0f -> growth
        timberRebirthProgress < 0.44f -> growth
        else -> {
            val regrowthFrac = ((timberRebirthProgress - 0.44f) / 0.56f).coerceIn(0f, 1f)
            0.04f + (growth - 0.04f).coerceAtLeast(0.18f) * regrowthFrac
        }
    }
    val timberTiltDegrees = if (timberRebirthProgress in 0.001f..0.44f) {
        val fallFrac = (timberRebirthProgress / 0.44f).coerceIn(0f, 1f)
        // Accelerating gravity tilt curve
        fallFrac * fallFrac * 76f
    } else {
        0f
    }

    val harvestShake = if (longPressHarvestProgress in 0.001f..0.45f) {
        val s = (longPressHarvestProgress / 0.45f)
        sin(s * 5f * PI.toFloat()) * (1f - s) * radius * 0.07f
    } else {
        0f
    }
    val tapSway = if (tapBurstProgress > 0f) {
        sin(tapBurstProgress * 3.5f * PI.toFloat()) * (1f - tapBurstProgress) * radius * 0.095f
    } else {
        0f
    }
    val sway = sin(windPhase) * radius * 0.020f * effectiveGrowth + tapSway + harvestShake

    // 1. Subterranean life energy & terraced sanctuary mound
    drawCircle(
        brush = baseAuraBrush,
        radius = baseAuraRadius * (0.68f + 0.34f * effectiveGrowth),
        center = auraCenter,
        alpha = (0.72f + 0.28f * effectiveGrowth) * auraPulse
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

    // Fallen blossoms / golden leaves on the sanctuary mound for mature flowering/ginkgo trees
    if (growth > 0.65f && (
            species == FocusTreeSpecies.SAKURA_BLOSSOM ||
                species == FocusTreeSpecies.GOLDEN_GINKGO ||
                species == FocusTreeSpecies.ROYAL_JACARANDA
            )
    ) {
        val petalAlpha = ((growth - 0.65f) / 0.35f).coerceIn(0f, 1f) * 0.72f
        val petalOffsets = floatArrayOf(-0.32f, -0.18f, 0.14f, 0.28f, -0.06f)
        for (p in petalOffsets.indices) {
            val px = center.x + radius * petalOffsets[p]
            val py = baseY + radius * (0.02f + (p % 2) * 0.03f)
            drawOval(
                color = sp.canopyHighlight.copy(alpha = petalAlpha),
                topLeft = Offset(px - radius * 0.028f, py - radius * 0.014f),
                size = Size(radius * 0.056f, radius * 0.026f)
            )
        }
    }

    // 2. Stage 1 (Seed: 0.00..0.15) glowing seed core at the soil line
    if (growth < 0.22f) {
        val seedFade = ((0.22f - growth) / 0.22f).coerceIn(0f, 1f)
        val seedRadius = radius * (0.065f + 0.020f * sin(windPhase * 2f))
        val seedCenter = Offset(center.x, baseY - radius * 0.03f)

        drawCircle(
            color = sp.canopyPrimary.copy(alpha = 0.22f * seedFade),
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

    // 3. Progressive Stem / Trunk / Root Flares (starts emerging at effectiveGrowth > 0.04)
    val trunkFactor = ((effectiveGrowth - 0.04f) / 0.96f).coerceIn(0f, 1f)
    if (trunkFactor > 0f) {
        withTransform({
            if (timberTiltDegrees != 0f) {
                rotate(degrees = timberTiltDegrees, pivot = Offset(center.x, baseY))
            }
        }) {
        val growth = effectiveGrowth
        val trunkHeight = radius * (0.16f + 0.64f * trunkFactor)
        val baseHalfWidth = radius * (0.022f + 0.075f * trunkFactor)
        val topHalfWidth = baseHalfWidth * 0.36f
        val topX = center.x + sway * 0.45f
        val topY = baseY - trunkHeight

        // Root buttress ground shadow & mossy root collar
        drawOval(
            color = Color.Black.copy(alpha = 0.42f * trunkFactor),
            topLeft = Offset(center.x - baseHalfWidth * 2.1f, baseY - baseHalfWidth * 0.35f),
            size = Size(baseHalfWidth * 4.2f, baseHalfWidth * 0.90f)
        )

        val trunkPath = scratch.trunkPath
        trunkPath.reset()
        trunkPath.moveTo(center.x - baseHalfWidth * 1.48f, baseY + radius * 0.02f)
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
            center.x + baseHalfWidth * 1.48f,
            baseY + radius * 0.02f
        )
        trunkPath.close()

        drawPath(
            path = trunkPath,
            brush = trunkBarkBrush
        )
        // Subtle 3D bark highlight ridge along the sunlit right side of the trunk
        drawLine(
            color = sp.canopyHighlight.copy(alpha = 0.32f * trunkFactor),
            start = Offset(center.x + baseHalfWidth * 0.58f, baseY - trunkHeight * 0.05f),
            end = Offset(topX + topHalfWidth * 0.65f, topY + trunkHeight * 0.08f),
            strokeWidth = max(1.2f * densityPx, baseHalfWidth * 0.22f),
            cap = StrokeCap.Round
        )
        // Subtle inner bark grain line
        drawLine(
            color = sp.barkDark.copy(alpha = 0.55f * trunkFactor),
            start = Offset(center.x - baseHalfWidth * 0.18f, baseY - trunkHeight * 0.08f),
            end = Offset(topX - topHalfWidth * 0.15f, topY + trunkHeight * 0.16f),
            strokeWidth = max(1.0f * densityPx, baseHalfWidth * 0.14f),
            cap = StrokeCap.Round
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
                leafColor = sp.canopyPrimary,
                highlightColor = sp.canopyHighlight,
                alpha = sproutScale
            )
            drawSculptedLeafCached(
                path = scratch.leafPath,
                origin = Offset(topX, topY + radius * 0.02f),
                tip = Offset(topX + leafSpan, topY - leafSpan * 0.65f),
                controlOffset = Offset(leafSpan * 0.25f, -leafSpan * 0.9f),
                leafColor = sp.canopyPrimary,
                highlightColor = sp.canopyHighlight,
                alpha = sproutScale
            )
        }

        // 4A. Species-specific canopy architecture: MYSTIC_PINE uses sculpted 4-tier alpine boughs
        if (species == FocusTreeSpecies.MYSTIC_PINE && growth >= 0.26f) {
            val pineMaturity = ((growth - 0.26f) / 0.74f).coerceIn(0f, 1f)
            val tierCount = 4
            val tierPath = scratch.tierPath
            val pineTopY = topY - radius * (0.14f + 0.22f * pineMaturity)
            val pineBottomY = baseY - trunkHeight * 0.26f
            val totalSpanY = (pineBottomY - pineTopY).coerceAtLeast(radius * 0.18f)

            for (t in 0 until tierCount) {
                val frac = t / tierCount.toFloat()
                val tierBottom = pineBottomY - totalSpanY * (t * 0.21f)
                val tierTop = tierBottom - totalSpanY * (0.44f - t * 0.05f)
                val halfW = radius * (0.44f - frac * 0.22f) * (0.45f + 0.55f * pineMaturity)
                val tierSway = sway * (0.4f + frac * 0.7f)

                // Shadow bough
                tierPath.reset()
                tierPath.moveTo(center.x + tierSway, tierTop + radius * 0.02f)
                tierPath.lineTo(center.x - halfW * 1.04f + tierSway * 0.6f, tierBottom + radius * 0.02f)
                tierPath.quadraticTo(
                    center.x + tierSway * 0.5f,
                    tierBottom + radius * 0.08f,
                    center.x + halfW * 1.04f + tierSway * 0.6f,
                    tierBottom + radius * 0.02f
                )
                tierPath.close()
                drawPath(path = tierPath, color = sp.canopyShadow)

                // Primary evergreen tier
                tierPath.reset()
                tierPath.moveTo(center.x + tierSway, tierTop)
                tierPath.lineTo(center.x - halfW + tierSway * 0.6f, tierBottom)
                tierPath.quadraticTo(
                    center.x + tierSway * 0.5f,
                    tierBottom + radius * 0.06f,
                    center.x + halfW + tierSway * 0.6f,
                    tierBottom
                )
                tierPath.close()
                drawPath(
                    path = tierPath,
                    color = if (t % 2 == 0) sp.canopyDeep else sp.canopyPrimary
                )

                // Left key-light highlight facet
                tierPath.reset()
                tierPath.moveTo(center.x + tierSway, tierTop)
                tierPath.lineTo(center.x - halfW * 0.78f + tierSway * 0.6f, tierBottom - radius * 0.01f)
                tierPath.quadraticTo(
                    center.x - halfW * 0.18f + tierSway * 0.5f,
                    tierBottom + radius * 0.02f,
                    center.x + tierSway * 0.7f,
                    tierBottom - radius * 0.015f
                )
                tierPath.close()
                drawPath(
                    path = tierPath,
                    color = sp.canopyHighlight.copy(alpha = 0.42f + 0.25f * pineMaturity)
                )
            }

            // Crown starlight jewel at the apex of Mystic Pine
            if (growth > 0.72f) {
                val starAlpha = ((growth - 0.72f) / 0.28f).coerceIn(0f, 1f)
                val apex = Offset(center.x + sway, pineTopY)
                drawCircle(
                    color = sp.blossomOuter.copy(alpha = 0.38f * starAlpha),
                    radius = radius * 0.09f,
                    center = apex
                )
                drawCircle(
                    color = WarmGoldCore.copy(alpha = 0.92f * starAlpha),
                    radius = radius * 0.036f,
                    center = apex
                )
            }
        } else {
            // 4B. Primary & Secondary Structural Branches (Sapling -> Fully Grown)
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
                        color = sp.barkRim,
                        style = Stroke(width = branchStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Secondary forked sub-branch twig for added botanical realism
                    if (branchProgress > 0.45f) {
                        val forkX = (ctrlX + endX) * 0.5f
                        val forkY = (ctrlY + endY) * 0.5f
                        drawLine(
                            color = sp.barkMid,
                            start = Offset(forkX, forkY),
                            end = Offset(
                                forkX + spec.dirX * radius * 0.08f * branchProgress,
                                forkY - radius * 0.09f * branchProgress
                            ),
                            strokeWidth = max(1.1f * densityPx, branchStrokeWidth * 0.52f),
                            cap = StrokeCap.Round
                        )
                    }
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

            // 5. Volumetric 3D Botanical Canopy (Layered depth spheres: zero per-frame Shader allocations)
            if (anchorCount > 0) {
                val canopyMaturity = ((growth - 0.26f) / 0.74f).coerceIn(0f, 1f)
                val clusterBaseRadius = radius * (0.11f + 0.15f * canopyMaturity)

                // Pass 1: Back occlusion shadow
                for (i in 0 until anchorCount) {
                    val r = clusterBaseRadius * scratch.anchorScale[i]
                    drawCircle(
                        color = sp.canopyShadow,
                        radius = r * 1.05f,
                        center = Offset(scratch.anchorX[i] - r * 0.12f, scratch.anchorY[i] + r * 0.16f)
                    )
                }

                // Pass 2: Deep core volume
                for (i in 0 until anchorCount) {
                    val r = clusterBaseRadius * scratch.anchorScale[i]
                    drawCircle(
                        color = sp.canopyDeep,
                        radius = r,
                        center = Offset(scratch.anchorX[i], scratch.anchorY[i])
                    )
                }

                // Pass 3: Mid-lit vibrant canopy dome shifted toward key light
                for (i in 0 until anchorCount) {
                    val r = clusterBaseRadius * scratch.anchorScale[i]
                    drawCircle(
                        color = sp.canopyPrimary,
                        radius = r * 0.78f,
                        center = Offset(scratch.anchorX[i] - r * 0.14f, scratch.anchorY[i] - r * 0.16f)
                    )
                }

                // Spirit Willow: cascading bioluminescent hanging vines from outer canopy boughs
                if (species == FocusTreeSpecies.SPIRIT_WILLOW && growth > 0.38f) {
                    val vineFactor = ((growth - 0.38f) / 0.62f).coerceIn(0f, 1f)
                    val vinePath = scratch.branchPath
                    val vineStroke = Stroke(width = max(1.1f * densityPx, radius * 0.014f), cap = StrokeCap.Round)
                    for (i in 0 until anchorCount) {
                        val r = clusterBaseRadius * scratch.anchorScale[i]
                        for (v in -1..1 step 2) {
                            val vx = scratch.anchorX[i] + v * r * 0.48f
                            val vy = scratch.anchorY[i] + r * 0.15f
                            val vineLen = r * (0.95f + (i % 3) * 0.24f) * vineFactor
                            val vineSway = sway * 1.35f
                            vinePath.reset()
                            vinePath.moveTo(vx, vy)
                            vinePath.quadraticTo(
                                vx + vineSway * 0.6f,
                                vy + vineLen * 0.55f,
                                vx + vineSway,
                                vy + vineLen
                            )
                            drawPath(
                                path = vinePath,
                                color = sp.canopyHighlight.copy(alpha = 0.52f * vineFactor),
                                style = vineStroke
                            )
                            drawCircle(
                                color = sp.blossomCore.copy(alpha = 0.85f * vineFactor),
                                radius = max(1.3f * densityPx, r * 0.09f),
                                center = Offset(vx + vineSway, vy + vineLen)
                            )
                        }
                    }
                }

                // Pass 4: Specular crown rim highlights + Stage 4-5 Blossoms / Petals
                val highlightAlpha = 0.50f + 0.38f * ((growth - 0.42f) / 0.58f).coerceIn(0f, 1f)
                for (i in 0 until anchorCount) {
                    val r = clusterBaseRadius * scratch.anchorScale[i]
                    val hlCenter = Offset(scratch.anchorX[i] - r * 0.25f, scratch.anchorY[i] - r * 0.28f)
                    drawCircle(
                        color = sp.canopyHighlight.copy(alpha = 0.58f * highlightAlpha),
                        radius = r * 0.46f,
                        center = hlCenter
                    )
                    if (growth > 0.52f) {
                        val crownGlowAlpha = ((growth - 0.52f) / 0.48f).coerceIn(0f, 1f)
                        drawCircle(
                            color = if (i % 2 == 0) {
                                sp.canopySoftGlow.copy(alpha = 0.52f * crownGlowAlpha)
                            } else {
                                sp.blossomCore.copy(alpha = 0.44f * crownGlowAlpha)
                            },
                            radius = r * 0.28f,
                            center = Offset(hlCenter.x - r * 0.05f, hlCenter.y - r * 0.05f)
                        )
                    }
                    // Stage 5 Fully Grown Luminous Blossoms / 5-Petal Flowers
                    if (growth > 0.72f && (i % 2 == 0 || i == anchorCount - 1)) {
                        val blossomAlpha = ((growth - 0.72f) / 0.28f).coerceIn(0f, 1f)
                        val blossomCenter = Offset(
                            scratch.anchorX[i] + (if (i % 3 == 0) r * 0.22f else -r * 0.18f),
                            scratch.anchorY[i] - r * 0.12f
                        )
                        if (species == FocusTreeSpecies.SAKURA_BLOSSOM ||
                            species == FocusTreeSpecies.ROYAL_JACARANDA
                        ) {
                            val petalOrbit = r * 0.16f
                            val petalRadius = r * 0.11f
                            for (p in 0 until 5) {
                                drawCircle(
                                    color = sp.blossomOuter.copy(alpha = 0.85f * blossomAlpha),
                                    radius = petalRadius,
                                    center = Offset(
                                        blossomCenter.x + PETAL_COS[p] * petalOrbit,
                                        blossomCenter.y + PETAL_SIN[p] * petalOrbit
                                    )
                                )
                            }
                            drawCircle(
                                color = SubtleGold.copy(alpha = 0.95f * blossomAlpha),
                                radius = r * 0.07f,
                                center = blossomCenter
                            )
                        } else {
                            drawCircle(
                                color = sp.blossomOuter.copy(alpha = 0.38f * blossomAlpha),
                                radius = r * 0.24f,
                                center = blossomCenter
                            )
                            drawCircle(
                                color = sp.blossomCore.copy(alpha = 0.92f * blossomAlpha),
                                radius = r * 0.10f,
                                center = blossomCenter
                            )
                        }
                    }

                    // Nestled Ripe Sanctuary Fruits on Mature Canopy Boughs (visible before & during harvest)
                    if (growth > 0.56f && i % 2 == 1 && longPressHarvestProgress < 0.15f) {
                        val fruitAlpha = ((growth - 0.56f) / 0.44f).coerceIn(0f, 1f)
                        val fruitPos = Offset(
                            scratch.anchorX[i] + r * 0.16f,
                            scratch.anchorY[i] + r * 0.22f
                        )
                        val fruitR = max(2.2f * densityPx, r * 0.17f)
                        drawCircle(
                            color = Color(0xFFF59E0B).copy(alpha = 0.92f * fruitAlpha),
                            radius = fruitR,
                            center = fruitPos
                        )
                        drawCircle(
                            color = WarmGoldCore.copy(alpha = 0.85f * fruitAlpha),
                            radius = fruitR * 0.42f,
                            center = Offset(fruitPos.x - fruitR * 0.25f, fruitPos.y - fruitR * 0.25f)
                        )
                    }
                }
            }
        }
        } // end withTransform for timber tilt
    }

    // 6. Floating Bioluminescent Sanctuary Spores / Drifting Blossom Petals
    if (drawParticles) {
        val particleCount = 6
        for (i in 0 until particleCount) {
            val phase = windPhase + i * 1.04f
            val orbitX = center.x + cos(phase * 0.8f + i) * radius * (0.24f + (i % 3) * 0.16f)
            val orbitY = center.y + sin(phase + i * 0.6f) * radius * 0.36f - radius * 0.08f
            val moteRadius = (1.5f + (i % 3) * 0.85f) * densityPx
            val moteCenter = Offset(orbitX, orbitY)
            val moteColor = if (i % 2 == 0) sp.sporePrimary else sp.sporeSecondary

            drawCircle(
                color = moteColor.copy(alpha = 0.26f * auraPulse),
                radius = moteRadius * 2.3f,
                center = moteCenter
            )
            drawCircle(
                color = sp.blossomCore.copy(alpha = 0.88f * auraPulse),
                radius = moteRadius * 0.72f,
                center = moteCenter
            )
        }
    }

    // 7. Interactive Tree Tap Reaction: Expanding Golden-Emerald Energy Wave & Falling Leaves/Petals
    if (tapBurstProgress > 0f) {
        val fadeOut = (1f - tapBurstProgress).coerceIn(0f, 1f)
        val crownCenter = Offset(center.x + tapSway * 0.5f, center.y - radius * 0.14f)

        drawCircle(
            color = sp.canopyHighlight.copy(alpha = 0.42f * fadeOut),
            radius = radius * (0.18f + 0.72f * tapBurstProgress),
            center = crownCenter,
            style = Stroke(width = 2.0f * densityPx)
        )
        drawCircle(
            color = SubtleGold.copy(alpha = 0.30f * fadeOut),
            radius = radius * (0.10f + 0.54f * tapBurstProgress),
            center = crownCenter,
            style = Stroke(width = 1.4f * densityPx)
        )

        for (i in 0 until 12) {
            val spreadNorm = ((i - 5.5f) / 5.5f)
            val startX = center.x + spreadNorm * radius * 0.48f
            val startY = center.y - radius * (0.34f - (i % 3) * 0.12f)
            val flutterX = sin(tapBurstProgress * 6.5f + i * 1.1f) * radius * 0.085f
            val fallDistance = radius * (0.42f + (i % 4) * 0.11f) * tapBurstProgress
            val lx = startX + flutterX + tapSway * 0.4f
            val ly = (startY + fallDistance).coerceAtMost(baseY + radius * 0.04f)

            val leafColor = when (i % 3) {
                0 -> sp.canopyHighlight
                1 -> sp.blossomOuter
                else -> sp.canopyPrimary
            }
            val leafW = radius * (0.064f - (i % 3) * 0.008f)
            val leafH = leafW * 0.52f

            drawOval(
                color = leafColor.copy(alpha = 0.90f * fadeOut),
                topLeft = Offset(lx - leafW * 0.5f, ly - leafH * 0.5f),
                size = Size(leafW, leafH)
            )
            drawCircle(
                color = WarmGoldCore.copy(alpha = 0.85f * fadeOut),
                radius = max(1.2f * densityPx, leafH * 0.32f),
                center = Offset(lx, ly)
            )
        }
    }

    // 8. 5-Tap Timber Fall Impact & Golden Rebirth Spirals
    if (timberRebirthProgress > 0f) {
        if (timberRebirthProgress in 0.26f..0.64f) {
            // Ground impact shockwave & wood-chip/leaf splash when the falling tree touches down
            val impactFrac = ((timberRebirthProgress - 0.26f) / 0.38f).coerceIn(0f, 1f)
            val impactFade = (1f - impactFrac).coerceIn(0f, 1f)
            val impactCenter = Offset(center.x + radius * 0.26f, baseY)
            drawOval(
                color = SubtleGold.copy(alpha = 0.52f * impactFade),
                topLeft = Offset(
                    impactCenter.x - radius * (0.20f + 0.55f * impactFrac),
                    impactCenter.y - radius * (0.06f + 0.18f * impactFrac)
                ),
                size = Size(
                    radius * 2f * (0.20f + 0.55f * impactFrac),
                    radius * 2f * (0.06f + 0.18f * impactFrac)
                ),
                style = Stroke(width = 2.0f * densityPx)
            )
            for (c in 0 until 10) {
                val angle = -PI.toFloat() * (0.12f + 0.76f * (c / 9f))
                val dist = radius * (0.12f + 0.52f * impactFrac)
                val cx = impactCenter.x + cos(angle) * dist
                val cy = impactCenter.y + sin(angle) * dist * 0.75f
                drawCircle(
                    color = (if (c % 2 == 0) sp.canopyHighlight else SubtleGold).copy(alpha = 0.88f * impactFade),
                    radius = max(1.8f * densityPx, radius * 0.028f),
                    center = Offset(cx, cy)
                )
            }
        }
        if (timberRebirthProgress >= 0.42f) {
            // Ascending golden helix motes celebrating the new tree growing from seed
            val rebirthFrac = ((timberRebirthProgress - 0.42f) / 0.58f).coerceIn(0f, 1f)
            val rebirthFade = sin(rebirthFrac * PI.toFloat()).coerceIn(0f, 1f)
            for (m in 0 until 8) {
                val spiralAngle = rebirthFrac * 5.2f + m * 0.78f
                val mx = center.x + cos(spiralAngle) * radius * (0.14f + (m % 3) * 0.08f)
                val my = baseY - radius * (0.06f + 0.72f * rebirthFrac) - (m % 4) * radius * 0.05f
                drawCircle(
                    color = SubtleGold.copy(alpha = 0.36f * rebirthFade),
                    radius = 4.2f * densityPx,
                    center = Offset(mx, my)
                )
                drawCircle(
                    color = WarmGoldCore.copy(alpha = 0.92f * rebirthFade),
                    radius = 1.8f * densityPx,
                    center = Offset(mx, my)
                )
            }
        }
    }

    // 9. Long-Press Harvest Effect: Flock of Soaring Songbirds & Falling Bouncing Sanctuary Fruits
    if (longPressHarvestProgress > 0f) {
        val p = longPressHarvestProgress.coerceIn(0f, 1f)
        val fade = (1f - (p - 0.72f).coerceAtLeast(0f) / 0.28f).coerceIn(0f, 1f)

        // 9A. 6 Soaring Songbirds bursting upward and outward from the tree canopy
        val birdPath = scratch.leafPath
        for (b in 0 until 6) {
            val dir = if (b % 2 == 0) -1f else 1f
            val lane = (b / 2) + 1
            val startX = center.x + dir * radius * 0.08f * lane
            val startY = center.y - radius * (0.12f + (b % 3) * 0.09f)
            val flightX = startX + dir * radius * (0.24f + lane * 0.22f) * p
            val flightY = startY - radius * (0.32f + lane * 0.16f) * p + sin(p * 4f + b) * radius * 0.04f
            val wingSpan = radius * (0.13f + (b % 2) * 0.025f)
            val wingLift = sin(p * 18f + b * 1.4f) * wingSpan * 0.30f
            val halfW = wingSpan * 0.5f

            birdPath.reset()
            birdPath.moveTo(flightX - halfW, flightY - wingLift)
            birdPath.quadraticTo(
                flightX - halfW * 0.38f,
                flightY - wingSpan * 0.18f,
                flightX,
                flightY
            )
            birdPath.quadraticTo(
                flightX + halfW * 0.38f,
                flightY - wingSpan * 0.18f,
                flightX + halfW,
                flightY - wingLift
            )
            drawPath(
                path = birdPath,
                color = Color(0xFFBAE6FD).copy(alpha = 0.94f * fade),
                style = Stroke(width = max(1.7f * densityPx, wingSpan * 0.10f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // 9B. 8 Ripe Golden & Ruby Sanctuary Fruits falling with gravity and bouncing on the soil mound
        val fruitOffsets = floatArrayOf(-0.36f, -0.24f, -0.14f, -0.05f, 0.06f, 0.16f, 0.26f, 0.38f)
        for (f in fruitOffsets.indices) {
            val stagger = f * 0.045f
            val localT = ((p - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            if (localT > 0f) {
                val startX = center.x + fruitOffsets[f] * radius
                val startY = center.y - radius * (0.28f - (f % 3) * 0.09f)
                val groundY = baseY + radius * (0.01f + (f % 2) * 0.025f)
                val dropSpan = (groundY - startY).coerceAtLeast(radius * 0.2f)

                // Gravity fall (0..0.58) -> Soft bounce on mossy mound (0.58..0.84) -> Rest (0.84..1.0)
                val yPos = when {
                    localT < 0.58f -> {
                        val fallT = localT / 0.58f
                        startY + dropSpan * (fallT * fallT)
                    }
                    localT < 0.86f -> {
                        val bounceT = (localT - 0.58f) / 0.28f
                        val arc = 4f * bounceT * (1f - bounceT)
                        groundY - dropSpan * 0.22f * arc
                    }
                    else -> groundY
                }
                val xDrift = fruitOffsets[f] * radius * 0.16f * localT
                val fx = startX + xDrift
                val fruitR = max(2.8f * densityPx, radius * 0.042f)
                val fruitMainColor = if (f % 2 == 0) Color(0xFFF59E0B) else Color(0xFFFB7185)

                // Soft glow halo around each falling fruit
                drawCircle(
                    color = fruitMainColor.copy(alpha = 0.28f * fade),
                    radius = fruitR * 2.1f,
                    center = Offset(fx, yPos)
                )
                // 3D fruit sphere
                drawCircle(
                    color = fruitMainColor.copy(alpha = 0.96f * fade),
                    radius = fruitR,
                    center = Offset(fx, yPos)
                )
                // Specular highlight dot
                drawCircle(
                    color = WarmGoldCore.copy(alpha = 0.92f * fade),
                    radius = fruitR * 0.38f,
                    center = Offset(fx - fruitR * 0.28f, yPos - fruitR * 0.28f)
                )
            }
        }
    }
}

private fun DrawScope.drawSculptedLeafCached(
    path: Path,
    origin: Offset,
    tip: Offset,
    controlOffset: Offset,
    leafColor: Color,
    highlightColor: Color,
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
        color = leafColor,
        alpha = alpha
    )
    drawCircle(
        color = highlightColor.copy(alpha = 0.70f * alpha),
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
