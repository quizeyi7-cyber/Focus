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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

// 18 scenic 3D terrain plots across both river banks & terraced hills
private val ISOMETRIC_PLOT_SLOTS = arrayOf(
    IsometricPlotSlot(-0.56f, -0.56f, 0.16f, 0.84f),
    IsometricPlotSlot(0.54f, -0.54f, 0.15f, 0.85f),
    IsometricPlotSlot(-0.28f, -0.62f, 0.15f, 0.82f),
    IsometricPlotSlot(0.28f, -0.58f, 0.14f, 0.84f),
    IsometricPlotSlot(-0.66f, -0.24f, 0.13f, 0.88f),
    IsometricPlotSlot(0.66f, -0.22f, 0.12f, 0.88f),
    IsometricPlotSlot(-0.36f, -0.28f, 0.12f, 0.90f),
    IsometricPlotSlot(0.36f, -0.24f, 0.11f, 0.92f),
    IsometricPlotSlot(-0.62f, 0.14f, 0.09f, 0.94f),
    IsometricPlotSlot(0.62f, 0.16f, 0.09f, 0.94f),
    IsometricPlotSlot(-0.32f, 0.06f, 0.08f, 0.95f),
    IsometricPlotSlot(0.34f, 0.08f, 0.08f, 0.96f),
    IsometricPlotSlot(-0.54f, 0.48f, 0.06f, 0.98f),
    IsometricPlotSlot(0.52f, 0.48f, 0.06f, 0.98f),
    IsometricPlotSlot(-0.26f, 0.42f, 0.05f, 1.01f),
    IsometricPlotSlot(0.26f, 0.44f, 0.05f, 1.02f),
    IsometricPlotSlot(-0.36f, 0.68f, 0.03f, 1.04f),
    IsometricPlotSlot(0.30f, 0.66f, 0.03f, 1.05f)
)

private data class ScenicPropSpec(
    val worldX: Float,
    val worldY: Float,
    val elevation: Float,
    val type: Int // 0 = Mossy Rock, 1 = Sanctuary Lantern, 2 = Wildflower Cluster
)

private val SCENIC_PROPS = arrayOf(
    ScenicPropSpec(-0.18f, -0.14f, 0.06f, 1), // Sanctuary stone lantern near west bridge approach
    ScenicPropSpec(0.18f, 0.12f, 0.06f, 1),   // Sanctuary stone lantern near east bridge approach
    ScenicPropSpec(-0.72f, -0.04f, 0.11f, 0), // Mossy boulder on west ridge
    ScenicPropSpec(0.70f, -0.38f, 0.12f, 0),  // Mossy boulder on north-east ridge
    ScenicPropSpec(-0.44f, 0.28f, 0.07f, 2),  // Golden wildflower patch
    ScenicPropSpec(0.45f, -0.06f, 0.09f, 2),  // Sakura wildflower patch
    ScenicPropSpec(-0.16f, 0.56f, 0.03f, 0),  // Riverbank mossy stone
    ScenicPropSpec(0.42f, 0.28f, 0.06f, 2)    // Luminous mushroom & flower cluster
)

private class ForestLandScratch {
    val topSlabPath = Path()
    val cliffFacePath = Path()
    val underCorePath = Path()
    val riverPath = Path()
    val bridgePath = Path()
    val treePath = Path()
    val animalPath = Path()
    val cornerScreenX = FloatArray(4)
    val cornerScreenY = FloatArray(4)
    val cornerDepth = FloatArray(4)
    val sortOrder = IntArray(ISOMETRIC_PLOT_SLOTS.size) { it }
    val sortDepths = FloatArray(ISOMETRIC_PLOT_SLOTS.size)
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
    return cy + ry * isoHalfH - wz * isoHalfH * 0.45f
}

private fun cameraDepth(wx: Float, wy: Float, cosYaw: Float, sinYaw: Float): Float {
    return wx * sinYaw + wy * cosYaw
}

/**
 * Interactive 3D Isometric Forest Viewport with:
 * - Full 360° 1-finger drag rotation, 2-finger pinch zoom & pan, and tap-to-breeze shockwave.
 * - Quick on-screen HUD buttons (`-`, `+`, `Rotate 45°`, `Reset`) so rotation and zoom work effortlessly on any device.
 * - Dynamic depth-sorted 3D terrain slab, crystal roots, river, arched wooden bridge, stone lanterns, boulders,
 *   trees, regrowable stumps, wildlife (Fireflies, Songbirds, Red Fox, Forest Deer), and Lumberjack.
 */
