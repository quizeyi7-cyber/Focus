package com.example.ui.components

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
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
import androidx.compose.runtime.mutableStateOf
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
 * Progressive 3D Village Huts, Houses & Buildings unlocked automatically as the user's forest grows.
 */
enum class ForestVillageBuilding(
    val id: String,
    val displayName: String,
    val requiredTrees: Int,
    val accentColor: Color
) {
    WOODEN_HUT("wooden_hut", "Cozy Log Hut", 1, Color(0xFFF59E0B)),
    COTTAGE_WATERMILL("cottage_watermill", "Cottage & Watermill", 3, Color(0xFF34D399)),
    HOMESTEAD_TOWER("homestead_tower", "2-Story House & Tower", 6, Color(0xFF60A5FA)),
    WINDMILL_GRAND_VILLA("windmill_villa", "Windmill & Grand Villa", 10, Color(0xFFF472B6))
}

/**
 * Immutable snapshot of the user's 3D Forest & Village Ecosystem:
 * - Tracks healthy standing trees, regrowable stumps cut by lumberjacks on missed days,
 *   active lumberjack status, unlocked wildlife tiers, unlocked 3D buildings, and auto-expanding island scale.
 */
data class ForestEcosystemSnapshot(
    val totalEarnedTrees: Int,
    val healthyTrees: Int,
    val cutStumps: Int,
    val missedDaysCount: Int,
    val regrownTodayCount: Int,
    val isLumberjackActive: Boolean,
    val unlockedAnimals: List<ForestAnimalType>,
    val nextAnimalMilestone: ForestAnimalType?,
    val unlockedBuildings: List<ForestVillageBuilding> = ForestVillageBuilding.entries.filter {
        healthyTrees >= it.requiredTrees
    },
    val islandLevel: Int = when {
        healthyTrees >= 10 -> 4
        healthyTrees >= 6 -> 3
        healthyTrees >= 3 -> 2
        else -> 1
    },
    val islandExpansionScale: Float = when {
        healthyTrees >= 12 -> 1.24f
        healthyTrees >= 10 -> 1.21f
        healthyTrees >= 6 -> 1.16f
        healthyTrees >= 3 -> 1.10f
        healthyTrees >= 1 -> 1.04f
        else -> 0.98f
    }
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
    val unlockedBldgs = ForestVillageBuilding.entries.filter { standingHealthyTrees >= it.requiredTrees }

    return ForestEcosystemSnapshot(
        totalEarnedTrees = totalEarned,
        healthyTrees = standingHealthyTrees,
        cutStumps = activeCutStumps,
        missedDaysCount = rawMissedDays,
        regrownTodayCount = regrownToday,
        isLumberjackActive = activeCutStumps > 0 && !focusedToday,
        unlockedAnimals = unlocked,
        nextAnimalMilestone = nextMilestone,
        unlockedBuildings = unlockedBldgs
    )
}

private data class IsometricPlotSlot(
    val worldX: Float, // -0.78f..0.78f across the 3D island
    val worldY: Float, // -0.78f..0.78f front-to-back across the 3D island
    val elevation: Float,
    val scale: Float
)

// 18 scenic 3D terrain plots arranged harmoniously around the 3D huts, cottages, towers, and river banks
private val ISOMETRIC_PLOT_SLOTS = arrayOf(
    IsometricPlotSlot(-0.52f, 0.14f, 0.10f, 1.16f),  // 0: West river overlook (front-left hero tree)
    IsometricPlotSlot(0.50f, -0.06f, 0.12f, 1.14f),  // 1: East ridge overlook (mid-right hero tree)
    IsometricPlotSlot(-0.46f, -0.48f, 0.16f, 1.08f), // 2: Northwest high terrace behind log hut
    IsometricPlotSlot(0.44f, 0.42f, 0.08f, 1.12f),   // 3: Southeast meadow grove
    IsometricPlotSlot(-0.70f, -0.10f, 0.14f, 1.02f), // 4: Far west ridge
    IsometricPlotSlot(0.68f, 0.18f, 0.11f, 1.04f),   // 5: Far east ridge
    IsometricPlotSlot(-0.30f, -0.70f, 0.17f, 0.98f), // 6: North shrine left guard tree
    IsometricPlotSlot(0.30f, -0.70f, 0.17f, 0.98f),  // 7: North shrine right guard tree
    IsometricPlotSlot(-0.60f, 0.54f, 0.07f, 1.06f),  // 8: Southwest corner grove
    IsometricPlotSlot(0.66f, -0.58f, 0.15f, 1.00f),  // 9: Northeast corner grove behind windmill
    IsometricPlotSlot(-0.26f, 0.68f, 0.05f, 1.06f),  // 10: South river west bank
    IsometricPlotSlot(0.28f, 0.66f, 0.05f, 1.06f),   // 11: South river east bank
    IsometricPlotSlot(-0.72f, -0.62f, 0.16f, 0.96f), // 12: Northwest peak
    IsometricPlotSlot(0.72f, -0.22f, 0.13f, 0.98f),  // 13: East cliff edge
    IsometricPlotSlot(-0.42f, 0.34f, 0.09f, 1.02f),  // 14: Mid-west garden plot
    IsometricPlotSlot(0.36f, 0.18f, 0.09f, 1.04f),   // 15: Inner east terrace
    IsometricPlotSlot(-0.68f, 0.26f, 0.09f, 1.00f),  // 16: Mid-southwest terrace
    IsometricPlotSlot(0.62f, 0.50f, 0.07f, 1.02f)    // 17: Far southeast cliff overlook
)

private data class ScenicPropSpec(
    val worldX: Float,
    val worldY: Float,
    val elevation: Float,
    val type: Int // 0 = Mossy Boulder, 1 = Stone Lantern, 2 = Wildflower Patch, 3 = Glowing Crystal, 4 = Wooden Fence
)

private val SCENIC_PROPS = arrayOf(
    ScenicPropSpec(-0.20f, -0.08f, 0.06f, 1), // Sanctuary stone lantern near west bridge approach
    ScenicPropSpec(0.20f, 0.08f, 0.06f, 1),   // Sanctuary stone lantern near east bridge approach
    ScenicPropSpec(-0.15f, -0.46f, 0.15f, 1), // Shrine approach lantern left
    ScenicPropSpec(0.15f, -0.46f, 0.15f, 1),  // Shrine approach lantern right
    ScenicPropSpec(-0.76f, 0.02f, 0.11f, 0),  // Mossy boulder on west ridge
    ScenicPropSpec(0.74f, -0.34f, 0.13f, 0),  // Mossy boulder on north-east ridge
    ScenicPropSpec(-0.15f, 0.78f, 0.03f, 0),  // Waterfall west boulder
    ScenicPropSpec(0.15f, 0.78f, 0.03f, 0),   // Waterfall east boulder
    ScenicPropSpec(-0.44f, 0.24f, 0.07f, 2),  // Golden wildflower patch
    ScenicPropSpec(0.42f, -0.02f, 0.10f, 2),  // Sakura wildflower patch
    ScenicPropSpec(0.36f, 0.50f, 0.06f, 2),   // Luminous blossom cluster
    ScenicPropSpec(-0.54f, -0.30f, 0.14f, 3), // Emerald crystal cluster on NW hill
    ScenicPropSpec(0.48f, -0.46f, 0.14f, 3),  // Cyan crystal cluster on NE hill
    ScenicPropSpec(-0.34f, 0.02f, 0.08f, 4),  // Rustic wooden picket fence near log hut
    ScenicPropSpec(0.34f, -0.08f, 0.09f, 4)   // Rustic wooden picket fence near cottage
)

