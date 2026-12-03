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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FocusSessionLog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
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
 * Immutable snapshot of the user's 3D Forest Ecosystem in Insights:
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

    // Determine how many days were missed since the user started focusing (up to last 14 days)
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

    // If user has prior sessions before today but has not focused yet today, count 1 active threat stump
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

    // Each missed day cuts 1 tree into a regrowable stump; today's completed sessions regrow stumps first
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
    val normX: Float, // -1f..1f across the isometric diamond width
    val normY: Float, // -1f..1f front-to-back depth
    val elevation: Float,
    val scale: Float
)

// 16 depth-sorted (back-to-front) 3D terrain plots across the dual banks of the river island
private val ISOMETRIC_PLOT_SLOTS = arrayOf(
    IsometricPlotSlot(-0.12f, -0.68f, 0.16f, 0.76f),
    IsometricPlotSlot(0.18f, -0.62f, 0.15f, 0.78f),
    IsometricPlotSlot(-0.42f, -0.46f, 0.14f, 0.82f),
    IsometricPlotSlot(0.46f, -0.40f, 0.12f, 0.84f),
    IsometricPlotSlot(-0.20f, -0.34f, 0.13f, 0.86f),
    IsometricPlotSlot(0.24f, -0.28f, 0.11f, 0.88f),
    IsometricPlotSlot(-0.62f, -0.18f, 0.10f, 0.88f),
    IsometricPlotSlot(0.64f, -0.14f, 0.09f, 0.90f),
    IsometricPlotSlot(-0.36f, -0.08f, 0.08f, 0.92f),
    IsometricPlotSlot(0.36f, -0.02f, 0.08f, 0.94f),
    IsometricPlotSlot(-0.54f, 0.16f, 0.06f, 0.95f),
    IsometricPlotSlot(0.52f, 0.20f, 0.06f, 0.96f),
    IsometricPlotSlot(-0.24f, 0.26f, 0.05f, 0.98f),
    IsometricPlotSlot(0.26f, 0.34f, 0.05f, 1.00f),
    IsometricPlotSlot(-0.34f, 0.50f, 0.03f, 1.03f),
    IsometricPlotSlot(0.14f, 0.56f, 0.02f, 1.05f)
)

private class ForestLandScratch {
    val topSlabPath = Path()
    val leftCliffPath = Path()
    val rightCliffPath = Path()
    val ridgePath = Path()
    val riverPath = Path()
    val treePath = Path()
    val animalPath = Path()
}

