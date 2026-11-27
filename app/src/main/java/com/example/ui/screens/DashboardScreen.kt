package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.StudyTask
import com.example.ui.components.DurationStepperUnit
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.FocusUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class StudyPreset(
    val label: String,
    val cycleBadge: String,
    val hours: Int,
    val minutes: Int,
    val workMin: Int,
    val breakMin: Int
)

private val STUDY_PRESETS = listOf(
    StudyPreset("25m", "25/5", 0, 25, 25, 5),
    StudyPreset("45m", "45/5", 0, 45, 45, 5),
    StudyPreset("50m", "50/10", 0, 50, 50, 10),
    StudyPreset("1h 30m", "45/5", 1, 30, 45, 5),
    StudyPreset("2h", "50/10", 2, 0, 50, 10)
)

/**
 * Vertically Scrollable Focus Mode Sanctuary (Main Focus Tab):
 * - Luxury Obsidian Forest command deck featuring an interactive circular drag-and-tap
 *   Living Focus Tree Hero Dial, 1-tap duration presets, Personal Forest Daily Goal Ring,
 *   inline Pomodoro rhythm switcher, study task selector, and App Shield status card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusSanctuaryScreen(
    uiState: FocusUiState,
    tasks: List<StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    onSetHours: (Int) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onSetTotalDurationMinutes: ((Int) -> Unit)? = null,
    onApplyPreset: (Int, Int, Int, Int) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit,
    onSelectTask: (Long?) -> Unit,
    onDismissCompletion: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenInsightsTab: () -> Unit = {},
    onOpenAppsTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onStartFocus: () -> Unit,
    recentSessions: List<com.example.data.FocusSessionLog> = emptyList()
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    var showCustomTimerControls by remember { mutableStateOf(false) }
    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showMissingPermDialog by remember { mutableStateOf(false) }

    val applyTotalMinutes: (Int) -> Unit = remember(onSetTotalDurationMinutes, onSetHours, onSetMinutes) {
        { targetMinutes: Int ->
            val clamped = targetMinutes.coerceIn(1, 12 * 60 + 55)
            if (onSetTotalDurationMinutes != null) {
                onSetTotalDurationMinutes(clamped)
            } else {
                val h = clamped / 60
                val m = clamped % 60
                if (m > 0) {
                    onSetMinutes(m)
                    onSetHours(h)
                } else {
                    onSetHours(h)
                    onSetMinutes(0)
                }
            }
        }
    }

    // Personal Forest metrics (Healthy Trees, Focus Hours, Daily Streak)
    val totalHealthyTrees = remember(recentSessions, todaySessions) {
        maxOf(recentSessions.count { it.completedNaturally }, todaySessions)
    }
    val totalFocusMinutesAllTime = remember(recentSessions, todayMinutes) {
        maxOf(recentSessions.sumOf { it.actualDurationMinutes }, todayMinutes)
    }
    val totalFocusHoursText = remember(totalFocusMinutesAllTime) {
        String.format(Locale.US, "%.1fh", totalFocusMinutesAllTime / 60f)
    }
    val currentStreakDays = remember(recentSessions, todayMinutes) {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        val dayMs = 24L * 60L * 60L * 1000L
        var streak = 0
        for (daysAgo in 0..30) {
            val start = todayStart - daysAgo * dayMs
            val end = start + dayMs
            val mins = recentSessions
                .filter { it.endedAt in start until end }
                .sumOf { it.actualDurationMinutes } + if (daysAgo == 0) todayMinutes else 0
            if (mins > 0) {
                streak++
            } else if (daysAgo > 0) {
                break
            }
        }
        streak
    }

    // Zero-polling time listener for accurate "Ends h:mm a" calculation
    var currentTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                currentTimeMs = System.currentTimeMillis()
            }
        }
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    val endTimeLabel = remember(currentTimeMs, uiState.selectedHours, uiState.selectedMinutes) {
        val endMs = currentTimeMs + uiState.totalSelectedMinutes * 60_000L
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(endMs))
    }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    var isRingDragging by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val adaptiveDialSize = minOf(maxWidth * 0.46f, maxHeight * 0.25f).coerceIn(138.dp, 184.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState(), enabled = !isRingDragging)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Clean, Zero-Truncation Top Header Row with Shield Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    com.example.ui.components.MiniSanctuaryTreeIcon(
                        growth = 1f,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Focus",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Study Sanctuary",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .iosSpringClick(onClick = onOpenSettingsTab)
                        .testTag("focus_header_shield_status"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (uiState.permissions.allRequiredGranted) {
                        palette.emeraldContainer.copy(alpha = 0.78f)
                    } else {
                        palette.coralContainer.copy(alpha = 0.82f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (uiState.permissions.allRequiredGranted) {
                            palette.emerald.copy(alpha = 0.34f)
                        } else {
                            palette.coral.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Shield Permissions Status",
                            tint = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.coral,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (uiState.permissions.allRequiredGranted) {
                                "Shield Ready"
                            } else {
                                "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount} Perms"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // 2. Compact Zero-Clip Personal Forest Summary Strip (Trees • Today Goal • Streak)
            val dailyGoalMinutes = 120
            val dailyGoalFraction = (todayMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
            val dailyGoalPercent = (dailyGoalFraction * 100f).toInt()
            GlassObsidianCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .iosSpringClick(onClick = onOpenInsightsTab)
                    .testTag("personal_forest_summary_banner"),
                cornerRadius = 20.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            com.example.ui.components.MiniSanctuaryTreeIcon(
                                growth = 1f,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "FOREST",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.emerald,
                                letterSpacing = 0.8.sp,
                                maxLines = 1
                            )
                        }
                        Surface(
                            modifier = Modifier.testTag("daily_focus_goal_ring"),
                            shape = RoundedCornerShape(8.dp),
                            color = palette.goldContainer.copy(alpha = 0.72f),
                            border = BorderStroke(0.8.dp, palette.gold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${todayMinutes}/${dailyGoalMinutes}m • ${dailyGoalPercent}%",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = (10.5f / fontScale.coerceAtLeast(1f)).coerceIn(8.8f, 10.5f).sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.gold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactForestStatTile(
                            value = "$totalHealthyTrees",
                            label = "Trees",
                            accentColor = palette.emerald,
                            fontScale = fontScale,
                            modifier = Modifier.weight(1f)
                        )
                        CompactForestStatTile(
                            value = totalFocusHoursText,
                            label = "Focused",
                            accentColor = palette.inkPrimary,
                            fontScale = fontScale,
                            modifier = Modifier.weight(1f)
                        )
                        CompactForestStatTile(
                            value = "${currentStreakDays}d",
                            label = "Streak",
                            accentColor = palette.gold,
                            fontScale = fontScale,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Slim glowing daily goal progress bar (replaces clipped 52dp circle)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.emerald.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(dailyGoalFraction.coerceAtLeast(0.04f))
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(palette.emerald, palette.accent, palette.gold)
                                    )
                                )
                        )
                    }
                }
            }

            // Session Completion Celebration Banner (appears after Focus finishes & adds a Healthy Tree)
            AnimatedVisibility(
                visible = uiState.showCompletionBanner,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("completion_celebration_banner"),
                    shape = RoundedCornerShape(18.dp),
                    color = palette.emeraldContainer.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Healthy Tree Planted!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "${uiState.lastCompletedMinutes}m logged • DND turned OFF.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        IconButton(
                            onClick = onDismissCompletion,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss completion banner",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 3. Main Focus Configuration Card with Interactive Dial, Effortless Time Adjusters & Start CTA
            GlassObsidianCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                accentBorderColor = palette.accent.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Dynamic 5-Stage Tree Growth Preview based on selected session minutes
                    val totalMins = uiState.totalSelectedMinutes
                    val previewGrowth = when {
                        totalMins <= 20 -> 0.12f // Stage 1: Seed
                        totalMins <= 40 -> 0.30f // Stage 2: Sprout
                        totalMins <= 55 -> 0.52f // Stage 3: Sapling
                        totalMins < 90 -> 0.76f  // Stage 4: Young Tree
                        else -> 0.96f            // Stage 5: Fully Grown Tree
                    }
                    val previewRing = (totalMins / 180f).coerceIn(0.04f, 1f)
                    val previewStage = com.example.ui.components.treeStageForElapsedFraction(previewGrowth)

                    // Single clean top bar inside card: Stage Badge on left, Custom H:M toggle on right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.emeraldContainer.copy(alpha = 0.76f),
                            border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.30f))
                        ) {
                            Text(
                                text = "Stage ${previewStage.stageNumber}/5 • ${previewStage.title}",
                                fontSize = (11f / fontScale.coerceAtLeast(1f)).coerceIn(9.2f, 11f).sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.emerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .iosSpringClick {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCustomTimerControls = !showCustomTimerControls
                                }
                                .testTag("toggle_steppers_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (showCustomTimerControls) palette.accent.copy(alpha = 0.22f) else palette.elevated.copy(alpha = 0.82f),
                            border = BorderStroke(
                                1.dp,
                                if (showCustomTimerControls) palette.accent.copy(alpha = 0.75f) else palette.border.copy(alpha = 0.65f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (showCustomTimerControls) "Done" else "H:M",
                                    fontSize = (11f / fontScale.coerceAtLeast(1f)).coerceIn(9.2f, 11f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Interactive Centerpiece 3D Living Focus Tree Dial (Drag or tap the circular emerald ring!)
                    com.example.ui.components.LivingFocusTreeDial(
                        elapsedFraction = previewGrowth,
                        ringProgress = previewRing,
                        isBreak = false,
                        cycleNumber = 1,
                        dialSize = adaptiveDialSize,
                        animateAmbience = false,
                        interactiveRing = true,
                        onRingDurationMinutesChanged = { scrubbedMinutes ->
                            applyTotalMinutes(scrubbedMinutes)
                        },
                        onRingDragStateChanged = { dragging ->
                            isRingDragging = dragging
                        }
                    )

                    // Effortless, Spacious Time Readout + Dedicated 4-Column Quick Nudge Deck
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Hero centered digital readout (tap to toggle fine-tune H:M steppers)
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCustomTimerControls = !showCustomTimerControls
                                }
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = (34f / fontScale.coerceAtLeast(1f)).coerceIn(24f, 36f).sp,
                                letterSpacing = (-0.8).sp,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Ends $endTimeLabel",
                                fontSize = (11.5f / fontScale.coerceAtLeast(1f)).coerceIn(9.5f, 12f).sp,
                                color = palette.gold,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        // Full-width symmetric 4-button nudge bar: [-5m] [-1m] [+1m] [+5m]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TimeNudgeChip(
                                label = "-5m",
                                enabled = totalMins > 1,
                                isAccent = false,
                                fontScale = fontScale,
                                testTag = "quick_minus_5m_button",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextTotal = if (totalMins > 5) totalMins - 5 else 1
                                    applyTotalMinutes(nextTotal)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TimeNudgeChip(
                                label = "-1m",
                                enabled = totalMins > 1,
                                isAccent = false,
                                fontScale = fontScale,
                                testTag = "quick_minus_1m_button",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    applyTotalMinutes((totalMins - 1).coerceAtLeast(1))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TimeNudgeChip(
                                label = "+1m",
                                enabled = totalMins < 12 * 60 + 55,
                                isAccent = true,
                                fontScale = fontScale,
                                testTag = "quick_plus_1m_button",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    applyTotalMinutes((totalMins + 1).coerceAtMost(12 * 60 + 55))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TimeNudgeChip(
                                label = "+5m",
                                enabled = totalMins < 12 * 60 + 55,
                                isAccent = true,
                                fontScale = fontScale,
                                testTag = "quick_plus_5m_button",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextTotal = if (totalMins == 1) {
                                        5
                                    } else {
                                        (totalMins + 5).coerceAtMost(12 * 60 + 55)
                                    }
                                    applyTotalMinutes(nextTotal)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // 1. Duration Presets (25m, 45m, 50m, 1h 30m, 2h) — Single clean row with adaptive font
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            STUDY_PRESETS.forEach { preset ->
                                PresetOptionPill(
                                    preset = preset,
                                    selected = uiState.selectedHours == preset.hours &&
                                        uiState.selectedMinutes == preset.minutes,
                                    fontScale = fontScale,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onApplyPreset(
                                            preset.hours,
                                            preset.minutes,
                                            preset.workMin,
                                            preset.breakMin
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // 1-Tap Inline Pomodoro Rhythm Chip (single source of truth for Pomodoro toggle)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePomodoro(!uiState.pomodoroEnabled)
                                }
                                .testTag("pomodoro_toggle"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (uiState.pomodoroEnabled) {
                                palette.goldContainer.copy(alpha = 0.56f)
                            } else {
                                palette.elevated.copy(alpha = 0.72f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (uiState.pomodoroEnabled) {
                                    palette.gold.copy(alpha = 0.36f)
                                } else {
                                    palette.border.copy(alpha = 0.60f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = if (uiState.pomodoroEnabled) palette.gold else palette.inkSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = if (uiState.pomodoroEnabled) {
                                            "Pomodoro • ${uiState.pomodoroWorkMinutes}m / ${uiState.pomodoroBreakMinutes}m"
                                        } else {
                                            "Continuous Focus"
                                        },
                                        fontSize = (11.5f / fontScale.coerceAtLeast(1f)).coerceIn(9.5f, 12f).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (uiState.pomodoroEnabled) palette.inkPrimary else palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (uiState.pomodoroEnabled) {
                                        palette.gold.copy(alpha = 0.22f)
                                    } else {
                                        palette.surface.copy(alpha = 0.85f)
                                    }
                                ) {
                                    Text(
                                        text = if (uiState.pomodoroEnabled) "ON" else "OFF",
                                        fontSize = (10f / fontScale.coerceAtLeast(1f)).coerceIn(8.8f, 10.5f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (uiState.pomodoroEnabled) palette.gold else palette.inkSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 2. Hours and Minutes Steppers + Pomodoro Interval Toggle (Expandable via H:M or tapping time)
                    AnimatedVisibility(
                        visible = showCustomTimerControls,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val stackVertically = maxWidth < 275.dp || fontScale >= 1.45f
                                if (stackVertically) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        DurationStepperUnit(
                                            value = uiState.selectedHours,
                                            label = "Hours",
                                            onDecrement = { onSetHours(uiState.selectedHours - 1) },
                                            onIncrement = { onSetHours(uiState.selectedHours + 1) },
                                            decrementTag = "hours_minus_button",
                                            incrementTag = "hours_plus_button",
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        DurationStepperUnit(
                                            value = uiState.selectedMinutes,
                                            label = "Minutes",
                                            onDecrement = {
                                                val next = (uiState.selectedMinutes - 1).coerceAtLeast(0)
                                                onSetMinutes(next)
                                            },
                                            onIncrement = {
                                                val next = (uiState.selectedMinutes + 1).coerceAtMost(59)
                                                onSetMinutes(next)
                                            },
                                            decrementTag = "minutes_minus_button",
                                            incrementTag = "minutes_plus_button",
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        DurationStepperUnit(
                                            value = uiState.selectedHours,
                                            label = "Hours",
                                            onDecrement = { onSetHours(uiState.selectedHours - 1) },
                                            onIncrement = { onSetHours(uiState.selectedHours + 1) },
                                            decrementTag = "hours_minus_button",
                                            incrementTag = "hours_plus_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                        DurationStepperUnit(
                                            value = uiState.selectedMinutes,
                                            label = "Minutes",
                                            onDecrement = {
                                                val next = (uiState.selectedMinutes - 1).coerceAtLeast(0)
                                                onSetMinutes(next)
                                            },
                                            onIncrement = {
                                                val next = (uiState.selectedMinutes + 1).coerceAtMost(59)
                                                onSetMinutes(next)
                                            },
                                            decrementTag = "minutes_minus_button",
                                            incrementTag = "minutes_plus_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                        }
                    }

                    // 3. Primary Action Button ("Start Focus") — Prominent, clean & zoom-safe
                    FocusGradientButton(
                        text = "Start Focus • ${formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes)}",
                        onClick = {
                            if (uiState.permissions.allRequiredGranted) {
                                showConfirmStartDialog = true
                            } else {
                                showMissingPermDialog = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_focus_button"),
                        accentGradient = listOf(palette.emerald, palette.accent, palette.accentDeep),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    )

                    // 4. Compact Task & App Shield Quick Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Task Selector Pill
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick(onClick = onOpenTasksTab)
                                .testTag("sanctuary_task_selector"),
                            shape = RoundedCornerShape(14.dp),
                            color = palette.elevated.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.60f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "STUDY TASK",
                                        fontSize = (9f / fontScale.coerceAtLeast(1f)).coerceIn(7.8f, 9f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkSecondary,
                                        letterSpacing = 0.6.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = selectedTask?.title ?: "Select task",
                                        fontSize = (11.5f / fontScale.coerceAtLeast(1f)).coerceIn(9.5f, 11.8f).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (activeTasks.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val currIdx = activeTasks.indexOfFirst { it.id == selectedTask?.id }
                                                val nextTask = activeTasks[(currIdx + 1) % activeTasks.size]
                                                onSelectTask(nextTask.id)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = "Switch task",
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // App Shield Pill
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick(onClick = onOpenAppsTab)
                                .testTag("sanctuary_stats_card"),
                            shape = RoundedCornerShape(14.dp),
                            color = palette.elevated.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.60f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = palette.emerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "APP SHIELD",
                                        fontSize = (9f / fontScale.coerceAtLeast(1f)).coerceIn(7.8f, 9f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkSecondary,
                                        letterSpacing = 0.6.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${uiState.allowedAppsCount} Allowed • ${uiState.blockedAppsCount} Blocked",
                                        fontSize = (11f / fontScale.coerceAtLeast(1f)).coerceIn(9.2f, 11.4f).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Manage Shield",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    // Strict Session Start Confirmation Dialog
    if (showConfirmStartDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmStartDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Lock In for ${formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes)}?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "• Allowed study apps stay accessible directly inside Focus; all disallowed apps are strictly blocked and auto-closed.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Incoming & active phone calls and volume controls remain allowed, and Do Not Disturb automatically turns OFF when Focus ends.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Early stop requires ANOTHER live person's face + 6-digit verification code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Lock & Start",
                    onClick = {
                        showConfirmStartDialog = false
                        onStartFocus()
                    },
                    accentGradient = listOf(palette.coral, palette.accent)
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStartDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }

    // Missing Required Permissions Guard Dialog
    if (showMissingPermDialog) {
        AlertDialog(
            onDismissRequest = { showMissingPermDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Enable Missing Permissions",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "${uiState.permissions.remainingRequiredCount} required permission(s) are currently turned off. Open Settings to re-enable them before starting Strict Focus.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Open Settings",
                    onClick = {
                        showMissingPermDialog = false
                        onOpenSettingsTab()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showMissingPermDialog = false }) {
                    Text("Not Now", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun CompactForestStatTile(
    value: String,
    label: String,
    accentColor: Color,
    fontScale: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.elevated.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.50f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontSize = (13.5f / fontScale.coerceAtLeast(1f)).coerceIn(10.5f, 14f).sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = (10.5f / fontScale.coerceAtLeast(1f)).coerceIn(8.8f, 11f).sp,
                fontWeight = FontWeight.Medium,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimeNudgeChip(
    label: String,
    enabled: Boolean,
    isAccent: Boolean,
    fontScale: Float,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(if (enabled) Modifier.iosSpringClick(onClick = onClick) else Modifier)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = when {
            !enabled -> palette.elevated.copy(alpha = 0.30f)
            isAccent -> palette.emeraldContainer.copy(alpha = 0.72f)
            else -> palette.elevated.copy(alpha = 0.85f)
        },
        border = BorderStroke(
            1.dp,
            when {
                !enabled -> palette.border.copy(alpha = 0.25f)
                isAccent -> palette.emerald.copy(alpha = 0.36f)
                else -> palette.border.copy(alpha = 0.65f)
            }
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = (13f / fontScale.coerceAtLeast(1f)).coerceIn(10.5f, 13.5f).sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    !enabled -> palette.inkSecondary.copy(alpha = 0.38f)
                    isAccent -> palette.emerald
                    else -> palette.inkPrimary
                },
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PresetOptionPill(
    preset: StudyPreset,
    selected: Boolean,
    fontScale: Float = 1f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .iosSpringClick(onClick = onClick)
            .testTag("preset_${preset.hours}_${preset.minutes}"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            palette.emeraldContainer.copy(alpha = 0.88f)
        } else {
            palette.elevated.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = if (selected) 1.25.dp else 1.dp,
            color = if (selected) palette.gold.copy(alpha = 0.68f) else palette.border.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = preset.label,
                fontSize = (11.5f / fontScale.coerceAtLeast(1f)).coerceIn(9.2f, 12f).sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) palette.inkPrimary else palette.inkPrimary.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.cycleBadge,
                fontSize = (8.8f / fontScale.coerceAtLeast(1f)).coerceIn(7.4f, 9f).sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) palette.gold else palette.inkSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun formatHoursMinutes(hours: Int, minutes: Int): String {
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}