// Stepping stones path from southern meadow across the bridge to the northern shrine & cottages
private val STEPPING_STONES = arrayOf(
    Offset(-0.34f, 0.72f),
    Offset(-0.30f, 0.54f),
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
private const val ENTITY_WOODEN_HUT = 7
private const val ENTITY_COTTAGE_WATERMILL = 8
private const val ENTITY_TWO_STORY_HOUSE = 9
private const val ENTITY_WATCHTOWER = 10
private const val ENTITY_WINDMILL = 11
private const val ENTITY_VILLAGER = 12
private const val MAX_SCENE_ENTITIES = 56

private class ForestLandScratch {
    val topSlabPath = Path()
    val cliffFacePath = Path()
    val underCorePath = Path()
    val riverPath = Path()
    val bridgePath = Path()
    val treePath = Path()
    val animalPath = Path()
    val pavilionPath = Path()
    val buildingPath = Path()
    val roofPath = Path()
    val cornerScreenX = FloatArray(4)
    val cornerScreenY = FloatArray(4)
    val cornerDepth = FloatArray(4)
    val riverPtsX = FloatArray(17)
    val riverPtsY = FloatArray(17)
    val bridgeNorthX = FloatArray(7)
    val bridgeNorthY = FloatArray(7)
    val bridgeSouthX = FloatArray(7)
    val bridgeSouthY = FloatArray(7)

    // Unified depth-sort buffers (plots + props + buildings + wildlife + villagers + lumberjack)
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
    return cy + ry * isoHalfH - wz * isoHalfH * 0.54f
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
 * Interactive 3D Cartoon-Realistic Isometric Forest & Village Viewport:
 * - Auto-expanding 3D island that grows larger and unlocks new 3D huts, cottages, watermills,
 *   2-story houses, watchtowers, spinning windmills, villagers, and wildlife as trees grow!
 * - High-contrast cartoon-realistic cel-shading with crisp dark botanical outlines, sunlit grass rims,
 *   layered stone cliffs, glowing windows, puffing chimney smoke, and 360° drag rotation & pinch zoom.
 * - Includes an on-screen Expand/Fullscreen toggle button (`330.dp` ↔ `440.dp`) and zero-clipping HUD controls.
 */
@Composable
fun InteractiveForest3DViewport(
    ecosystem: ForestEcosystemSnapshot,
    primarySpecies: FocusTreeSpecies,
    modifier: Modifier = Modifier,
    viewportHeight: Dp = 326.dp
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val scope = rememberCoroutineScope()
    val scratch = remember { ForestLandScratch() }

    // Camera state: 360° yaw rotation, zoom scale (0.75x..2.35x), pan offset, and Expanded Viewport toggle
    var yawRadians by remember { mutableFloatStateOf(0.72f) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }
    var panOffsetY by remember { mutableFloatStateOf(0f) }
    var isExpandedViewport by remember { mutableStateOf(false) }

    val effectiveHeight = if (isExpandedViewport) maxOf(viewportHeight + 110.dp, 430.dp) else viewportHeight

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
            .animateContentSize()
            .height(effectiveHeight)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 1.2.dp,
                color = if (ecosystem.isLumberjackActive) {
                    palette.coral.copy(alpha = 0.48f)
                } else {
                    palette.emerald.copy(alpha = 0.46f)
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
                                zoomScale = (zoomScale * zoomChange).coerceIn(0.75f, 2.35f)
                                val maxPanX = size.width * 0.30f * zoomScale
                                val maxPanY = size.height * 0.26f * zoomScale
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

                            if (abs(dx) > abs(dy) * 0.85f && abs(dx) > 1.2f) {
                                change.consume()
                                yawRadians = (yawRadians - dx * 0.0115f) % (2f * PI.toFloat())
                                if (zoomScale > 1.05f) {
                                    val maxPanY = size.height * 0.24f * zoomScale
                                    panOffsetY = (panOffsetY + dy * 0.55f).coerceIn(-maxPanY, maxPanY)
                                }
                            }
                        }
                    }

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
                            Color(0xFF28111B),
                            Color(0xFF142A24),
                            Color(0xFF071612)
                        )
                    } else {
                        listOf(
                            Color(0xFF072B24),
                            Color(0xFF0C3E32),
                            Color(0xFF041813)
                        )
                    }
                )
                val sunGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFFDE047))
                            .copy(alpha = 0.34f),
                        Color(0xFF34D399).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f, h * 0.15f),
                    radius = (w * 0.58f).coerceAtLeast(1f)
                )
                val turfOverhangStroke = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val turfHighlightStroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val cartoonOutlineStroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

                onDrawBehind {
                    val phase = ambientPhase
                    val tapP = breezeImpulse.value
                    val tapWave = if (tapP > 0f) {
                        sin(tapP * 3.2f * PI.toFloat()) * (1f - tapP)
                    } else {
                        0f
                    }

                    // Auto-expansion multiplier: island visibly grows bigger as healthyTrees increases!
                    val autoGrowScale = ecosystem.islandExpansionScale
                    val zScale = zoomScale * autoGrowScale
                    val cx = w * 0.5f + panOffsetX
                    val cy = h * 0.49f + panOffsetY
                    // Generous island footprint filling ~84-92% of the viewport width
                    val isoHalfW = w * 0.382f * zScale
                    val isoHalfH = h * 0.224f * zScale
                    val slabDepth = h * 0.125f * zScale
                    val cosYaw = cos(yawRadians)
                    val sinYaw = sin(yawRadians)

                    // 1. Vibrant Cartoon-Realistic Atmospheric Sky, Sunbeams, Clouds & Sun/Moon Orb
                    drawRect(brush = skyBrush)
                    drawCircle(
                        brush = sunGlowBrush,
                        radius = w * 0.58f,
                        center = Offset(w * 0.82f, h * 0.15f)
                    )
                    val orbCenter = Offset(w * 0.82f, h * 0.15f)
                    drawCircle(
                        color = (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFFEF08A))
                            .copy(alpha = 0.26f),
                        radius = min(w, h) * 0.095f,
                        center = orbCenter
                    )
                    drawCircle(
                        color = (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFFEF08A))
                            .copy(alpha = 0.96f),
                        radius = min(w, h) * 0.060f,
                        center = orbCenter
                    )

                    // Drifting stylized cartoon clouds in upper sky
                    for (cl in 0..1) {
                        val cloudDrift = sin(phase * 0.45f + cl * 2.1f) * w * 0.03f
                        val clX = w * (0.22f + cl * 0.36f) + cloudDrift
                        val clY = h * (0.11f + cl * 0.04f)
                        val clR = min(w, h) * (0.042f - cl * 0.006f)
                        drawOval(
                            color = Color(0xFFA7F3D0).copy(alpha = 0.13f),
                            topLeft = Offset(clX - clR * 1.7f, clY - clR * 0.45f),
                            size = Size(clR * 3.4f, clR * 1.0f)
                        )
                        drawCircle(
                            color = Color(0xFFD1FAE5).copy(alpha = 0.15f),
                            radius = clR * 0.72f,
                            center = Offset(clX - clR * 0.45f, clY - clR * 0.15f)
                        )
                        drawCircle(
                            color = Color(0xFFECFDF5).copy(alpha = 0.16f),
                            radius = clR * 0.88f,
                            center = Offset(clX + clR * 0.25f, clY - clR * 0.25f)
                        )
                    }

                    // Twinkling starlight motes
                    for (s in 0 until 8) {
                        val sx = w * (0.08f + (s * 0.11f) % 0.84f)
                        val sy = h * (0.06f + (s % 3) * 0.048f)
                        val twinkle = 0.30f + 0.45f * sin(phase * 2f + s)
                        drawCircle(
                            color = Color.White.copy(alpha = twinkle),
                            radius = (1.1f + (s % 2) * 0.55f) * densityPx,
                            center = Offset(sx, sy)
                        )
                    }

                    // 2. Floating 3D Island Abyssal Shadow & Bioluminescent Halo
                    drawOval(
                        color = Color.Black.copy(alpha = 0.54f),
                        topLeft = Offset(cx - isoHalfW * 0.96f, cy + isoHalfH * 0.68f + slabDepth * 0.58f),
                        size = Size(isoHalfW * 1.92f, isoHalfH * 1.24f)
                    )
                    drawOval(
                        color = Color(0xFF10B981).copy(alpha = 0.20f),
                        topLeft = Offset(cx - isoHalfW * 0.76f, cy + isoHalfH * 0.80f + slabDepth * 0.66f),
                        size = Size(isoHalfW * 1.52f, isoHalfH * 0.94f)
                    )

                    // Compute the 4 rotated 3D island corners: 0:(-1,-1), 1:(1,-1), 2:(1,1), 3:(-1,1)
                    val cornersWX = floatArrayOf(-1f, 1f, 1f, -1f)
                    val cornersWY = floatArrayOf(-1f, -1f, 1f, 1f)
                    for (c in 0 until 4) {
                        scratch.cornerScreenX[c] = projectIsoX(cornersWX[c], cornersWY[c], cosYaw, sinYaw, cx, isoHalfW)
                        scratch.cornerScreenY[c] = projectIsoY(cornersWX[c], cornersWY[c], 0f, cosYaw, sinYaw, cy, isoHalfH)
                        scratch.cornerDepth[c] = cameraDepth(cornersWX[c], cornersWY[c], cosYaw, sinYaw)
                    }

                    val edgeNormalWX = floatArrayOf(0f, 1f, 0f, -1f)
                    val edgeNormalWY = floatArrayOf(-1f, 0f, 1f, 0f)

                    // Tapered under-island crystal root spire (strictly front-facing faces only)
                    val underApex = Offset(cx, cy + isoHalfH * 0.50f + slabDepth * 1.72f)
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
                                color = if (c % 2 == 0) Color(0xFF231914) else Color(0xFF31231C)
                            )

                            val midEdgeX = (topLeftX + topRightX) * 0.5f
                            val midEdgeY = (topLeftY + topRightY) * 0.5f
                            drawLine(
                                color = Color(0xFF34D399).copy(alpha = 0.35f),
                                start = Offset(midEdgeX, midEdgeY),
                                end = underApex,
                                strokeWidth = 1.5f * densityPx
                            )
                        }
                    }

                    drawCircle(
                        color = Color(0xFF34D399).copy(alpha = 0.40f),
                        radius = 5.8f * densityPx * zScale,
                        center = underApex
                    )
                    drawCircle(
                        color = Color(0xFFA7F3D0),
                        radius = 2.6f * densityPx * zScale,
                        center = underApex
                    )

                    // Cartoon-Realistic 3D Layered Terracotta/Stone Cliff Walls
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

                            val cliffColor = if (c % 2 == 0) Color(0xFF5C4033) else Color(0xFF432D22)
                            drawPath(path = scratch.cliffFacePath, color = cliffColor)
                            drawPath(
                                path = scratch.cliffFacePath,
                                color = Color(0xFF1F140E),
                                style = cartoonOutlineStroke
                            )

                            // Cartoon geological strata bands & stone blocks
                            for (layer in 1..2) {
                                val frac = layer * 0.34f
                                val sx0 = x0 + (bx0 - x0) * frac
                                val sy0 = y0 + slabDepth * frac
                                val sx1 = x1 + (bx1 - x1) * frac
                                val sy1 = y1 + slabDepth * frac
                                drawLine(
                                    color = if (layer == 1) Color(0xFF7C5846) else Color(0xFF2E1E17),
                                    start = Offset(sx0, sy0),
                                    end = Offset(sx1, sy1),
                                    strokeWidth = 1.6f * densityPx
                                )
                            }

                            // Thick cartoon grass turf lip overhanging the top of the cliff wall
                            for (v in 1..5) {
                                val vf = v / 6f
                                val vx = x0 + (x1 - x0) * vf
                                val vy = y0 + (y1 - y0) * vf
                                val vineLen = slabDepth * (0.22f + (v % 2) * 0.16f)
                                drawLine(
                                    color = Color(0xFF10B981),
                                    start = Offset(vx, vy),
                                    end = Offset(vx, vy + vineLen),
                                    strokeWidth = 2.6f * densityPx,
                                    cap = StrokeCap.Round
                                )
                                drawCircle(
                                    color = Color(0xFF6EE7B7),
                                    radius = 1.6f * densityPx,
                                    center = Offset(vx, vy + vineLen)
                                )
                            }
                        }
                    }

                    // 3. Top Rotated 3D Lush Cartoon Meadow Diamond (Vibrant Multi-Tone Emerald & Sunlit Lime)
                    scratch.topSlabPath.reset()
                    scratch.topSlabPath.moveTo(scratch.cornerScreenX[0], scratch.cornerScreenY[0])
                    for (c in 1 until 4) {
                        scratch.topSlabPath.lineTo(scratch.cornerScreenX[c], scratch.cornerScreenY[c])
                    }
                    scratch.topSlabPath.close()

                    drawPath(
                        path = scratch.topSlabPath,
                        color = if (ecosystem.isLumberjackActive) Color(0xFF154E3B) else Color(0xFF157353)
                    )

                    // Inner sunlit grass pasture zone (gives warm cartoon-diorama depth instead of a flat dark box)
                    val innerScale = 0.84f
                    scratch.cliffFacePath.reset()
                    for (c in 0 until 4) {
                        val ix = cx + (scratch.cornerScreenX[c] - cx) * innerScale
                        val iy = cy + (scratch.cornerScreenY[c] - cy) * innerScale
                        if (c == 0) scratch.cliffFacePath.moveTo(ix, iy) else scratch.cliffFacePath.lineTo(ix, iy)
                    }
                    scratch.cliffFacePath.close()
                    drawPath(
                        path = scratch.cliffFacePath,
                        color = if (ecosystem.isLumberjackActive) Color(0xFF1B5E47) else Color(0xFF1C8862)
                    )

                    // Subtle isometric pasture tile lines
                    for (g in -2..2) {
                        val coord = g * 0.33f
                        val gx0 = projectIsoX(coord, -0.94f, cosYaw, sinYaw, cx, isoHalfW)
                        val gy0 = projectIsoY(coord, -0.94f, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        val gx1 = projectIsoX(coord, 0.94f, cosYaw, sinYaw, cx, isoHalfW)
                        val gy1 = projectIsoY(coord, 0.94f, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        drawLine(
                            color = Color(0xFFA7F3D0).copy(alpha = 0.08f),
                            start = Offset(gx0, gy0),
                            end = Offset(gx1, gy1),
                            strokeWidth = 1f * densityPx
                        )
                        val hx0 = projectIsoX(-0.94f, coord, cosYaw, sinYaw, cx, isoHalfW)
                        val hy0 = projectIsoY(-0.94f, coord, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        val hx1 = projectIsoX(0.94f, coord, cosYaw, sinYaw, cx, isoHalfW)
                        val hy1 = projectIsoY(0.94f, coord, 0f, cosYaw, sinYaw, cy, isoHalfH)
                        drawLine(
                            color = Color(0xFFA7F3D0).copy(alpha = 0.08f),
                            start = Offset(hx0, hy0),
                            end = Offset(hx1, hy1),
                            strokeWidth = 1f * densityPx
                        )
                    }

                    // Thick 3D Cartoon Grass Overhang Lip around the entire island perimeter
                    drawPath(
                        path = scratch.topSlabPath,
                        color = Color(0xFF059669),
                        style = turfOverhangStroke
                    )
                    drawPath(
                        path = scratch.topSlabPath,
                        color = Color(0xFF6EE7B7).copy(alpha = 0.82f),
                        style = turfHighlightStroke
                    )

                    // Multi-tiered 3D Terraced Hill Mounds with 3D Riser Depth
                    drawTerraced3DHill(
                        wx = -0.46f,
                        wy = -0.24f,
                        wz = 0.13f,
                        rxRatio = 0.35f,
                        ryRatio = 0.29f,
                        color = Color(0xFF22A073),
                        rimColor = Color(0xFF6EE7B7).copy(alpha = 0.55f),
                        cosYaw = cosYaw,
                        sinYaw = sinYaw,
                        cx = cx,
                        cy = cy,
                        isoHalfW = isoHalfW,
                        isoHalfH = isoHalfH
                    )
                    drawTerraced3DHill(
                        wx = 0.46f,
                        wy = -0.22f,
                        wz = 0.12f,
                        rxRatio = 0.34f,
                        ryRatio = 0.27f,
                        color = Color(0xFF24A678),
                        rimColor = Color(0xFF6EE7B7).copy(alpha = 0.52f),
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
                        rxRatio = 0.32f,
                        ryRatio = 0.24f,
                        color = Color(0xFF1F9A6E),
                        rimColor = Color(0xFFFDE047).copy(alpha = 0.50f),
                        cosYaw = cosYaw,
                        sinYaw = sinYaw,
                        cx = cx,
                        cy = cy,
                        isoHalfW = isoHalfW,
                        isoHalfH = isoHalfH
                    )

                    // 3D Cobblestone Stepping Stone Village Trail across the Meadow
                    val unitScale = min(w, h) * 0.124f * zScale
                    for (st in STEPPING_STONES) {
                        val sx = projectIsoX(st.x, st.y, cosYaw, sinYaw, cx, isoHalfW)
                        val sy = projectIsoY(st.x, st.y, 0.04f, cosYaw, sinYaw, cy, isoHalfH)
                        drawOval(
                            color = Color(0xFF062E22).copy(alpha = 0.45f),
                            topLeft = Offset(sx - unitScale * 0.14f, sy - unitScale * 0.05f),
                            size = Size(unitScale * 0.28f, unitScale * 0.13f)
                        )
                        drawOval(
                            color = Color(0xFFCBD5E1),
                            topLeft = Offset(sx - unitScale * 0.12f, sy - unitScale * 0.07f),
                            size = Size(unitScale * 0.24f, unitScale * 0.11f)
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

                    val riverWidth = (w * 0.042f * zScale).coerceAtLeast(8.5f)
                    // Sandy/mossy cartoon river bank rim
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFFFDE68A).copy(alpha = 0.36f),
                        style = Stroke(width = riverWidth * 1.95f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Deep water channel outline
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFF0284C7),
                        style = Stroke(width = riverWidth * 1.32f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Luminous turquoise cartoon surface stream
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFF38BDF8),
                        style = Stroke(width = riverWidth * 0.90f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Specular center water ribbon
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFFBAE6FD).copy(alpha = 0.72f),
                        style = Stroke(width = riverWidth * 0.34f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Floating Water Lily Pads & Pink Lotus Blooms
                    val lilyTs = floatArrayOf(0.24f, 0.38f, 0.66f, 0.78f)
                    for (lIdx in lilyTs.indices) {
                        val lt = lilyTs[lIdx]
                        val sideOffset = if (lIdx % 2 == 0) -0.036f else 0.036f
                        val lwx = riverWorldX(lt) + sideOffset
                        val lwy = riverWorldY(lt)
                        val lx = projectIsoX(lwx, lwy, cosYaw, sinYaw, cx, isoHalfW)
                        val ly = projectIsoY(lwx, lwy, riverWorldZ(lt), cosYaw, sinYaw, cy, isoHalfH)
                        val padR = riverWidth * 0.26f
                        drawOval(
                            color = Color(0xFF10B981),
                            topLeft = Offset(lx - padR, ly - padR * 0.65f),
                            size = Size(padR * 2f, padR * 1.3f)
                        )
                        if (lIdx % 2 == 0) {
                            drawCircle(
                                color = Color(0xFFF472B6),
                                radius = padR * 0.50f,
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
                            color = Color.White.copy(alpha = 0.78f),
                            radius = riverWidth * 0.16f,
                            center = Offset(rx, ry)
                        )
                    }
                    for (k in 0..1) {
                        val koiT = 0.30f + k * 0.34f + sin(phase * 1.2f + k * 2f) * 0.08f
                        val kwx = riverWorldX(koiT) + (k * 2 - 1) * 0.022f
                        val kwy = riverWorldY(koiT)
                        val kx = projectIsoX(kwx, kwy, cosYaw, sinYaw, cx, isoHalfW)
                        val ky = projectIsoY(kwx, kwy, 0.02f, cosYaw, sinYaw, cy, isoHalfH)
                        drawOval(
                            color = if (k == 0) Color(0xFFFB923C) else Color(0xFFFBBF24),
                            topLeft = Offset(kx - riverWidth * 0.24f, ky - riverWidth * 0.11f),
                            size = Size(riverWidth * 0.48f, riverWidth * 0.22f)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = riverWidth * 0.065f,
                            center = Offset(kx + riverWidth * 0.08f, ky)
                        )
                    }

                    // Waterfall cascade on Edge 2 (wy = +1.0f) when Edge 2 is front-facing
                    val southEdgeFacing = cameraDepth(0f, 1f, cosYaw, sinYaw)
                    if (southEdgeFacing > 0.005f) {
                        val wfTopX = scratch.riverPtsX[riverSteps]
                        val wfTopY = scratch.riverPtsY[riverSteps]
                        val wfW = riverWidth * 1.05f
                        drawRoundRect(
                            color = Color(0xFF0284C7),
                            topLeft = Offset(wfTopX - wfW * 0.58f, wfTopY - 1f),
                            size = Size(wfW * 1.16f, slabDepth * 1.04f),
                            cornerRadius = CornerRadius(wfW * 0.35f, wfW * 0.35f)
                        )
                        drawRoundRect(
                            color = Color(0xFF7DD3FC),
                            topLeft = Offset(wfTopX - wfW * 0.36f, wfTopY),
                            size = Size(wfW * 0.72f, slabDepth * 0.98f),
                            cornerRadius = CornerRadius(wfW * 0.3f, wfW * 0.3f)
                        )
                        for (m in 0..4) {
                            val mistPulse = sin(phase * 3.2f + m * 1.3f)
                            val mx = wfTopX + (m - 2f) * wfW * 0.38f
                            val my = wfTopY + slabDepth * 0.95f + mistPulse * 2.8f * densityPx
                            drawCircle(
                                color = Color.White.copy(alpha = 0.72f),
                                radius = wfW * (0.30f + (m % 2) * 0.14f),
                                center = Offset(mx, my)
                            )
                        }
                    }

                    // 5. True 3D Double-Railing Wooden Arched Sanctuary Bridge with Deck Planks & Handrails
                    val bridgeSegments = 6
                    for (bStep in 0..bridgeSegments) {
                        val bt = bStep.toFloat() / bridgeSegments.toFloat()
                        val bwx = -0.19f + bt * 0.38f
                        val archZ = 0.03f + 4f * bt * (1f - bt) * 0.15f
                        scratch.bridgeNorthX[bStep] = projectIsoX(bwx, -0.058f, cosYaw, sinYaw, cx, isoHalfW)
                        scratch.bridgeNorthY[bStep] = projectIsoY(bwx, -0.058f, archZ, cosYaw, sinYaw, cy, isoHalfH)
                        scratch.bridgeSouthX[bStep] = projectIsoX(bwx, 0.058f, cosYaw, sinYaw, cx, isoHalfW)
                        scratch.bridgeSouthY[bStep] = projectIsoY(bwx, 0.058f, archZ, cosYaw, sinYaw, cy, isoHalfH)
                    }
                    for (bStep in 0..bridgeSegments) {
                        drawLine(
                            color = Color(0xFF451A03),
                            start = Offset(scratch.bridgeNorthX[bStep], scratch.bridgeNorthY[bStep]),
                            end = Offset(scratch.bridgeSouthX[bStep], scratch.bridgeSouthY[bStep]),
                            strokeWidth = max(3.0f, riverWidth * 0.42f),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFB45309),
                            start = Offset(scratch.bridgeNorthX[bStep], scratch.bridgeNorthY[bStep]),
                            end = Offset(scratch.bridgeSouthX[bStep], scratch.bridgeSouthY[bStep]),
                            strokeWidth = max(2.2f, riverWidth * 0.32f),
                            cap = StrokeCap.Round
                        )
                    }
                    val postH = unitScale * 0.22f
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
                            style = Stroke(width = max(2.2f, riverWidth * 0.28f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = scratch.bridgePath,
                            color = Color(0xFFF59E0B),
                            style = Stroke(width = max(1.4f, riverWidth * 0.16f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        scratch.bridgePath.reset()
                        scratch.bridgePath.moveTo(xs[0], ys[0] - postH)
                        for (bStep in 1..bridgeSegments) {
                            scratch.bridgePath.lineTo(xs[bStep], ys[bStep] - postH)
                        }
                        drawPath(
                            path = scratch.bridgePath,
                            color = Color(0xFFDC2626),
                            style = Stroke(width = max(1.4f, unitScale * 0.05f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        for (pIdx in intArrayOf(0, 3, 6)) {
                            val px = xs[pIdx]
                            val py = ys[pIdx]
                            drawLine(
                                color = Color(0xFFB91C1C),
                                start = Offset(px, py),
                                end = Offset(px, py - postH),
                                strokeWidth = max(1.8f, unitScale * 0.06f),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = Color(0xFFFDE047),
                                radius = max(1.6f, unitScale * 0.048f),
                                center = Offset(px, py - postH)
                            )
                        }
                    }

                    // 6. Unified 3D Depth-Sorted Surface Entities
                    // All trees, stumps, saplings, 3D human huts/houses/watermills/towers/windmills,
                    // villagers, shrine pavilion, campfire hearth, scenic props, red fox, forest deer,
                    // and lumberjack are sorted together back-to-front by cameraDepth!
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

                    // 6B. Register all scenic props
                    for (pIdx in SCENIC_PROPS.indices) {
                        val prop = SCENIC_PROPS[pIdx]
                        registerEntity(ENTITY_PROP, pIdx, prop.worldX, prop.worldY, prop.elevation)
                    }

                    // 6C. Register Northern Sanctuary Shrine Pavilion & Riverbank Campfire Hearth
                    registerEntity(ENTITY_SHRINE, 0, 0.0f, -0.64f, 0.16f)
                    registerEntity(ENTITY_CAMPFIRE, 0, -0.18f, 0.26f, 0.06f)

                    // 6D. Register Progressive 3D Human Huts, Houses, Buildings & Strolling Villagers!
                    // Tier 1 (1+ Trees, or preview hut): Cozy 3D Log Hut with chimney smoke
                    registerEntity(ENTITY_WOODEN_HUT, 0, -0.32f, -0.20f, 0.12f)

                    // Tier 2 (3+ Trees): Half-Timbered Cottage + Spinning River Waterwheel Mill + Friendly Villager
                    if (adjustedHealthy >= 3) {
                        registerEntity(ENTITY_COTTAGE_WATERMILL, 0, 0.24f, -0.24f, 0.11f)
                        val villagerWalk = sin(phase * 0.7f) * 0.09f
                        registerEntity(ENTITY_VILLAGER, 0, -0.14f + villagerWalk, 0.14f - villagerWalk * 0.5f, 0.06f)
                    }

                    // Tier 3 (6+ Trees): Two-Story Homestead House + Stone Watchtower
                    if (adjustedHealthy >= 6) {
                        registerEntity(ENTITY_TWO_STORY_HOUSE, 0, -0.26f, 0.44f, 0.07f)
                        registerEntity(ENTITY_WATCHTOWER, 0, -0.60f, -0.34f, 0.15f)
                    }

                    // Tier 4 (10+ Trees): Hilltop Windmill with Spinning Sails + Second Villager
                    if (adjustedHealthy >= 10) {
                        registerEntity(ENTITY_WINDMILL, 0, 0.52f, -0.40f, 0.15f)
                        val villager2Walk = cos(phase * 0.6f) * 0.08f
                        registerEntity(ENTITY_VILLAGER, 1, 0.18f + villager2Walk, -0.36f, 0.13f)
                    }

                    // 6E. Register Active Ground Wildlife (Red Fox & Forest Deer)
                    val unlockedSet = ecosystem.unlockedAnimals
                    if (unlockedSet.contains(ForestAnimalType.RED_FOX)) {
                        val foxWX = -0.32f + sin(phase * 0.8f) * 0.07f
                        val foxWY = 0.28f
                        registerEntity(ENTITY_FOX, 0, foxWX, foxWY, 0.06f)
                    }
                    if (unlockedSet.contains(ForestAnimalType.FOREST_DEER)) {
                        val deerWX = 0.28f + cos(phase * 0.5f) * 0.05f
                        val deerWY = 0.24f
                        registerEntity(ENTITY_DEER, 0, deerWX, deerWY, 0.07f)
                    }

                    // 6F. Register Animated Lumberjack beside the cut stump when a focus day is missed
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
                                        scale = treeScale * 1.22f,
                                        swayX = treeSway,
                                        species = plotSpecies,
                                        scratch = scratch
                                    )
                                } else if (itemIdx < adjustedHealthy + visibleStumps) {
                                    drawIsometric3DTreeStump(
                                        base = screenPos,
                                        scale = treeScale * 1.05f
                                    )
                                } else {
                                    val shrubSway = sin(phase + itemIdx * 0.7f) * treeScale * 0.04f
                                    drawIsometric3DLushFloraPlot(
                                        base = screenPos,
                                        scale = treeScale * 0.80f,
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
                                    scale = unitScale * (if (adjustedHealthy >= 10) 1.15f else 0.98f),
                                    phase = phase,
                                    isGrandVilla = adjustedHealthy >= 10,
                                    scratch = scratch
                                )
                            }

                            ENTITY_CAMPFIRE -> {
                                drawIsometric3DCampfireHearth(
                                    base = screenPos,
                                    scale = unitScale * 0.60f,
                                    phase = phase
                                )
                            }

                            ENTITY_WOODEN_HUT -> {
                                drawIsometric3DWoodenHut(
                                    base = screenPos,
                                    scale = unitScale * 0.88f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_COTTAGE_WATERMILL -> {
                                drawIsometric3DTimberCottageMill(
                                    base = screenPos,
                                    scale = unitScale * 0.94f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_TWO_STORY_HOUSE -> {
                                drawIsometric3DTwoStoryHouse(
                                    base = screenPos,
                                    scale = unitScale * 0.96f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_WATCHTOWER -> {
                                drawIsometric3DWatchtower(
                                    base = screenPos,
                                    scale = unitScale * 0.92f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_WINDMILL -> {
                                drawIsometric3DWindmill(
                                    base = screenPos,
                                    scale = unitScale * 1.02f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_VILLAGER -> {
                                drawAnimatedForestVillager(
                                    pos = screenPos,
                                    scale = unitScale * 0.56f,
                                    phase = phase + itemIdx * 1.7f,
                                    variant = itemIdx
                                )
                            }

                            ENTITY_FOX -> {
                                drawIsometricRedFox(
                                    pos = screenPos,
                                    scale = unitScale * 0.64f,
                                    phase = phase + tapWave * 2f,
                                    scratch = scratch
                                )
                            }

                            ENTITY_DEER -> {
                                drawIsometricForestDeer(
                                    pos = screenPos,
                                    scale = unitScale * 0.78f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            ENTITY_LUMBERJACK -> {
                                drawAnimatedLumberjack(
                                    stumpPos = screenPos,
                                    scale = unitScale * 0.72f,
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
                            radius = unitScale * 0.80f,
                            center = seedPos
                        )
                        drawIsometric3DTree(
                            base = seedPos,
                            scale = unitScale * 0.96f,
                            swayX = sin(phase) * 2f + tapWave * 6f,
                            species = primarySpecies,
                            scratch = scratch
                        )
                    }

                    // 7. Aerial Wildlife (Soaring Songbirds & Glowing Fireflies)
                    if (unlockedSet.contains(ForestAnimalType.SONGBIRDS) || tapP > 0f) {
                        val birdCount = if (tapP > 0f) 6 else 4
                        for (b in 0 until birdCount) {
                            val birdAngle = phase * 1.15f + b * 1.35f + tapP * 2.8f
                            val bx = cx + cos(birdAngle) * isoHalfW * (0.30f + (b % 3) * 0.16f)
                            val by = (cy - isoHalfH * (0.58f + tapP * 0.25f)) + sin(birdAngle * 1.6f) * isoHalfH * 0.22f
                            drawSoaringSongbird(
                                center = Offset(bx, by),
                                wingSpan = unitScale * (0.44f + (b % 2) * 0.10f),
                                flapPhase = phase * 4.5f + b * 1.3f + tapP * 6f,
                                path = scratch.animalPath
                            )
                        }
                    }

                    if (unlockedSet.contains(ForestAnimalType.FIREFLIES) || adjustedHealthy > 0) {
                        val fireflyCount = if (unlockedSet.contains(ForestAnimalType.FIREFLIES)) 14 else 6
                        for (f in 0 until fireflyCount) {
                            val fAngle = phase + f * 0.68f
                            val fx = cx + cos(fAngle * 0.9f + f) * isoHalfW * (0.18f + (f % 4) * 0.19f)
                            val fy = cy - isoHalfH * 0.18f + sin(fAngle * 1.3f + f) * isoHalfH * 0.58f
                            val r = (1.6f + (f % 3) * 0.65f) * densityPx * zScale.coerceIn(0.85f, 1.35f)
                            drawCircle(
                                color = Color(0xFFF5C451).copy(alpha = 0.36f),
                                radius = r * 2.4f,
                                center = Offset(fx, fy)
                            )
                            drawCircle(
                                color = Color(0xFFFDE68A),
                                radius = r * 0.90f,
                                center = Offset(fx, fy)
                            )
                        }
                    }

                    // 8. Tap Breeze Shockwave & Drifting Canopy Leaves/Fruits on User Tap
                    if (tapP > 0f) {
                        val waveAlpha = (1f - tapP).coerceIn(0f, 1f)
                        drawOval(
                            color = Color(0xFF6EE7B7).copy(alpha = 0.42f * waveAlpha),
                            topLeft = Offset(
                                cx - isoHalfW * (0.25f + 0.76f * tapP),
                                cy - isoHalfH * (0.25f + 0.76f * tapP)
                            ),
                            size = Size(
                                isoHalfW * 2f * (0.25f + 0.76f * tapP),
                                isoHalfH * 2f * (0.25f + 0.76f * tapP)
                            ),
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                        for (l in 0 until 14) {
                            val leafAngle = l * (2f * PI.toFloat() / 14f) + tapP * 2.4f
                            val dist = isoHalfW * (0.12f + 0.72f * tapP)
                            val lx = cx + cos(leafAngle) * dist
                            val ly = cy - isoHalfH * 0.22f + sin(leafAngle) * dist * 0.55f + tapP * 22f
                            drawOval(
                                color = primarySpecies.badgeAccent.copy(alpha = 0.90f * waveAlpha),
                                topLeft = Offset(lx - 4.5.dp.toPx(), ly - 2.2.dp.toPx()),
                                size = Size(9.dp.toPx(), 4.5.dp.toPx())
                            )
                        }
                    }
                }
            }
            .testTag("isometric_forest_3d_canvas")
    ) {
        val hudFontSp = (9.5f / fontScale.coerceAtLeast(1f)).coerceIn(8f, 10f).sp

        // Top-Left 3D Village Expansion Level, Camera Angle & Zoom Status Pill
        val angleDeg = (((Math.toDegrees(yawRadians.toDouble()).toInt()) % 360) + 360) % 360
        val zoomPercent = (zoomScale * 100f).toInt()
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF041410).copy(alpha = 0.82f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Text(
                text = "Lv.${ecosystem.islandLevel} Village • ${angleDeg}° • ${zoomPercent}%",
                fontFamily = JetBrainsMonoFamily,
                fontSize = hudFontSp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Top-Right Expand / Compact 3D Viewport Button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Forest3DHudButton(
                icon = if (isExpandedViewport) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                contentDescription = if (isExpandedViewport) "Compact 3D Forest" else "Expand 3D Forest",
                tag = "forest_3d_expand_button",
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isExpandedViewport = !isExpandedViewport
                }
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
                color = Color(0xFF041410).copy(alpha = 0.82f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Text(
                    text = "Drag rotate • Pinch zoom",
                    fontSize = hudFontSp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.90f),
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
                Forest3DHudButton(
                    icon = Icons.Rounded.RotateRight,
                    contentDescription = "Rotate 3D Forest",
                    tag = "forest_3d_rotate_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        yawRadians = (yawRadians + (PI / 4.0).toFloat()) % (2f * PI.toFloat())
                    }
                )
                Forest3DHudButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Zoom Out 3D Forest",
                    tag = "forest_3d_zoom_out_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        zoomScale = (zoomScale - 0.20f).coerceIn(0.75f, 2.35f)
                        if (zoomScale <= 1.0f) {
                            panOffsetX = 0f
                            panOffsetY = 0f
                        }
                    }
                )
                Forest3DHudButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Zoom In 3D Forest",
                    tag = "forest_3d_zoom_in_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        zoomScale = (zoomScale + 0.20f).coerceIn(0.75f, 2.35f)
                    }
                )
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
            .background(Color(0xFF041410).copy(alpha = 0.90f))
            .border(1.dp, palette.emerald.copy(alpha = 0.52f), RoundedCornerShape(9.dp))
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
 * Hardware-accelerated 3D Isometric Forest & Village Sanctuary Card for the Insights screen.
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
            // 1. Adaptive Header Block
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
                            text = "3D Forest & Village",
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
                                    text = if (ecosystem.isLumberjackActive) "Logger Alert" else "Lv.${ecosystem.islandLevel} 3D Land",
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
                                "${ecosystem.healthyTrees} tree${if (ecosystem.healthyTrees == 1) "" else "s"} • ${maxOf(1, ecosystem.unlockedBuildings.size)}/4 buildings • ${ecosystem.unlockedAnimals.size}/4 wildlife"
                            else ->
                                "Grow trees to expand your 3D island, village huts & wildlife"
                        },
                        fontSize = subtitleSp,
                        color = if (ecosystem.isLumberjackActive) palette.coral else palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Large Auto-Expanding 3D Cartoon-Realistic Forest & Village Viewport
            InteractiveForest3DViewport(
                ecosystem = ecosystem,
                primarySpecies = primarySpecies,
                viewportHeight = 326.dp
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

            // 4. Progressive 3D Village Buildings & Wildlife Unlock Badges
            val chipTextSp = (10.5f / fontScale.coerceAtLeast(1f)).coerceIn(9.2f, 11.2f).sp
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ForestVillageBuilding.entries.forEach { bldg ->
                    val isUnlocked = ecosystem.unlockedBuildings.contains(bldg) ||
                        (bldg == ForestVillageBuilding.WOODEN_HUT && ecosystem.healthyTrees >= 0)
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (isUnlocked) {
                            bldg.accentColor.copy(alpha = 0.16f)
                        } else {
                            palette.elevated.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isUnlocked) bldg.accentColor.copy(alpha = 0.50f)
                            else palette.border.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isUnlocked) bldg.accentColor
                                        else palette.inkSubtle.copy(alpha = 0.45f)
                                    )
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isUnlocked) {
                                    bldg.displayName
                                } else {
                                    "${bldg.displayName} (${bldg.requiredTrees} trees)"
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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

            // 5. Four Sanctuary Metrics Row (Trees, Stumps, Focus, Streak)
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
 * Draws a multi-tier 3D terraced hill mound with cartoon earth riser and sunlit grass rim.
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
        projectIsoY(wx, wy, wz * 0.55f, cosYaw, sinYaw, cy, isoHalfH)
    )
    val w1 = isoHalfW * rxRatio * 2f
    val h1 = isoHalfH * ryRatio * 2f

    // 3D earth terrace riser wall below the hill top
    drawOval(
        color = Color(0xFF432D22).copy(alpha = 0.78f),
        topLeft = Offset(shadowCenter.x - w1 * 0.5f, shadowCenter.y - h1 * 0.46f),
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
        style = Stroke(width = 1.4.dp.toPx())
    )

    val upperCenter = Offset(
        projectIsoX(wx, wy, cosYaw, sinYaw, cx, isoHalfW),
        projectIsoY(wx, wy, wz, cosYaw, sinYaw, cy, isoHalfH)
    )
    val w2 = w1 * 0.68f
    val h2 = h1 * 0.68f
    drawOval(
        color = Color(0xFF28B482).copy(alpha = 0.85f),
        topLeft = Offset(upperCenter.x - w2 * 0.5f, upperCenter.y - h2 * 0.5f),
        size = Size(w2, h2)
    )
    drawOval(
        color = rimColor.copy(alpha = 0.65f),
        topLeft = Offset(upperCenter.x - w2 * 0.5f, upperCenter.y - h2 * 0.5f),
        size = Size(w2, h2),
        style = Stroke(width = 1.1.dp.toPx())
    )
}

/**
 * Draws an individual 3D scenic prop (Mossy Boulder, Stone Lantern, Wildflower Patch, Glowing Crystal, or Wooden Picket Fence).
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
            // 3D Mossy Boulder with cartoon outline & faceted highlight
            val rW = unitScale * 0.42f
            val rH = unitScale * 0.28f
            drawOval(
                color = Color.Black.copy(alpha = 0.32f),
                topLeft = Offset(px - rW * 0.54f, py - rH * 0.35f),
                size = Size(rW * 1.08f, rH * 0.68f)
            )
            drawOval(
                color = Color(0xFF1E293B),
                topLeft = Offset(px - rW * 0.54f, py - rH * 0.89f),
                size = Size(rW * 1.08f, rH * 1.08f)
            )
            drawOval(
                color = Color(0xFF64748B),
                topLeft = Offset(px - rW * 0.5f, py - rH * 0.85f),
                size = Size(rW, rH)
            )
            drawOval(
                color = Color(0xFF10B981),
                topLeft = Offset(px - rW * 0.36f, py - rH * 0.88f),
                size = Size(rW * 0.68f, rH * 0.50f)
            )
        }

        1 -> {
            // Glowing Japanese-style Sanctuary Stone Lantern
            val lScale = unitScale * 0.46f
            drawOval(
                color = Color.Black.copy(alpha = 0.30f),
                topLeft = Offset(px - lScale * 0.30f, py - lScale * 0.08f),
                size = Size(lScale * 0.60f, lScale * 0.20f)
            )
            drawRoundRect(
                color = Color(0xFF475569),
                topLeft = Offset(px - lScale * 0.18f, py - lScale * 0.76f),
                size = Size(lScale * 0.36f, lScale * 0.76f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawOval(
                color = Color(0xFF94A3B8),
                topLeft = Offset(px - lScale * 0.36f, py - lScale * 0.86f),
                size = Size(lScale * 0.72f, lScale * 0.22f)
            )
            drawCircle(
                color = Color(0xFFF5C451).copy(alpha = 0.42f),
                radius = lScale * 0.62f,
                center = Offset(px, py - lScale * 0.56f)
            )
            drawCircle(
                color = Color(0xFFFEF08A),
                radius = lScale * 0.20f,
                center = Offset(px, py - lScale * 0.56f)
            )
        }

        2 -> {
            // Cartoon Wildflower & Blossom Patch
            val fColor = if (propIndex % 2 == 0) Color(0xFFF472B6) else Color(0xFFFDE047)
            for (fl in -1..1) {
                val fx = px + fl * unitScale * 0.15f
                val fy = py - (fl % 2) * unitScale * 0.09f
                val r = max(2.2f * densityPx, unitScale * 0.085f)
                drawCircle(color = Color(0xFF064E3B), radius = r * 1.25f, center = Offset(fx, fy))
                drawCircle(color = fColor, radius = r, center = Offset(fx, fy))
                drawCircle(color = Color.White, radius = r * 0.38f, center = Offset(fx, fy))
            }
        }

        3 -> {
            // Glowing Bioluminescent Crystal Cluster
            val cColor = if (propIndex % 2 == 0) Color(0xFF34D399) else Color(0xFF38BDF8)
            val cH = unitScale * 0.40f
            drawCircle(
                color = cColor.copy(alpha = 0.32f),
                radius = cH * 0.95f,
                center = Offset(px, py - cH * 0.4f)
            )
            drawLine(
                color = Color(0xFF0F172A),
                start = Offset(px, py),
                end = Offset(px, py - cH),
                strokeWidth = max(3.2f, unitScale * 0.13f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = cColor,
                start = Offset(px, py),
                end = Offset(px, py - cH),
                strokeWidth = max(2.2f, unitScale * 0.095f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(px - unitScale * 0.09f, py),
                end = Offset(px - unitScale * 0.15f, py - cH * 0.70f),
                strokeWidth = max(1.6f, unitScale * 0.065f),
                cap = StrokeCap.Round
            )
        }

        else -> {
            // 3D Rustic Wooden Picket Fence Segment
            val fenceW = unitScale * 0.44f
            val fenceH = unitScale * 0.24f
            val railStroke = max(1.6f, unitScale * 0.048f)
            drawLine(
                color = Color(0xFF78350F),
                start = Offset(px - fenceW * 0.5f, py - fenceH * 0.4f),
                end = Offset(px + fenceW * 0.5f, py - fenceH * 0.65f),
                strokeWidth = railStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF92400E),
                start = Offset(px - fenceW * 0.5f, py - fenceH * 0.75f),
                end = Offset(px + fenceW * 0.5f, py - fenceH * 1.0f),
                strokeWidth = railStroke,
                cap = StrokeCap.Round
            )
            for (post in -1..1) {
                val postX = px + post * fenceW * 0.42f
                val postBaseY = py - (post + 1) * fenceH * 0.12f
                drawLine(
                    color = Color(0xFFD97706),
                    start = Offset(postX, postBaseY),
                    end = Offset(postX, postBaseY - fenceH * 0.95f),
                    strokeWidth = max(2.0f, unitScale * 0.06f),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Tier 1 Building (1+ Trees): Draws a Cozy 3D Isometric Wooden Log Forest Hut
 * with volumetric 3D front & side walls, pitched shingle gable roof, warm glowing window,
 * wooden door, and stone chimney with animated rising smoke puffs!
 */
private fun DrawScope.drawIsometric3DWoodenHut(
    base: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    val w = scale * 0.88f
    val h = scale * 0.56f
    val outline = Stroke(width = max(1.3f, scale * 0.036f), join = StrokeJoin.Round, cap = StrokeCap.Round)

    // Ground shadow & stone foundation pad
    drawOval(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(base.x - w * 0.65f, base.y - h * 0.25f),
        size = Size(w * 1.30f, h * 0.55f)
    )
    drawOval(
        color = Color(0xFF64748B),
        topLeft = Offset(base.x - w * 0.56f, base.y - h * 0.22f),
        size = Size(w * 1.12f, h * 0.42f)
    )

    // 3D Stone Chimney on the back-right with animated puffing white smoke rings
    val chimX = base.x + w * 0.26f
    val chimTopY = base.y - h * 1.38f
    drawRoundRect(
        color = Color(0xFF475569),
        topLeft = Offset(chimX - w * 0.09f, chimTopY),
        size = Size(w * 0.18f, h * 0.75f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    drawRoundRect(
        color = Color(0xFF94A3B8),
        topLeft = Offset(chimX - w * 0.11f, chimTopY - h * 0.06f),
        size = Size(w * 0.22f, h * 0.09f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    for (p in 0..2) {
        val smokeT = ((phase / (2f * PI.toFloat())) + p * 0.33f) % 1f
        val sx = chimX + sin(phase * 1.8f + p) * scale * 0.10f * smokeT + scale * 0.08f * smokeT
        val sy = chimTopY - scale * (0.08f + 0.46f * smokeT)
        val sr = scale * (0.065f + 0.095f * smokeT)
        drawCircle(
            color = Color.White.copy(alpha = (1f - smokeT) * 0.62f),
            radius = sr,
            center = Offset(sx, sy)
        )
    }

    // Left 3D Isometric Wall (Sunlit warm honey log wall)
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x - w * 0.46f, base.y - h * 0.12f)
    scratch.buildingPath.lineTo(base.x, base.y + h * 0.10f)
    scratch.buildingPath.lineTo(base.x, base.y - h * 0.58f)
    scratch.buildingPath.lineTo(base.x - w * 0.46f, base.y - h * 0.78f)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFD97706))
    drawPath(path = scratch.buildingPath, color = Color(0xFF3E1F0D), style = outline)

    // Right 3D Isometric Wall (Rich shaded timber wall + gable triangle)
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x, base.y + h * 0.10f)
    scratch.buildingPath.lineTo(base.x + w * 0.46f, base.y - h * 0.12f)
    scratch.buildingPath.lineTo(base.x + w * 0.46f, base.y - h * 0.78f)
    scratch.buildingPath.lineTo(base.x + w * 0.23f, base.y - h * 1.16f)
    scratch.buildingPath.lineTo(base.x, base.y - h * 0.58f)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFB45309))
    drawPath(path = scratch.buildingPath, color = Color(0xFF3E1F0D), style = outline)

    // Arched Wooden Door on the right wall
    drawRoundRect(
        color = Color(0xFF451A03),
        topLeft = Offset(base.x + w * 0.14f, base.y - h * 0.48f),
        size = Size(w * 0.18f, h * 0.46f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    drawCircle(
        color = Color(0xFFFBBF24),
        radius = max(1.4f, scale * 0.025f),
        center = Offset(base.x + w * 0.27f, base.y - h * 0.25f)
    )

    // Glowing Warm Amber Window on the left wall
    val winGlow = 0.88f + 0.12f * sin(phase * 3.0f)
    val winCenter = Offset(base.x - w * 0.23f, base.y - h * 0.44f)
    drawCircle(
        color = Color(0xFFF59E0B).copy(alpha = 0.34f * winGlow),
        radius = scale * 0.24f,
        center = winCenter
    )
    drawRoundRect(
        color = Color(0xFFFEF08A),
        topLeft = Offset(winCenter.x - w * 0.11f, winCenter.y - h * 0.14f),
        size = Size(w * 0.22f, h * 0.26f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(
        color = Color(0xFF451A03),
        topLeft = Offset(winCenter.x - w * 0.11f, winCenter.y - h * 0.14f),
        size = Size(w * 0.22f, h * 0.26f),
        cornerRadius = CornerRadius(3f, 3f),
        style = outline
    )

    // Overhanging 3D Pitched Shingle Gable Roof
    scratch.roofPath.reset()
    scratch.roofPath.moveTo(base.x - w * 0.56f, base.y - h * 0.72f)
    scratch.roofPath.lineTo(base.x + w * 0.04f, base.y - h * 0.48f)
    scratch.roofPath.lineTo(base.x + w * 0.26f, base.y - h * 1.24f)
    scratch.roofPath.lineTo(base.x - w * 0.28f, base.y - h * 1.38f)
    scratch.roofPath.close()
    drawPath(path = scratch.roofPath, color = Color(0xFF991B1B))
    drawPath(
        path = scratch.roofPath,
        color = Color(0xFFDC2626),
        style = Stroke(width = max(1.8f, scale * 0.045f), join = StrokeJoin.Round)
    )
    drawPath(path = scratch.roofPath, color = Color(0xFF2A0A0A), style = outline)
    // Right roof eave trim
    drawLine(
        color = Color(0xFFF59E0B),
        start = Offset(base.x + w * 0.04f, base.y - h * 0.48f),
        end = Offset(base.x + w * 0.26f, base.y - h * 1.24f),
        strokeWidth = max(2.2f, scale * 0.055f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFF59E0B),
        start = Offset(base.x + w * 0.26f, base.y - h * 1.24f),
        end = Offset(base.x + w * 0.54f, base.y - h * 0.74f),
        strokeWidth = max(2.2f, scale * 0.055f),
        cap = StrokeCap.Round
    )
}

/**
 * Tier 2 Building (3+ Trees): Draws a 3D Half-Timbered Village Cottage with a
 * Continuously Spinning 3D Wooden Waterwheel dipping into the river stream!
 */
private fun DrawScope.drawIsometric3DTimberCottageMill(
    base: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    val w = scale * 0.94f
    val h = scale * 0.60f
    val outline = Stroke(width = max(1.3f, scale * 0.036f), join = StrokeJoin.Round, cap = StrokeCap.Round)

    drawOval(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(base.x - w * 0.68f, base.y - h * 0.25f),
        size = Size(w * 1.36f, h * 0.56f)
    )

    // Left 3D Cream-Plaster & Timber Wall
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x - w * 0.48f, base.y - h * 0.12f)
    scratch.buildingPath.lineTo(base.x, base.y + h * 0.12f)
    scratch.buildingPath.lineTo(base.x, base.y - h * 0.62f)
    scratch.buildingPath.lineTo(base.x - w * 0.48f, base.y - h * 0.82f)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFFEF3C7))
    drawPath(path = scratch.buildingPath, color = Color(0xFF451A03), style = outline)

    // Half-timber dark wood cross beam on left wall
    drawLine(
        color = Color(0xFF78350F),
        start = Offset(base.x - w * 0.48f, base.y - h * 0.45f),
        end = Offset(base.x, base.y - h * 0.24f),
        strokeWidth = max(1.6f, scale * 0.042f)
    )

    // Right 3D Shaded Cream Wall
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x, base.y + h * 0.12f)
    scratch.buildingPath.lineTo(base.x + w * 0.46f, base.y - h * 0.12f)
    scratch.buildingPath.lineTo(base.x + w * 0.46f, base.y - h * 0.82f)
    scratch.buildingPath.lineTo(base.x + w * 0.23f, base.y - h * 1.24f)
    scratch.buildingPath.lineTo(base.x, base.y - h * 0.62f)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFFDE68A))
    drawPath(path = scratch.buildingPath, color = Color(0xFF451A03), style = outline)

    // Glowing Cottage Window with Flower Box
    val winCenter = Offset(base.x + w * 0.23f, base.y - h * 0.48f)
    drawRoundRect(
        color = Color(0xFFFEF08A),
        topLeft = Offset(winCenter.x - w * 0.11f, winCenter.y - h * 0.16f),
        size = Size(w * 0.22f, h * 0.28f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(
        color = Color(0xFF451A03),
        topLeft = Offset(winCenter.x - w * 0.11f, winCenter.y - h * 0.16f),
        size = Size(w * 0.22f, h * 0.28f),
        cornerRadius = CornerRadius(3f, 3f),
        style = outline
    )
    // Flower box under window
    drawCircle(color = Color(0xFFF43F5E), radius = scale * 0.042f, center = Offset(winCenter.x - w * 0.06f, winCenter.y + h * 0.15f))
    drawCircle(color = Color(0xFF10B981), radius = scale * 0.042f, center = Offset(winCenter.x, winCenter.y + h * 0.15f))
    drawCircle(color = Color(0xFFF43F5E), radius = scale * 0.042f, center = Offset(winCenter.x + w * 0.06f, winCenter.y + h * 0.15f))

    //Emerald-Teal & Terracotta Pitched Cottage Roof
    scratch.roofPath.reset()
    scratch.roofPath.moveTo(base.x - w * 0.56f, base.y - h * 0.76f)
    scratch.roofPath.lineTo(base.x + w * 0.04f, base.y - h * 0.52f)
    scratch.roofPath.lineTo(base.x + w * 0.25f, base.y - h * 1.30f)
    scratch.roofPath.lineTo(base.x - w * 0.30f, base.y - h * 1.44f)
    scratch.roofPath.close()
    drawPath(path = scratch.roofPath, color = Color(0xFF047857))
    drawPath(path = scratch.roofPath, color = Color(0xFF064E3B), style = outline)
    drawLine(
        color = Color(0xFFFBBF24),
        start = Offset(base.x + w * 0.04f, base.y - h * 0.52f),
        end = Offset(base.x + w * 0.25f, base.y - h * 1.30f),
        strokeWidth = max(2.0f, scale * 0.05f),
        cap = StrokeCap.Round
    )

    // Animated 3D Rotating Wooden Waterwheel on the river-facing side of the cottage
    val wheelCenter = Offset(base.x - w * 0.36f, base.y - h * 0.22f)
    val wheelR = scale * 0.28f
    drawCircle(
        color = Color(0xFF451A03),
        radius = wheelR,
        center = wheelCenter,
        style = Stroke(width = max(2.4f, scale * 0.065f))
    )
    drawCircle(
        color = Color(0xFFD97706),
        radius = wheelR,
        center = wheelCenter,
        style = Stroke(width = max(1.4f, scale * 0.038f))
    )
    for (spoke in 0 until 4) {
        val ang = phase * 1.8f + spoke * (PI.toFloat() / 4f)
        val dx = cos(ang) * wheelR
        val dy = sin(ang) * wheelR
        drawLine(
            color = Color(0xFFB45309),
            start = Offset(wheelCenter.x - dx, wheelCenter.y - dy),
            end = Offset(wheelCenter.x + dx, wheelCenter.y + dy),
            strokeWidth = max(1.5f, scale * 0.04f),
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = Color(0xFFFDE047), radius = wheelR * 0.22f, center = wheelCenter)
    // Water droplets splashing off the spinning waterwheel
    val splashX = wheelCenter.x - wheelR * 0.75f
    val splashY = wheelCenter.y + wheelR * 0.70f + sin(phase * 4f) * scale * 0.04f
    drawCircle(color = Color(0xFFBAE6FD), radius = max(1.5f, scale * 0.042f), center = Offset(splashX, splashY))
}

/**
 * Tier 3 Building (6+ Trees): Draws a 3D Two-Story Village Homestead House with Stone Ground Floor,
 * Timber Second Story, Balcony, and Slate-Blue Peaked Roof!
 */
private fun DrawScope.drawIsometric3DTwoStoryHouse(
    base: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    val w = scale * 0.92f
    val h = scale * 0.82f
    val outline = Stroke(width = max(1.3f, scale * 0.035f), join = StrokeJoin.Round, cap = StrokeCap.Round)

    drawOval(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(base.x - w * 0.66f, base.y - h * 0.18f),
        size = Size(w * 1.32f, h * 0.42f)
    )

    // Left 2-Story Wall (Stone lower + Warm Cream upper)
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x - w * 0.46f, base.y - h * 0.08f)
    scratch.buildingPath.lineTo(base.x, base.y + h * 0.10f)
    scratch.buildingPath.lineTo(base.x, base.y - h * 0.76f)
    scratch.buildingPath.lineTo(base.x - w * 0.46f, base.y - h * 0.92f)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFFDE68A))
    drawPath(path = scratch.buildingPath, color = Color(0xFF3E1F0D), style = outline)

    // Right 2-Story Wall
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x, base.y + h * 0.10f)
    scratch.buildingPath.lineTo(base.x + w * 0.46f, base.y - h * 0.08f)
    scratch.buildingPath.lineTo(base.x + w * 0.46f, base.y - h * 0.92f)
    scratch.buildingPath.lineTo(base.x + w * 0.23f, base.y - h * 1.28f)
    scratch.buildingPath.lineTo(base.x, base.y - h * 0.76f)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFF59E0B))
    drawPath(path = scratch.buildingPath, color = Color(0xFF3E1F0D), style = outline)

    // Wooden balcony rail separating 1st & 2nd floor
    drawLine(
        color = Color(0xFF78350F),
        start = Offset(base.x - w * 0.48f, base.y - h * 0.48f),
        end = Offset(base.x + w * 0.02f, base.y - h * 0.30f),
        strokeWidth = max(2.0f, scale * 0.055f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF78350F),
        start = Offset(base.x, base.y - h * 0.30f),
        end = Offset(base.x + w * 0.48f, base.y - h * 0.48f),
        strokeWidth = max(2.0f, scale * 0.055f),
        cap = StrokeCap.Round
    )

    // Glowing upper & lower story windows
    val winGlow = 0.88f + 0.12f * sin(phase * 2.6f)
    val windows = arrayOf(
        Offset(base.x - w * 0.23f, base.y - h * 0.64f),
        Offset(base.x - w * 0.23f, base.y - h * 0.26f),
        Offset(base.x + w * 0.23f, base.y - h * 0.68f)
    )
    for (wc in windows) {
        drawRoundRect(
            color = Color(0xFFFEF08A).copy(alpha = winGlow),
            topLeft = Offset(wc.x - w * 0.09f, wc.y - h * 0.10f),
            size = Size(w * 0.18f, h * 0.18f),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawRoundRect(
            color = Color(0xFF451A03),
            topLeft = Offset(wc.x - w * 0.09f, wc.y - h * 0.10f),
            size = Size(w * 0.18f, h * 0.18f),
            cornerRadius = CornerRadius(2.5f, 2.5f),
            style = outline
        )
    }

    // Royal Slate-Blue Peaked Roof
    scratch.roofPath.reset()
    scratch.roofPath.moveTo(base.x - w * 0.56f, base.y - h * 0.86f)
    scratch.roofPath.lineTo(base.x + w * 0.04f, base.y - h * 0.68f)
    scratch.roofPath.lineTo(base.x + w * 0.25f, base.y - h * 1.34f)
    scratch.roofPath.lineTo(base.x - w * 0.28f, base.y - h * 1.46f)
    scratch.roofPath.close()
    drawPath(path = scratch.roofPath, color = Color(0xFF1D4ED8))
    drawPath(path = scratch.roofPath, color = Color(0xFF0F172A), style = outline)
    drawLine(
        color = Color(0xFFFBBF24),
        start = Offset(base.x + w * 0.04f, base.y - h * 0.68f),
        end = Offset(base.x + w * 0.25f, base.y - h * 1.34f),
        strokeWidth = max(2.0f, scale * 0.05f),
        cap = StrokeCap.Round
    )
}

/**
 * Tier 3 Building (6+ Trees): Draws a 3D Cartoon-Realistic Stone Guard Watchtower
 * with battlements, conical turret roof, and fluttering golden flag!
 */
private fun DrawScope.drawIsometric3DWatchtower(
    base: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    val towerW = scale * 0.44f
    val towerH = scale * 0.95f
    val outline = Stroke(width = max(1.3f, scale * 0.035f), join = StrokeJoin.Round, cap = StrokeCap.Round)

    drawOval(
        color = Color.Black.copy(alpha = 0.38f),
        topLeft = Offset(base.x - towerW * 0.85f, base.y - towerW * 0.30f),
        size = Size(towerW * 1.70f, towerW * 0.65f)
    )

    // Cylindrical 3D Stone Tower Column
    drawRoundRect(
        color = Color(0xFF64748B),
        topLeft = Offset(base.x - towerW * 0.5f, base.y - towerH),
        size = Size(towerW, towerH),
        cornerRadius = CornerRadius(towerW * 0.25f, towerW * 0.25f)
    )
    drawRoundRect(
        color = Color(0xFF94A3B8),
        topLeft = Offset(base.x - towerW * 0.42f, base.y - towerH),
        size = Size(towerW * 0.44f, towerH),
        cornerRadius = CornerRadius(towerW * 0.15f, towerW * 0.15f)
    )
    drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(base.x - towerW * 0.5f, base.y - towerH),
        size = Size(towerW, towerH),
        cornerRadius = CornerRadius(towerW * 0.25f, towerW * 0.25f),
        style = outline
    )

    // Glowing watchtower beacon window
    drawCircle(
        color = Color(0xFFFEF08A),
        radius = towerW * 0.18f,
        center = Offset(base.x, base.y - towerH * 0.68f)
    )

    // Conical Turret Roof
    val roofBaseY = base.y - towerH * 0.96f
    val apexY = roofBaseY - scale * 0.52f
    scratch.roofPath.reset()
    scratch.roofPath.moveTo(base.x, apexY)
    scratch.roofPath.lineTo(base.x - towerW * 0.72f, roofBaseY)
    scratch.roofPath.quadraticTo(base.x, roofBaseY + scale * 0.10f, base.x + towerW * 0.72f, roofBaseY)
    scratch.roofPath.close()
    drawPath(path = scratch.roofPath, color = Color(0xFF2563EB))
    drawPath(path = scratch.roofPath, color = Color(0xFF0F172A), style = outline)

    // Fluttering Golden Flag Pennant at the Spire
    val flagWave = sin(phase * 3.5f) * scale * 0.06f
    drawLine(
        color = Color(0xFFFDE047),
        start = Offset(base.x, apexY),
        end = Offset(base.x, apexY - scale * 0.22f),
        strokeWidth = max(1.5f, scale * 0.04f),
        cap = StrokeCap.Round
    )
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x, apexY - scale * 0.22f)
    scratch.buildingPath.lineTo(base.x + scale * 0.24f, apexY - scale * 0.15f + flagWave)
    scratch.buildingPath.lineTo(base.x, apexY - scale * 0.09f)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFF59E0B))
}

/**
 * Tier 4 Building (10+ Trees): Draws a 3D Hilltop Windmill with 4 Continuously Spinning Canvas Sails!
 */
private fun DrawScope.drawIsometric3DWindmill(
    base: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    val baseW = scale * 0.54f
    val topW = scale * 0.34f
    val towerH = scale * 0.98f
    val outline = Stroke(width = max(1.3f, scale * 0.036f), join = StrokeJoin.Round, cap = StrokeCap.Round)

    drawOval(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(base.x - baseW * 0.80f, base.y - baseW * 0.26f),
        size = Size(baseW * 1.60f, baseW * 0.54f)
    )

    // Tapered 3D Windmill Tower Body
    scratch.buildingPath.reset()
    scratch.buildingPath.moveTo(base.x - baseW * 0.5f, base.y)
    scratch.buildingPath.lineTo(base.x + baseW * 0.5f, base.y)
    scratch.buildingPath.lineTo(base.x + topW * 0.5f, base.y - towerH)
    scratch.buildingPath.lineTo(base.x - topW * 0.5f, base.y - towerH)
    scratch.buildingPath.close()
    drawPath(path = scratch.buildingPath, color = Color(0xFFFEF3C7))
    drawPath(path = scratch.buildingPath, color = Color(0xFF451A03), style = outline)

    // Domed Crimson Windmill Cap
    drawArc(
        color = Color(0xFFDC2626),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(base.x - topW * 0.62f, base.y - towerH - topW * 0.55f),
        size = Size(topW * 1.24f, topW * 1.10f)
    )

    // Arched door & window
    drawRoundRect(
        color = Color(0xFF78350F),
        topLeft = Offset(base.x - baseW * 0.16f, base.y - towerH * 0.34f),
        size = Size(baseW * 0.32f, towerH * 0.34f),
        cornerRadius = CornerRadius(baseW * 0.15f, baseW * 0.15f)
    )
    drawCircle(
        color = Color(0xFFFEF08A),
        radius = scale * 0.08f,
        center = Offset(base.x, base.y - towerH * 0.60f)
    )

    // 4 Continuously Rotating Windmill Sails
    val hub = Offset(base.x, base.y - towerH * 0.88f)
    val sailLen = scale * 0.68f
    for (b in 0 until 4) {
        val ang = phase * 1.35f + b * (PI.toFloat() / 2f)
        val tipX = hub.x + cos(ang) * sailLen
        val tipY = hub.y + sin(ang) * sailLen
        val perpX = -sin(ang) * scale * 0.11f
        val perpY = cos(ang) * scale * 0.11f

        // Sail canvas blade polygon
        scratch.roofPath.reset()
        scratch.roofPath.moveTo(hub.x + cos(ang) * scale * 0.12f, hub.y + sin(ang) * scale * 0.12f)
        scratch.roofPath.lineTo(tipX, tipY)
        scratch.roofPath.lineTo(tipX + perpX, tipY + perpY)
        scratch.roofPath.lineTo(hub.x + cos(ang) * scale * 0.12f + perpX, hub.y + sin(ang) * scale * 0.12f + perpY)
        scratch.roofPath.close()
        drawPath(path = scratch.roofPath, color = Color(0xFFFFFBEB).copy(alpha = 0.92f))
        drawPath(path = scratch.roofPath, color = Color(0xFF92400E), style = outline)

        // Main timber spar
        drawLine(
            color = Color(0xFF451A03),
            start = hub,
            end = Offset(tipX, tipY),
            strokeWidth = max(2.0f, scale * 0.052f),
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = Color(0xFFF59E0B), radius = scale * 0.085f, center = hub)
    drawCircle(color = Color(0xFF451A03), radius = scale * 0.085f, center = hub, style = outline)
}

/**
 * Draws an animated friendly Forest Villager strolling peacefully along the village paths.
 */
private fun DrawScope.drawAnimatedForestVillager(
    pos: Offset,
    scale: Float,
    phase: Float,
    variant: Int
) {
    val bobY = abs(sin(phase * 3.2f)) * scale * 0.07f
    val vx = pos.x
    val vy = pos.y - bobY

    drawOval(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(vx - scale * 0.24f, pos.y - scale * 0.08f),
        size = Size(scale * 0.48f, scale * 0.18f)
    )
    // Tunic / Cloak
    val tunicColor = if (variant % 2 == 0) Color(0xFF10B981) else Color(0xFF38BDF8)
    drawRoundRect(
        color = tunicColor,
        topLeft = Offset(vx - scale * 0.16f, vy - scale * 0.52f),
        size = Size(scale * 0.32f, scale * 0.36f),
        cornerRadius = CornerRadius(scale * 0.10f, scale * 0.10f)
    )
    // Head & Straw Sun Hat
    val headCenter = Offset(vx, vy - scale * 0.64f)
    drawCircle(color = Color(0xFFFDE68A), radius = scale * 0.13f, center = headCenter)
    drawOval(
        color = Color(0xFFF59E0B),
        topLeft = Offset(headCenter.x - scale * 0.22f, headCenter.y - scale * 0.16f),
        size = Size(scale * 0.44f, scale * 0.14f)
    )
    // Warm handheld lantern
    val lanternPos = Offset(vx + scale * 0.20f, vy - scale * 0.36f)
    drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.38f), radius = scale * 0.22f, center = lanternPos)
    drawCircle(color = Color(0xFFFEF08A), radius = scale * 0.075f, center = lanternPos)
}

/**
 * Draws a sculpted 3D Wooden Sanctuary Pavilion / Grand Pagoda Villa on the Northern Ridge Overlook.
 */
private fun DrawScope.drawIsometric3DSanctuaryPavilion(
    base: Offset,
    scale: Float,
    phase: Float,
    isGrandVilla: Boolean,
    scratch: ForestLandScratch
) {
    val outline = Stroke(width = max(1.3f, scale * 0.036f), join = StrokeJoin.Round, cap = StrokeCap.Round)

    // Stone foundation platform shadow & base steps
    drawOval(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(base.x - scale * 0.72f, base.y - scale * 0.18f),
        size = Size(scale * 1.44f, scale * 0.40f)
    )
    drawRoundRect(
        color = Color(0xFF475569),
        topLeft = Offset(base.x - scale * 0.58f, base.y - scale * 0.15f),
        size = Size(scale * 1.16f, scale * 0.22f),
        cornerRadius = CornerRadius(scale * 0.06f, scale * 0.06f)
    )
    drawRoundRect(
        color = Color(0xFF94A3B8),
        topLeft = Offset(base.x - scale * 0.48f, base.y - scale * 0.20f),
        size = Size(scale * 0.96f, scale * 0.11f),
        cornerRadius = CornerRadius(scale * 0.04f, scale * 0.04f)
    )

    // Inner glowing Shoji Sanctuary Chamber when upgraded or night lit
    val lanternPulse = 0.86f + 0.14f * sin(phase * 2.4f)
    drawRoundRect(
        color = Color(0xFFFEF3C7).copy(alpha = 0.90f),
        topLeft = Offset(base.x - scale * 0.34f, base.y - scale * 0.62f),
        size = Size(scale * 0.68f, scale * 0.46f),
        cornerRadius = CornerRadius(scale * 0.04f, scale * 0.04f)
    )
    drawRoundRect(
        color = Color(0xFF78350F),
        topLeft = Offset(base.x - scale * 0.34f, base.y - scale * 0.62f),
        size = Size(scale * 0.68f, scale * 0.46f),
        cornerRadius = CornerRadius(scale * 0.04f, scale * 0.04f),
        style = outline
    )

    // Crimson sanctuary pillars
    val pillarH = scale * 0.54f
    val pillarStroke = max(2.2f, scale * 0.088f)
    val pillarOffsets = floatArrayOf(-0.38f, -0.15f, 0.15f, 0.38f)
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

    // Warm glowing sanctuary lantern suspended in the center
    val lanternCenter = Offset(base.x, base.y - scale * 0.40f)
    drawCircle(
        color = Color(0xFFF5C451).copy(alpha = 0.45f * lanternPulse),
        radius = scale * 0.38f,
        center = lanternCenter
    )
    drawCircle(
        color = Color(0xFFFEF08A),
        radius = scale * 0.12f,
        center = lanternCenter
    )

    // Lower curved pagoda roof eave
    val roofBaseY = base.y - scale * 0.62f
    scratch.pavilionPath.reset()
    scratch.pavilionPath.moveTo(base.x - scale * 0.76f, roofBaseY)
    scratch.pavilionPath.quadraticTo(base.x, roofBaseY - scale * 0.38f, base.x + scale * 0.76f, roofBaseY)
    scratch.pavilionPath.quadraticTo(base.x, roofBaseY - scale * 0.06f, base.x - scale * 0.76f, roofBaseY)
    scratch.pavilionPath.close()
    drawPath(path = scratch.pavilionPath, color = Color(0xFF1E293B))
    drawPath(
        path = scratch.pavilionPath,
        color = Color(0xFFFBBF24),
        style = Stroke(width = max(1.6f, scale * 0.048f))
    )

    // Upper pagoda roof tier & golden spire finial
    val upperRoofY = roofBaseY - scale * 0.24f
    scratch.pavilionPath.reset()
    scratch.pavilionPath.moveTo(base.x - scale * 0.52f, upperRoofY)
    scratch.pavilionPath.quadraticTo(base.x, upperRoofY - scale * 0.32f, base.x + scale * 0.52f, upperRoofY)
    scratch.pavilionPath.close()
    drawPath(path = scratch.pavilionPath, color = if (isGrandVilla) Color(0xFFB91C1C) else Color(0xFF334155))
    drawPath(
        path = scratch.pavilionPath,
        color = Color(0xFFFBBF24),
        style = Stroke(width = max(1.4f, scale * 0.042f))
    )
    drawCircle(
        color = Color(0xFFFDE047),
        radius = max(2.2f, scale * 0.078f),
        center = Offset(base.x, upperRoofY - scale * 0.23f)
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
    drawOval(
        color = Color(0xFFF59E0B).copy(alpha = 0.30f * flicker),
        topLeft = Offset(base.x - scale * 0.96f, base.y - scale * 0.38f),
        size = Size(scale * 1.92f, scale * 0.76f)
    )
    drawLine(
        color = Color(0xFF78350F),
        start = Offset(base.x - scale * 0.34f, base.y + scale * 0.05f),
        end = Offset(base.x + scale * 0.34f, base.y - scale * 0.12f),
        strokeWidth = max(2.2f, scale * 0.15f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF92400E),
        start = Offset(base.x - scale * 0.32f, base.y - scale * 0.12f),
        end = Offset(base.x + scale * 0.32f, base.y + scale * 0.05f),
        strokeWidth = max(2.2f, scale * 0.15f),
        cap = StrokeCap.Round
    )
    for (s in 0..4) {
        val ang = s * (PI.toFloat() / 2.5f)
        drawCircle(
            color = Color(0xFF94A3B8),
            radius = scale * 0.12f,
            center = Offset(base.x + cos(ang) * scale * 0.38f, base.y + sin(ang) * scale * 0.15f)
        )
    }
    val flameSway = sin(phase * 4.5f) * scale * 0.08f
    drawCircle(
        color = Color(0xFFF97316),
        radius = scale * 0.29f * flicker,
        center = Offset(base.x + flameSway * 0.5f, base.y - scale * 0.22f)
    )
    drawCircle(
        color = Color(0xFFFEF08A),
        radius = scale * 0.17f * flicker,
        center = Offset(base.x + flameSway, base.y - scale * 0.26f)
    )
    for (sp in 0..1) {
        val sparkRise = ((phase * 0.5f + sp * 0.5f) % 1f)
        val sx = base.x + (sp * 2 - 1) * scale * 0.12f * sparkRise + flameSway
        val sy = base.y - scale * (0.34f + 0.58f * sparkRise)
        drawCircle(
            color = Color(0xFFFEF08A).copy(alpha = (1f - sparkRise).coerceIn(0f, 1f)),
            radius = max(1.4f, scale * 0.055f),
            center = Offset(sx, sy)
        )
    }
}

/**
 * Draws a lush 3D cartoon forest shrub, fern & blooming sapling cluster on unplanted plots.
 */
private fun DrawScope.drawIsometric3DLushFloraPlot(
    base: Offset,
    scale: Float,
    swayX: Float,
    slotIdx: Int
) {
    drawOval(
        color = Color.Black.copy(alpha = 0.26f),
        topLeft = Offset(base.x - scale * 0.38f, base.y - scale * 0.12f),
        size = Size(scale * 0.76f, scale * 0.25f)
    )
    val outlineColor = Color(0xFF042F24)
    val deepShrub = if (slotIdx % 2 == 0) Color(0xFF059669) else Color(0xFF0D9488)
    val midShrub = if (slotIdx % 2 == 0) Color(0xFF10B981) else Color(0xFF14B8A6)
    val lightShrub = Color(0xFFA7F3D0)

    val r = scale * 0.25f
    // Cartoon outline spheres
    drawCircle(
        color = outlineColor,
        radius = r * 1.02f,
        center = Offset(base.x - r * 0.55f + swayX * 0.5f, base.y - r * 0.70f)
    )
    drawCircle(
        color = outlineColor,
        radius = r * 1.00f,
        center = Offset(base.x + r * 0.55f + swayX * 0.5f, base.y - r * 0.68f)
    )
    drawCircle(
        color = outlineColor,
        radius = r * 1.15f,
        center = Offset(base.x + swayX, base.y - r * 0.95f)
    )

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
        color = lightShrub.copy(alpha = 0.82f),
        radius = r * 0.54f,
        center = Offset(base.x + r * 0.22f + swayX, base.y - r * 1.22f)
    )

    val blossomColor = when (slotIdx % 3) {
        0 -> Color(0xFFF472B6)
        1 -> Color(0xFFFDE047)
        else -> Color(0xFF38BDF8)
    }
    drawCircle(
        color = blossomColor,
        radius = max(1.6f, r * 0.24f),
        center = Offset(base.x - r * 0.28f + swayX, base.y - r * 0.92f)
    )
}

/**
 * Draws a Cartoon-Realistic Volumetric 3D Botanical Tree:
 * - Distinct dark cartoon outline around trunk & canopy clusters so every tree stands out in 3D relief
 * - Multi-layered cel-shaded foliage domes with bright top-right key light & glossy specular highlights
 * - Species-specific geometry (Mystic Pine 4-tier alpine cones, Spirit Willow glowing cyan vines,
 *   Sakura/Jacaranda blossoms, and Golden Ginkgo/Emerald Oak ripe sanctuary fruits).
 */
private fun DrawScope.drawIsometric3DTree(
    base: Offset,
    scale: Float,
    swayX: Float,
    species: FocusTreeSpecies,
    scratch: ForestLandScratch
) {
    val outlineStroke = Stroke(
        width = max(1.4f, scale * 0.042f),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    // Isometric ground cast shadow & sunlit mossy root ring
    drawOval(
        color = Color.Black.copy(alpha = 0.44f),
        topLeft = Offset(base.x - scale * 0.52f, base.y - scale * 0.17f),
        size = Size(scale * 1.04f, scale * 0.36f)
    )
    drawOval(
        color = species.badgeAccent.copy(alpha = 0.26f),
        topLeft = Offset(base.x - scale * 0.36f, base.y - scale * 0.12f),
        size = Size(scale * 0.72f, scale * 0.24f)
    )

    // Tapered 3D trunk with flared root buttresses & cartoon outline
    val trunkH = scale * 0.60f
    val trunkBaseW = scale * 0.165f
    val topX = base.x + swayX * 0.6f
    val topY = base.y - trunkH

    scratch.treePath.reset()
    scratch.treePath.moveTo(base.x - trunkBaseW * 1.42f, base.y + scale * 0.02f)
    scratch.treePath.quadraticTo(
        base.x - trunkBaseW * 0.65f,
        base.y - trunkH * 0.45f,
        topX - trunkBaseW * 0.48f,
        topY
    )
    scratch.treePath.lineTo(topX + trunkBaseW * 0.48f, topY)
    scratch.treePath.quadraticTo(
        base.x + trunkBaseW * 0.65f,
        base.y - trunkH * 0.45f,
        base.x + trunkBaseW * 1.42f,
        base.y + scale * 0.02f
    )
    scratch.treePath.close()
    drawPath(path = scratch.treePath, color = Color(0xFF6B4423))
    drawPath(path = scratch.treePath, color = Color(0xFF28160B), style = outlineStroke)

    // Forked 3D lower branches extending into the canopy
    val branchStroke = max(1.8f, scale * 0.062f)
    drawLine(
        color = Color(0xFF4A2E16),
        start = Offset(topX, topY + trunkH * 0.24f),
        end = Offset(topX - scale * 0.26f, topY - scale * 0.06f),
        strokeWidth = branchStroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF8C5A32),
        start = Offset(topX, topY + trunkH * 0.24f),
        end = Offset(topX + scale * 0.26f, topY - scale * 0.06f),
        strokeWidth = branchStroke,
        cap = StrokeCap.Round
    )

    // Sunlit right bark highlight ridge
    drawLine(
        color = Color(0xFFC29B61),
        start = Offset(base.x + trunkBaseW * 0.52f, base.y),
        end = Offset(topX + trunkBaseW * 0.34f, topY),
        strokeWidth = max(1.6f, scale * 0.050f),
        cap = StrokeCap.Round
    )

    val primaryColor = species.badgeAccent
    val cartoonOutlineColor = Color(
        red = (primaryColor.red * 0.22f).coerceIn(0f, 1f),
        green = (primaryColor.green * 0.22f).coerceIn(0f, 1f),
        blue = (primaryColor.blue * 0.22f).coerceIn(0f, 1f),
        alpha = 0.96f
    )
    val deepColor = Color(
        red = (primaryColor.red * 0.56f).coerceIn(0f, 1f),
        green = (primaryColor.green * 0.56f).coerceIn(0f, 1f),
        blue = (primaryColor.blue * 0.56f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val highlightColor = Color(
        red = (primaryColor.red + (1f - primaryColor.red) * 0.58f).coerceIn(0f, 1f),
        green = (primaryColor.green + (1f - primaryColor.green) * 0.58f).coerceIn(0f, 1f),
        blue = (primaryColor.blue + (1f - primaryColor.blue) * 0.58f).coerceIn(0f, 1f),
        alpha = 1f
    )

    if (species == FocusTreeSpecies.MYSTIC_PINE) {
        for (tier in 0 until 4) {
            val tierBaseY = topY + scale * (0.16f - tier * 0.21f)
            val tierApexY = tierBaseY - scale * (0.46f - tier * 0.05f)
            val halfW = scale * (0.48f - tier * 0.08f)
            val tierSway = swayX * (0.45f + tier * 0.22f)

            scratch.treePath.reset()
            scratch.treePath.moveTo(base.x + tierSway, tierApexY)
            scratch.treePath.lineTo(base.x - halfW + tierSway * 0.6f, tierBaseY)
            scratch.treePath.quadraticTo(
                base.x + tierSway * 0.6f,
                tierBaseY + scale * 0.09f,
                base.x + halfW + tierSway * 0.6f,
                tierBaseY
            )
            scratch.treePath.close()
            drawPath(path = scratch.treePath, color = if (tier % 2 == 0) deepColor else primaryColor)
            drawPath(path = scratch.treePath, color = cartoonOutlineColor, style = outlineStroke)

            scratch.treePath.reset()
            scratch.treePath.moveTo(base.x + tierSway, tierApexY)
            scratch.treePath.lineTo(base.x + tierSway * 0.6f, tierBaseY + scale * 0.04f)
            scratch.treePath.lineTo(base.x + halfW * 0.85f + tierSway * 0.6f, tierBaseY - scale * 0.01f)
            scratch.treePath.close()
            drawPath(path = scratch.treePath, color = highlightColor.copy(alpha = 0.68f))
        }
        drawCircle(
            color = Color(0xFFFEF08A),
            radius = max(1.8f, scale * 0.062f),
            center = Offset(base.x + swayX, topY - scale * 0.64f)
        )
    } else {
        val crownCenter = Offset(topX + swayX * 0.4f, topY - scale * 0.22f)
        val mainR = scale * 0.48f
        val rimPad = max(1.4f, scale * 0.045f)

        // 0. Crisp Cartoon Rim Outlines around the 3D Canopy Clusters
        drawCircle(
            color = cartoonOutlineColor,
            radius = mainR * 0.86f + rimPad,
            center = Offset(crownCenter.x - mainR * 0.50f, crownCenter.y + mainR * 0.20f)
        )
        drawCircle(
            color = cartoonOutlineColor,
            radius = mainR * 0.88f + rimPad,
            center = Offset(crownCenter.x + mainR * 0.48f, crownCenter.y + mainR * 0.18f)
        )
        drawCircle(
            color = cartoonOutlineColor,
            radius = mainR + rimPad,
            center = crownCenter
        )
        drawCircle(
            color = cartoonOutlineColor,
            radius = mainR * 0.76f + rimPad,
            center = Offset(crownCenter.x, crownCenter.y - mainR * 0.36f)
        )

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

        // 2. Mid-tone volumetric foliage clusters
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
            radius = mainR * 0.76f,
            center = Offset(crownCenter.x, crownCenter.y - mainR * 0.36f)
        )

        // Spirit Willow: cascading bioluminescent cyan vines
        if (species == FocusTreeSpecies.SPIRIT_WILLOW) {
            val vineStroke = max(1.4f, scale * 0.040f)
            val vineOffsets = floatArrayOf(-0.62f, -0.34f, 0.34f, 0.62f)
            for (vo in vineOffsets) {
                val vx = crownCenter.x + mainR * vo
                val vy = crownCenter.y + mainR * 0.22f
                val vLen = mainR * 0.86f
                drawLine(
                    color = highlightColor.copy(alpha = 0.82f),
                    start = Offset(vx, vy),
                    end = Offset(vx + swayX * 0.65f, vy + vLen),
                    strokeWidth = vineStroke,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.White,
                    radius = max(1.5f, scale * 0.042f),
                    center = Offset(vx + swayX * 0.65f, vy + vLen)
                )
            }
        }

        // 3. Sunlit 3D cartoon cel-shaded specular highlight domes
        drawCircle(
            color = highlightColor.copy(alpha = 0.88f),
            radius = mainR * 0.56f,
            center = Offset(crownCenter.x + mainR * 0.20f, crownCenter.y - mainR * 0.28f)
        )
        drawCircle(
            color = highlightColor.copy(alpha = 0.68f),
            radius = mainR * 0.40f,
            center = Offset(crownCenter.x - mainR * 0.26f, crownCenter.y - mainR * 0.12f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.48f),
            radius = mainR * 0.24f,
            center = Offset(crownCenter.x + mainR * 0.26f, crownCenter.y - mainR * 0.38f)
        )

        // 4. Ripe golden & ruby cartoon sanctuary fruits with outline
        val fruitR = max(2.0f, mainR * 0.16f)
        val f1 = Offset(crownCenter.x - mainR * 0.38f, crownCenter.y + mainR * 0.14f)
        val f2 = Offset(crownCenter.x + mainR * 0.32f, crownCenter.y + mainR * 0.20f)
        val f3 = Offset(crownCenter.x - mainR * 0.06f, crownCenter.y - mainR * 0.18f)
        drawCircle(color = cartoonOutlineColor, radius = fruitR * 1.22f, center = f1)
        drawCircle(color = Color(0xFFF59E0B), radius = fruitR, center = f1)
        drawCircle(color = cartoonOutlineColor, radius = fruitR * 1.15f, center = f2)
        drawCircle(color = Color(0xFFFB7185), radius = fruitR * 0.95f, center = f2)
        drawCircle(color = cartoonOutlineColor, radius = fruitR * 1.10f, center = f3)
        drawCircle(color = Color(0xFFFEF08A), radius = fruitR * 0.88f, center = f3)
    }
}

/**
 * Draws a 3D regrowable tree stump with exposed wood rings and a green recovery shoot.
 */
private fun DrawScope.drawIsometric3DTreeStump(
    base: Offset,
    scale: Float
) {
    val stumpW = scale * 0.44f
    val stumpH = scale * 0.26f
    drawOval(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(base.x - stumpW * 0.74f, base.y - stumpH * 0.35f),
        size = Size(stumpW * 1.48f, stumpH * 0.85f)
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
        style = Stroke(width = 1.4f)
    )
    drawCircle(
        color = Color(0xFF10B981),
        radius = scale * 0.08f,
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
        color = Color.Black.copy(alpha = 0.40f),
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
 * Draws an animated 3D Cartoon Red Fox with a wagging white-tipped tail.
 */
private fun DrawScope.drawIsometricRedFox(
    pos: Offset,
    scale: Float,
    phase: Float,
    scratch: ForestLandScratch
) {
    drawOval(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(pos.x - scale * 0.36f, pos.y - scale * 0.10f),
        size = Size(scale * 0.72f, scale * 0.22f)
    )
    drawOval(
        color = Color(0xFF7C2D12),
        topLeft = Offset(pos.x - scale * 0.31f, pos.y - scale * 0.31f),
        size = Size(scale * 0.58f, scale * 0.28f)
    )
    drawOval(
        color = Color(0xFFEA580C),
        topLeft = Offset(pos.x - scale * 0.28f, pos.y - scale * 0.28f),
        size = Size(scale * 0.52f, scale * 0.24f)
    )
    val tailWag = sin(phase * 3f) * scale * 0.09f
    drawLine(
        color = Color(0xFFFB923C),
        start = Offset(pos.x - scale * 0.24f, pos.y - scale * 0.18f),
        end = Offset(pos.x - scale * 0.50f, pos.y - scale * 0.33f + tailWag),
        strokeWidth = max(2.8f, scale * 0.15f),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.White,
        radius = scale * 0.08f,
        center = Offset(pos.x - scale * 0.52f, pos.y - scale * 0.34f + tailWag)
    )
    val headCenter = Offset(pos.x + scale * 0.24f, pos.y - scale * 0.28f)
    drawCircle(color = Color(0xFFF97316), radius = scale * 0.15f, center = headCenter)
    drawCircle(color = Color.White, radius = scale * 0.06f, center = Offset(headCenter.x + scale * 0.05f, headCenter.y + scale * 0.04f))
    scratch.animalPath.reset()
    scratch.animalPath.moveTo(headCenter.x - scale * 0.06f, headCenter.y - scale * 0.08f)
    scratch.animalPath.lineTo(headCenter.x - scale * 0.02f, headCenter.y - scale * 0.25f)
    scratch.animalPath.lineTo(headCenter.x + scale * 0.06f, headCenter.y - scale * 0.08f)
    scratch.animalPath.close()
    drawPath(path = scratch.animalPath, color = Color(0xFFEA580C))
}

/**
 * Draws an animated 3D Cartoon Forest Deer with golden antlers near the river bank.
 */
private fun DrawScope.drawIsometricForestDeer(
    pos: Offset,
    scale: Float,
    phase: Float,
    @Suppress("UNUSED_PARAMETER") scratch: ForestLandScratch
) {
    val headNod = sin(phase * 1.4f) * scale * 0.06f
    drawOval(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(pos.x - scale * 0.38f, pos.y - scale * 0.10f),
        size = Size(scale * 0.76f, scale * 0.22f)
    )
    val legColor = Color(0xFF451A03)
    val legStroke = max(1.8f, scale * 0.065f)
    drawLine(legColor, Offset(pos.x - scale * 0.18f, pos.y), Offset(pos.x - scale * 0.18f, pos.y - scale * 0.28f), legStroke)
    drawLine(legColor, Offset(pos.x + scale * 0.16f, pos.y), Offset(pos.x + scale * 0.16f, pos.y - scale * 0.28f), legStroke)

    drawRoundRect(
        color = Color(0xFFB45309),
        topLeft = Offset(pos.x - scale * 0.26f, pos.y - scale * 0.44f),
        size = Size(scale * 0.50f, scale * 0.22f),
        cornerRadius = CornerRadius(scale * 0.10f, scale * 0.10f)
    )
    drawCircle(Color(0xFFFEF3C7), scale * 0.04f, Offset(pos.x - scale * 0.08f, pos.y - scale * 0.34f))
    drawCircle(Color(0xFFFEF3C7), scale * 0.04f, Offset(pos.x + scale * 0.05f, pos.y - scale * 0.36f))

    val headPos = Offset(pos.x - scale * 0.26f, pos.y - scale * 0.58f + headNod)
    drawLine(
        color = Color(0xFFB45309),
        start = Offset(pos.x - scale * 0.18f, pos.y - scale * 0.38f),
        end = headPos,
        strokeWidth = max(2.4f, scale * 0.12f),
        cap = StrokeCap.Round
    )
    drawCircle(color = Color(0xFFD97706), radius = scale * 0.12f, center = headPos)
    val antlerStroke = max(1.4f, scale * 0.045f)
    drawLine(
        color = Color(0xFFFEF08A),
        start = Offset(headPos.x, headPos.y - scale * 0.08f),
        end = Offset(headPos.x + scale * 0.11f, headPos.y - scale * 0.25f),
        strokeWidth = antlerStroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFFEF08A),
        start = Offset(headPos.x - scale * 0.03f, headPos.y - scale * 0.08f),
        end = Offset(headPos.x - scale * 0.13f, headPos.y - scale * 0.23f),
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
        color = Color(0xFFE0F2FE).copy(alpha = 0.94f),
        style = Stroke(width = max(1.8f, wingSpan * 0.10f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
