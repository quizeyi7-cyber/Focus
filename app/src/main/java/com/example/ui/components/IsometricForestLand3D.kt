package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FocusSessionLog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Progressive wildlife tiers unlocked automatically as the user grows healthy trees.
 */
enum class ForestAnimalType(
    val id: String,
    val displayName: String,
    val requiredTrees: Int,
    val accentColor: Color
) {
    FIREFLIES("fireflies", "Fireflies", 1, Color(0xFFF5C451)),
    SONGBIRDS("songbirds", "Songbirds", 3, Color(0xFF38BDF8)),
    RED_FOX("red_fox", "Red Fox", 6, Color(0xFFFB923C)),
    FOREST_DEER("forest_deer", "Forest Deer", 10, Color(0xFFA78BFA))
}

/**
 * Immutable snapshot of the user's 3D Forest Ecosystem:
 * - Tracks healthy standing trees, regrowable stumps cut by lumberjacks on missed days,
 *   active lumberjack status, unlocked wildlife tiers, and next wildlife milestone.
 */
data class ForestEcosystemSnapshot(
    val totalEarnedTrees: Int,
    val healthyTrees: Int,
    val cutStumps: Int,
    val missedDaysCount: Int,
    val regrownTodayCount: Int,
    val isLumberjackActive: Boolean,
    val unlockedAnimals: List<ForestAnimalType>,
    val nextAnimalMilestone: ForestAnimalType?
)

/**
 * Computes the user's 3D Forest Ecosystem state from session history and today's focus progress:
 * - Each missed focus day (after the user's first recorded focus day within the last 14 days)
 *   causes a lumberjack to cut 1 tree into a regrowable stump.
 * - Completing focus sessions today regrows cut stumps back into healthy trees (1 stump regrown per session).
 */
fun computeForestEcosystemSnapshot(
    sessions: List<FocusSessionLog>,
    todayMinutes: Int,
    todaySessions: Int
): ForestEcosystemSnapshot {
    val naturalSessions = sessions.count { it.completedNaturally }
    val totalEarned = maxOf(naturalSessions, todaySessions)

    var missedDaysInWindow = 0
    var foundFirstActiveDay = false
    for (offset in 13 downTo 1) {
        val dayCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -offset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = dayCal.timeInMillis
        val dayEnd = dayStart + 86_400_000L
        val dayCompleted = sessions.any {
            it.startedAt in dayStart until dayEnd && (it.completedNaturally || it.actualDurationMinutes > 0)
        }
        if (dayCompleted) {
            foundFirstActiveDay = true
        } else if (foundFirstActiveDay) {
            missedDaysInWindow++
        }
    }

    val hasPriorHistory = sessions.any {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        it.startedAt < todayStart
    }
    val focusedToday = todayMinutes > 0 || todaySessions > 0
    val rawMissedDays = if (hasPriorHistory && !focusedToday && missedDaysInWindow == 0) {
        1
    } else {
        missedDaysInWindow
    }

    val maxCuttable = totalEarned.coerceAtLeast(0)
    val rawCutStumps = rawMissedDays.coerceIn(0, maxCuttable)
    val regrownToday = minOf(rawCutStumps, todaySessions.coerceAtLeast(0))
    val activeCutStumps = (rawCutStumps - regrownToday).coerceAtLeast(0)
    val standingHealthyTrees = (totalEarned - activeCutStumps).coerceAtLeast(0)

    val unlocked = ForestAnimalType.entries.filter { standingHealthyTrees >= it.requiredTrees }
    val nextMilestone = ForestAnimalType.entries.firstOrNull { standingHealthyTrees < it.requiredTrees }

    return ForestEcosystemSnapshot(
        totalEarnedTrees = totalEarned,
        healthyTrees = standingHealthyTrees,
        cutStumps = activeCutStumps,
        missedDaysCount = rawMissedDays,
        regrownTodayCount = regrownToday,
        isLumberjackActive = activeCutStumps > 0 && !focusedToday,
        unlockedAnimals = unlocked,
        nextAnimalMilestone = nextMilestone
    )
}

private data class IsometricPlotSlot(
    val worldX: Float, // -0.78f..0.78f across the 3D island
    val worldY: Float, // -0.78f..0.78f front-to-back across the 3D island
    val elevation: Float,
    val scale: Float
)

// 18 scenic 3D terrain plots arranged across terraced hills & river banks
// Ordered so the first 3-6 trees populate balanced, prominent landmarks across both banks
private val ISOMETRIC_PLOT_SLOTS = arrayOf(
    IsometricPlotSlot(-0.46f, 0.14f, 0.10f, 1.08f),  // 0: West river overlook (front-left hero)
    IsometricPlotSlot(0.46f, -0.18f, 0.13f, 1.06f),  // 1: East ridge overlook (mid-right hero)
    IsometricPlotSlot(-0.44f, -0.44f, 0.16f, 1.00f), // 2: Northwest high terrace
    IsometricPlotSlot(0.42f, 0.36f, 0.08f, 1.06f),   // 3: Southeast meadow grove
    IsometricPlotSlot(-0.66f, -0.14f, 0.14f, 0.95f), // 4: Far west ridge
    IsometricPlotSlot(0.64f, 0.10f, 0.11f, 0.97f),   // 5: Far east ridge
    IsometricPlotSlot(-0.28f, -0.66f, 0.17f, 0.92f), // 6: North shrine left guard tree
    IsometricPlotSlot(0.28f, -0.66f, 0.17f, 0.92f),  // 7: North shrine right guard tree
    IsometricPlotSlot(-0.56f, 0.50f, 0.07f, 1.01f),  // 8: Southwest corner grove
    IsometricPlotSlot(0.56f, -0.52f, 0.15f, 0.94f),  // 9: Northeast corner grove
    IsometricPlotSlot(-0.26f, 0.56f, 0.05f, 1.03f),  // 10: South river west bank
    IsometricPlotSlot(0.28f, 0.62f, 0.05f, 1.03f),   // 11: South river east bank
    IsometricPlotSlot(-0.68f, -0.58f, 0.16f, 0.90f), // 12: Northwest peak
    IsometricPlotSlot(0.68f, -0.24f, 0.13f, 0.92f),  // 13: East cliff edge
    IsometricPlotSlot(-0.32f, -0.20f, 0.11f, 0.96f), // 14: Inner west terrace
    IsometricPlotSlot(0.32f, 0.12f, 0.09f, 0.97f),   // 15: Inner east terrace
    IsometricPlotSlot(-0.64f, 0.24f, 0.09f, 0.95f),  // 16: Mid-southwest terrace
    IsometricPlotSlot(0.60f, 0.46f, 0.07f, 0.98f)    // 17: Far southeast cliff overlook
)

private data class ScenicPropSpec(
    val worldX: Float,
    val worldY: Float,
    val elevation: Float,
    val type: Int // 0 = Mossy Boulder, 1 = Stone Lantern, 2 = Wildflower Patch, 3 = Glowing Crystal
)

private val SCENIC_PROPS = arrayOf(
    ScenicPropSpec(-0.20f, -0.08f, 0.06f, 1), // Sanctuary stone lantern near west bridge approach
    ScenicPropSpec(0.20f, 0.08f, 0.06f, 1),   // Sanctuary stone lantern near east bridge approach
    ScenicPropSpec(-0.15f, -0.46f, 0.15f, 1), // Shrine approach lantern left
    ScenicPropSpec(0.15f, -0.46f, 0.15f, 1),  // Shrine approach lantern right
    ScenicPropSpec(-0.74f, 0.02f, 0.11f, 0),  // Mossy boulder on west ridge
    ScenicPropSpec(0.72f, -0.36f, 0.13f, 0),  // Mossy boulder on north-east ridge
    ScenicPropSpec(-0.15f, 0.78f, 0.03f, 0),  // Waterfall west boulder
    ScenicPropSpec(0.15f, 0.78f, 0.03f, 0),   // Waterfall east boulder
    ScenicPropSpec(-0.40f, 0.34f, 0.07f, 2),  // Golden wildflower patch
    ScenicPropSpec(0.42f, -0.04f, 0.10f, 2),  // Sakura wildflower patch
    ScenicPropSpec(0.36f, 0.48f, 0.06f, 2),   // Luminous blossom cluster
    ScenicPropSpec(-0.54f, -0.30f, 0.14f, 3), // Emerald crystal cluster on NW hill
    ScenicPropSpec(0.52f, -0.34f, 0.14f, 3)   // Cyan crystal cluster on NE hill
)

// Stepping stones path from southern meadow across the bridge to the northern shrine
private val STEPPING_STONES = arrayOf(
    Offset(-0.34f, 0.72f),
    Offset(-0.30f, 0.52f),
    Offset(-0.26f, 0.34f),
    Offset(-0.22f, 0.14f),
    Offset(-0.18f, 0.02f),
    Offset(0.18f, -0.02f),
    Offset(0.16f, -0.18f),
    Offset(0.10f, -0.34f),
    Offset(0.04f, -0.46f)
)

// Unified 3D entity types for zero-allocation depth-sorted rendering
private const val ENTITY_PLOT = 0
private const val ENTITY_PROP = 1
private const val ENTITY_SHRINE = 2
private const val ENTITY_CAMPFIRE = 3
private const val ENTITY_FOX = 4
private const val ENTITY_DEER = 5
private const val ENTITY_LUMBERJACK = 6
private const val MAX_SCENE_ENTITIES = 40

private class ForestLandScratch {
    val topSlabPath = Path()
    val cliffFacePath = Path()
    val underCorePath = Path()
    val riverPath = Path()
    val bridgePath = Path()
    val treePath = Path()
    val animalPath = Path()
    val pavilionPath = Path()
    val cornerScreenX = FloatArray(4)
    val cornerScreenY = FloatArray(4)
    val cornerDepth = FloatArray(4)
    val riverPtsX = FloatArray(17)
    val riverPtsY = FloatArray(17)
    val bridgeNorthX = FloatArray(7)
    val bridgeNorthY = FloatArray(7)
    val bridgeSouthX = FloatArray(7)
    val bridgeSouthY = FloatArray(7)

    // Unified depth-sort buffers (plots + props + shrine + campfire + wildlife + lumberjack)
    val entityKind = IntArray(MAX_SCENE_ENTITIES)
    val entityIndex = IntArray(MAX_SCENE_ENTITIES)
    val entityWX = FloatArray(MAX_SCENE_ENTITIES)
    val entityWY = FloatArray(MAX_SCENE_ENTITIES)
    val entityWZ = FloatArray(MAX_SCENE_ENTITIES)
    val entityDepth = FloatArray(MAX_SCENE_ENTITIES)
    val entityOrder = IntArray(MAX_SCENE_ENTITIES)
}

/**
 * Projects a 3D world point (wx, wy in -1..1, wz >= 0) onto 2D isometric screen coordinates
 * with full 360-degree camera yaw rotation.
 */
private fun projectIsoX(
    wx: Float,
    wy: Float,
    cosYaw: Float,
    sinYaw: Float,
    cx: Float,
    isoHalfW: Float
): Float {
    val rx = wx * cosYaw - wy * sinYaw
    return cx + rx * isoHalfW
}

private fun projectIsoY(
    wx: Float,
    wy: Float,
    wz: Float,
    cosYaw: Float,
    sinYaw: Float,
    cy: Float,
    isoHalfH: Float
): Float {
    val ry = wx * sinYaw + wy * cosYaw
    return cy + ry * isoHalfH - wz * isoHalfH * 0.50f
}

private fun cameraDepth(wx: Float, wy: Float, cosYaw: Float, sinYaw: Float): Float {
    return wx * sinYaw + wy * cosYaw
}

/**
 * Evaluates the winding 3D river centerline at parameter t in [0, 1].
 */
private fun riverWorldX(t: Float): Float {
    return sin(t * 2f * PI.toFloat()) * 0.16f * (1f - 0.25f * abs(2f * t - 1f))
}