/**
 * Hardware-accelerated 3D Isometric Forest Sanctuary Land for the Insights screen:
 * - Renders a multi-tiered 3D floating emerald terrain island with sunlit hills & glowing river stream.
 * - Grows up to 16 depth-sorted 3D trees & regrowable stumps based on the user's real focus history.
 * - Spawns animated Fireflies, Songbirds, Red Foxes, and Forest Deer as trees grow.
 * - Spawns an animated Lumberjack chopping trees into stumps when daily focus is missed.
 * - Responds to user taps with a sweeping 3D wind breeze wave, flying leaf particles, and haptic feedback.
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
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scratch = remember { ForestLandScratch() }

    // Continuous smooth ambient life clock (paused automatically by Compose when off-screen)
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

    // On-demand tap breeze & particle shockwave animation
    val breezeImpulse = remember { Animatable(0f) }

    val allSpecies = remember { FocusTreeSpecies.entries }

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

            // 2. Interactive 3D Isometric Forest Land Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = 1.dp,
                        color = if (ecosystem.isLumberjackActive) {
                            palette.coral.copy(alpha = 0.35f)
                        } else {
                            palette.emerald.copy(alpha = 0.32f)
                        },
                        shape = RoundedCornerShape(20.dp)
                    )
                    .pointerInput(Unit) {
                        detectTapGestures {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                breezeImpulse.snapTo(0.01f)
                                breezeImpulse.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = 1050,
                                        easing = FastOutSlowInEasing
                                    )
                                )
                                breezeImpulse.snapTo(0f)
                            }
                        }
                    }
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val cx = w * 0.5f
                        val cy = h * 0.54f
                        val isoHalfW = w * 0.44f
                        val isoHalfH = h * 0.27f
                        val slabDepth = h * 0.13f
                        val densityPx = 1.dp.toPx()

                        val skyBrush = Brush.verticalGradient(
                            colors = if (ecosystem.isLumberjackActive) {
                                listOf(
                                    Color(0xFF1D0D12),
                                    Color(0xFF0E1715),
                                    Color(0xFF040A08)
                                )
                            } else {
                                listOf(
                                    Color(0xFF061E19),
                                    Color(0xFF08261E),
                                    Color(0xFF030B09)
                                )
                            }
                        )
                        val sunGlowBrush = Brush.radialGradient(
                            colors = listOf(
                                (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFF5C451))
                                    .copy(alpha = 0.24f),
                                Color(0xFF10B981).copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.78f, h * 0.18f),
                            radius = (w * 0.45f).coerceAtLeast(1f)
                        )
                        val islandShadowBrush = Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.56f),
                                Color(0xFF10B981).copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy + slabDepth * 1.15f),
                            radius = (isoHalfW * 0.96f).coerceAtLeast(1f)
                        )
                        val topTerrainBrush = Brush.linearGradient(
                            colors = if (ecosystem.isLumberjackActive) {
                                listOf(
                                    Color(0xFF14382A),
                                    Color(0xFF0E2D22),
                                    Color(0xFF1E2923)
                                )
                            } else {
                                listOf(
                                    Color(0xFF155E46),
                                    Color(0xFF0B4635),
                                    Color(0xFF063225)
                                )
                            },
                            start = Offset(cx - isoHalfW * 0.5f, cy - isoHalfH),
                            end = Offset(cx + isoHalfW * 0.5f, cy + isoHalfH)
                        )
                        val leftCliffBrush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF2B211B), Color(0xFF16110E)),
                            startY = cy,
                            endY = cy + isoHalfH + slabDepth
                        )
                        val rightCliffBrush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF1F1713), Color(0xFF0E0A08)),
                            startY = cy,
                            endY = cy + isoHalfH + slabDepth
                        )
                        val riverBrush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.75f),
                                Color(0xFF22D3EE).copy(alpha = 0.90f),
                                Color(0xFF6EE7B7).copy(alpha = 0.78f)
                            ),
                            start = Offset(cx - isoHalfW * 0.18f, cy - isoHalfH * 0.72f),
                            end = Offset(cx + isoHalfW * 0.16f, cy + isoHalfH * 0.85f)
                        )
                        val topRimStroke = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                        val riverStroke = Stroke(width = (w * 0.036f).coerceAtLeast(8f), cap = StrokeCap.Round)
                        val riverGlowStroke = Stroke(width = (w * 0.062f).coerceAtLeast(14f), cap = StrokeCap.Round)

                        onDrawBehind {
                            val phase = ambientPhase
                            val tapP = breezeImpulse.value
                            val tapWave = if (tapP > 0f) {
                                sin(tapP * 3.2f * PI.toFloat()) * (1f - tapP)
                            } else {
                                0f
                            }

                            // 2A. Atmospheric 3D Sky & Sun/Moon Horizon Glow
                            drawRect(brush = skyBrush)
                            drawCircle(
                                brush = sunGlowBrush,
                                radius = w * 0.45f,
                                center = Offset(w * 0.78f, h * 0.18f)
                            )

                            // Celestial orb (Golden Sun when thriving, Amber Harvest Moon when logger alert)
                            val orbCenter = Offset(w * 0.80f, h * 0.19f)
                            drawCircle(
                                color = (if (ecosystem.isLumberjackActive) Color(0xFFFB7185) else Color(0xFFFDE68A))
                                    .copy(alpha = 0.88f),
                                radius = min(w, h) * 0.065f,
                                center = orbCenter
                            )

                            // 2B. Floating 3D Isometric Terrain Island (Shadow + Left/Right Rock Cliffs + Top Meadow)
                            drawOval(
                                brush = islandShadowBrush,
                                topLeft = Offset(cx - isoHalfW * 0.82f, cy + isoHalfH * 0.55f),
                                size = Size(isoHalfW * 1.64f, isoHalfH * 1.05f)
                            )

                            val topN = Offset(cx, cy - isoHalfH)
                            val topE = Offset(cx + isoHalfW, cy)
                            val topS = Offset(cx, cy + isoHalfH)
                            val topW = Offset(cx - isoHalfW, cy)

                            // Left 3D Earth/Cliff Facet
                            scratch.leftCliffPath.reset()
                            scratch.leftCliffPath.moveTo(topW.x, topW.y)
                            scratch.leftCliffPath.lineTo(topS.x, topS.y)
                            scratch.leftCliffPath.lineTo(topS.x, topS.y + slabDepth)
                            scratch.leftCliffPath.lineTo(topW.x + isoHalfW * 0.06f, topW.y + slabDepth * 0.78f)
                            scratch.leftCliffPath.close()
                            drawPath(path = scratch.leftCliffPath, brush = leftCliffBrush)

                            // Right 3D Earth/Cliff Facet
                            scratch.rightCliffPath.reset()
                            scratch.rightCliffPath.moveTo(topS.x, topS.y)
                            scratch.rightCliffPath.lineTo(topE.x, topE.y)
                            scratch.rightCliffPath.lineTo(topE.x - isoHalfW * 0.06f, topE.y + slabDepth * 0.78f)
                            scratch.rightCliffPath.lineTo(topS.x, topS.y + slabDepth)
                            scratch.rightCliffPath.close()
                            drawPath(path = scratch.rightCliffPath, brush = rightCliffBrush)

                            // Waterfall cascade spilling over the front-south cliff tip
                            val waterfallW = isoHalfW * 0.08f
                            drawRoundRect(
                                color = Color(0xFF38BDF8).copy(alpha = 0.65f),
                                topLeft = Offset(topS.x - waterfallW * 0.5f, topS.y - 2f),
                                size = Size(waterfallW, slabDepth * 0.96f),
                                cornerRadius = CornerRadius(waterfallW * 0.4f, waterfallW * 0.4f)
                            )

                            // Top Isometric Emerald Meadow Diamond
                            scratch.topSlabPath.reset()
                            scratch.topSlabPath.moveTo(topN.x, topN.y)
                            scratch.topSlabPath.lineTo(topE.x, topE.y)
                            scratch.topSlabPath.lineTo(topS.x, topS.y)
                            scratch.topSlabPath.lineTo(topW.x, topW.y)
                            scratch.topSlabPath.close()
                            drawPath(path = scratch.topSlabPath, brush = topTerrainBrush)
                            drawPath(
                                path = scratch.topSlabPath,
                                color = Color(0xFF6EE7B7).copy(alpha = 0.36f),
                                style = topRimStroke
                            )

                            // Subtle 3D Terraced Hill Mounds on Left & Right Banks
                            drawOval(
                                color = Color(0xFF10B981).copy(alpha = 0.16f),
                                topLeft = Offset(cx - isoHalfW * 0.64f, cy - isoHalfH * 0.42f),
                                size = Size(isoHalfW * 0.52f, isoHalfH * 0.55f)
                            )
                            drawOval(
                                color = Color(0xFF34D399).copy(alpha = 0.13f),
                                topLeft = Offset(cx + isoHalfW * 0.14f, cy - isoHalfH * 0.34f),
                                size = Size(isoHalfW * 0.50f, isoHalfH * 0.52f)
                            )

                            // Winding Bioluminescent Sanctuary Stream down the center of the island
                            scratch.riverPath.reset()
                            scratch.riverPath.moveTo(cx - isoHalfW * 0.04f, topN.y + isoHalfH * 0.16f)
                            scratch.riverPath.cubicTo(
                                cx - isoHalfW * 0.18f,
                                cy - isoHalfH * 0.20f,
                                cx + isoHalfW * 0.18f,
                                cy + isoHalfH * 0.28f,
                                topS.x,
                                topS.y - 1f
                            )
                            drawPath(
                                path = scratch.riverPath,
                                color = Color(0xFF22D3EE).copy(alpha = 0.18f),
                                style = riverGlowStroke
                            )
                            drawPath(
                                path = scratch.riverPath,
                                brush = riverBrush,
                                style = riverStroke
                            )

                            // 2C. Depth-Sorted 3D Trees & Regrowable Cut Stumps (Back-to-Front Painter's Order)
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

                            var latestStumpPos: Offset? = null
                            val unitScale = min(w, h) * 0.115f

                            for (idx in 0 until totalSlots) {
                                val slot = ISOMETRIC_PLOT_SLOTS[idx]
                                val plotX = cx + slot.normX * isoHalfW * 0.82f
                                val plotY = cy + slot.normY * isoHalfH * 0.78f - slot.elevation * isoHalfH * 0.25f
                                val plotPos = Offset(plotX, plotY)
                                val treeScale = unitScale * slot.scale

                                if (idx < adjustedHealthy) {
                                    // Rotate species across plots, keeping the user's selected species dominant
                                    val plotSpecies = if (idx % 2 == 0) {
                                        primarySpecies
                                    } else {
                                        allSpecies[(primarySpecies.ordinal + idx) % allSpecies.size]
                                    }
                                    val treeSway = (sin(phase + idx * 0.55f) * 0.25f + tapWave * 1.15f) * treeScale * 0.14f
                                    drawIsometric3DTree(
                                        base = plotPos,
                                        scale = treeScale,
                                        swayX = treeSway,
                                        species = plotSpecies,
                                        scratch = scratch
                                    )
                                } else if (idx < adjustedHealthy + visibleStumps) {
                                    drawIsometric3DTreeStump(
                                        base = plotPos,
                                        scale = treeScale
                                    )
                                    latestStumpPos = plotPos
                                } else {
                                    // Soft mossy plantingstone marker for future trees
                                    drawOval(
                                        color = Color(0xFF6EE7B7).copy(alpha = 0.14f),
                                        topLeft = Offset(plotX - treeScale * 0.22f, plotY - treeScale * 0.08f),
                                        size = Size(treeScale * 0.44f, treeScale * 0.16f)
                                    )
                                }
                            }

                            // If no focus sessions yet, show a glowing Golden Seedling in the center meadow
                            if (adjustedHealthy == 0 && visibleStumps == 0) {
                                val seedPos = Offset(cx - isoHalfW * 0.20f, cy + isoHalfH * 0.05f)
                                drawCircle(
                                    color = Color(0xFFF5C451).copy(alpha = 0.28f),
                                    radius = unitScale * 0.72f,
                                    center = seedPos
                                )
                                drawIsometric3DTree(
                                    base = seedPos,
                                    scale = unitScale * 0.62f,
                                    swayX = sin(phase) * 2f + tapWave * 6f,
                                    species = primarySpecies,
                                    scratch = scratch
                                )
                            }

                            // 2D. Progressive Wildlife (Unlocked as Healthy Trees Grow)
                            val unlockedSet = ecosystem.unlockedAnimals
                            if (unlockedSet.contains(ForestAnimalType.RED_FOX)) {
                                val foxX = cx - isoHalfW * 0.28f + sin(phase * 0.8f) * isoHalfW * 0.06f
                                val foxY = cy + isoHalfH * 0.34f
                                drawIsometricRedFox(
                                    pos = Offset(foxX, foxY),
                                    scale = unitScale * 0.54f,
                                    phase = phase + tapWave * 2f,
                                    scratch = scratch
                                )
                            }

                            if (unlockedSet.contains(ForestAnimalType.FOREST_DEER)) {
                                val deerX = cx + isoHalfW * 0.28f + cos(phase * 0.5f) * isoHalfW * 0.04f
                                val deerY = cy + isoHalfH * 0.14f
                                drawIsometricForestDeer(
                                    pos = Offset(deerX, deerY),
                                    scale = unitScale * 0.68f,
                                    phase = phase,
                                    scratch = scratch
                                )
                            }

                            if (unlockedSet.contains(ForestAnimalType.SONGBIRDS)) {
                                for (b in 0 until 3) {
                                    val birdAngle = phase * 1.15f + b * 2.1f + tapP * 2.5f
                                    val bx = cx + cos(birdAngle) * isoHalfW * (0.34f + b * 0.12f)
                                    val by = (cy - isoHalfH * 0.55f) + sin(birdAngle * 1.6f) * isoHalfH * 0.22f
                                    drawSoaringSongbird(
                                        center = Offset(bx, by),
                                        wingSpan = unitScale * (0.42f + (b % 2) * 0.08f),
                                        flapPhase = phase * 4.5f + b * 1.3f,
                                        path = scratch.animalPath
                                    )
                                }
                            }

                            if (unlockedSet.contains(ForestAnimalType.FIREFLIES) || adjustedHealthy > 0) {
                                val fireflyCount = if (unlockedSet.contains(ForestAnimalType.FIREFLIES)) 8 else 4
                                for (f in 0 until fireflyCount) {
                                    val fAngle = phase + f * 0.85f
                                    val fx = cx + cos(fAngle * 0.9f + f) * isoHalfW * (0.22f + (f % 4) * 0.16f)
                                    val fy = cy - isoHalfH * 0.12f + sin(fAngle * 1.3f + f) * isoHalfH * 0.52f
                                    val r = (1.6f + (f % 3) * 0.65f) * densityPx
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

                            // 2E. Animated Lumberjack Human (Appears beside cut stump when a focus day is missed)
                            if (ecosystem.isLumberjackActive || latestStumpPos != null) {
                                val targetStump = latestStumpPos ?: Offset(cx + isoHalfW * 0.16f, cy + isoHalfH * 0.30f)
                                drawAnimatedLumberjack(
                                    stumpPos = targetStump,
                                    scale = unitScale * 0.68f,
                                    phase = phase,
                                    isActivelyChopping = ecosystem.isLumberjackActive,
                                    scratch = scratch
                                )
                            }

                            // 2F. Tap Breeze Shockwave & Drifting Canopy Leaves on User Tap
                            if (tapP > 0f) {
                                val waveAlpha = (1f - tapP).coerceIn(0f, 1f)
                                drawOval(
                                    color = Color(0xFF6EE7B7).copy(alpha = 0.34f * waveAlpha),
                                    topLeft = Offset(
                                        cx - isoHalfW * (0.25f + 0.72f * tapP),
                                        cy - isoHalfH * (0.25f + 0.72f * tapP)
                                    ),
                                    size = Size(
                                        isoHalfW * 2f * (0.25f + 0.72f * tapP),
                                        isoHalfH * 2f * (0.25f + 0.72f * tapP)
                                    ),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                for (l in 0 until 10) {
                                    val leafAngle = l * (2f * PI.toFloat() / 10f) + tapP * 2.4f
                                    val dist = isoHalfW * (0.12f + 0.68f * tapP)
                                    val lx = cx + cos(leafAngle) * dist
                                    val ly = cy - isoHalfH * 0.2f + sin(leafAngle) * dist * 0.55f + tapP * 18f
                                    drawOval(
                                        color = primarySpecies.badgeAccent.copy(alpha = 0.85f * waveAlpha),
                                        topLeft = Offset(lx - 4.dp.toPx(), ly - 2.dp.toPx()),
                                        size = Size(8.dp.toPx(), 4.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                    .testTag("isometric_forest_3d_canvas")
            ) {
                // Bottom-Right Subtle Interactive Hint Pill inside the 3D Viewport
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF041410).copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = palette.emerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tap land for breeze",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1
                        )
                    }
                }
            }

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
 * Draws a volumetric 3D-shaded botanical tree on the isometric terrain island.
 */