@Composable
fun InteractiveForest3DViewport(
    ecosystem: ForestEcosystemSnapshot,
    primarySpecies: FocusTreeSpecies,
    modifier: Modifier = Modifier,
    viewportHeight: Dp = 252.dp
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scratch = remember { ForestLandScratch() }

    // Camera state: 360° yaw rotation, zoom scale (0.75x..2.20x), and pan offset
    var yawRadians by remember { mutableFloatStateOf(0.7853982f) } // 45° classic isometric angle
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
                    palette.coral.copy(alpha = 0.38f)
                } else {
                    palette.emerald.copy(alpha = 0.36f)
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
                            Color(0xFF1D0D13),
                            Color(0xFF0E1816),
                            Color(0xFF030807)
                        )
                    } else {
                        listOf(
                            Color(0xFF041A16),
                            Color(0xFF07261E),
                            Color(0xFF020907)
                        )
                    }
                )
                val sunGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFF5C451))
                            .copy(alpha = 0.26f),
                        Color(0xFF10B981).copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.80f, h * 0.17f),
                    radius = (w * 0.48f).coerceAtLeast(1f)
                )
                val topRimStroke = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)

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
                    val cy = h * 0.50f + panOffsetY
                    val isoHalfW = w * 0.36f * zScale
                    val isoHalfH = h * 0.21f * zScale
                    val slabDepth = h * 0.125f * zScale
                    val cosYaw = cos(yawRadians)
                    val sinYaw = sin(yawRadians)

                    // 1. Deep Atmospheric 3D Sky, Starlight & Celestial Sun/Moon
                    drawRect(brush = skyBrush)
                    drawCircle(
                        brush = sunGlowBrush,
                        radius = w * 0.48f,
                        center = Offset(w * 0.80f, h * 0.17f)
                    )
                    val orbCenter = Offset(w * 0.80f, h * 0.17f)
                    drawCircle(
                        color = (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFFDE68A))
                            .copy(alpha = 0.90f),
                        radius = min(w, h) * 0.062f,
                        center = orbCenter
                    )

                    // Subtle starlight motes in the upper sky
                    for (s in 0 until 8) {
                        val sx = w * (0.08f + (s * 0.11f) % 0.84f)
                        val sy = h * (0.07f + (s % 3) * 0.055f)
                        val twinkle = 0.35f + 0.45f * sin(phase * 2f + s)
                        drawCircle(
                            color = Color.White.copy(alpha = twinkle),
                            radius = (1.1f + (s % 2) * 0.5f) * densityPx,
                            center = Offset(sx, sy)
                        )
                    }

                    // 2. Floating 3D Island Shadow & Crystal Root Under-Core
                    drawOval(
                        color = Color.Black.copy(alpha = 0.50f),
                        topLeft = Offset(cx - isoHalfW * 0.95f, cy + isoHalfH * 0.65f + slabDepth * 0.55f),
                        size = Size(isoHalfW * 1.90f, isoHalfH * 1.25f)
                    )
                    drawOval(
                        color = Color(0xFF10B981).copy(alpha = 0.12f),
                        topLeft = Offset(cx - isoHalfW * 0.72f, cy + isoHalfH * 0.78f + slabDepth * 0.65f),
                        size = Size(isoHalfW * 1.44f, isoHalfH * 0.95f)
                    )

                    // Compute the 4 rotated 3D island corners: (-1,-1), (1,-1), (1,1), (-1,1)
                    val cornersWX = floatArrayOf(-1f, 1f, 1f, -1f)
                    val cornersWY = floatArrayOf(-1f, -1f, 1f, 1f)
                    for (c in 0 until 4) {
                        scratch.cornerScreenX[c] = projectIsoX(cornersWX[c], cornersWY[c], cosYaw, sinYaw, cx, isoHalfW)
                        scratch.cornerScreenY[c] = projectIsoY(cornersWX[c], cornersWY[c], 0f, cosYaw, sinYaw, cy, isoHalfH)
                        scratch.cornerDepth[c] = cameraDepth(cornersWX[c], cornersWY[c], cosYaw, sinYaw)
                    }

                    // tapered under-island crystal root spire
                    val underApex = Offset(cx, cy + isoHalfH * 0.55f + slabDepth * 1.72f)
                    for (c in 0 until 4) {
                        val next = (c + 1) % 4
                        if (scratch.cornerDepth[c] + scratch.cornerDepth[next] > -0.25f) {
                            scratch.underCorePath.reset()
                            scratch.underCorePath.moveTo(
                                scratch.cornerScreenX[c],
                                scratch.cornerScreenY[c] + slabDepth * 0.85f
                            )
                            scratch.underCorePath.lineTo(
                                scratch.cornerScreenX[next],
                                scratch.cornerScreenY[next] + slabDepth * 0.85f
                            )
                            scratch.underCorePath.lineTo(underApex.x, underApex.y)
                            scratch.underCorePath.close()
                            drawPath(
                                path = scratch.underCorePath,
                                color = if (c % 2 == 0) Color(0xFF12100E) else Color(0xFF1B1613)
                            )
                        }
                    }

                    // Draw visible front-facing 3D rock cliff sides of the rotating island
                    for (c in 0 until 4) {
                        val next = (c + 1) % 4
                        val edgeMidDepth = (scratch.cornerDepth[c] + scratch.cornerDepth[next]) * 0.5f
                        if (edgeMidDepth > -0.05f) {
                            scratch.cliffFacePath.reset()
                            scratch.cliffFacePath.moveTo(scratch.cornerScreenX[c], scratch.cornerScreenY[c])
                            scratch.cliffFacePath.lineTo(scratch.cornerScreenX[next], scratch.cornerScreenY[next])
                            scratch.cliffFacePath.lineTo(
                                scratch.cornerScreenX[next] * 0.94f + cx * 0.06f,
                                scratch.cornerScreenY[next] + slabDepth
                            )
                            scratch.cliffFacePath.lineTo(
                                scratch.cornerScreenX[c] * 0.94f + cx * 0.06f,
                                scratch.cornerScreenY[c] + slabDepth
                            )
                            scratch.cliffFacePath.close()

                            val cliffColor = if (scratch.cornerScreenX[c] < scratch.cornerScreenX[next]) {
                                if (c % 2 == 0) Color(0xFF2C221C) else Color(0xFF211915)
                            } else {
                                Color(0xFF18120F)
                            }
                            drawPath(path = scratch.cliffFacePath, color = cliffColor)

                            // Sub-layer rock stratum line
                            drawLine(
                                color = Color(0xFF6EE7B7).copy(alpha = 0.14f),
                                start = Offset(
                                    scratch.cornerScreenX[c],
                                    scratch.cornerScreenY[c] + slabDepth * 0.42f
                                ),
                                end = Offset(
                                    scratch.cornerScreenX[next],
                                    scratch.cornerScreenY[next] + slabDepth * 0.42f
                                ),
                                strokeWidth = 1.2f * densityPx
                            )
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
                        color = if (ecosystem.isLumberjackActive) Color(0xFF113528) else Color(0xFF0E4F3B)
                    )
                    drawPath(
                        path = scratch.topSlabPath,
                        color = Color(0xFF6EE7B7).copy(alpha = 0.42f),
                        style = topRimStroke
                    )

                    // Elevated 3D Terraced Hill Mounds on West (-X) and East (+X) sides
                    val westHillCenter = Offset(
                        projectIsoX(-0.48f, -0.15f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(-0.48f, -0.15f, 0.12f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    drawOval(
                        color = Color(0xFF10B981).copy(alpha = 0.18f),
                        topLeft = Offset(westHillCenter.x - isoHalfW * 0.34f, westHillCenter.y - isoHalfH * 0.28f),
                        size = Size(isoHalfW * 0.68f, isoHalfH * 0.56f)
                    )
                    val eastHillCenter = Offset(
                        projectIsoX(0.48f, -0.10f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(0.48f, -0.10f, 0.11f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    drawOval(
                        color = Color(0xFF34D399).copy(alpha = 0.15f),
                        topLeft = Offset(eastHillCenter.x - isoHalfW * 0.32f, eastHillCenter.y - isoHalfH * 0.26f),
                        size = Size(isoHalfW * 0.64f, isoHalfH * 0.52f)
                    )

                    // 4. Winding Bioluminescent River & Waterfall (Rotates in 3D with the Island!)
                    val rStart = Offset(
                        projectIsoX(0.0f, -0.94f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(0.0f, -0.94f, 0.04f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    val rCtrl1 = Offset(
                        projectIsoX(-0.22f, -0.32f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(-0.22f, -0.32f, 0.02f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    val rCtrl2 = Offset(
                        projectIsoX(0.20f, 0.34f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(0.20f, 0.34f, 0.02f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    val rEnd = Offset(
                        projectIsoX(0.0f, 0.96f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(0.0f, 0.96f, 0.0f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    scratch.riverPath.reset()
                    scratch.riverPath.moveTo(rStart.x, rStart.y)
                    scratch.riverPath.cubicTo(rCtrl1.x, rCtrl1.y, rCtrl2.x, rCtrl2.y, rEnd.x, rEnd.y)

                    val riverWidth = (w * 0.036f * zScale).coerceAtLeast(7f)
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFF22D3EE).copy(alpha = 0.22f),
                        style = Stroke(width = riverWidth * 1.75f, cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = scratch.riverPath,
                        color = Color(0xFF38BDF8).copy(alpha = 0.86f),
                        style = Stroke(width = riverWidth, cap = StrokeCap.Round)
                    )

                    // Waterfall cascade & mist if the river mouth faces the camera
                    val waterfallDepth = cameraDepth(0f, 0.96f, cosYaw, sinYaw)
                    if (waterfallDepth > -0.15f) {
                        val wfW = riverWidth * 0.95f
                        drawRoundRect(
                            color = Color(0xFF38BDF8).copy(alpha = 0.76f),
                            topLeft = Offset(rEnd.x - wfW * 0.5f, rEnd.y - 1f),
                            size = Size(wfW, slabDepth * 0.98f),
                            cornerRadius = CornerRadius(wfW * 0.4f, wfW * 0.4f)
                        )
                        // Animated waterfall splash mist bubbles
                        for (m in 0..3) {
                            val mistPulse = sin(phase * 3f + m * 1.4f)
                            val mx = rEnd.x + (m - 1.5f) * wfW * 0.48f
                            val my = rEnd.y + slabDepth * 0.92f + mistPulse * 3f * densityPx
                            drawCircle(
                                color = Color(0xFFE0F2FE).copy(alpha = 0.45f),
                                radius = wfW * (0.28f + (m % 2) * 0.10f),
                                center = Offset(mx, my)
                            )
                        }
                    }

                    // 5. Sculpted 3D Wooden Arched Sanctuary Bridge Across the Center River
                    val bridgeWest = Offset(
                        projectIsoX(-0.18f, 0.0f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(-0.18f, 0.0f, 0.03f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    val bridgeApex = Offset(
                        projectIsoX(0.0f, 0.0f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(0.0f, 0.0f, 0.16f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    val bridgeEast = Offset(
                        projectIsoX(0.18f, 0.0f, cosYaw, sinYaw, cx, isoHalfW),
                        projectIsoY(0.18f, 0.0f, 0.03f, cosYaw, sinYaw, cy, isoHalfH)
                    )
                    scratch.bridgePath.reset()
                    scratch.bridgePath.moveTo(bridgeWest.x, bridgeWest.y)
                    scratch.bridgePath.quadraticTo(bridgeApex.x, bridgeApex.y, bridgeEast.x, bridgeEast.y)
                    drawPath(
                        path = scratch.bridgePath,
                        color = Color(0xFF78350F),
                        style = Stroke(width = riverWidth * 0.85f, cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = scratch.bridgePath,
                        color = Color(0xFFD97706),
                        style = Stroke(width = riverWidth * 0.48f, cap = StrokeCap.Round)
                    )

                    val unitScale = min(w, h) * 0.112f * zScale

                    // 6. Scenic Sanctuary Props (Mossy Boulders, Glowing Stone Lanterns & Wildflowers)
                    for (pIdx in SCENIC_PROPS.indices) {
                        val prop = SCENIC_PROPS[pIdx]
                        val px = projectIsoX(prop.worldX, prop.worldY, cosYaw, sinYaw, cx, isoHalfW)
                        val py = projectIsoY(prop.worldX, prop.worldY, prop.elevation, cosYaw, sinYaw, cy, isoHalfH)
                        when (prop.type) {
                            0 -> {
                                // 3D Mossy Boulder
                                val rW = unitScale * 0.36f
                                val rH = unitScale * 0.24f
                                drawOval(
                                    color = Color(0xFF334155),
                                    topLeft = Offset(px - rW * 0.5f, py - rH * 0.8f),
                                    size = Size(rW, rH)
                                )
                                drawOval(
                                    color = Color(0xFF10B981).copy(alpha = 0.55f),
                                    topLeft = Offset(px - rW * 0.35f, py - rH * 0.82f),
                                    size = Size(rW * 0.65f, rH * 0.48f)
                                )
                            }
                            1 -> {
                                // Glowing Japanese-style Sanctuary Stone Lantern
                                val lScale = unitScale * 0.38f
                                drawRoundRect(
                                    color = Color(0xFF64748B),
                                    topLeft = Offset(px - lScale * 0.16f, py - lScale * 0.72f),
                                    size = Size(lScale * 0.32f, lScale * 0.72f),
                                    cornerRadius = CornerRadius(2f, 2f)
                                )
                                // Warm glowing lantern chamber
                                drawCircle(
                                    color = Color(0xFFF5C451).copy(alpha = 0.38f),
                                    radius = lScale * 0.58f,
                                    center = Offset(px, py - lScale * 0.54f)
                                )
                                drawCircle(
                                    color = Color(0xFFFDE68A),
                                    radius = lScale * 0.18f,
                                    center = Offset(px, py - lScale * 0.54f)
                                )
                            }
                            else -> {
                                // Wildflower & Bioluminescent Blossom Patch
                                val fColor = if (pIdx % 2 == 0) Color(0xFFF472B6) else Color(0xFFFBBF24)
                                for (fl in -1..1) {
                                    drawCircle(
                                        color = fColor.copy(alpha = 0.88f),
                                        radius = max(1.6f * densityPx, unitScale * 0.065f),
                                        center = Offset(px + fl * unitScale * 0.14f, py - (fl % 2) * unitScale * 0.08f)
                                    )
                                }
                            }
                        }
                    }

                    // 7. Depth-Sorted 3D Trees & Regrowable Cut Stumps (Dynamic Camera Painter's Order)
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

                    // Sort all plot slots back-to-front according to current 360° camera yaw
                    for (i in 0 until totalSlots) {
                        val s = ISOMETRIC_PLOT_SLOTS[i]
                        scratch.sortOrder[i] = i
                        scratch.sortDepths[i] = cameraDepth(s.worldX, s.worldY, cosYaw, sinYaw)
                    }
                    // Insertion sort on 18 elements (zero allocation, < 50 nanoseconds)
                    for (i in 1 until totalSlots) {
                        val keySlot = scratch.sortOrder[i]
                        val keyDepth = scratch.sortDepths[keySlot]
                        var j = i - 1
                        while (j >= 0 && scratch.sortDepths[scratch.sortOrder[j]] > keyDepth) {
                            scratch.sortOrder[j + 1] = scratch.sortOrder[j]
                            j--
                        }
                        scratch.sortOrder[j + 1] = keySlot
                    }

                    var latestStumpPos: Offset? = null

                    for (renderIdx in 0 until totalSlots) {
                        val slotIdx = scratch.sortOrder[renderIdx]
                        val slot = ISOMETRIC_PLOT_SLOTS[slotIdx]
                        val plotX = projectIsoX(slot.worldX, slot.worldY, cosYaw, sinYaw, cx, isoHalfW)
                        val plotY = projectIsoY(slot.worldX, slot.worldY, slot.elevation, cosYaw, sinYaw, cy, isoHalfH)
                        val plotPos = Offset(plotX, plotY)
                        val treeScale = unitScale * slot.scale

                        if (slotIdx < adjustedHealthy) {
                            val plotSpecies = if (slotIdx % 2 == 0) {
                                primarySpecies
                            } else {
                                allSpecies[(primarySpecies.ordinal + slotIdx) % allSpecies.size]
                            }
                            val treeSway = (sin(phase + slotIdx * 0.55f) * 0.26f + tapWave * 1.25f) * treeScale * 0.14f
                            drawIsometric3DTree(
                                base = plotPos,
                                scale = treeScale,
                                swayX = treeSway,
                                species = plotSpecies,
                                scratch = scratch
                            )
                        } else if (slotIdx < adjustedHealthy + visibleStumps) {
                            drawIsometric3DTreeStump(
                                base = plotPos,
                                scale = treeScale
                            )
                            latestStumpPos = plotPos
                        } else {
                            drawOval(
                                color = Color(0xFF6EE7B7).copy(alpha = 0.14f),
                                topLeft = Offset(plotX - treeScale * 0.22f, plotY - treeScale * 0.08f),
                                size = Size(treeScale * 0.44f, treeScale * 0.16f)
                            )
                        }
                    }

                    if (adjustedHealthy == 0 && visibleStumps == 0) {
                        val seedPos = Offset(
                            projectIsoX(-0.22f, 0.08f, cosYaw, sinYaw, cx, isoHalfW),
                            projectIsoY(-0.22f, 0.08f, 0.08f, cosYaw, sinYaw, cy, isoHalfH)
                        )
                        drawCircle(
                            color = Color(0xFFF5C451).copy(alpha = 0.28f),
                            radius = unitScale * 0.72f,
                            center = seedPos
                        )
                        drawIsometric3DTree(
                            base = seedPos,
                            scale = unitScale * 0.65f,
                            swayX = sin(phase) * 2f + tapWave * 6f,
                            species = primarySpecies,
                            scratch = scratch
                        )
                    }

                    // 8. Progressive Wildlife (Rotates in 3D space with the Terrain)
                    val unlockedSet = ecosystem.unlockedAnimals
                    if (unlockedSet.contains(ForestAnimalType.RED_FOX)) {
                        val foxWX = -0.32f + sin(phase * 0.8f) * 0.07f
                        val foxWY = 0.30f
                        val foxPos = Offset(
                            projectIsoX(foxWX, foxWY, cosYaw, sinYaw, cx, isoHalfW),
                            projectIsoY(foxWX, foxWY, 0.06f, cosYaw, sinYaw, cy, isoHalfH)
                        )
                        drawIsometricRedFox(
                            pos = foxPos,
                            scale = unitScale * 0.56f,
                            phase = phase + tapWave * 2f,
                            scratch = scratch
                        )
                    }

                    if (unlockedSet.contains(ForestAnimalType.FOREST_DEER)) {
                        val deerWX = 0.30f + cos(phase * 0.5f) * 0.05f
                        val deerWY = 0.18f
                        val deerPos = Offset(
                            projectIsoX(deerWX, deerWY, cosYaw, sinYaw, cx, isoHalfW),
                            projectIsoY(deerWX, deerWY, 0.07f, cosYaw, sinYaw, cy, isoHalfH)
                        )
                        drawIsometricForestDeer(
                            pos = deerPos,
                            scale = unitScale * 0.70f,
                            phase = phase,
                            scratch = scratch
                        )
                    }

                    if (unlockedSet.contains(ForestAnimalType.SONGBIRDS) || tapP > 0f) {
                        val birdCount = if (tapP > 0f) 5 else 3
                        for (b in 0 until birdCount) {
                            val birdAngle = phase * 1.15f + b * 1.45f + tapP * 2.8f
                            val bx = cx + cos(birdAngle) * isoHalfW * (0.32f + (b % 3) * 0.16f)
                            val by = (cy - isoHalfH * (0.52f + tapP * 0.25f)) + sin(birdAngle * 1.6f) * isoHalfH * 0.22f
                            drawSoaringSongbird(
                                center = Offset(bx, by),
                                wingSpan = unitScale * (0.42f + (b % 2) * 0.09f),
                                flapPhase = phase * 4.5f + b * 1.3f + tapP * 6f,
                                path = scratch.animalPath
                            )
                        }
                    }

                    if (unlockedSet.contains(ForestAnimalType.FIREFLIES) || adjustedHealthy > 0) {
                        val fireflyCount = if (unlockedSet.contains(ForestAnimalType.FIREFLIES)) 10 else 5
                        for (f in 0 until fireflyCount) {
                            val fAngle = phase + f * 0.75f
                            val fx = cx + cos(fAngle * 0.9f + f) * isoHalfW * (0.20f + (f % 4) * 0.18f)
                            val fy = cy - isoHalfH * 0.14f + sin(fAngle * 1.3f + f) * isoHalfH * 0.54f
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

                    // 9. Animated Lumberjack Human (Appears beside cut stump when a focus day is missed)
                    if (ecosystem.isLumberjackActive || latestStumpPos != null) {
                        val targetStump = latestStumpPos ?: Offset(
                            projectIsoX(0.22f, 0.32f, cosYaw, sinYaw, cx, isoHalfW),
                            projectIsoY(0.22f, 0.32f, 0.05f, cosYaw, sinYaw, cy, isoHalfH)
                        )
                        drawAnimatedLumberjack(
                            stumpPos = targetStump,
                            scale = unitScale * 0.68f,
                            phase = phase,
                            isActivelyChopping = ecosystem.isLumberjackActive,
                            scratch = scratch
                        )
                    }

                    // 10. Tap Breeze Shockwave & Drifting Canopy Leaves/Fruits on User Tap
                    if (tapP > 0f) {
                        val waveAlpha = (1f - tapP).coerceIn(0f, 1f)
                        drawOval(
                            color = Color(0xFF6EE7B7).copy(alpha = 0.36f * waveAlpha),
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
        // Top-Left 3D Camera Angle & Zoom Status Pill
        val angleDeg = (((Math.toDegrees(yawRadians.toDouble()).toInt()) % 360) + 360) % 360
        val zoomPercent = (zoomScale * 100f).toInt()
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF041410).copy(alpha = 0.78f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Text(
                text = "3D View • ${angleDeg}° • ${zoomPercent}%",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Bottom Controls Bar: Drag/Pinch Hint + One-Tap Rotate & Zoom HUD Buttons
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF041410).copy(alpha = 0.78f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Text(
                    text = "Drag to rotate • Pinch to zoom",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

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
                if (zoomScale != 1.0f || abs(yawRadians - 0.7853982f) > 0.05f || panOffsetX != 0f || panOffsetY != 0f) {
                    Forest3DHudButton(
                        icon = Icons.Rounded.CenterFocusStrong,
                        contentDescription = "Reset 3D View",
                        tag = "forest_3d_reset_button",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            yawRadians = 0.7853982f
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
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF041410).copy(alpha = 0.86f))
            .border(1.dp, palette.emerald.copy(alpha = 0.42f), RoundedCornerShape(9.dp))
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
            // 1. Header Row with Ecosystem Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    MiniSanctuaryTreeIcon(
                        growth = 1f,
                        species = primarySpecies,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                    )
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "3D Forest Sanctuary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                ecosystem.isLumberjackActive ->
                                    "${ecosystem.cutStumps} tree${if (ecosystem.cutStumps == 1) "" else "s"} cut • Focus today to regrow!"
                                ecosystem.cutStumps > 0 ->
                                    "${ecosystem.healthyTrees} standing • ${ecosystem.cutStumps} stump${if (ecosystem.cutStumps == 1) "" else "s"} ready to regrow"
                                ecosystem.healthyTrees > 0 ->
                                    "${ecosystem.healthyTrees} healthy tree${if (ecosystem.healthyTrees == 1) "" else "s"} • ${ecosystem.unlockedAnimals.size}/4 wildlife unlocked"
                                else ->
                                    "Complete a focus session to grow your 3D forest"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ecosystem.isLumberjackActive) palette.coral else palette.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (ecosystem.isLumberjackActive) "Logger Alert" else "Thriving 3D",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (ecosystem.isLumberjackActive) palette.coral else palette.emerald,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 2. Rotatable & Zoomable 3D Isometric Forest Land Viewport
            InteractiveForest3DViewport(
                ecosystem = ecosystem,
                primarySpecies = primarySpecies,
                viewportHeight = 252.dp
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
                                style = MaterialTheme.typography.labelSmall,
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
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isUnlocked) FontWeight.Bold else FontWeight.Medium,
                                color = if (isUnlocked) palette.inkPrimary else palette.inkSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 5. Four Sanctuary Metrics Row (Trees, Stumps, Total Focus, Streak)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.elevated.copy(alpha = 0.72f))
                    .border(1.dp, palette.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(vertical = 11.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ForestMetricPillar(
                    value = "${ecosystem.healthyTrees}",
                    label = "Trees",
                    valueColor = palette.emerald,
                    modifier = Modifier.weight(1f)
                )
                VerticalMetricDivider(color = palette.border.copy(alpha = 0.55f))
                ForestMetricPillar(
                    value = "${ecosystem.cutStumps}",
                    label = "Stumps",
                    valueColor = if (ecosystem.cutStumps > 0) palette.coral else palette.inkSecondary,
                    modifier = Modifier.weight(1f)
                )
                VerticalMetricDivider(color = palette.border.copy(alpha = 0.55f))
                ForestMetricPillar(
                    value = allTimeFocusMinutesText,
                    label = "Total Time",
                    valueColor = palette.inkPrimary,
                    modifier = Modifier.weight(1f)
                )
                VerticalMetricDivider(color = palette.border.copy(alpha = 0.55f))
                ForestMetricPillar(
                    value = "${streakDays}d",
                    label = "Streak",
                    valueColor = palette.gold,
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
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary,
            maxLines = 1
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
 * Draws a volumetric 3D-shaded botanical tree with glowing fruits/blossoms on the isometric terrain island.
 */
private fun DrawScope.drawIsometric3DTree(
    base: Offset,
    scale: Float,
    swayX: Float,
    species: FocusTreeSpecies,
    scratch: ForestLandScratch
) {
    // Isometric ground cast shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(base.x - scale * 0.44f, base.y - scale * 0.14f),
        size = Size(scale * 0.88f, scale * 0.30f)
    )

    // Tapered 3D trunk with root buttresses
    val trunkH = scale * 0.54f
    val trunkBaseW = scale * 0.14f
    val topX = base.x + swayX * 0.6f
    val topY = base.y - trunkH

    scratch.treePath.reset()
    scratch.treePath.moveTo(base.x - trunkBaseW * 1.25f, base.y + scale * 0.02f)
    scratch.treePath.lineTo(topX - trunkBaseW * 0.45f, topY)
    scratch.treePath.lineTo(topX + trunkBaseW * 0.45f, topY)
    scratch.treePath.lineTo(base.x + trunkBaseW * 1.25f, base.y + scale * 0.02f)
    scratch.treePath.close()
    drawPath(path = scratch.treePath, color = Color(0xFF4A372B))

    // Key-lit right bark edge
    drawLine(
        color = Color(0xFF9C7E5E),
        start = Offset(base.x + trunkBaseW * 0.55f, base.y),
        end = Offset(topX + trunkBaseW * 0.35f, topY),
        strokeWidth = max(1.5f, scale * 0.045f)
    )

    val primaryColor = species.badgeAccent
    val deepColor = Color(
        red = (primaryColor.red * 0.54f).coerceIn(0f, 1f),
        green = (primaryColor.green * 0.54f).coerceIn(0f, 1f),
        blue = (primaryColor.blue * 0.54f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val highlightColor = Color(
        red = (primaryColor.red + (1f - primaryColor.red) * 0.50f).coerceIn(0f, 1f),
        green = (primaryColor.green + (1f - primaryColor.green) * 0.50f).coerceIn(0f, 1f),
        blue = (primaryColor.blue + (1f - primaryColor.blue) * 0.50f).coerceIn(0f, 1f),
        alpha = 1f
    )

    if (species == FocusTreeSpecies.MYSTIC_PINE) {
        for (tier in 0 until 3) {
            val tierBaseY = topY + scale * (0.14f - tier * 0.24f)
            val tierApexY = tierBaseY - scale * (0.48f - tier * 0.06f)
            val halfW = scale * (0.44f - tier * 0.09f)
            val tierSway = swayX * (0.5f + tier * 0.25f)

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
            drawPath(path = scratch.treePath, color = highlightColor.copy(alpha = 0.56f))
        }
    } else {
        val crownCenter = Offset(topX + swayX * 0.4f, topY - scale * 0.17f)
        val mainR = scale * 0.43f

        // Back shadow lobes
        drawCircle(
            color = deepColor,
            radius = mainR * 0.85f,
            center = Offset(crownCenter.x - mainR * 0.46f, crownCenter.y + mainR * 0.18f)
        )
        drawCircle(
            color = deepColor,
            radius = mainR * 0.87f,
            center = Offset(crownCenter.x + mainR * 0.44f, crownCenter.y + mainR * 0.16f)
        )

        // Primary volumetric canopy spheres
        drawCircle(color = primaryColor, radius = mainR, center = crownCenter)
        drawCircle(
            color = primaryColor,
            radius = mainR * 0.74f,
            center = Offset(crownCenter.x - mainR * 0.36f, crownCenter.y + mainR * 0.06f)
        )
        drawCircle(
            color = primaryColor,
            radius = mainR * 0.76f,
            center = Offset(crownCenter.x + mainR * 0.36f, crownCenter.y + mainR * 0.04f)
        )

        // Top-right sunlit 3D specular highlight dome
        drawCircle(
            color = highlightColor.copy(alpha = 0.78f),
            radius = mainR * 0.52f,
            center = Offset(crownCenter.x + mainR * 0.18f, crownCenter.y - mainR * 0.24f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.34f),
            radius = mainR * 0.24f,
            center = Offset(crownCenter.x + mainR * 0.24f, crownCenter.y - mainR * 0.32f)
        )

        // Ripe golden-amber sanctuary fruits nestled in the canopy
        val fruitR = max(1.6f, mainR * 0.14f)
        drawCircle(
            color = Color(0xFFF59E0B),
            radius = fruitR,
            center = Offset(crownCenter.x - mainR * 0.34f, crownCenter.y + mainR * 0.12f)
        )
        drawCircle(
            color = Color(0xFFFB7185),
            radius = fruitR * 0.92f,
            center = Offset(crownCenter.x + mainR * 0.28f, crownCenter.y + mainR * 0.20f)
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
    val lx = stumpPos.x + scale * 0.72f
    val ly = stumpPos.y + scale * 0.05f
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
