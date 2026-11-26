package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FocusSessionLog
import com.example.data.StudyTask
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class RechartsStyleMode {
    AREA,
    BAR
}

private data class DailyFocusPoint(
    val dayStartMs: Long,
    val shortDayLabel: String,
    val fullDateLabel: String,
    val focusMinutes: Int,
    val completedSessions: Int,
    val blockedAttempts: Int,
    val tasksCompletedOnDay: Int,
    val isToday: Boolean
)

private data class SubjectCompletionMetric(
    val subject: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val completedPomodoros: Int,
    val estimatedPomodoros: Int
) {
    val completionPercent: Int
        get() = if (totalTasks > 0) ((completedTasks * 100f) / totalTasks).roundToInt().coerceIn(0, 100) else 0
}

/**
 * Recharts-Inspired Interactive Data Visualization Screen:
 * - Visualizes Daily Focus Time Trends (Smooth Cubic Area Chart & Bar Chart with Cartesian dashed grids,
 *   interactive touch/drag tooltip inspector, and 7-Day / 14-Day window selectors).
 * - Visualizes Task Completion Rates (Radial Multi-Ring Completion Gauge, Pomodoro efficiency,
 *   natural session completion rate, and Subject/Priority breakdown bars).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    sessions: List<FocusSessionLog>,
    tasks: List<StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    onOpenTasksTab: () -> Unit,
    onOpenFocusTab: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current

    var selectedDayRange by remember { mutableIntStateOf(7) }
    var chartMode by remember { mutableStateOf(RechartsStyleMode.AREA) }

    val dailyPoints = remember(sessions, tasks, selectedDayRange, todayMinutes, todaySessions) {
        buildDailyFocusPoints(
            sessions = sessions,
            tasks = tasks,
            daysCount = selectedDayRange,
            liveTodayMinutes = todayMinutes,
            liveTodaySessions = todaySessions
        )
    }

    var selectedPointIndex by remember(dailyPoints.size) {
        mutableIntStateOf((dailyPoints.size - 1).coerceAtLeast(0))
    }

    LaunchedEffect(dailyPoints.size) {
        selectedPointIndex = (dailyPoints.size - 1).coerceAtLeast(0)
    }

    val activePoint = dailyPoints.getOrNull(selectedPointIndex) ?: dailyPoints.lastOrNull()

    // Aggregate metrics
    val totalRangeMinutes = remember(dailyPoints) { dailyPoints.sumOf { it.focusMinutes } }
    val avgDailyMinutes = remember(dailyPoints, totalRangeMinutes) {
        if (dailyPoints.isNotEmpty()) (totalRangeMinutes.toFloat() / dailyPoints.size).roundToInt() else 0
    }
    val activeStreakDays = remember(sessions, todayMinutes) {
        computeFocusStreakDays(sessions, todayMinutes)
    }
    val totalBlockedAttempts = remember(dailyPoints) { dailyPoints.sumOf { it.blockedAttempts } }

    // Task completion metrics
    val totalTasksCount = tasks.size
    val completedTasksCount = remember(tasks) { tasks.count { it.isCompleted } }
    val taskCompletionRate = remember(totalTasksCount, completedTasksCount) {
        if (totalTasksCount > 0) {
            ((completedTasksCount * 100f) / totalTasksCount).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
    }

    val totalEstimatedPomodoros = remember(tasks) {
        tasks.sumOf { it.estimatedPomodoros.coerceAtLeast(1) }
    }
    val totalCompletedPomodoros = remember(tasks) {
        tasks.sumOf {
            if (it.isCompleted) it.CompletedOrEstimatedPomodoros() else it.completedPomodoros
        }
    }
    val pomodoroCompletionRate = remember(totalEstimatedPomodoros, totalCompletedPomodoros) {
        if (totalEstimatedPomodoros > 0) {
            ((totalCompletedPomodoros * 100f) / totalEstimatedPomodoros).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
    }

    val naturalSessionRate = remember(sessions) {
        if (sessions.isNotEmpty()) {
            val natural = sessions.count { it.completedNaturally }
            ((natural * 100f) / sessions.size).roundToInt().coerceIn(0, 100)
        } else {
            100
        }
    }

    val subjectMetrics = remember(tasks) {
        buildSubjectCompletionMetrics(tasks)
    }

    val chartEntranceProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "recharts_entrance"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .testTag("insights_screen_root"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row + Range Toggle (7D / 14D)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(palette.accent, palette.emerald)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueryStats,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Focus Analytics",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Daily Focus Trends & Task Completion Rates",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // 7D / 14D Range Selector
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.elevated)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(7 to "7D", 14 to "14D").forEach { (days, label) ->
                        val selected = selectedDayRange == days
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .iosSpringClick {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedDayRange = days
                                }
                                .testTag("insights_range_${days}d"),
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) palette.accent else Color.Transparent
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else palette.inkSecondary,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Top KPI Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InsightKpiCard(
                    label = "${selectedDayRange}D Focus",
                    value = formatMinutesCompact(totalRangeMinutes),
                    subtext = "Avg ${avgDailyMinutes}m/day",
                    accentColor = palette.accent,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                InsightKpiCard(
                    label = "Task Rate",
                    value = "$taskCompletionRate%",
                    subtext = "$completedTasksCount/$totalTasksCount done",
                    accentColor = palette.emerald,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.FactCheck,
                            contentDescription = null,
                            tint = palette.emerald,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                InsightKpiCard(
                    label = "Streak",
                    value = "${activeStreakDays}d",
                    subtext = "$totalBlockedAttempts shielded",
                    accentColor = palette.gold,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Personal Forest Sanctuary Card (Planted 3D Healthy Trees, Total Focus Hours & Daily Streak)
            run {
                val healthySessions = remember(sessions) { sessions.filter { it.completedNaturally } }
                val totalHealthyTrees = maxOf(healthySessions.size, todaySessions)
                val allTimeMinutes = maxOf(sessions.sumOf { it.actualDurationMinutes }, todayMinutes)
                val allTimeHoursText = String.format(Locale.US, "%.1fh", allTimeMinutes / 60f)

                GlassObsidianCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_forest_sanctuary_card"),
                    cornerRadius = 24.dp,
                    accentBorderColor = palette.emerald.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PERSONAL FOREST SANCTUARY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.emerald,
                                    letterSpacing = 1.0.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$totalHealthyTrees Healthy Trees • $allTimeHoursText Total Focus • ${activeStreakDays}d Streak",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .iosSpringClick(onClick = onOpenFocusTab),
                                shape = RoundedCornerShape(12.dp),
                                color = palette.goldContainer.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "+ Plant Tree",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.gold,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Visual Forest Grove Grid of Planted 3D Emerald Trees
                        val displayTrees = if (healthySessions.isNotEmpty()) {
                            healthySessions.take(8)
                        } else {
                            emptyList()
                        }

                        if (displayTrees.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                displayTrees.forEach { treeSession ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = palette.elevated.copy(alpha = 0.82f),
                                        border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.35f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .width(72.dp)
                                                .padding(vertical = 8.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            com.example.ui.components.MiniSanctuaryTreeIcon(
                                                growth = (treeSession.actualDurationMinutes / 25f).coerceIn(0.65f, 1f),
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Text(
                                                text = "${treeSession.actualDurationMinutes}m",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = palette.emerald,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.elevated.copy(alpha = 0.65f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.example.ui.components.MiniSanctuaryTreeIcon(
                                    growth = 1f,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Complete a Focus Session to plant your first tree",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Every completed session permanently grows a 3D emerald tree in your offline sanctuary.",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1. Recharts-Style Daily Focus Time Trend Card (Area / Bar Interactive Chart)
            GlassObsidianCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_focus_trend_chart_card"),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card Header + Area/Bar Chart Switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DAILY FOCUS TIME TRENDS",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                letterSpacing = 1.0.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tap or drag across days to inspect",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(13.dp))
                                .background(palette.elevated)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            ChartTypeChip(
                                label = "Area",
                                selected = chartMode == RechartsStyleMode.AREA,
                                icon = Icons.Rounded.ShowChart,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    chartMode = RechartsStyleMode.AREA
                                },
                                tag = "chart_mode_area"
                            )
                            ChartTypeChip(
                                label = "Bar",
                                selected = chartMode == RechartsStyleMode.BAR,
                                icon = Icons.Rounded.BarChart,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    chartMode = RechartsStyleMode.BAR
                                },
                                tag = "chart_mode_bar"
                            )
                        }
                    }

                    // Recharts Active Day Inspector Tooltip Header
                    if (activePoint != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recharts_active_tooltip"),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.elevated.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.42f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (activePoint.isToday) {
                                                "${activePoint.fullDateLabel} • Today"
                                            } else {
                                                activePoint.fullDateLabel
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${activePoint.completedSessions} sessions • ${activePoint.tasksCompletedOnDay} tasks • ${activePoint.blockedAttempts} apps shielded",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = palette.accent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = formatMinutesCompact(activePoint.focusMinutes),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Interactive Recharts Canvas (Cartesian Grid + Smooth Area / Bar + Active Crosshair)
                    RechartsFocusTrendCanvas(
                        points = dailyPoints,
                        selectedIndex = selectedPointIndex,
                        mode = chartMode,
                        progress = chartEntranceProgress,
                        onSelectIndex = { idx ->
                            if (idx != selectedPointIndex && idx in dailyPoints.indices) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedPointIndex = idx
                            }
                        }
                    )
                }
            }

            // 2. Task Completion Rate & Study Efficiency Card (Multi-Ring Radial Gauge + Breakdown)
            GlassObsidianCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_completion_rate_card"),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TASK COMPLETION & EFFICIENCY",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                letterSpacing = 1.0.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Completion rate across study tasks & Pomodoros",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .iosSpringClick(onClick = onOpenTasksTab)
                                .testTag("insights_open_tasks_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = palette.emerald.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "Tasks",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.emerald,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Radial Donut Gauge + 3 Completion Rate Metrics
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackVertically = maxWidth < 310.dp
                        if (stackVertically) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CompletionRadialDonutGauge(
                                    taskRate = taskCompletionRate,
                                    pomodoroRate = pomodoroCompletionRate,
                                    sessionRate = naturalSessionRate,
                                    progress = chartEntranceProgress
                                )
                                CompletionLegendColumn(
                                    taskRate = taskCompletionRate,
                                    completedTasks = completedTasksCount,
                                    totalTasks = totalTasksCount,
                                    pomodoroRate = pomodoroCompletionRate,
                                    completedPomodoros = totalCompletedPomodoros,
                                    estimatedPomodoros = totalEstimatedPomodoros,
                                    sessionRate = naturalSessionRate,
                                    totalSessions = sessions.size
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CompletionRadialDonutGauge(
                                    taskRate = taskCompletionRate,
                                    pomodoroRate = pomodoroCompletionRate,
                                    sessionRate = naturalSessionRate,
                                    progress = chartEntranceProgress
                                )
                                CompletionLegendColumn(
                                    taskRate = taskCompletionRate,
                                    completedTasks = completedTasksCount,
                                    totalTasks = totalTasksCount,
                                    pomodoroRate = pomodoroCompletionRate,
                                    completedPomodoros = totalCompletedPomodoros,
                                    estimatedPomodoros = totalEstimatedPomodoros,
                                    sessionRate = naturalSessionRate,
                                    totalSessions = sessions.size,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Subject / Category Completion Rate Bars
                    if (subjectMetrics.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(
                                text = "COMPLETION BY SUBJECT",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                letterSpacing = 0.9.sp
                            )

                            subjectMetrics.forEach { item ->
                                SubjectCompletionBarRow(
                                    metric = item,
                                    progress = chartEntranceProgress
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .iosSpringClick(onClick = onOpenTasksTab),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.elevated.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Add study tasks to track subject completion",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Subject completion bars update automatically as you check off tasks.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.accent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "+ Task",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Recent Focus Sessions Log Summary
            if (sessions.isNotEmpty()) {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "RECENT FOCUS SESSIONS",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            letterSpacing = 0.9.sp
                        )

                        sessions.take(5).forEach { log ->
                            RecentSessionLogRow(log = log)
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .iosSpringClick(onClick = onOpenFocusTab),
                    shape = RoundedCornerShape(20.dp),
                    color = palette.elevated.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Start a Focus Session to build your trend",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Every completed study session logs focus minutes & shielded app attempts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = palette.accent
                        ) {
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InsightKpiCard(
    label: String,
    value: String,
    subtext: String,
    accentColor: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = palette.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                icon()
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChartTypeChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .iosSpringClick(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.accent.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, palette.accent) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.accent else palette.inkSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) palette.inkPrimary else palette.inkSecondary
            )
        }
    }
}

@Composable
private fun RechartsFocusTrendCanvas(
    points: List<DailyFocusPoint>,
    selectedIndex: Int,
    mode: RechartsStyleMode,
    progress: Float,
    onSelectIndex: (Int) -> Unit
) {
    val palette = LocalFocusPalette.current
    if (points.isEmpty()) return

    val maxMinutes = remember(points) {
        val rawMax = points.maxOfOrNull { it.focusMinutes } ?: 0
        when {
            rawMax <= 30 -> 45
            rawMax <= 60 -> 75
            rawMax <= 120 -> 150
            else -> ((rawMax + 29) / 30) * 30
        }
    }

    val yAxisTicks = remember(maxMinutes) {
        listOf(maxMinutes, (maxMinutes * 2) / 3, maxMinutes / 3, 0)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Y-Axis Labels (Recharts YAxis style)
            Column(
                modifier = Modifier
                    .width(36.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yAxisTicks.forEach { tick ->
                    Text(
                        text = "${tick}m",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = palette.inkSecondary.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Main Interactive Chart Plot Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.elevated.copy(alpha = 0.45f))
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && points.isNotEmpty()) {
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 0.9999f)
                                val idx = (fraction * points.size).toInt().coerceIn(0, points.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                    }
                    .pointerInput(points.size) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (size.width > 0 && points.isNotEmpty()) {
                                val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 0.9999f)
                                val idx = (fraction * points.size).toInt().coerceIn(0, points.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                    }
                    .testTag("recharts_plot_canvas")
            ) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
                    label = "recharts_mode_switch"
                ) { activeMode ->
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@Canvas

                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                        // 1. Recharts CartesianGrid Horizontal Dashed Lines
                        for (i in 0..3) {
                            val y = h * (i / 3f)
                            drawLine(
                                color = palette.border.copy(alpha = 0.65f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (i < 3) dashEffect else null
                            )
                        }

                        val count = points.size
                        val stepX = if (count > 1) w / (count - 1).toFloat() else w / 2f

                        val coords = points.mapIndexed { index, pt ->
                            val x = if (count > 1) index * stepX else w / 2f
                            val norm = (pt.focusMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f) * progress
                            val y = h - (norm * (h - 6.dp.toPx()))
                            Offset(x, y)
                        }

                        val safeSelected = selectedIndex.coerceIn(0, coords.lastIndex)
                        val selectedOffset = coords[safeSelected]

                        // 2. Recharts Vertical Cursor Crosshair Line on Selected Day
                        drawLine(
                            color = palette.accent.copy(alpha = 0.55f),
                            start = Offset(selectedOffset.x, 0f),
                            end = Offset(selectedOffset.x, h),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = dashEffect
                        )

                        if (activeMode == RechartsStyleMode.AREA) {
                            // Build Smooth Monotone Cubic Bezier Curve Path
                            val linePath = Path()
                            val fillPath = Path()

                            coords.forEachIndexed { idx, pt ->
                                if (idx == 0) {
                                    linePath.moveTo(pt.x, pt.y)
                                    fillPath.moveTo(pt.x, h)
                                    fillPath.lineTo(pt.x, pt.y)
                                } else {
                                    val prev = coords[idx - 1]
                                    val ctrlX1 = prev.x + (pt.x - prev.x) * 0.45f
                                    val ctrlX2 = prev.x + (pt.x - prev.x) * 0.55f
                                    linePath.cubicTo(ctrlX1, prev.y, ctrlX2, pt.y, pt.x, pt.y)
                                    fillPath.cubicTo(ctrlX1, prev.y, ctrlX2, pt.y, pt.x, pt.y)
                                }
                            }

                            fillPath.lineTo(coords.last().x, h)
                            fillPath.close()

                            // Gradient Fill under Smooth Curve
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        palette.accent.copy(alpha = 0.42f),
                                        palette.emerald.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = h
                                )
                            )

                            // Main Smooth Trend Stroke
                            drawPath(
                                path = linePath,
                                brush = Brush.horizontalGradient(
                                    listOf(palette.accent, palette.emerald)
                                ),
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )

                            // Data Dots + Active Recharts Halo Dot
                            coords.forEachIndexed { idx, pt ->
                                val isSel = idx == safeSelected
                                if (isSel) {
                                    drawCircle(
                                        color = palette.accent.copy(alpha = 0.26f),
                                        radius = 10.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 5.5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = palette.accent,
                                        radius = 3.8.dp.toPx(),
                                        center = pt
                                    )
                                } else {
                                    drawCircle(
                                        color = palette.surface,
                                        radius = 4.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = palette.accent,
                                        radius = 2.6.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        } else {
                            // Recharts Rounded Bar Chart Mode
                            val slotWidth = w / count.toFloat()
                            val barWidth = (slotWidth * 0.56f).coerceIn(8.dp.toPx(), 26.dp.toPx())

                            points.forEachIndexed { idx, pt ->
                                val centerX = if (count > 1) idx * stepX else w / 2f
                                val norm = (pt.focusMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f) * progress
                                val barHeight = (norm * (h - 6.dp.toPx())).coerceAtLeast(4.dp.toPx())
                                val topY = h - barHeight
                                val isSel = idx == safeSelected

                                drawRoundRect(
                                    brush = if (isSel) {
                                        Brush.verticalGradient(
                                            listOf(palette.accent, palette.emerald)
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(
                                                palette.accent.copy(alpha = 0.58f),
                                                palette.accentDeep.copy(alpha = 0.35f)
                                            )
                                        )
                                    },
                                    topLeft = Offset(centerX - barWidth / 2f, topY),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }

        // X-Axis Day Labels (Recharts XAxis style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 44.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val stride = if (points.size > 8) 2 else 1
            points.forEachIndexed { idx, pt ->
                if (idx % stride == 0 || idx == points.lastIndex) {
                    val isSelected = idx == selectedIndex
                    Text(
                        text = pt.shortDayLabel,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected || pt.isToday) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isSelected -> palette.accent
                            pt.isToday -> palette.emerald
                            else -> palette.inkSecondary
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelectIndex(idx) }
                            .padding(horizontal = 3.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletionRadialDonutGauge(
    taskRate: Int,
    pomodoroRate: Int,
    sessionRate: Int,
    progress: Float
) {
    val palette = LocalFocusPalette.current
    Box(
        modifier = Modifier.size(132.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeOuter = 11.dp.toPx()
            val strokeInner = 9.dp.toPx()
            val gap = 6.dp.toPx()

            // Outer Ring: Task Completion Rate
            val outerInset = strokeOuter / 2f
            val outerSize = Size(size.width - strokeOuter, size.height - strokeOuter)
            drawArc(
                color = palette.emerald.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(outerInset, outerInset),
                size = outerSize,
                style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(palette.emerald, palette.accent, palette.emerald)
                ),
                startAngle = -90f,
                sweepAngle = 360f * (taskRate / 100f) * progress,
                useCenter = false,
                topLeft = Offset(outerInset, outerInset),
                size = outerSize,
                style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
            )

            // Inner Ring: Pomodoro Target Efficiency
            val innerInset = strokeOuter + gap + strokeInner / 2f
            val innerDiameter = size.width - innerInset * 2f
            if (innerDiameter > 10f) {
                val innerSize = Size(innerDiameter, innerDiameter)
                drawArc(
                    color = palette.accent.copy(alpha = 0.16f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(innerInset, innerInset),
                    size = innerSize,
                    style = Stroke(width = strokeInner, cap = StrokeCap.Round)
                )
                drawArc(
                    color = palette.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * (pomodoroRate / 100f) * progress,
                    useCenter = false,
                    topLeft = Offset(innerInset, innerInset),
                    size = innerSize,
                    style = Stroke(width = strokeInner, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$taskRate%",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = palette.inkPrimary
            )
            Text(
                text = "Completed",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = palette.inkSecondary
            )
        }
    }
}

@Composable
private fun CompletionLegendColumn(
    taskRate: Int,
    completedTasks: Int,
    totalTasks: Int,
    pomodoroRate: Int,
    completedPomodoros: Int,
    estimatedPomodoros: Int,
    sessionRate: Int,
    totalSessions: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        CompletionLegendRow(
            dotColor = palette.emerald,
            title = "Tasks Completed",
            subtitle = "$completedTasks of $totalTasks tasks done",
            percentText = "$taskRate%"
        )
        CompletionLegendRow(
            dotColor = palette.accent,
            title = "Pomodoro Cycles",
            subtitle = "$completedPomodoros / $estimatedPomodoros cycles logged",
            percentText = "$pomodoroRate%"
        )
        CompletionLegendRow(
            dotColor = palette.gold,
            title = "Full Lock Finish",
            subtitle = "$totalSessions recorded sessions",
            percentText = "$sessionRate%"
        )
    }
}

@Composable
private fun CompletionLegendRow(
    dotColor: Color,
    title: String,
    subtitle: String,
    percentText: String
) {
    val palette = LocalFocusPalette.current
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
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = percentText,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = dotColor
        )
    }
}

@Composable
private fun SubjectCompletionBarRow(
    metric: SubjectCompletionMetric,
    progress: Float
) {
    val palette = LocalFocusPalette.current
    val fillFraction = ((metric.completionPercent / 100f) * progress).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = metric.subject,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${metric.completedTasks}/${metric.totalTasks} tasks",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
            }
            Text(
                text = "${metric.completionPercent}%",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (metric.completionPercent >= 70) palette.emerald else palette.accent
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(palette.elevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillFraction.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(palette.accent, palette.emerald)
                        )
                    )
            )
        }
    }
}

@Composable
private fun RecentSessionLogRow(log: FocusSessionLog) {
    val palette = LocalFocusPalette.current
    val dateStr = remember(log.endedAt) {
        SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(Date(log.endedAt))
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = palette.elevated.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (log.completedNaturally) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (log.completedNaturally) palette.emerald else palette.gold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.taskTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$dateStr • ${log.blockedAppAttempts} shielded",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${log.actualDurationMinutes}m",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (log.completedNaturally) palette.emerald else palette.gold
            )
        }
    }
}

private fun StudyTask.CompletedOrEstimatedPomodoros(): Int {
    return completedPomodoros.coerceAtLeast(estimatedPomodoros.coerceAtLeast(1))
}

private fun buildDailyFocusPoints(
    sessions: List<FocusSessionLog>,
    tasks: List<StudyTask>,
    daysCount: Int,
    liveTodayMinutes: Int,
    liveTodaySessions: Int
): List<DailyFocusPoint> {
    val shortFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val numFmt = SimpleDateFormat("M/d", Locale.getDefault())
    val fullFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    val todayCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStartMs = todayCal.timeInMillis
    val dayMs = 24L * 60L * 60L * 1000L

    return (daysCount - 1 downTo 0).map { daysAgo ->
        val dayStart = todayStartMs - daysAgo * dayMs
        val dayEnd = dayStart + dayMs
        val isToday = daysAgo == 0

        val daySessions = sessions.filter { it.endedAt in dayStart until dayEnd }
        val loggedMin = daySessions.sumOf { it.actualDurationMinutes }
        val focusMin = if (isToday) maxOf(loggedMin, liveTodayMinutes) else loggedMin
        val completedSess = if (isToday) {
            maxOf(daySessions.count { it.completedNaturally }, liveTodaySessions)
        } else {
            daySessions.count { it.completedNaturally }
        }
        val blockedCount = daySessions.sumOf { it.blockedAppAttempts }
        val tasksDoneOnDay = tasks.count { task ->
            task.isCompleted && task.createdAt in dayStart until dayEnd
        }

        val dateObj = Date(dayStart)
        val shortLabel = if (daysCount <= 7) {
            shortFmt.format(dateObj)
        } else {
            numFmt.format(dateObj)
        }

        DailyFocusPoint(
            dayStartMs = dayStart,
            shortDayLabel = shortLabel,
            fullDateLabel = fullFmt.format(dateObj),
            focusMinutes = focusMin,
            completedSessions = completedSess,
            blockedAttempts = blockedCount,
            tasksCompletedOnDay = tasksDoneOnDay,
            isToday = isToday
        )
    }
}

private fun buildSubjectCompletionMetrics(tasks: List<StudyTask>): List<SubjectCompletionMetric> {
    if (tasks.isEmpty()) return emptyList()
    return tasks
        .groupBy { it.subject.ifBlank { "General" } }
        .map { (subject, list) ->
            SubjectCompletionMetric(
                subject = subject,
                totalTasks = list.size,
                completedTasks = list.count { it.isCompleted },
                completedPomodoros = list.sumOf {
                    if (it.isCompleted) it.CompletedOrEstimatedPomodoros() else it.completedPomodoros
                },
                estimatedPomodoros = list.sumOf { it.estimatedPomodoros.coerceAtLeast(1) }
            )
        }
        .sortedByDescending { it.totalTasks }
}

private fun computeFocusStreakDays(sessions: List<FocusSessionLog>, todayMinutes: Int): Int {
    val todayCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStartMs = todayCal.timeInMillis
    val dayMs = 24L * 60L * 60L * 1000L

    var streak = 0
    for (daysAgo in 0..30) {
        val start = todayStartMs - daysAgo * dayMs
        val end = start + dayMs
        val mins = sessions
            .filter { it.endedAt in start until end }
            .sumOf { it.actualDurationMinutes } + if (daysAgo == 0) todayMinutes else 0

        if (mins > 0) {
            streak++
        } else if (daysAgo > 0) {
            break
        }
    }
    return streak
}

private fun formatMinutesCompact(minutes: Int): String {
    return when {
        minutes >= 60 -> {
            val h = minutes / 60
            val m = minutes % 60
            if (m == 0) "${h}h" else "${h}h ${m}m"
        }
        else -> "${minutes}m"
    }
}
