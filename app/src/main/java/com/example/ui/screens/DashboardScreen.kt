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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
        val adaptiveDialSize = minOf(maxWidth * 0.54f, maxHeight * 0.34f).coerceIn(156.dp, 216.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState(), enabled = !isRingDragging)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row with Shield Status Pill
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
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Focus Sanctuary",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Obsidian Forest • Interactive Study Lock",
                            style = MaterialTheme.typography.bodySmall,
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
                        .clip(RoundedCornerShape(16.dp))
                        .iosSpringClick(onClick = onOpenSettingsTab)
                        .testTag("focus_header_shield_status"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (uiState.permissions.allRequiredGranted) {
                        palette.emeraldContainer
                    } else {
                        palette.coralContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (uiState.permissions.allRequiredGranted) {
                            palette.emerald.copy(alpha = 0.55f)
                        } else {
                            palette.coral.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Shield Permissions Status",
                            tint = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.coral,
                            modifier = Modifier.size(15.dp)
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

            // Personal Forest Summary Banner with Daily Focus Goal Ring (120m daily goal)
            val dailyGoalMinutes = 120
            val dailyGoalFraction = (todayMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
            GlassObsidianCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .iosSpringClick(onClick = onOpenInsightsTab)
                    .testTag("personal_forest_summary_banner"),
                cornerRadius = 22.dp,
                accentBorderColor = palette.emerald.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        com.example.ui.components.MiniSanctuaryTreeIcon(
                            growth = 1f,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "YOUR PERSONAL FOREST",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.emerald,
                                    letterSpacing = 0.9.sp
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = palette.goldContainer.copy(alpha = 0.75f),
                                    border = BorderStroke(0.8.dp, palette.gold.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "${todayMinutes}/${dailyGoalMinutes}m Today",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.gold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "$totalHealthyTrees Trees • $totalFocusHoursText Focused • ${currentStreakDays}d Streak",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap to explore your 3D Forest & Analytics →",
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DailyFocusGoalRingBadge(
                        progress = dailyGoalFraction,
                        todayMinutes = todayMinutes
                    )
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
                    shape = RoundedCornerShape(20.dp),
                    color = palette.emeraldContainer.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Healthy Tree Planted in Your Forest!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "${uiState.lastCompletedMinutes}m logged • Tree fully grown & Do Not Disturb turned OFF.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        IconButton(
                            onClick = onDismissCompletion,
                            modifier = Modifier.size(36.dp)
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

            // Main Focus Configuration Card with Interactive Circular Drag-and-Tap Hero Dial
            GlassObsidianCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                accentBorderColor = palette.accent.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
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

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.emeraldContainer.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.48f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Stage ${previewStage.stageNumber}/5 • ${previewStage.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.emerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCustomTimerControls = !showCustomTimerControls
                                }
                                .testTag("toggle_steppers_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (showCustomTimerControls) palette.accent.copy(alpha = 0.22f) else palette.elevated,
                            border = BorderStroke(
                                1.dp,
                                if (showCustomTimerControls) palette.accent else palette.border
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (showCustomTimerControls) "Hide Steppers" else "Fine-Tune H/M",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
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
                            val newHours = scrubbedMinutes / 60
                            val newMins = scrubbedMinutes % 60
                            onSetHours(newHours)
                            onSetMinutes(newMins)
                        },
                        onRingDragStateChanged = { dragging ->
                            isRingDragging = dragging
                        }
                    )

                    // Interactive Duration Readout with Quick -5m / +5m Tactile Nudge Pills & End Time
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .iosSpringClick {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val nextTotal = (totalMins - 5).coerceAtLeast(5)
                                        onSetHours(nextTotal / 60)
                                        onSetMinutes(nextTotal % 60)
                                    }
                                    .testTag("quick_minus_5m_button"),
                                shape = RoundedCornerShape(13.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "-5m",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkSecondary
                                    )
                                }
                            }

                            Text(
                                text = formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (fontScale >= 1.35f) 28.sp else 36.sp,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                softWrap = false
                            )

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .iosSpringClick {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val nextTotal = (totalMins + 5).coerceAtMost(12 * 60 + 55)
                                        onSetHours(nextTotal / 60)
                                        onSetMinutes(nextTotal % 60)
                                    }
                                    .testTag("quick_plus_5m_button"),
                                shape = RoundedCornerShape(13.dp),
                                color = palette.emeraldContainer.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.45f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+5m",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.emerald
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = palette.gold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Drag ring or tap preset • Ends $endTimeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        // 1-Tap Inline Pomodoro Rhythm Chip (always accessible without expanding drawer)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .iosSpringClick {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePomodoro(!uiState.pomodoroEnabled)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (uiState.pomodoroEnabled) {
                                palette.goldContainer.copy(alpha = 0.70f)
                            } else {
                                palette.elevated.copy(alpha = 0.75f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (uiState.pomodoroEnabled) palette.gold.copy(alpha = 0.50f) else palette.border
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (uiState.pomodoroEnabled) {
                                        "Pomodoro Rhythm ON • ${uiState.pomodoroWorkMinutes}m Focus / ${uiState.pomodoroBreakMinutes}m Forest Break"
                                    } else {
                                        "Continuous Deep Focus • Tap to enable Pomodoro Breaks"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (uiState.pomodoroEnabled) palette.gold else palette.inkSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // 1. Duration Presets (25m, 45m, 50m, 1h 30m, 2h) — Responsive, Zero Horizontal Overflow
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val wrapPresets = maxWidth < 330.dp || fontScale >= 1.25f
                        if (wrapPresets) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                STUDY_PRESETS.chunked(3).forEach { rowPresets ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowPresets.forEach { preset ->
                                            PresetOptionPill(
                                                preset = preset,
                                                selected = uiState.selectedHours == preset.hours &&
                                                    uiState.selectedMinutes == preset.minutes,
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
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                STUDY_PRESETS.forEach { preset ->
                                    PresetOptionPill(
                                        preset = preset,
                                        selected = uiState.selectedHours == preset.hours &&
                                            uiState.selectedMinutes == preset.minutes,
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
                        }
                    }

                    // 2. Hours and Minutes Steppers + Pomodoro Interval Toggle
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
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes - 5
                                                } else {
                                                    uiState.selectedMinutes - 1
                                                }
                                                onSetMinutes(next.coerceAtLeast(0))
                                            },
                                            onIncrement = {
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes + 5
                                                } else {
                                                    uiState.selectedMinutes + 1
                                                }
                                                onSetMinutes(next.coerceAtMost(55))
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
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes - 5
                                                } else {
                                                    uiState.selectedMinutes - 1
                                                }
                                                onSetMinutes(next.coerceAtLeast(0))
                                            },
                                            onIncrement = {
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes + 5
                                                } else {
                                                    uiState.selectedMinutes + 1
                                                }
                                                onSetMinutes(next.coerceAtMost(55))
                                            },
                                            decrementTag = "minutes_minus_button",
                                            incrementTag = "minutes_plus_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onTogglePomodoro(!uiState.pomodoroEnabled) },
                                shape = RoundedCornerShape(18.dp),
                                color = palette.elevated.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pomodoro Intervals",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = "${uiState.pomodoroWorkMinutes}m focus • ${uiState.pomodoroBreakMinutes}m rest",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = uiState.pomodoroEnabled,
                                        onCheckedChange = onTogglePomodoro,
                                        modifier = Modifier.testTag("pomodoro_toggle"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = palette.accent
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 5. Task Selection Card (Unclipped text, full area clickable, proper alignment)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick(onClick = onOpenTasksTab)
                            .testTag("sanctuary_task_selector"),
                        shape = RoundedCornerShape(18.dp),
                        color = palette.elevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.gold.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTIVE STUDY TASK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    letterSpacing = 0.9.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = selectedTask?.title ?: "Tap to select or add a study task",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selectedTask != null) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selectedTask != null) palette.inkPrimary else palette.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (activeTasks.size > 1) {
                                Surface(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .iosSpringClick {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val currIdx = activeTasks.indexOfFirst { it.id == selectedTask?.id }
                                            val nextTask = activeTasks[(currIdx + 1) % activeTasks.size]
                                            onSelectTask(nextTask.id)
                                        },
                                    shape = CircleShape,
                                    color = palette.surface,
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = "Switch task",
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Open tasks",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // 4. Optimized Statistics & App Shield Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick(onClick = onOpenAppsTab)
                            .testTag("sanctuary_stats_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = palette.elevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, palette.border)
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
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.emerald.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = palette.emerald,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "APP SHIELD & TODAY'S USAGE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary,
                                            letterSpacing = 0.9.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${todayMinutes}m focused today • $todaySessions sessions",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.accent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "Manage",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.emeraldContainer.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = "${uiState.allowedAppsCount} Allowed",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.emerald,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.coralContainer.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = "${uiState.blockedAppsCount} Blocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.coral,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onOpenInsightsTab)
                                        .testTag("sanctuary_open_insights_chip"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.40f))
                                ) {
                                    Text(
                                        text = "View Trends →",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Bottom Action Button ("Plant & Start Focus") — Always 100% Accessible
                    FocusGradientButton(
                        text = "Plant & Start Focus",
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
                        accentGradient = listOf(palette.emerald, palette.accentDeep, palette.gold.copy(alpha = 0.88f)),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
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
private fun DailyFocusGoalRingBadge(
    progress: Float,
    todayMinutes: Int
) {
    val palette = LocalFocusPalette.current
    val clamped = progress.coerceIn(0f, 1f)
    val percent = (clamped * 100f).toInt()
    Box(
        modifier = Modifier
            .size(48.dp)
            .testTag("daily_focus_goal_ring"),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 4.2.dp.toPx()
            drawArc(
                color = palette.emerald.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = stroke,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to palette.emerald,
                    0.7f to palette.accent,
                    1.0f to palette.gold
                ),
                startAngle = -90f,
                sweepAngle = (360f * clamped).coerceAtLeast(8f),
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = stroke,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (todayMinutes > 0) "${percent}%" else "0%",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (clamped >= 1f) palette.gold else palette.inkPrimary
            )
            Text(
                text = "GOAL",
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                color = palette.emerald,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun PresetOptionPill(
    preset: StudyPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(15.dp))
            .iosSpringClick(onClick = onClick)
            .testTag("preset_${preset.hours}_${preset.minutes}"),
        shape = RoundedCornerShape(15.dp),
        color = if (selected) {
            palette.emeraldContainer.copy(alpha = 0.92f)
        } else {
            palette.elevated.copy(alpha = 0.85f)
        },
        border = BorderStroke(
            width = if (selected) 1.3.dp else 1.dp,
            color = if (selected) palette.gold.copy(alpha = 0.80f) else palette.border
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) palette.inkPrimary else palette.inkPrimary.copy(alpha = 0.90f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.cycleBadge,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) palette.gold else palette.inkSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1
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