private fun DrawScope.drawIsometric3DTree(
    base: Offset,
    scale: Float,
    swayX: Float,
    species: FocusTreeSpecies,
    scratch: ForestLandScratch
) {
    val shadowColor = Color.Black.copy(alpha = 0.34f)
    // Isometric ground cast shadow
    drawOval(
        color = shadowColor,
        topLeft = Offset(base.x - scale * 0.42f, base.y - scale * 0.14f),
        size = Size(scale * 0.84f, scale * 0.30f)
    )

    // Tapered 3D trunk
    val trunkH = scale * 0.52f
    val trunkBaseW = scale * 0.13f
    val topX = base.x + swayX * 0.6f
    val topY = base.y - trunkH

    scratch.treePath.reset()
    scratch.treePath.moveTo(base.x - trunkBaseW, base.y)
    scratch.treePath.lineTo(topX - trunkBaseW * 0.45f, topY)
    scratch.treePath.lineTo(topX + trunkBaseW * 0.45f, topY)
    scratch.treePath.lineTo(base.x + trunkBaseW, base.y)
    scratch.treePath.close()
    drawPath(path = scratch.treePath, color = Color(0xFF4A372B))

    // Key-lit right bark edge
    drawLine(
        color = Color(0xFF8C7355),
        start = Offset(base.x + trunkBaseW * 0.55f, base.y),
        end = Offset(topX + trunkBaseW * 0.35f, topY),
        strokeWidth = max(1.5f, scale * 0.04f)
    )

    val primaryColor = species.badgeAccent
    val deepColor = Color(
        red = (primaryColor.red * 0.56f).coerceIn(0f, 1f),
        green = (primaryColor.green * 0.56f).coerceIn(0f, 1f),
        blue = (primaryColor.blue * 0.56f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val highlightColor = Color(
        red = (primaryColor.red + (1f - primaryColor.red) * 0.48f).coerceIn(0f, 1f),
        green = (primaryColor.green + (1f - primaryColor.green) * 0.48f).coerceIn(0f, 1f),
        blue = (primaryColor.blue + (1f - primaryColor.blue) * 0.48f).coerceIn(0f, 1f),
        alpha = 1f
    )

    if (species == FocusTreeSpecies.MYSTIC_PINE) {
        // 3-Tier Sculpted 3D Alpine Pine Cone Layers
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

            // Sunlit right facet
            scratch.treePath.reset()
            scratch.treePath.moveTo(base.x + tierSway, tierApexY)
            scratch.treePath.lineTo(base.x + tierSway * 0.6f, tierBaseY + scale * 0.04f)
            scratch.treePath.lineTo(base.x + halfW * 0.85f + tierSway * 0.6f, tierBaseY - scale * 0.01f)
            scratch.treePath.close()
            drawPath(path = scratch.treePath, color = highlightColor.copy(alpha = 0.55f))
        }
    } else {
        // Volumetric 3D Multi-Sphere Botanical Crown (Back Shadow -> Mid Core -> Key-Light Specular)
        val crownCenter = Offset(topX + swayX * 0.4f, topY - scale * 0.16f)
        val mainR = scale * 0.42f

        // Back shadow lobes
        drawCircle(
            color = deepColor,
            radius = mainR * 0.84f,
            center = Offset(crownCenter.x - mainR * 0.46f, crownCenter.y + mainR * 0.18f)
        )
        drawCircle(
            color = deepColor,
            radius = mainR * 0.86f,
            center = Offset(crownCenter.x + mainR * 0.44f, crownCenter.y + mainR * 0.16f)
        )

        // Primary volumetric canopy spheres
        drawCircle(
            color = primaryColor,
            radius = mainR,
            center = crownCenter
        )
        drawCircle(
            color = primaryColor,
            radius = mainR * 0.72f,
            center = Offset(crownCenter.x - mainR * 0.36f, crownCenter.y + mainR * 0.06f)
        )
        drawCircle(
            color = primaryColor,
            radius = mainR * 0.75f,
            center = Offset(crownCenter.x + mainR * 0.36f, crownCenter.y + mainR * 0.04f)
        )

        // Top-right sunlit 3D specular highlight dome
        drawCircle(
            color = highlightColor.copy(alpha = 0.76f),
            radius = mainR * 0.52f,
            center = Offset(crownCenter.x + mainR * 0.18f, crownCenter.y - mainR * 0.24f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.32f),
            radius = mainR * 0.24f,
            center = Offset(crownCenter.x + mainR * 0.24f, crownCenter.y - mainR * 0.32f)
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
    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(base.x - stumpW * 0.72f, base.y - stumpH * 0.35f),
        size = Size(stumpW * 1.44f, stumpH * 0.85f)
    )
    // Bark cylinder body
    drawRoundRect(
        color = Color(0xFF4A3525),
        topLeft = Offset(base.x - stumpW * 0.5f, base.y - stumpH),
        size = Size(stumpW, stumpH),
        cornerRadius = CornerRadius(stumpW * 0.2f, stumpW * 0.2f)
    )
    // Exposed cut heartwood top ellipse
    drawOval(
        color = Color(0xFFD6B388),
        topLeft = Offset(base.x - stumpW * 0.5f, base.y - stumpH - stumpH * 0.28f),
        size = Size(stumpW, stumpH * 0.56f)
    )
    // Inner wood growth ring
    drawOval(
        color = Color(0xFF9C7448),
        topLeft = Offset(base.x - stumpW * 0.30f, base.y - stumpH - stumpH * 0.16f),
        size = Size(stumpW * 0.60f, stumpH * 0.32f),
        style = Stroke(width = 1.2f)
    )
    // Tiny emerald recovery sprout on the side of the stump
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

    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.38f),
        topLeft = Offset(lx - scale * 0.28f, ly - scale * 0.10f),
        size = Size(scale * 0.56f, scale * 0.20f)
    )

    // Boots & legs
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

    // Red-plaid lumberjack jacket torso
    drawRoundRect(
        color = Color(0xFFE11D48),
        topLeft = Offset(lx - scale * 0.16f, ly - scale * 0.58f),
        size = Size(scale * 0.32f, scale * 0.32f),
        cornerRadius = CornerRadius(scale * 0.08f, scale * 0.08f)
    )

    // Head & yellow logger hard-hat
    val headCenter = Offset(lx, ly - scale * 0.70f)
    drawCircle(
        color = Color(0xFFFDE68A),
        radius = scale * 0.12f,
        center = headCenter
    )
    drawArc(
        color = Color(0xFFF59E0B),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(headCenter.x - scale * 0.15f, headCenter.y - scale * 0.16f),
        size = Size(scale * 0.30f, scale * 0.24f)
    )

    // Animated swinging axe handle & metallic blade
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
    // Silver axe blade wedge
    scratch.animalPath.reset()
    scratch.animalPath.moveTo(axeHeadPos.x, axeHeadPos.y)
    scratch.animalPath.lineTo(axeHeadPos.x - scale * 0.15f, axeHeadPos.y - scale * 0.08f)
    scratch.animalPath.lineTo(axeHeadPos.x - scale * 0.11f, axeHeadPos.y + scale * 0.11f)
    scratch.animalPath.close()
    drawPath(path = scratch.animalPath, color = Color(0xFFE2E8F0))

    // Flying wood chips when actively chopping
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
    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.30f),
        topLeft = Offset(pos.x - scale * 0.35f, pos.y - scale * 0.10f),
        size = Size(scale * 0.70f, scale * 0.22f)
    )
    // Agile orange body
    drawOval(
        color = Color(0xFFEA580C),
        topLeft = Offset(pos.x - scale * 0.28f, pos.y - scale * 0.28f),
        size = Size(scale * 0.52f, scale * 0.24f)
    )
    // Fluffy wagging tail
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
    // Fox head & pointed ears
    val headCenter = Offset(pos.x + scale * 0.24f, pos.y - scale * 0.28f)
    drawCircle(
        color = Color(0xFFF97316),
        radius = scale * 0.14f,
        center = headCenter
    )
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
    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.32f),
        topLeft = Offset(pos.x - scale * 0.36f, pos.y - scale * 0.10f),
        size = Size(scale * 0.72f, scale * 0.22f)
    )
    // Slender legs
    val legColor = Color(0xFF78350F)
    val legStroke = max(1.6f, scale * 0.06f)
    drawLine(legColor, Offset(pos.x - scale * 0.18f, pos.y), Offset(pos.x - scale * 0.18f, pos.y - scale * 0.28f), legStroke)
    drawLine(legColor, Offset(pos.x + scale * 0.16f, pos.y), Offset(pos.x + scale * 0.16f, pos.y - scale * 0.28f), legStroke)

    // Warm fawn torso
    drawRoundRect(
        color = Color(0xFFB45309),
        topLeft = Offset(pos.x - scale * 0.26f, pos.y - scale * 0.44f),
        size = Size(scale * 0.50f, scale * 0.22f),
        cornerRadius = CornerRadius(scale * 0.10f, scale * 0.10f)
    )
    // White fawn spots
    drawCircle(Color(0xFFFEF3C7).copy(alpha = 0.75f), scale * 0.035f, Offset(pos.x - scale * 0.08f, pos.y - scale * 0.34f))
    drawCircle(Color(0xFFFEF3C7).copy(alpha = 0.75f), scale * 0.035f, Offset(pos.x + scale * 0.04f, pos.y - scale * 0.36f))

    // Neck & head
    val headPos = Offset(pos.x - scale * 0.26f, pos.y - scale * 0.58f + headNod)
    drawLine(
        color = Color(0xFFB45309),
        start = Offset(pos.x - scale * 0.18f, pos.y - scale * 0.38f),
        end = headPos,
        strokeWidth = max(2.2f, scale * 0.11f),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFFD97706),
        radius = scale * 0.11f,
        center = headPos
    )
    // Golden antlers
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
        color = Color(0xFFBAE6FD).copy(alpha = 0.88f),
        style = Stroke(width = max(1.5f, wingSpan * 0.09f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