private fun riverWorldY(t: Float): Float {
    return -0.96f + t * 1.96f // From -0.96 (North Spring) to +1.00 (South Cliff Rim)
}

private fun riverWorldZ(t: Float): Float {
    return (1f - t) * 0.05f
}

/**
 * Interactive 3D Isometric Forest Viewport with:
 * - Full 360° 1-finger drag rotation, 2-finger pinch zoom & pan, and tap-to-breeze shockwave.
 * - Zero-clipping adaptive HUD buttons (`Rotate 45°`, `-`, `+`, `Reset`) that stay 100% visible on all screen widths and font scales.
 * - Unified 3D depth-sorted scene graph (all trees, saplings, props, shrine pavilion, campfire hearth, fox, deer, and lumberjack occlude each other accurately at every 360° angle).
 * - True 3D double-railing arched wooden bridge with deck planks, lily pads, golden koi fish, waterfall plunge mist, and species-specific 3D trees.
 */
@Composable
fun InteractiveForest3DViewport(
    ecosystem: ForestEcosystemSnapshot,
    primarySpecies: FocusTreeSpecies,
    modifier: Modifier = Modifier,
    viewportHeight: Dp = 266.dp
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val scope = rememberCoroutineScope()
    val scratch = remember { ForestLandScratch() }

    // Camera state: 360° yaw rotation, zoom scale (0.75x..2.25x), and pan offset
    var yawRadians by remember { mutableFloatStateOf(0.72f) } // Classic scenic isometric angle
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }
    var panOffsetY by remember { mutableFloatStateOf(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "forest_3d_life_clock")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )

    val breezeImpulse = remember { Animatable(0f) }
    val allSpecies = remember { FocusTreeSpecies.entries }

    val triggerBreezeAndBirds: () -> Unit = remember(haptics, scope) {
        {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                breezeImpulse.snapTo(0.01f)
                breezeImpulse.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
                )
                breezeImpulse.snapTo(0f)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(viewportHeight)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 1.dp,
                color = if (ecosystem.isLumberjackActive) {
                    palette.coral.copy(alpha = 0.42f)
                } else {
                    palette.emerald.copy(alpha = 0.40f)
                },
                shape = RoundedCornerShape(22.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalMoveDist = 0f
                    var wasMultiTouch = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) break

                        if (pressedCount >= 2) {
                            wasMultiTouch = true
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroidSize = event.calculateCentroidSize(useCurrent = false)
                            if (abs(zoomChange - 1f) > 0.004f || centroidSize > 8f) {
                                zoomScale = (zoomScale * zoomChange).coerceIn(0.75f, 2.25f)
                                val maxPanX = size.width * 0.28f * zoomScale
                                val maxPanY = size.height * 0.24f * zoomScale
                                panOffsetX = (panOffsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                panOffsetY = (panOffsetY + panChange.y).coerceIn(-maxPanY, maxPanY)
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (!wasMultiTouch) {
                            val change = event.changes.firstOrNull() ?: break
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            val stepDist = hypot(dx, dy)
                            totalMoveDist += stepDist

                            // Horizontal drag rotates the 3D island smoothly without fighting vertical scroll
                            if (abs(dx) > abs(dy) * 0.85f && abs(dx) > 1.2f) {
                                change.consume()
                                yawRadians = (yawRadians - dx * 0.0115f) % (2f * PI.toFloat())
                                if (zoomScale > 1.05f) {
                                    val maxPanY = size.height * 0.22f * zoomScale
                                    panOffsetY = (panOffsetY + dy * 0.55f).coerceIn(-maxPanY, maxPanY)
                                }
                            }
                        }
                    }

                    // Quick tap (minimal drag) triggers the sweeping breeze & flying birds burst
                    if (!wasMultiTouch && totalMoveDist < 18.dp.toPx()) {
                        down.consume()
                        triggerBreezeAndBirds()
                    }
                }
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val densityPx = 1.dp.toPx()

                val skyBrush = Brush.verticalGradient(
                    colors = if (ecosystem.isLumberjackActive) {
                        listOf(
                            Color(0xFF1E0D14),
                            Color(0xFF0E1B18),
                            Color(0xFF030907)
                        )
                    } else {
                        listOf(
                            Color(0xFF041D18),
                            Color(0xFF072B22),
                            Color(0xFF020B08)
                        )
                    }
                )
                val sunGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFF5C451))
                            .copy(alpha = 0.28f),
                        Color(0xFF10B981).copy(alpha = 0.11f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f, h * 0.16f),
                    radius = (w * 0.52f).coerceAtLeast(1f)
                )
                val topRimStroke = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)

                onDrawBehind {
                    val phase = ambientPhase
                    val tapP = breezeImpulse.value
                    val tapWave = if (tapP > 0f) {
                        sin(tapP * 3.2f * PI.toFloat()) * (1f - tapP)
                    } else {
                        0f
                    }

                    val zScale = zoomScale
                    val cx = w * 0.5f + panOffsetX
                    val cy = h * 0.48f + panOffsetY
                    val isoHalfW = w * 0.35f * zScale
                    val isoHalfH = h * 0.205f * zScale
                    val slabDepth = h * 0.115f * zScale
                    val cosYaw = cos(yawRadians)
                    val sinYaw = sin(yawRadians)

                    // 1. Deep Atmospheric 3D Sky, Aurora Horizon & Celestial Sun/Moon
                    drawRect(brush = skyBrush)
                    drawCircle(
                        brush = sunGlowBrush,
                        radius = w * 0.52f,
                        center = Offset(w * 0.82f, h * 0.16f)
                    )
                    val orbCenter = Offset(w * 0.82f, h * 0.16f)
                    drawCircle(
                        color = (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFFDE68A))
                            .copy(alpha = 0.22f),
                        radius = min(w, h) * 0.088f,
                        center = orbCenter
                    )
                    drawCircle(
                        color = (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFFDE68A))
                            .copy(alpha = 0.92f),
                        radius = min(w, h) * 0.056f,
                        center = orbCenter
                    )

                    // Twinkling starlight motes in the upper sky
                    for (s in 0 until 10) {
                        val sx = w * (0.07f + (s * 0.095f) % 0.86f)
                        val sy = h * (0.06f + (s % 3) * 0.052f)
                        val twinkle = 0.32f + 0.48f * sin(phase * 2f + s)
                        drawCircle(
                            color = Color.White.copy(alpha = twinkle),
                            radius = (1.0f + (s % 2) * 0.55f) * densityPx,
                            center = Offset(sx, sy)
                        )
                    }

                    // 2. Floating 3D Island Abyssal Shadow & Bioluminescent Halo
                    drawOval(
                        color = Color.Black.copy(alpha = 0.52f),
                        topLeft = Offset(cx - isoHalfW * 0.96f, cy + isoHalfH * 0.68f + slabDepth * 0.58f),
                        size = Size(isoHalfW * 1.92f, isoHalfH * 1.24f)
                    )
                    drawOval(
                        color = Color(0xFF10B981).copy(alpha = 0.15f),
                        topLeft = Offset(cx - isoHalfW * 0.72f, cy + isoHalfH * 0.82f + slabDepth * 0.68f),
                        size = Size(isoHalfW * 1.44f, isoHalfH * 0.92f)
                    )

                    // Compute the 4 rotated 3D island corners: 0:(-1,-1), 1:(1,-1), 2:(1,1), 3:(-1,1)
                    val cornersWX = floatArrayOf(-1f, 1f, 1f, -1f)
                    val cornersWY = floatArrayOf(-1f, -1f, 1f, 1f)
                    for (c in 0 until 4) {
                        scratch.cornerScreenX[c] = projectIsoX(cornersWX[c], cornersWY[c], cosYaw, sinYaw, cx, isoHalfW)
                        scratch.cornerScreenY[c] = projectIsoY(cornersWX[c], cornersWY[c], 0f, cosYaw, sinYaw, cy, isoHalfH)
                        scratch.cornerDepth[c] = cameraDepth(cornersWX[c], cornersWY[c], cosYaw, sinYaw)
                    }

                    // Outward normals for the 4 edges:
                    // Edge 0 (0->1): (0, -1), Edge 1 (1->2): (1, 0), Edge 2 (2->3): (0, 1), Edge 3 (3->0): (-1, 0)
                    val edgeNormalWX = floatArrayOf(0f, 1f, 0f, -1f)
                    val edgeNormalWY = floatArrayOf(-1f, 0f, 1f, 0f)

                    // Tapered under-island crystal root spire (strictly front-facing faces only!)
                    val underApex = Offset(cx, cy + isoHalfH * 0.50f + slabDepth * 1.78f)
                    for (c in 0 until 4) {
                        val next = (c + 1) % 4
                        val edgeFacing = cameraDepth(edgeNormalWX[c], edgeNormalWY[c], cosYaw, sinYaw)
                        if (edgeFacing > 0.001f) {
                            val topLeftX = scratch.cornerScreenX[c] * 0.94f + cx * 0.06f
                            val topLeftY = scratch.cornerScreenY[c] + slabDepth * 0.96f
                            val topRightX = scratch.cornerScreenX[next] * 0.94f + cx * 0.06f
                            val topRightY = scratch.cornerScreenY[next] + slabDepth * 0.96f

                            scratch.underCorePath.reset()
                            scratch.underCorePath.moveTo(topLeftX, topLeftY)
                            scratch.underCorePath.lineTo(topRightX, topRightY)
                            scratch.underCorePath.lineTo(underApex.x, underApex.y)
                            scratch.underCorePath.close()
                            drawPath(
                                path = scratch.underCorePath,
                                color = if (c % 2 == 0) Color(0xFF14110F) else Color(0xFF1D1714)
                            )

                            // Glowing emerald energy vein running down the crystal root spire
                            val midEdgeX = (topLeftX + topRightX) * 0.5f
                            val midEdgeY = (topLeftY + topRightY) * 0.5f
                            drawLine(
                                color = Color(0xFF10B981).copy(alpha = 0.28f),
                                start = Offset(midEdgeX, midEdgeY),
                                end = underApex,
                                strokeWidth = 1.4f * densityPx
                            )
                        }
                    }

                    // Glowing crystal tip at the bottom apex of the floating island
                    drawCircle(
                        color = Color(0xFF34D399).copy(alpha = 0.35f),
                        radius = 5.5f * densityPx * zScale,
                        center = underApex
                    )
                    drawCircle(
                        color = Color(0xFFA7F3D0),
                        radius = 2.4f * densityPx * zScale,
                        center = underApex
                    )

                    // Draw strictly front-facing 3D rock cliff walls (never inside-out at any 0°..360° angle!)
                    for (c in 0 until 4) {
                        val next = (c + 1) % 4
                        val edgeFacing = cameraDepth(edgeNormalWX[c], edgeNormalWY[c], cosYaw, sinYaw)
                        if (edgeFacing > 0.001f) {
                            val x0 = scratch.cornerScreenX[c]
                            val y0 = scratch.cornerScreenY[c]
                            val x1 = scratch.cornerScreenX[next]
                            val y1 = scratch.cornerScreenY[next]
                            val bx1 = x1 * 0.94f + cx * 0.06f
                            val by1 = y1 + slabDepth
                            val bx0 = x0 * 0.94f + cx * 0.06f
                            val by0 = y0 + slabDepth

                            scratch.cliffFacePath.reset()
                            scratch.cliffFacePath.moveTo(x0, y0)
                            scratch.cliffFacePath.lineTo(x1, y1)
                            scratch.cliffFacePath.lineTo(bx1, by1)
                            scratch.cliffFacePath.lineTo(bx0, by0)
                            scratch.cliffFacePath.close()

                            val cliffColor = if (c % 2 == 0) Color(0xFF2B211B) else Color(0xFF1F1713)
                            drawPath(path = scratch.cliffFacePath, color = cliffColor)

                            // Geological rock strata lines
                            for (layer in 1..2) {
                                val frac = layer * 0.34f
                                drawLine(
                                    color = Color(0xFF6EE7B7).copy(alpha = if (layer == 1) 0.16f else 0.10f),
                                    start = Offset(x0 + (bx0 - x0) * frac, y0 + slabDepth * frac),
                                    end = Offset(x1 + (bx1 - x1) * frac, y1 + slabDepth * frac),
                                    strokeWidth = 1.2f * densityPx
                                )
                            }

                            // Hanging emerald moss vines draping over the 3D cliff rim
                            for (v in 1..4) {
                                val vf = v / 5f
                                val vx = x0 + (x1 - x0) * vf
                                val vy = y0 + (y1 - y0) * vf
                                val vineLen = slabDepth * (0.24f + (v % 2) * 0.16f)
                                drawLine(
                                    color = Color(0xFF10B981).copy(alpha = 0.58f),
                                    start = Offset(vx, vy),
                                    end = Offset(vx, vy + vineLen),
                                    strokeWidth = 1.8f * densityPx,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // 3. Top Rotated 3D Emerald Meadow Diamond
                    scratch.topSlabPath.reset()
                    scratch.topSlabPath.moveTo(scratch.cornerScreenX[0], scratch.cornerScreenY[0])
                    for (c in 1 until 4) {
                        scratch.topSlabPath.lineTo(scratch.cornerScreenX[c], scratch.cornerScreenY[c])
                    }
                    scratch.topSlabPath.close()

                    drawPath(
                        path = scratch.topSlabPath,
                        color = if (ecosystem.isLumberjackActive) Color(0xFF12382A) else Color(0xFF0E523D)
                    )
                    // Subtle inner contour grid lines on the meadow for realistic 3D depth perception
                    for (g in -2..2) {
                        val coord = g * 0.33f
                        val gx0 = projectIsoX(coord, -0.95f, cosYaw, sinYaw, cx, isoHalfW)
                        val gy0 = projectIsoY(coord, -0.95f, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        val gx1 = projectIsoX(coord, 0.95f, cosYaw, sinYaw, cx, isoHalfW)
                        val gy1 = projectIsoY(coord, 0.95f, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        drawLine(
                            color = Color(0xFF6EE7B7).copy(alpha = 0.055f),
                            start = Offset(gx0, gy0),
                            end = Offset(gx1, gy1),
                            strokeWidth = 1f * densityPx
                        )
                        val hx0 = projectIsoX(-0.95f, coord, cosYaw, sinYaw, cx, isoHalfW)
                        val hy0 = projectIsoY(-0.95f, coord, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        val hx1 = projectIsoX(0.95f, coord, cosYaw, sinYaw, cx, isoHalfW)
                        val hy1 = projectIsoY(0.95f, coord, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        drawLine(
                            color = Color(0xFF6EE7B7).copy(alpha = 0.055f),
                            start = Offset(hx0, hy0),
                            end = Offset(hx1, hy1),
                            strokeWidth = 1f * densityPx
                        )
                    }

                    // Outer lush meadow rim highlight
                    drawPath(
                        path = scratch.topSlabPath,
                        color = Color(0xFF6EE7B7).copy(alpha = 0.48f),
                        style = topRimStroke
                    )

                    // Multi-tiered 3D Terraced Hill Mounds with 3D Riser Depth (NW Ridge, NE Peak, North Shrine Plateau, SW Knoll)
                    drawTerraced3DHill(
                        wx = -0.48f,
                        wy = -0.26f,
                        wz = 0.13f,
                        rxRatio = 0.34f,
                        ryRatio = 0.28f,
                        color = Color(0xFF10B981).copy(alpha = 0.20f),
                        rimColor = Color(0xFF6EE7B7).copy(alpha = 0.26f),
                        cosYaw = cosYaw,
                        sinYaw = sinYaw,
                        cx = cx,
                        cy = cy,
                        isoHalfW = isoHalfW,
                        isoHalfH = isoHalfH
                    )
                    drawTerraced3DHill(
                        wx = 0.48f,
                        wy = -0.22f,
                        wz = 0.12f,
                        rxRatio = 0.32f,
                        ryRatio = 0.26f,
                        color = Color(0xFF34D399).copy(alpha = 0.18f),
                        rimColor = Color(0xFF6EE7B7).copy(alpha = 0.24f),
                        cosYaw = cosYaw,
                        sinYaw = sinYaw,
                        cx = cx,
                        cy = cy,
                        isoHalfW = isoHalfW,
                        isoHalfH = isoHalfH
                    )
                    drawTerraced3DHill(
                        wx = 0.0f,
                        wy = -0.64f,
                        wz = 0.16f,
                        rxRatio = 0.30f,
                        ryRatio = 0.23f,
                        color = Color(0xFF059669).copy(alpha = 0.28f),
                        rimColor = Color(0xFFF5C451).copy(alpha = 0.32f),
                        cosYaw = cosYaw,
                        sinYaw = sinYaw,
                        cx = cx,
                        cy = cy,
                        isoHalfW = isoHalfW,
                        isoHalfH = isoHalfH
                    )

                    // 3D Stepping Stone Trail across the Meadow
                    val unitScale = min(w, h) * 0.116f * zScale
                    for (st in STEPPING_STONES) {
                        val sx = projectIsoX(st.x, st.y, cosYaw, sinYaw, cx, isoHalfW)
                        val sy = projectIsoY(st.x, st.y, 0.04f, cosYaw, sinYaw, cy, isoHalfH)
                        drawOval(
                            color = Color.Black.copy(alpha = 0.25f),
                            topLeft = Offset(sx - unitScale * 0.12f, sy - unitScale * 0.04f),
                            size = Size(unitScale * 0.24f, unitScale * 0.11f)
                        )
                        drawOval(
                            color = Color(0xFF94A3B8).copy(alpha = 0.72f),
                            topLeft = Offset(sx - unitScale * 0.11f, sy - unitScale * 0.06f),
                            size = Size(unitScale * 0.22f, unitScale * 0.10f)
                        )
                    }

                    // 4. True 3D Sampled Bioluminescent River, Lily Pads, Golden Koi Fish & Waterfall Cascade
                    val riverSteps = 16
                    for (step in 0..riverSteps) {
                        val t = step.toFloat() / riverSteps.toFloat()
                        val rwx = riverWorldX(t)
                        val rwy = riverWorldY(t)
                        val rwz = riverWorldZ(t)
                        scratch.riverPtsX[step] = projectIsoX(rwx, rwy, cosYaw, sinYaw, cx, isoHalfW)
                        scratch.riverPtsY[step] = projectIsoY(rwx, rwy, rwz, cosYaw, sinYaw, cy, isoHalfH)
                    }
                    scratch.riverPath.reset()
                    scratch.riverPath.moveTo(scratch.riverPtsX[0], scratch.riverPtsY[0])
                    for (step in 1..riverSteps) {
                        scratch.riverPath.lineTo(scratch.riverPtsX[step], scratch.riverPtsY[step])
                    }

                    val riverWidth = (w * 0.039f * zScale).coerceAtLeast(7.5f)
                    // Mossy/golden river bank rim
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFF34D399).copy(alpha = 0.30f),
                        style = Stroke(width = riverWidth * 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Deep water channel
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFF0369A1).copy(alpha = 0.90f),
                        style = Stroke(width = riverWidth * 1.18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Luminous surface stream
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFF38BDF8).copy(alpha = 0.94f),
                        style = Stroke(width = riverWidth * 0.78f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Floating Water Lily Pads & Pink Lotus Blooms in the calm river bends
                    val lilyTs = floatArrayOf(0.24f, 0.38f, 0.66f, 0.76f)
                    for (lIdx in lilyTs.indices) {
                        val lt = lilyTs[lIdx]
                        val sideOffset = if (lIdx % 2 == 0) -0.035f else 0.035f
                        val lwx = riverWorldX(lt) + sideOffset
                        val lwy = riverWorldY(lt)
                        val lx = projectIsoX(lwx, lwy, cosYaw, sinYaw, cx, isoHalfW)
                        val ly = projectIsoY(lwx, lwy, riverWorldZ(lt), cosYaw, sinYaw, cy, isoHalfH)
                        val padR = riverWidth * 0.24f
                        drawOval(
                            color = Color(0xFF10B981).copy(alpha = 0.88f),
                            topLeft = Offset(lx - padR, ly - padR * 0.65f),
                            size = Size(padR * 2f, padR * 1.3f)
                        )
                        if (lIdx % 2 == 0) {
                            drawCircle(
                                color = Color(0xFFF472B6),
                                radius = padR * 0.48f,
                                center = Offset(lx, ly - padR * 0.15f)
                            )
                        }
                    }

                    // Animated flowing water shimmer ripples & 2 swimming golden Koi fish
                    for (r in 0..4) {
                        val flowT = ((phase / (2f * PI.toFloat())) + r * 0.20f) % 1f
                        val rwx = riverWorldX(flowT)
                        val rwy = riverWorldY(flowT)
                        val rwz = riverWorldZ(flowT)
                        val rx = projectIsoX(rwx, rwy, cosYaw, sinYaw, cx, isoHalfW)
                        val ry = projectIsoY(rwx, rwy, rwz, cosYaw, sinYaw, cy, isoHalfH)
                        drawCircle(
                            color = Color(0xFFE0F2FE).copy(alpha = 0.68f),
                            radius = riverWidth * 0.15f,
                            center = Offset(rx, ry)
                        )
                    }
                    // 2 Golden Koi Fish gliding with animated tail swish in the river
                    for (k in 0..1) {
                        val koiT = 0.30f + k * 0.34f + sin(phase * 1.2f + k * 2f) * 0.08f
                        val kwx = riverWorldX(koiT) + (k * 2 - 1) * 0.022f
                        val kwy = riverWorldY(koiT)
                        val kx = projectIsoX(kwx, kwy, cosYaw, sinYaw, cx, isoHalfW)
                        val ky = projectIsoY(kwx, kwy, 0.02f, cosYaw, sinYaw, cy, isoHalfH)
                        drawOval(
                            color = if (k == 0) Color(0xFFFB923C) else Color(0xFFFBBF24),
                            topLeft = Offset(kx - riverWidth * 0.22f, ky - riverWidth * 0.10f),
                            size = Size(riverWidth * 0.44f, riverWidth * 0.20f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = riverWidth * 0.06f,
                            center = Offset(kx + riverWidth * 0.08f, ky)
                        )
                    }

                    // Waterfall cascade on Edge 2 (wy = +1.0f) when Edge 2 is front-facing
                    val southEdgeFacing = cameraDepth(0f, 1f, cosYaw, sinYaw)
                    if (southEdgeFacing > 0.005f) {
                        val wfTopX = scratch.riverPtsX[riverSteps]
                        val wfTopY = scratch.riverPtsY[riverSteps]
                        val wfW = riverWidth * 0.98f
                        drawRoundRect(
                            color = Color(0xFF0284C7).copy(alpha = 0.88f),
                            topLeft = Offset(wfTopX - wfW * 0.56f, wfTopY - 1f),
                            size = Size(wfW * 1.12f, slabDepth * 1.03f),
                            cornerRadius = CornerRadius(wfW * 0.35f, wfW * 0.35f)
                        )
                        drawRoundRect(
                            color = Color(0xFF7DD3FC).copy(alpha = 0.92f),
                            topLeft = Offset(wfTopX - wfW * 0.34f, wfTopY),
                            size = Size(wfW * 0.68f, slabDepth * 0.98f),
                            cornerRadius = CornerRadius(wfW * 0.3f, wfW * 0.3f)
                        )
                        // Animated waterfall splash mist clouds at the base of the cliff
                        for (m in 0..4) {
                            val mistPulse = sin(phase * 3.2f + m * 1.3f)
                            val mx = wfTopX + (m - 2f) * wfW * 0.38f
                            val my = wfTopY + slabDepth * 0.95f + mistPulse * 2.5f * densityPx
                            drawCircle(
                                color = Color(0xFFE0F2FE).copy(alpha = 0.56f),
                                radius = wfW * (0.28f + (m % 2) * 0.12f),
                                center = Offset(mx, my)
                            )
                        }
                    }

                    // 5. True 3D Double-Railing Wooden Arched Sanctuary Bridge with Deck Planks & Handrails
                    val bridgeSegments = 6
                    for (bStep in 0..bridgeSegments) {
                        val bt = bStep.toFloat() / bridgeSegments.toFloat()
                        val bwx = -0.19f + bt * 0.38f
                        val archZ = 0.03f + 4f * bt * (1f - bt) * 0.14f
                        scratch.bridgeNorthX[bStep] = projectIsoX(bwx, -0.055f, cosYaw, sinYaw, cx, isoHalfW)
                        scratch.bridgeNorthY[bStep] = projectIsoY(bwx, -0.055f, archZ, cosYaw, sinYaw, cy, isoHalfH)
                        scratch.bridgeSouthX[bStep] = projectIsoX(bwx, 0.055f, cosYaw, sinYaw, cx, isoHalfW)
                        scratch.bridgeSouthY[bStep] = projectIsoY(bwx, 0.055f, archZ, cosYaw, sinYaw, cy, isoHalfH)
                    }
                    // Wooden bridge deck planks connecting the two 3D arch ribs
                    for (bStep in 0..bridgeSegments) {
                        drawLine(
                            color = Color(0xFF92400E),
                            start = Offset(scratch.bridgeNorthX[bStep], scratch.bridgeNorthY[bStep]),
                            end = Offset(scratch.bridgeSouthX[bStep], scratch.bridgeSouthY[bStep]),
                            strokeWidth = max(2.2f, riverWidth * 0.34f),
                            cap = StrokeCap.Round
                        )
                    }
                    // North & South 3D arched timber beams + elevated crimson handrail ropes
                    val postH = unitScale * 0.21f
                    for (side in 0..1) {
                        val xs = if (side == 0) scratch.bridgeNorthX else scratch.bridgeSouthX
                        val ys = if (side == 0) scratch.bridgeNorthY else scratch.bridgeSouthY

                        scratch.bridgePath.reset()
                        scratch.bridgePath.moveTo(xs[0], ys[0])
                        for (bStep in 1..bridgeSegments) {
                            scratch.bridgePath.lineTo(xs[bStep], ys[bStep])
                        }
                        drawPath(
                            path = scratch.bridgePath,
                            color = Color(0xFF78350F),
                            style = Stroke(width = max(2.0f, riverWidth * 0.26f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = scratch.bridgePath,
                            color = Color(0xFFD97706),
                            style = Stroke(width = max(1.3f, riverWidth * 0.15f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        // Handrail top cord
                        scratch.bridgePath.reset()
                        scratch.bridgePath.moveTo(xs[0], ys[0] - postH)
                        for (bStep in 1..bridgeSegments) {
                            scratch.bridgePath.lineTo(xs[bStep], ys[bStep] - postH)
                        }
                        drawPath(
                            path = scratch.bridgePath,
                            color = Color(0xFFDC2626),
                            style = Stroke(width = max(1.2f, unitScale * 0.045f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        // Crimson & Gold posts at ends and apex
                        for (pIdx in intArrayOf(0, 3, 6)) {
                            val px = xs[pIdx]
                            val py = ys[pIdx]
                            drawLine(
                                color = Color(0xFFB91C1C),
                                start = Offset(px, py),
                                end = Offset(px, py - postH),
                                strokeWidth = max(1.6f, unitScale * 0.055f),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = Color(0xFFFBBF24),
                                radius = max(1.4f, unitScale * 0.042f),
                                center = Offset(px, py - postH)
                            )
                        }
                    }

                    // 6. Unified 3D Depth-Sorted Surface Entities
                    // All trees, regrowable stumps, lush saplings, shrine pavilion, campfire hearth, scenic props,
                    // red fox, forest deer, and lumberjack are sorted together back-to-front by cameraDepth!
                    val totalSlots = ISOMETRIC_PLOT_SLOTS.size
                    val visibleHealthy = if (ecosystem.healthyTrees > 0) {
                        ecosystem.healthyTrees.coerceIn(1, totalSlots)
                    } else {
                        0
                    }
                    val remainingSlots = (totalSlots - visibleHealthy).coerceAtLeast(0)
                    val visibleStumps = if (ecosystem.cutStumps > 0) {
                        minOf(ecosystem.cutStumps, maxOf(1, remainingSlots))
                    } else {
                        0
                    }
                    val adjustedHealthy = (totalSlots - visibleStumps).coerceAtMost(visibleHealthy)

                    var entityCount = 0
                    fun registerEntity(kind: Int, index: Int, wx: Float, wy: Float, wz: Float) {
                        if (entityCount >= MAX_SCENE_ENTITIES) return
                        val idx = entityCount++
                        scratch.entityKind[idx] = kind
                        scratch.entityIndex[idx] = index
                        scratch.entityWX[idx] = wx
                        scratch.entityWY[idx] = wy
                        scratch.entityWZ[idx] = wz
                        scratch.entityDepth[idx] = cameraDepth(wx, wy, cosYaw, sinYaw)
                        scratch.entityOrder[idx] = idx
                    }

                    // 6A. Register all 18 botanical plot slots
                    var lumberjackTargetSlot = -1
                    for (slotIdx in 0 until totalSlots) {
                        val slot = ISOMETRIC_PLOT_SLOTS[slotIdx]
                        registerEntity(ENTITY_PLOT, slotIdx, slot.worldX, slot.worldY, slot.elevation)
                        if (slotIdx in adjustedHealthy until (adjustedHealthy + visibleStumps)) {
                            lumberjackTargetSlot = slotIdx
                        }
                    }

                    // 6B. Register all 13 scenic props
                    for (pIdx in SCENIC_PROPS.indices) {
                        val prop = SCENIC_PROPS[pIdx]
                        registerEntity(ENTITY_PROP, pIdx, prop.worldX, prop.worldY, prop.elevation)
                    }

                    // 6C. Register Northern Sanctuary Shrine Pavilion & Riverbank Campfire Hearth
                    registerEntity(ENTITY_SHRINE, 0, 0.0f, -0.64f, 0.16f)
                    registerEntity(ENTITY_CAMPFIRE, 0, -0.18f, 0.26f, 0.06f)

                    // 6D. Register Active Ground Wildlife (Red Fox & Forest Deer)
                    val unlockedSet = ecosystem.unlockedAnimals
                    if (unlockedSet.contains(ForestAnimalType.RED_FOX)) {
                        val foxWX = -0.30f + sin(phase * 0.8f) * 0.07f
                        val foxWY = 0.34f
                        registerEntity(ENTITY_FOX, 0, foxWX, foxWY, 0.06f)
                    }
                    if (unlockedSet.contains(ForestAnimalType.FOREST_DEER)) {
                        val deerWX = 0.30f + cos(phase * 0.5f) * 0.05f
                        val deerWY = 0.20f
                        registerEntity(ENTITY_DEER, 0, deerWX, deerWY, 0.07f)
                    }

                    // 6E. Register Animated Lumberjack beside the cut stump when a focus day is missed
                    if (ecosystem.isLumberjackActive || lumberjackTargetSlot >= 0) {
                        val targetSlot = if (lumberjackTargetSlot >= 0) {
                            ISOMETRIC_PLOT_SLOTS[lumberjackTargetSlot]
                        } else {
                            IsometricPlotSlot(0.22f, 0.32f, 0.05f, 1.0f)
                        }
                        registerEntity(
                            ENTITY_LUMBERJACK,
                            0,
                            targetSlot.worldX + 0.03f,
                            targetSlot.worldY + 0.02f,
                            targetSlot.elevation
                        )
                    }

                    // Zero-allocation insertion sort across all registered 3D scene entities
                    for (i in 1 until entityCount) {
                        val keyEntity = scratch.entityOrder[i]
                        val keyDepth = scratch.entityDepth[keyEntity]
                        var j = i - 1
                        while (j >= 0 && scratch.entityDepth[scratch.entityOrder[j]] > keyDepth) {
                            scratch.entityOrder[j + 1] = scratch.entityOrder[j]
                            j--
                        }
                        scratch.entityOrder[j + 1] = keyEntity
                    }

                    // Render all depth-sorted 3D entities back-to-front
                    for (orderIdx in 0 until entityCount) {
                        val eIdx = scratch.entityOrder[orderIdx]
                        val kind = scratch.entityKind[eIdx]
                        val itemIdx = scratch.entityIndex[eIdx]
                        val wx = scratch.entityWX[eIdx]
                        val wy = scratch.entityWY[eIdx]
                        val wz = scratch.entityWZ[eIdx]
                        val screenX = projectIsoX(wx, wy, cosYaw, sinYaw, cx, isoHalfW)
                        val screenY = projectIsoY(wx, wy, wz, cosYaw, sinYaw, cy, isoHalfH)
                        val screenPos = Offset(screenX, screenY)

                        when (kind) {
                            ENTITY_PLOT -> {
                                val slot = ISOMETRIC_PLOT_SLOTS[itemIdx]
                                val treeScale = unitScale * slot.scale
                                if (itemIdx < adjustedHealthy) {
                                    val plotSpecies = if (itemIdx % 2 == 0) {
                                        primarySpecies
                                    } else {
                                        allSpecies[(primarySpecies.ordinal + itemIdx) % allSpecies.size]
                                    }
                                    val treeSway = (sin(phase + itemIdx * 0.55f) * 0.26f + tapWave * 1.25f) * treeScale * 0.14f
                                    drawIsometric3DTree(
                                        base = screenPos,
                                        scale = treeScale * 1.15f,
                                        swayX = treeSway,
                                        species = plotSpecies,
                                        scratch = scratch
                                    )
                                } else if (itemIdx < adjustedHealthy + visibleStumps) {
                                    drawIsometric3DTreeStump(
                                        base = screenPos,
                                        scale = treeScale
                                    )
                                } else {
                                    val shrubSway = sin(phase + itemIdx * 0.7f) * treeScale * 0.04f
                                    drawIsometric3DLushFloraPlot(
                                        base = screenPos,
                                        scale = treeScale * 0.74f,
                                        swayX = shrubSway,
                                        slotIdx = itemIdx
                                    )
                                }
                            }

                            ENTITY_PROP -> {
                                val prop = SCENIC_PROPS[itemIdx]
                                drawScenicProp3D(
                                    pos = screenPos,
                                    propType = prop.type,
                                    propIndex = itemIdx,
                                    unitScale = unitScale,
                                    densityPx = densityPx
                                )
                            }

                            ENTITY_SHRINE -> {
                                drawIsometric3DSanctuaryPavilion(
                                    base = screenPos,
                                    scale = unitScale * 0.96f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_CAMPFIRE -> {
                                drawIsometric3DCampfireHearth(
                                    base = screenPos,
                                    scale = unitScale * 0.56f,
                                    phase = phase
                                )
                            }

                            ENTITY_FOX -> {
                                drawIsometricRedFox(
                                    pos = screenPos,
                                    scale = unitScale * 0.58f,
                                    phase = phase + tapWave * 2f,
                                    scratch = scratch
                                )
                            }

                            ENTITY_DEER -> {
                                drawIsometricForestDeer(
                                    pos = screenPos,
                                    scale = unitScale * 0.72f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_LUMBERJACK -> {
                                drawAnimatedLumberjack(
                                    stumpPos = screenPos,
                                    scale = unitScale * 0.68f,
                                    phase = phase,
                                    isActivelyChopping = ecosystem.isLumberjackActive,
                                    scratch = scratch
                                )
                            }
                        }
                    }

                    if (adjustedHealthy == 0 && visibleStumps == 0) {
                        val seedPos = Offset(
                            projectIsoX(-0.26f, 0.12f, cosYaw, sinYaw, cx, isoHalfW),
                            projectIsoY(-0.26f, 0.12f, 0.09f, cosYaw, sinYaw, cy, isoHalfH)
                        )
                        drawCircle(
                            color = Color(0xFFF5C451).copy(alpha = 0.28f),
                            radius = unitScale * 0.76f,
                            center = seedPos
                        )
                        drawIsometric3DTree(
                            base = seedPos,
                            scale = unitScale * 0.85f,
                            swayX = sin(phase) * 2f + tapWave * 6f,
                            species = primarySpecies,
                            scratch = scratch
                        )
                    }

                    // 7. Aerial Wildlife (Soaring Songbirds & Glowing Fireflies)
                    if (unlockedSet.contains(ForestAnimalType.SONGBIRDS) || tapP > 0f) {
                        val birdCount = if (tapP > 0f) 6 else 3
                        for (b in 0 until birdCount) {
                            val birdAngle = phase * 1.15f + b * 1.35f + tapP * 2.8f
                            val bx = cx + cos(birdAngle) * isoHalfW * (0.30f + (b % 3) * 0.16f)
                            val by = (cy - isoHalfH * (0.54f + tapP * 0.25f)) + sin(birdAngle * 1.6f) * isoHalfH * 0.22f
                            drawSoaringSongbird(
                                center = Offset(bx, by),
                                wingSpan = unitScale * (0.42f + (b % 2) * 0.09f),
                                flapPhase = phase * 4.5f + b * 1.3f + tapP * 6f,
                                path = scratch.animalPath
                            )
                        }
                    }

                    if (unlockedSet.contains(ForestAnimalType.FIREFLIES) || adjustedHealthy > 0) {
                        val fireflyCount = if (unlockedSet.contains(ForestAnimalType.FIREFLIES)) 12 else 6
                        for (f in 0 until fireflyCount) {
                            val fAngle = phase + f * 0.68f
                            val fx = cx + cos(fAngle * 0.9f + f) * isoHalfW * (0.18f + (f % 4) * 0.19f)
                            val fy = cy - isoHalfH * 0.16f + sin(fAngle * 1.3f + f) * isoHalfH * 0.56f
                            val r = (1.6f + (f % 3) * 0.65f) * densityPx * zScale.coerceIn(0.85f, 1.35f)
                            drawCircle(
                                color = Color(0xFFF5C451).copy(alpha = 0.34f),
                                radius = r * 2.4f,
                                center = Offset(fx, fy)
                            )
                            drawCircle(
                                color = Color(0xFFFDE68A),
                                radius = r * 0.85f,
                                center = Offset(fx, fy)
                            )
                        }
                    }

                    // 8. Tap Breeze Shockwave & Drifting Canopy Leaves/Fruits on User Tap
                    if (tapP > 0f) {
                        val waveAlpha = (1f - tapP).coerceIn(0f, 1f)
                        drawOval(
                            color = Color(0xFF6EE7B7).copy(alpha = 0.38f * waveAlpha),
                            topLeft = Offset(
                                cx - isoHalfW * (0.25f + 0.76f * tapP),
                                cy - isoHalfH * (0.25f + 0.76f * tapP)
                            ),
                            size = Size(
                                isoHalfW * 2f * (0.25f + 0.76f * tapP),
                                isoHalfH * 2f * (0.25f + 0.76f * tapP)
                            ),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        for (l in 0 until 12) {
                            val leafAngle = l * (2f * PI.toFloat() / 12f) + tapP * 2.4f
                            val dist = isoHalfW * (0.12f + 0.70f * tapP)
                            val lx = cx + cos(leafAngle) * dist
                            val ly = cy - isoHalfH * 0.22f + sin(leafAngle) * dist * 0.55f + tapP * 20f
                            drawOval(
                                color = primarySpecies.badgeAccent.copy(alpha = 0.88f * waveAlpha),
                                topLeft = Offset(lx - 4.dp.toPx(), ly - 2.dp.toPx()),
                                size = Size(8.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                }
            }
            .testTag("isometric_forest_3d_canvas")
    ) {
        val hudFontSp = (9.5f / fontScale.coerceAtLeast(1f)).coerceIn(8f, 10f).sp

        // Top-Left 3D Camera Angle & Zoom Status Pill
        val angleDeg = (((Math.toDegrees(yawRadians.toDouble()).toInt()) % 360) + 360) % 360
        val zoomPercent = (zoomScale * 100f).toInt()
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF041410).copy(alpha = 0.80f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Text(
                text = "3D View • ${angleDeg}° • ${zoomPercent}%",
                fontFamily = JetBrainsMonoFamily,
                fontSize = hudFontSp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Bottom Controls Bar: Weighted Drag/Pinch Hint + Never-Clipped One-Tap Rotate & Zoom HUD Buttons
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.weight(1f, fill = false),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF041410).copy(alpha = 0.80f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Text(
                    text = "Drag rotate • Pinch zoom",
                    fontSize = hudFontSp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rotate 45° button
                Forest3DHudButton(
                    icon = Icons.Rounded.RotateRight,
                    contentDescription = "Rotate 3D Forest",
                    tag = "forest_3d_rotate_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        yawRadians = (yawRadians + (PI / 4.0).toFloat()) % (2f * PI.toFloat())
                    }
                )
                // Zoom Out button
                Forest3DHudButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Zoom Out 3D Forest",
                    tag = "forest_3d_zoom_out_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        zoomScale = (zoomScale - 0.20f).coerceIn(0.75f, 2.25f)
                        if (zoomScale <= 1.0f) {
                            panOffsetX = 0f
                            panOffsetY = 0f
                        }
                    }
                )
                // Zoom In button
                Forest3DHudButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Zoom In 3D Forest",
                    tag = "forest_3d_zoom_in_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        zoomScale = (zoomScale + 0.20f).coerceIn(0.75f, 2.25f)
                    }
                )
                // Reset 3D Camera button
                if (zoomScale != 1.0f || abs(yawRadians - 0.72f) > 0.05f || panOffsetX != 0f || panOffsetY != 0f) {
                    Forest3DHudButton(
                        icon = Icons.Rounded.CenterFocusStrong,
                        contentDescription = "Reset 3D View",
                        tag = "forest_3d_reset_button",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            yawRadians = 0.72f
                            zoomScale = 1.0f
                            panOffsetX = 0f
                            panOffsetY = 0f
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Forest3DHudButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    Box(
        modifier = Modifier
            .requiredSize(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF041410).copy(alpha = 0.88f))
            .border(1.dp, palette.emerald.copy(alpha = 0.48f), RoundedCornerShape(9.dp))
            .iosSpringClick(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = palette.emerald,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * Hardware-accelerated 3D Isometric Forest Sanctuary Land Card for the Insights screen.
 * Designed with adaptive typography & layout so titles, subtitles, HUD buttons, and stats never truncate on any screen size or font scale.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IsometricForestLand3DCard(
    ecosystem: ForestEcosystemSnapshot,
    primarySpecies: FocusTreeSpecies,
    streakDays: Int,
    allTimeFocusMinutesText: String,
    onStartFocusClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val fontScale = LocalDensity.current.fontScale
    val titleSp = (16.5f / fontScale.coerceAtLeast(1f)).coerceIn(13.5f, 17f).sp
    val subtitleSp = (12f / fontScale.coerceAtLeast(1f)).coerceIn(10f, 12.5f).sp
    val badgeSp = (10.5f / fontScale.coerceAtLeast(1f)).coerceIn(9f, 11f).sp

    GlassObsidianCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("personal_forest_sanctuary_card"),
        cornerRadius = 26.dp,
        accentBorderColor = if (ecosystem.isLumberjackActive) {
            palette.coral.copy(alpha = 0.52f)
        } else {
            palette.emerald.copy(alpha = 0.48f)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Adaptive Header Block (Title + Badge on top row, full-width subtitle below so nothing ever truncates!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniSanctuaryTreeIcon(
                    growth = 1f,
                    species = primarySpecies,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "3D Forest Sanctuary",
                            fontSize = titleSp,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (ecosystem.isLumberjackActive) {
                                palette.coralContainer.copy(alpha = 0.85f)
                            } else {
                                palette.emeraldContainer.copy(alpha = 0.78f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (ecosystem.isLumberjackActive) palette.coral.copy(alpha = 0.45f)
                                else palette.emerald.copy(alpha = 0.40f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (ecosystem.isLumberjackActive) {
                                        Icons.Rounded.WarningAmber
                                    } else {
                                        Icons.Rounded.AutoAwesome
                                    },
                                    contentDescription = null,
                                    tint = if (ecosystem.isLumberjackActive) palette.coral else palette.emerald,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (ecosystem.isLumberjackActive) "Logger Alert" else "Thriving 3D",
                                    fontSize = badgeSp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ecosystem.isLumberjackActive) palette.coral else palette.emerald,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Text(
                        text = when {
                            ecosystem.isLumberjackActive ->
                                "${ecosystem.cutStumps} tree${if (ecosystem.cutStumps == 1) "" else "s"} cut • Focus today to regrow!"
                            ecosystem.cutStumps > 0 ->
                                "${ecosystem.healthyTrees} standing • ${ecosystem.cutStumps} stump${if (ecosystem.cutStumps == 1) "" else "s"} ready to regrow"
                            ecosystem.healthyTrees > 0 ->
                                "${ecosystem.healthyTrees} healthy tree${if (ecosystem.healthyTrees == 1) "" else "s"} • ${ecosystem.unlockedAnimals.size}/4 wildlife active"
                            else ->
                                "Complete a focus session to grow your 3D forest"
                        },
                        fontSize = subtitleSp,
                        color = if (ecosystem.isLumberjackActive) palette.coral else palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Rotatable & Zoomable 3D Isometric Forest Land Viewport
            InteractiveForest3DViewport(
                ecosystem = ecosystem,
                primarySpecies = primarySpecies,
                viewportHeight = 266.dp
            )

            // 3. Missed-Day Lumberjack Warning / Regrowth Action Strip (shown when stumps exist)
            if (ecosystem.cutStumps > 0) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .iosSpringClick(onClick = onStartFocusClick)
                        .testTag("forest_lumberjack_alert_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.coralContainer.copy(alpha = 0.76f),
                    border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (ecosystem.isLumberjackActive) {
                                    "Lumberjack cut ${ecosystem.cutStumps} tree${if (ecosystem.cutStumps == 1) "" else "s"} into a stump!"
                                } else {
                                    "${ecosystem.cutStumps} stump${if (ecosystem.cutStumps == 1) "" else "s"} waiting to regrow"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Complete a focus session today to chase loggers away & regrow your stump.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.emerald,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = "Regrow",
                                fontSize = badgeSp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 4. Progressive Wildlife Unlock Badges (Fireflies, Songbirds, Red Fox, Forest Deer)
            val chipTextSp = (11f / fontScale.coerceAtLeast(1f)).coerceIn(9.5f, 11.5f).sp
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ForestAnimalType.entries.forEach { animal ->
                    val isUnlocked = ecosystem.unlockedAnimals.contains(animal)
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (isUnlocked) {
                            animal.accentColor.copy(alpha = 0.16f)
                        } else {
                            palette.elevated.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isUnlocked) animal.accentColor.copy(alpha = 0.50f)
                            else palette.border.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isUnlocked) animal.accentColor
                                        else palette.inkSubtle.copy(alpha = 0.45f)
                                    )
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isUnlocked) {
                                    animal.displayName
                                } else {
                                    "${animal.displayName} (${animal.requiredTrees} trees)"
                                },
                                fontSize = chipTextSp,
                                fontWeight = if (isUnlocked) FontWeight.Bold else FontWeight.Medium,
                                color = if (isUnlocked) palette.inkPrimary else palette.inkSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 5. Four Sanctuary Metrics Row (Trees, Stumps, Focus, Streak) - evenly weighted & never colliding
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.elevated.copy(alpha = 0.72f))
                    .border(1.dp, palette.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(vertical = 11.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ForestMetricPillar(
                    value = "${ecosystem.healthyTrees}",
                    label = "Trees",
                    valueColor = palette.emerald,
                    fontScale = fontScale,
                    modifier = Modifier.weight(1f)
                )
                VerticalMetricDivider(color = palette.border.copy(alpha = 0.55f))
                ForestMetricPillar(
                    value = "${ecosystem.cutStumps}",
                    label = "Stumps",
                    valueColor = if (ecosystem.cutStumps > 0) palette.coral else palette.inkSecondary,
                    fontScale = fontScale,
                    modifier = Modifier.weight(1f)
                )
                VerticalMetricDivider(color = palette.border.copy(alpha = 0.55f))
                ForestMetricPillar(
                    value = allTimeFocusMinutesText,
                    label = "Focus",
                    valueColor = palette.inkPrimary,
                    fontScale = fontScale,
                    modifier = Modifier.weight(1f)
                )
                VerticalMetricDivider(color = palette.border.copy(alpha = 0.55f))
                ForestMetricPillar(
                    value = "${streakDays}d",
                    label = "Streak",
                    valueColor = palette.gold,
                    fontScale = fontScale,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ForestMetricPillar(
    value: String,
    label: String,
    valueColor: Color,
    fontScale: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val valSp = (16.5f / fontScale.coerceAtLeast(1f)).coerceIn(13.5f, 17f).sp
    val labelSp = (11f / fontScale.coerceAtLeast(1f)).coerceIn(9.5f, 11.5f).sp
    Column(
        modifier = modifier.padding(horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = valSp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            fontSize = labelSp,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VerticalMetricDivider(color: Color) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(color)
    )
}

/**
 * Draws a multi-tier 3D terraced hill mound with subtle 3D earth riser lip and contour elevation rims.
 */
private fun DrawScope.drawTerraced3DHill(
    wx: Float,
    wy: Float,
    wz: Float,
    rxRatio: Float,
    ryRatio: Float,
    color: Color,
    rimColor: Color,
    cosYaw: Float,
    sinYaw: Float,
    cx: Float,
    cy: Float,
    isoHalfW: Float,
    isoHalfH: Float
) {
    val shadowCenter = Offset(
        projectIsoX(wx, wy, cosYaw, sinYaw, cx, isoHalfW),
        projectIsoY(wx, wy, 0f, cosYaw, sinYaw, cy, isoHalfH)
    )
    val baseCenter = Offset(
        projectIsoX(wx, wy, cosYaw, sinYaw, cx, isoHalfW),
        projectIsoY(wx, wy, wz * 0.52f, cosYaw, sinYaw, cy, isoHalfH)
    )
    val w1 = isoHalfW * rxRatio * 2f
    val h1 = isoHalfH * ryRatio * 2f

    // 3D earth terrace riser wall below the hill top
    drawOval(
        color = Color(0xFF062E22).copy(alpha = 0.72f),
        topLeft = Offset(shadowCenter.x - w1 * 0.5f, shadowCenter.y - h1 * 0.48f),
        size = Size(w1, h1)
    )
    drawOval(
        color = color,
        topLeft = Offset(baseCenter.x - w1 * 0.5f, baseCenter.y - h1 * 0.5f),
        size = Size(w1, h1)
    )
    drawOval(
        color = rimColor,
        topLeft = Offset(baseCenter.x - w1 * 0.5f, baseCenter.y - h1 * 0.5f),
        size = Size(w1, h1),
        style = Stroke(width = 1.dp.toPx())
    )

    val upperCenter = Offset(
        projectIsoX(wx, wy, cosYaw, sinYaw, cx, isoHalfW),
        projectIsoY(wx, wy, wz, cosYaw, sinYaw, cy, isoHalfH)
    )
    val w2 = w1 * 0.66f
    val h2 = h1 * 0.66f
    drawOval(
        color = color,
        topLeft = Offset(upperCenter.x - w2 * 0.5f, upperCenter.y - h2 * 0.5f),
        size = Size(w2, h2)
    )
    drawOval(
        color = rimColor.copy(alpha = 0.18f),
        topLeft = Offset(upperCenter.x - w2 * 0.5f, upperCenter.y - h2 * 0.5f),
        size = Size(w2, h2),
        style = Stroke(width = 0.9.dp.toPx())
    )
}

/**
 * Draws an individual 3D scenic prop (Mossy Boulder, Stone Lantern, Wildflower Patch, or Glowing Crystal).
 */
private fun DrawScope.drawScenicProp3D(
    pos: Offset,
    propType: Int,
    propIndex: Int,
    unitScale: Float,
    densityPx: Float
) {
    val px = pos.x
    val py = pos.y
    when (propType) {
        0 -> {
            // 3D Mossy Boulder with faceted highlight
            val rW = unitScale * 0.38f
            val rH = unitScale * 0.25f
            drawOval(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(px - rW * 0.52f, py - rH * 0.35f),
                size = Size(rW * 1.04f, rH * 0.65f)
            )
            drawOval(
                color = Color(0xFF475569),
                topLeft = Offset(px - rW * 0.5f, py - rH * 0.85f),
                size = Size(rW, rH)
            )
            drawOval(
                color = Color(0xFF10B981).copy(alpha = 0.64f),
                topLeft = Offset(px - rW * 0.36f, py - rH * 0.88f),
                size = Size(rW * 0.68f, rH * 0.50f)
            )
        }

        1 -> {
            // Glowing Japanese-style Sanctuary Stone Lantern
            val lScale = unitScale * 0.42f
            drawOval(
                color = Color.Black.copy(alpha = 0.26f),
                topLeft = Offset(px - lScale * 0.28f, py - lScale * 0.08f),
                size = Size(lScale * 0.56f, lScale * 0.18f)
            )
            drawRoundRect(
                color = Color(0xFF64748B),
                topLeft = Offset(px - lScale * 0.16f, py - lScale * 0.74f),
                size = Size(lScale * 0.32f, lScale * 0.74f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawOval(
                color = Color(0xFF94A3B8),
                topLeft = Offset(px - lScale * 0.34f, py - lScale * 0.84f),
                size = Size(lScale * 0.68f, lScale * 0.20f)
            )
            drawCircle(
                color = Color(0xFFF5C451).copy(alpha = 0.38f),
                radius = lScale * 0.58f,
                center = Offset(px, py - lScale * 0.56f)
            )
            drawCircle(
                color = Color(0xFFFDE68A),
                radius = lScale * 0.18f,
                center = Offset(px, py - lScale * 0.56f)
            )
        }

        2 -> {
            // Wildflower & Bioluminescent Blossom Patch
            val fColor = if (propIndex % 2 == 0) Color(0xFFF472B6) else Color(0xFFFBBF24)
            for (fl in -1..1) {
                drawCircle(
                    color = fColor.copy(alpha = 0.90f),
                    radius = max(1.8f * densityPx, unitScale * 0.072f),
                    center = Offset(px + fl * unitScale * 0.14f, py - (fl % 2) * unitScale * 0.08f)
                )
            }
        }

        else -> {
            // Glowing Bioluminescent Crystal Cluster
            val cColor = if (propIndex % 2 == 0) Color(0xFF34D399) else Color(0xFF38BDF8)
            val cH = unitScale * 0.36f
            drawCircle(
                color = cColor.copy(alpha = 0.28f),
                radius = cH * 0.95f,
                center = Offset(px, py - cH * 0.4f)
            )
            drawLine(
                color = cColor,
                start = Offset(px, py),
                end = Offset(px, py - cH),
                strokeWidth = max(2f, unitScale * 0.09f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = Offset(px - unitScale * 0.08f, py),
                end = Offset(px - unitScale * 0.14f, py - cH * 0.68f),
                strokeWidth = max(1.5f, unitScale * 0.06f),
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Draws a sculpted 3D Wooden Sanctuary Pavilion / Shrine on the Northern Ridge Overlook.
 */
private fun DrawScope.drawIsometric3DSanctuaryPavilion(
    base: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    // Stone foundation platform shadow & base steps
    drawOval(
        color = Color.Black.copy(alpha = 0.38f),
        topLeft = Offset(base.x - scale * 0.64f, base.y - scale * 0.16f),
        size = Size(scale * 1.28f, scale * 0.36f)
    )
    drawRoundRect(
        color = Color(0xFF475569),
        topLeft = Offset(base.x - scale * 0.52f, base.y - scale * 0.14f),
        size = Size(scale * 1.04f, scale * 0.20f),
        cornerRadius = CornerRadius(scale * 0.06f, scale * 0.06f)
    )
    drawRoundRect(
        color = Color(0xFF64748B),
        topLeft = Offset(base.x - scale * 0.44f, base.y - scale * 0.19f),
        size = Size(scale * 0.88f, scale * 0.10f),
        cornerRadius = CornerRadius(scale * 0.04f, scale * 0.04f)
    )

    // Crimson sanctuary pillars
    val pillarH = scale * 0.52f
    val pillarStroke = max(2f, scale * 0.082f)
    val pillarOffsets = floatArrayOf(-0.34f, -0.14f, 0.14f, 0.34f)
    for (po in pillarOffsets) {
        val px = base.x + po * scale
        drawLine(
            color = Color(0xFFDC2626),
            start = Offset(px, base.y - scale * 0.12f),
            end = Offset(px, base.y - scale * 0.12f - pillarH),
            strokeWidth = pillarStroke,
            cap = StrokeCap.Round
        )
    }

    // Warm glowing sanctuary lantern suspended in the center of the pavilion
    val lanternPulse = 0.85f + 0.15f * sin(phase * 2.4f)
    val lanternCenter = Offset(base.x, base.y - scale * 0.38f)
    drawCircle(
        color = Color(0xFFF5C451).copy(alpha = 0.40f * lanternPulse),
        radius = scale * 0.36f,
        center = lanternCenter
    )
    drawCircle(
        color = Color(0xFFFDE68A),
        radius = scale * 0.105f,
        center = lanternCenter
    )

    // Lower curved pagoda roof eave
    val roofBaseY = base.y - scale * 0.60f
    scratch.pavilionPath.reset()
    scratch.pavilionPath.moveTo(base.x - scale * 0.70f, roofBaseY)
    scratch.pavilionPath.quadraticTo(base.x, roofBaseY - scale * 0.34f, base.x + scale * 0.70f, roofBaseY)
    scratch.pavilionPath.quadraticTo(base.x, roofBaseY - scale * 0.06f, base.x - scale * 0.70f, roofBaseY)
    scratch.pavilionPath.close()
    drawPath(path = scratch.pavilionPath, color = Color(0xFF1E293B))
    drawPath(
        path = scratch.pavilionPath,
        color = Color(0xFFF59E0B).copy(alpha = 0.76f),
        style = Stroke(width = max(1.2f, scale * 0.042f))
    )

    // Upper pagoda roof tier & golden spire finial
    val upperRoofY = roofBaseY - scale * 0.21f
    scratch.pavilionPath.reset()
    scratch.pavilionPath.moveTo(base.x - scale * 0.46f, upperRoofY)
    scratch.pavilionPath.quadraticTo(base.x, upperRoofY - scale * 0.29f, base.x + scale * 0.46f, upperRoofY)
    scratch.pavilionPath.close()
    drawPath(path = scratch.pavilionPath, color = Color(0xFF334155))
    drawCircle(
        color = Color(0xFFFBBF24),
        radius = max(1.8f, scale * 0.068f),
        center = Offset(base.x, upperRoofY - scale * 0.21f)
    )
}

/**
 * Draws a warm flickering 3D Sanctuary Campfire Hearth near the river bend with rising ember sparks.
 */
private fun DrawScope.drawIsometric3DCampfireHearth(
    base: Offset,
    scale: Float,
    phase: Float
) {
    val flicker = 0.88f + 0.12f * sin(phase * 5.2f)
    // Warm ground firelight halo
    drawOval(
        color = Color(0xFFF59E0B).copy(alpha = 0.26f * flicker),
        topLeft = Offset(base.x - scale * 0.92f, base.y - scale * 0.36f),
        size = Size(scale * 1.84f, scale * 0.72f)
    )
    // Crossed wooden logs
    drawLine(
        color = Color(0xFF78350F),
        start = Offset(base.x - scale * 0.32f, base.y + scale * 0.05f),
        end = Offset(base.x + scale * 0.32f, base.y - scale * 0.12f),
        strokeWidth = max(2f, scale * 0.14f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF92400E),
        start = Offset(base.x - scale * 0.30f, base.y - scale * 0.12f),
        end = Offset(base.x + scale * 0.30f, base.y + scale * 0.05f),
        strokeWidth = max(2f, scale * 0.14f),
        cap = StrokeCap.Round
    )
    // Stone ring around hearth
    for (s in 0..4) {
        val ang = s * (PI.toFloat() / 2.5f)
        drawCircle(
            color = Color(0xFF64748B),
            radius = scale * 0.11f,
            center = Offset(base.x + cos(ang) * scale * 0.36f, base.y + sin(ang) * scale * 0.14f)
        )
    }
    // Outer & inner flickering flames + 2 rising ember sparks
    val flameSway = sin(phase * 4.5f) * scale * 0.08f
    drawCircle(
        color = Color(0xFFF97316).copy(alpha = 0.90f),
        radius = scale * 0.27f * flicker,
        center = Offset(base.x + flameSway * 0.5f, base.y - scale * 0.22f)
    )
    drawCircle(
        color = Color(0xFFFDE047),
        radius = scale * 0.16f * flicker,
        center = Offset(base.x + flameSway, base.y - scale * 0.26f)
    )
    for (sp in 0..1) {
        val sparkRise = ((phase * 0.5f + sp * 0.5f) % 1f)
        val sx = base.x + (sp * 2 - 1) * scale * 0.12f * sparkRise + flameSway
        val sy = base.y - scale * (0.34f + 0.55f * sparkRise)
        drawCircle(
            color = Color(0xFFFDE047).copy(alpha = (1f - sparkRise).coerceIn(0f, 1f)),
            radius = max(1.2f, scale * 0.05f),
            center = Offset(sx, sy)
        )
    }
}

/**
 * Draws a lush 3D young forest shrub, fern & blooming sapling cluster on unplanted plots
 * so the 3D forest island looks rich, detailed, and alive even when the user only has 1-3 mature trees.
 */
private fun DrawScope.drawIsometric3DLushFloraPlot(
    base: Offset,
    scale: Float,
    swayX: Float,
    slotIdx: Int
) {
    // Soft ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(base.x - scale * 0.36f, base.y - scale * 0.12f),
        size = Size(scale * 0.72f, scale * 0.24f)
    )
    // Layered 3D botanical bush spheres
    val deepShrub = if (slotIdx % 2 == 0) Color(0xFF065F46) else Color(0xFF115E59)
    val midShrub = if (slotIdx % 2 == 0) Color(0xFF10B981) else Color(0xFF14B8A6)
    val lightShrub = Color(0xFF6EE7B7)

    val r = scale * 0.24f
    drawCircle(
        color = deepShrub,
        radius = r * 0.92f,
        center = Offset(base.x - r * 0.55f + swayX * 0.5f, base.y - r * 0.70f)
    )
    drawCircle(
        color = deepShrub,
        radius = r * 0.90f,
        center = Offset(base.x + r * 0.55f + swayX * 0.5f, base.y - r * 0.68f)
    )
    drawCircle(
        color = midShrub,
        radius = r * 1.05f,
        center = Offset(base.x + swayX, base.y - r * 0.95f)
    )
    drawCircle(
        color = lightShrub.copy(alpha = 0.72f),
        radius = r * 0.52f,
        center = Offset(base.x + r * 0.22f + swayX, base.y - r * 1.22f)
    )

    // Tiny berry or blossom accent on the shrub
    val blossomColor = when (slotIdx % 3) {
        0 -> Color(0xFFF472B6)
        1 -> Color(0xFFFBBF24)
        else -> Color(0xFF38BDF8)
    }
    drawCircle(
        color = blossomColor,
        radius = max(1.4f, r * 0.22f),
        center = Offset(base.x - r * 0.28f + swayX, base.y - r * 0.92f)
    )
}

/**
 * Draws a grand volumetric 3D-shaded botanical tree with species-specific canopy realism
 * (Mystic Pine alpine tiers, Spirit Willow hanging cyan vines, Sakura/Jacaranda flower clusters,
 * and multi-dome Ginkgo/Oak crowns with ripe sanctuary fruits).
 */
private fun DrawScope.drawIsometric3DTree(
    base: Offset,
    scale: Float,
    swayX: Float,
    species: FocusTreeSpecies,
    scratch: ForestLandScratch
) {
    // Isometric ground cast shadow & mossy root ring
    drawOval(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(base.x - scale * 0.48f, base.y - scale * 0.16f),
        size = Size(scale * 0.96f, scale * 0.34f)
    )
    drawOval(
        color = species.badgeAccent.copy(alpha = 0.20f),
        topLeft = Offset(base.x - scale * 0.34f, base.y - scale * 0.11f),
        size = Size(scale * 0.68f, scale * 0.22f)
    )

    // Tapered 3D trunk with flared root buttresses
    val trunkH = scale * 0.58f
    val trunkBaseW = scale * 0.155f
    val topX = base.x + swayX * 0.6f
    val topY = base.y - trunkH

    scratch.treePath.reset()
    scratch.treePath.moveTo(base.x - trunkBaseW * 1.38f, base.y + scale * 0.02f)
    scratch.treePath.quadraticTo(
        base.x - trunkBaseW * 0.65f,
        base.y - trunkH * 0.45f,
        topX - trunkBaseW * 0.46f,
        topY
    )
    scratch.treePath.lineTo(topX + trunkBaseW * 0.46f, topY)
    scratch.treePath.quadraticTo(
        base.x + trunkBaseW * 0.65f,
        base.y - trunkH * 0.45f,
        base.x + trunkBaseW * 1.38f,
        base.y + scale * 0.02f
    )
    scratch.treePath.close()
    drawPath(path = scratch.treePath, color = Color(0xFF433024))

    // Forked 3D lower branches extending into the canopy
    val branchStroke = max(1.6f, scale * 0.056f)
    drawLine(
        color = Color(0xFF5C4333),
        start = Offset(topX, topY + trunkH * 0.24f),
        end = Offset(topX - scale * 0.25f, topY - scale * 0.06f),
        strokeWidth = branchStroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF7C5D46),
        start = Offset(topX, topY + trunkH * 0.24f),
        end = Offset(topX + scale * 0.25f, topY - scale * 0.06f),
        strokeWidth = branchStroke,
        cap = StrokeCap.Round
    )

    // Key-lit right bark ridge
    drawLine(
        color = Color(0xFFA68666),
        start = Offset(base.x + trunkBaseW * 0.55f, base.y),
        end = Offset(topX + trunkBaseW * 0.35f, topY),
        strokeWidth = max(1.5f, scale * 0.048f),
        cap = StrokeCap.Round
    )

    val primaryColor = species.badgeAccent
    val deepColor = Color(
        red = (primaryColor.red * 0.50f).coerceIn(0f, 1f),
        green = (primaryColor.green * 0.50f).coerceIn(0f, 1f),
        blue = (primaryColor.blue * 0.50f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val highlightColor = Color(
        red = (primaryColor.red + (1f - primaryColor.red) * 0.54f).coerceIn(0f, 1f),
        green = (primaryColor.green + (1f - primaryColor.green) * 0.54f).coerceIn(0f, 1f),
        blue = (primaryColor.blue + (1f - primaryColor.blue) * 0.54f).coerceIn(0f, 1f),
        alpha = 1f
    )

    if (species == FocusTreeSpecies.MYSTIC_PINE) {
        for (tier in 0 until 4) {
            val tierBaseY = topY + scale * (0.16f - tier * 0.21f)
            val tierApexY = tierBaseY - scale * (0.45f - tier * 0.05f)
            val halfW = scale * (0.46f - tier * 0.08f)
            val tierSway = swayX * (0.45f + tier * 0.22f)

            scratch.treePath.reset()
            scratch.treePath.moveTo(base.x + tierSway, tierApexY)
            scratch.treePath.lineTo(base.x - halfW + tierSway * 0.6f, tierBaseY)
            scratch.treePath.quadraticTo(
                base.x + tierSway * 0.6f,
                tierBaseY + scale * 0.08f,
                base.x + halfW + tierSway * 0.6f,
                tierBaseY
            )
            scratch.treePath.close()
            drawPath(path = scratch.treePath, color = if (tier % 2 == 0) deepColor else primaryColor)

            scratch.treePath.reset()
            scratch.treePath.moveTo(base.x + tierSway, tierApexY)
            scratch.treePath.lineTo(base.x + tierSway * 0.6f, tierBaseY + scale * 0.04f)
            scratch.treePath.lineTo(base.x + halfW * 0.85f + tierSway * 0.6f, tierBaseY - scale * 0.01f)
            scratch.treePath.close()
            drawPath(path = scratch.treePath, color = highlightColor.copy(alpha = 0.60f))
        }
        // Starlight jewel at apex
        drawCircle(
            color = Color(0xFFFDE68A),
            radius = max(1.6f, scale * 0.055f),
            center = Offset(base.x + swayX, topY - scale * 0.62f)
        )
    } else {
        val crownCenter = Offset(topX + swayX * 0.4f, topY - scale * 0.20f)
        val mainR = scale * 0.46f

        // 1. Deep ambient occlusion lower canopy lobes
        drawCircle(
            color = deepColor,
            radius = mainR * 0.86f,
            center = Offset(crownCenter.x - mainR * 0.50f, crownCenter.y + mainR * 0.20f)
        )
        drawCircle(
            color = deepColor,
            radius = mainR * 0.88f,
            center = Offset(crownCenter.x + mainR * 0.48f, crownCenter.y + mainR * 0.18f)
        )

        // 2. Mid-tone volumetric foliage clusters (left, right, center, apex)
        drawCircle(
            color = primaryColor,
            radius = mainR * 0.78f,
            center = Offset(crownCenter.x - mainR * 0.42f, crownCenter.y + mainR * 0.04f)
        )
        drawCircle(
            color = primaryColor,
            radius = mainR * 0.80f,
            center = Offset(crownCenter.x + mainR * 0.42f, crownCenter.y + mainR * 0.02f)
        )
        drawCircle(color = primaryColor, radius = mainR, center = crownCenter)
        drawCircle(
            color = primaryColor,
            radius = mainR * 0.74f,
            center = Offset(crownCenter.x, crownCenter.y - mainR * 0.34f)
        )

        // Spirit Willow: cascading bioluminescent cyan vines hanging from outer boughs
        if (species == FocusTreeSpecies.SPIRIT_WILLOW) {
            val vineStroke = max(1.2f, scale * 0.036f)
            val vineOffsets = floatArrayOf(-0.62f, -0.34f, 0.34f, 0.62f)
            for (vo in vineOffsets) {
                val vx = crownCenter.x + mainR * vo
                val vy = crownCenter.y + mainR * 0.22f
                val vLen = mainR * 0.85f
                drawLine(
                    color = highlightColor.copy(alpha = 0.75f),
                    start = Offset(vx, vy),
                    end = Offset(vx + swayX * 0.65f, vy + vLen),
                    strokeWidth = vineStroke,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.White,
                    radius = max(1.3f, scale * 0.038f),
                    center = Offset(vx + swayX * 0.65f, vy + vLen)
                )
            }
        }

        // 3. Sunlit 3D specular highlight domes (top-right key light)
        drawCircle(
            color = highlightColor.copy(alpha = 0.82f),
            radius = mainR * 0.54f,
            center = Offset(crownCenter.x + mainR * 0.20f, crownCenter.y - mainR * 0.28f)
        )
        drawCircle(
            color = highlightColor.copy(alpha = 0.64f),
            radius = mainR * 0.38f,
            center = Offset(crownCenter.x - mainR * 0.26f, crownCenter.y - mainR * 0.12f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.38f),
            radius = mainR * 0.24f,
            center = Offset(crownCenter.x + mainR * 0.26f, crownCenter.y - mainR * 0.38f)
        )

        // 4. Ripe golden & ruby sanctuary fruits nestled in the 3D canopy
        val fruitR = max(1.8f, mainR * 0.15f)
        drawCircle(
            color = Color(0xFFF59E0B),
            radius = fruitR,
            center = Offset(crownCenter.x - mainR * 0.38f, crownCenter.y + mainR * 0.14f)
        )
        drawCircle(
            color = Color(0xFFFB7185),
            radius = fruitR * 0.94f,
            center = Offset(crownCenter.x + mainR * 0.32f, crownCenter.y + mainR * 0.20f)
        )
        drawCircle(
            color = Color(0xFFFDE047),
            radius = fruitR * 0.85f,
            center = Offset(crownCenter.x - mainR * 0.06f, crownCenter.y - mainR * 0.18f)
        )
    }
}

/**
 * Draws a 3D regrowable tree stump with exposed wood rings and a tiny green recovery shoot.
 */
private fun DrawScope.drawIsometric3DTreeStump(
    base: Offset,
    scale: Float
) {
    val stumpW = scale * 0.42f
    val stumpH = scale * 0.24f
    drawOval(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(base.x - stumpW * 0.72f, base.y - stumpH * 0.35f),
        size = Size(stumpW * 1.44f, stumpH * 0.85f)
    )
    drawRoundRect(
        color = Color(0xFF4A3525),
        topLeft = Offset(base.x - stumpW * 0.5f, base.y - stumpH),
        size = Size(stumpW, stumpH),
        cornerRadius = CornerRadius(stumpW * 0.2f, stumpW * 0.2f)
    )
    drawOval(
        color = Color(0xFFD6B388),
        topLeft = Offset(base.x - stumpW * 0.5f, base.y - stumpH - stumpH * 0.28f),
        size = Size(stumpW, stumpH * 0.56f)
    )
    drawOval(
        color = Color(0xFF9C7448),
        topLeft = Offset(base.x - stumpW * 0.30f, base.y - stumpH - stumpH * 0.16f),
        size = Size(stumpW * 0.60f, stumpH * 0.32f),
        style = Stroke(width = 1.2f)
    )
    drawCircle(
        color = Color(0xFF10B981),
        radius = scale * 0.07f,
        center = Offset(base.x - stumpW * 0.35f, base.y - stumpH * 0.85f)
    )
}

/**
 * Draws an animated lumberjack human with an axe next to a cut tree stump when daily focus is missed.
 */
private fun DrawScope.drawAnimatedLumberjack(
    stumpPos: Offset,
    scale: Float,
    phase: Float,
    isActivelyChopping: Boolean,
    scratch: ForestLandScratch
) {
    val lx = stumpPos.x + scale * 0.52f
    val ly = stumpPos.y + scale * 0.04f
    val chopSwing = if (isActivelyChopping) sin(phase * 3.5f) else sin(phase * 0.8f) * 0.2f

    drawOval(
        color = Color.Black.copy(alpha = 0.38f),
        topLeft = Offset(lx - scale * 0.28f, ly - scale * 0.10f),
        size = Size(scale * 0.56f, scale * 0.20f)
    )
    drawLine(
        color = Color(0xFF1E293B),
        start = Offset(lx - scale * 0.08f, ly),
        end = Offset(lx - scale * 0.06f, ly - scale * 0.28f),
        strokeWidth = max(2f, scale * 0.10f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF1E293B),
        start = Offset(lx + scale * 0.08f, ly),
        end = Offset(lx + scale * 0.06f, ly - scale * 0.28f),
        strokeWidth = max(2f, scale * 0.10f),
        cap = StrokeCap.Round
    )
    drawRoundRect(
        color = Color(0xFFE11D48),
        topLeft = Offset(lx - scale * 0.16f, ly - scale * 0.58f),
        size = Size(scale * 0.32f, scale * 0.32f),
        cornerRadius = CornerRadius(scale * 0.08f, scale * 0.08f)
    )

    val headCenter = Offset(lx, ly - scale * 0.70f)
    drawCircle(color = Color(0xFFFDE68A), radius = scale * 0.12f, center = headCenter)
    drawArc(
        color = Color(0xFFF59E0B),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(headCenter.x - scale * 0.15f, headCenter.y - scale * 0.16f),
        size = Size(scale * 0.30f, scale * 0.24f)
    )

    val shoulder = Offset(lx - scale * 0.10f, ly - scale * 0.48f)
    val axeAngle = -2.2f + chopSwing * 0.65f
    val handleLen = scale * 0.46f
    val axeHeadPos = Offset(
        x = shoulder.x + cos(axeAngle) * handleLen,
        y = shoulder.y + sin(axeAngle) * handleLen
    )
    drawLine(
        color = Color(0xFFB45309),
        start = shoulder,
        end = axeHeadPos,
        strokeWidth = max(2f, scale * 0.065f),
        cap = StrokeCap.Round
    )
    scratch.animalPath.reset()
    scratch.animalPath.moveTo(axeHeadPos.x, axeHeadPos.y)
    scratch.animalPath.lineTo(axeHeadPos.x - scale * 0.15f, axeHeadPos.y - scale * 0.08f)
    scratch.animalPath.lineTo(axeHeadPos.x - scale * 0.11f, axeHeadPos.y + scale * 0.11f)
    scratch.animalPath.close()
    drawPath(path = scratch.animalPath, color = Color(0xFFE2E8F0))

    if (isActivelyChopping && chopSwing > 0.35f) {
        for (c in 0..1) {
            val chipX = stumpPos.x + (c * 2 - 1) * scale * 0.18f * chopSwing
            val chipY = stumpPos.y - scale * (0.28f + c * 0.12f) * chopSwing
            drawCircle(
                color = Color(0xFFFCD34D),
                radius = max(1.5f, scale * 0.045f),
                center = Offset(chipX, chipY)
            )
        }
    }
}

/**
 * Draws an animated 3D Red Fox with a wagging white-tipped tail on the forest meadow.
 */
private fun DrawScope.drawIsometricRedFox(
    pos: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    drawOval(
        color = Color.Black.copy(alpha = 0.30f),
        topLeft = Offset(pos.x - scale * 0.35f, pos.y - scale * 0.10f),
        size = Size(scale * 0.70f, scale * 0.22f)
    )
    drawOval(
        color = Color(0xFFEA580C),
        topLeft = Offset(pos.x - scale * 0.28f, pos.y - scale * 0.28f),
        size = Size(scale * 0.52f, scale * 0.24f)
    )
    val tailWag = sin(phase * 3f) * scale * 0.08f
    drawLine(
        color = Color(0xFFFB923C),
        start = Offset(pos.x - scale * 0.24f, pos.y - scale * 0.18f),
        end = Offset(pos.x - scale * 0.48f, pos.y - scale * 0.32f + tailWag),
        strokeWidth = max(2.5f, scale * 0.14f),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.White,
        radius = scale * 0.07f,
        center = Offset(pos.x - scale * 0.50f, pos.y - scale * 0.33f + tailWag)
    )
    val headCenter = Offset(pos.x + scale * 0.24f, pos.y - scale * 0.28f)
    drawCircle(color = Color(0xFFF97316), radius = scale * 0.14f, center = headCenter)
    scratch.animalPath.reset()
    scratch.animalPath.moveTo(headCenter.x - scale * 0.06f, headCenter.y - scale * 0.08f)
    scratch.animalPath.lineTo(headCenter.x - scale * 0.02f, headCenter.y - scale * 0.24f)
    scratch.animalPath.lineTo(headCenter.x + scale * 0.06f, headCenter.y - scale * 0.08f)
    scratch.animalPath.close()
    drawPath(path = scratch.animalPath, color = Color(0xFFEA580C))
}

/**
 * Draws an animated 3D Forest Deer with antlers near the river bank.
 */
private fun DrawScope.drawIsometricForestDeer(
    pos: Offset,
    scale: Float,
    phase: Float,
    @Suppress("UNUSED_PARAMETER") scratch: ForestLandScratch
) {
    val headNod = sin(phase * 1.4f) * scale * 0.06f
    drawOval(
        color = Color.Black.copy(alpha = 0.32f),
        topLeft = Offset(pos.x - scale * 0.36f, pos.y - scale * 0.10f),
        size = Size(scale * 0.72f, scale * 0.22f)
    )
    val legColor = Color(0xFF78350F)
    val legStroke = max(1.6f, scale * 0.06f)
    drawLine(legColor, Offset(pos.x - scale * 0.18f, pos.y), Offset(pos.x - scale * 0.18f, pos.y - scale * 0.28f), legStroke)
    drawLine(legColor, Offset(pos.x + scale * 0.16f, pos.y), Offset(pos.x + scale * 0.16f, pos.y - scale * 0.28f), legStroke)

    drawRoundRect(
        color = Color(0xFFB45309),
        topLeft = Offset(pos.x - scale * 0.26f, pos.y - scale * 0.44f),
        size = Size(scale * 0.50f, scale * 0.22f),
        cornerRadius = CornerRadius(scale * 0.10f, scale * 0.10f)
    )
    drawCircle(Color(0xFFFEF3C7).copy(alpha = 0.75f), scale * 0.035f, Offset(pos.x - scale * 0.08f, pos.y - scale * 0.34f))
    drawCircle(Color(0xFFFEF3C7).copy(alpha = 0.75f), scale * 0.035f, Offset(pos.x + scale * 0.04f, pos.y - scale * 0.36f))

    val headPos = Offset(pos.x - scale * 0.26f, pos.y - scale * 0.58f + headNod)
    drawLine(
        color = Color(0xFFB45309),
        start = Offset(pos.x - scale * 0.18f, pos.y - scale * 0.38f),
        end = headPos,
        strokeWidth = max(2.2f, scale * 0.11f),
        cap = StrokeCap.Round
    )
    drawCircle(color = Color(0xFFD97706), radius = scale * 0.11f, center = headPos)
    val antlerStroke = max(1.2f, scale * 0.04f)
    drawLine(
        color = Color(0xFFFDE68A),
        start = Offset(headPos.x, headPos.y - scale * 0.08f),
        end = Offset(headPos.x + scale * 0.10f, headPos.y - scale * 0.24f),
        strokeWidth = antlerStroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFFDE68A),
        start = Offset(headPos.x - scale * 0.03f, headPos.y - scale * 0.08f),
        end = Offset(headPos.x - scale * 0.12f, headPos.y - scale * 0.22f),
        strokeWidth = antlerStroke,
        cap = StrokeCap.Round
    )
}

/**
 * Draws a soaring songbird silhouette gliding over the 3D canopy.
 */
private fun DrawScope.drawSoaringSongbird(
    center: Offset,
    wingSpan: Float,
    flapPhase: Float,
    path: Path
) {
    val wingLift = sin(flapPhase) * wingSpan * 0.26f
    val halfW = wingSpan * 0.5f
    path.reset()
    path.moveTo(center.x - halfW, center.y - wingLift)
    path.quadraticTo(center.x - halfW * 0.4f, center.y - wingSpan * 0.16f, center.x, center.y)
    path.quadraticTo(center.x + halfW * 0.4f, center.y - wingSpan * 0.16f, center.x + halfW, center.y - wingLift)
    drawPath(
        path = path,
        color = Color(0xFFBAE6FD).copy(alpha = 0.90f),
        style = Stroke(width = max(1.6f, wingSpan * 0.095f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
