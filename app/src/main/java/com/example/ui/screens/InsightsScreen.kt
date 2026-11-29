package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.example.ui.components.MiniSanctuaryTreeIcon
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private data class DailyFocusPoint(
    val shortDayLabel: String,
    val fullDateLabel: String,
    val minutes: Int,
    val completedSessions: Int,
    val blockedAttempts: Int,
    val isToday: Boolean
)

/**
 * Clean, Simple, User-Friendly & Premium Focus Insights Screen:
 * - Zero cluttered sub-toggles or nested drag gestures that fight vertical scrolling.
 * - Highlights Personal Forest Sanctuary, clear Summary Metrics, a tap-to-inspect Daily Focus Bar Chart,
 *   streamlined Study Task progress, and Recent Focus Sessions.
 */
@Composable
fun InsightsScreen(
    sessions: List<FocusSessionLog>,
    tasks: List<StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    onOpenTasksTab: () -> Unit = {},
    onOpenFocusTab: () -> Unit = {}
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current

    var selectedRangeDays by remember { mutableIntStateOf(7) }

    val dailyPoints = remember(sessions, todayMinutes, todaySessions, selectedRangeDays) {
        buildDailyFocusPoints(
            sessions = sessions,
            todayMinutes = todayMinutes,
            todaySessions = todaySessions,
            daysCount = selectedRangeDays
        )
    }

    var selectedPointIndex by remember(selectedRangeDays, dailyPoints.size) {
        mutableIntStateOf((dailyPoints.size - 1).coerceAtLeast(0))
    }
    val safeSelectedIndex = selectedPointIndex.coerceIn(0, (dailyPoints.size - 1).coerceAtLeast(0))
    val activePoint = dailyPoints.getOrNull(safeSelectedIndex)

    val periodTotalMinutes = remember(dailyPoints) { dailyPoints.sumOf { it.minutes } }
    val activeDaysInPeriod = remember(dailyPoints) {
        dailyPoints.count { it.minutes > 0 }.coerceAtLeast(1)
    }
    val dailyAverageMinutes = remember(periodTotalMinutes, activeDaysInPeriod) {
        (periodTotalMinutes.toFloat() / activeDaysInPeriod.toFloat()).roundToInt()
    }

    val healthyTreesCount = remember(sessions, todaySessions) {
        maxOf(sessions.count { it.completedNaturally }, todaySessions)
    }
    val allTimeFocusMinutes = remember(sessions, todayMinutes) {
        maxOf(sessions.sumOf { it.actualDurationMinutes }, todayMinutes)
    }
    val totalBlockedApps = remember(sessions) {
        sessions.sumOf { it.blockedAppAttempts }
    }
    val streakDays = remember(sessions, todayMinutes) {
        computeFocusStreakDays(sessions, todayMinutes)
    }

    val totalTasksCount = tasks.size
    val completedTasksCount = remember(tasks) { tasks.count { it.isCompleted } }
    val taskCompletionRatio = if (totalTasksCount > 0) {
        (completedTasksCount.toFloat() / totalTasksCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val taskCompletionPercent = (taskCompletionRatio * 100f).roundToInt()

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactScreen = maxWidth < 360.dp
        val isLargeScreen = maxWidth >= 600.dp
        val horizontalPad = when {
            isCompactScreen -> 12.dp
            isLargeScreen -> 24.dp
            else -> 18.dp
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLargeScreen) 720.dp else 620.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean Top Header + 7D / 14D Range Switcher
            item(key = "insights_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Insights",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Your focus progress & forest",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.elevated)
                            .border(1.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(7 to "7D", 14 to "14D").forEach { (days, label) ->
                            val selected = selectedRangeDays == days
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) palette.accent else Color.Transparent)
                                    .iosSpringClick {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedRangeDays = days
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("insights_range_$days"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 2. Hero Personal Forest Sanctuary Card
            item(key = "insights_forest_card") {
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            MiniSanctuaryTreeIcon(
                                growth = 1f,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Personal Forest",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (healthyTreesCount > 0) {
                                        "$healthyTreesCount healthy tree${if (healthyTreesCount == 1) "" else "s"} grown"
                                    } else {
                                        "Complete a focus session to grow your first tree"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        val plantBtnShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(plantBtnShape)
                                .background(palette.emeraldContainer.copy(alpha = 0.85f))
                                .border(1.dp, palette.emerald.copy(alpha = 0.48f), plantBtnShape)
                                .iosSpringClick(onClick = onOpenFocusTab)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("insights_plant_tree_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Park,
                                    contentDescription = null,
                                    tint = palette.emerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Focus",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.emerald
                                )
                            }
                        }
                    }

                    // 3 Clean Sanctuary Stat Pillars inside the card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.elevated.copy(alpha = 0.72f))
                            .border(1.dp, palette.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SanctuaryStatColumn(
                            value = "$healthyTreesCount",
                            label = "Trees",
                            valueColor = palette.emerald,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(28.dp)
                                .background(palette.border.copy(alpha = 0.55f))
                        )
                        SanctuaryStatColumn(
                            value = formatCompactMinutes(allTimeFocusMinutes),
                            label = "Total Time",
                            valueColor = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(28.dp)
                                .background(palette.border.copy(alpha = 0.55f))
                        )
                        SanctuaryStatColumn(
                            value = "${streakDays}d",
                            label = "Streak",
                            valueColor = palette.gold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                }
            }

            // 3. Two Spacious Summary KPI Cards (Today & Period Total)
            item(key = "insights_kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InsightSummaryCard(
                        icon = Icons.Rounded.Schedule,
                        accent = palette.emerald,
                        label = "Today",
                        value = formatCompactMinutes(todayMinutes),
                        subtext = "$todaySessions session${if (todaySessions == 1) "" else "s"} completed",
                        modifier = Modifier.weight(1f)
                    )
                    InsightSummaryCard(
                        icon = Icons.Rounded.TrendingUp,
                        accent = palette.accent,
                        label = "${selectedRangeDays}-Day Total",
                        value = formatCompactMinutes(periodTotalMinutes),
                        subtext = "Avg ${formatCompactMinutes(dailyAverageMinutes)} / active day",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Simple, Bug-Free Daily Focus Bar Chart Card (Tap any day bar to inspect)
            item(key = "insights_chart_card") {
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Focus Time",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap any day to view details",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (activePoint != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            val pillShape = RoundedCornerShape(12.dp)
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(palette.elevated)
                                    .border(1.dp, palette.accent.copy(alpha = 0.40f), pillShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("recharts_active_tooltip")
                            ) {
                                Text(
                                    text = "${activePoint.fullDateLabel} • ${formatCompactMinutes(activePoint.minutes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    SimpleDailyFocusBarChart(
                        points = dailyPoints,
                        selectedIndex = safeSelectedIndex,
                        onSelectIndex = { idx ->
                            if (idx != safeSelectedIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedPointIndex = idx
                            }
                        }
                    )
                }
            }
            }

            // 5. Streamlined Tasks & Distractions Shield Card
            item(key = "insights_tasks_card") {
                GlassObsidianCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_completion_analytics_card"),
                    cornerRadius = 22.dp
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Study Tasks",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = if (totalTasksCount > 0) {
                                        "$completedTasksCount of $totalTasksCount completed ($taskCompletionPercent%)"
                                    } else {
                                        "No study tasks added yet"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val manageBtnShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(manageBtnShape)
                                .background(palette.accent.copy(alpha = 0.16f))
                                .border(1.dp, palette.accent.copy(alpha = 0.42f), manageBtnShape)
                                .iosSpringClick(onClick = onOpenTasksTab)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("insights_open_tasks_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (palette.isLight) palette.accent else palette.inkPrimary
                            )
                        }
                    }

                    val animatedTaskRatio by animateFloatAsState(
                        targetValue = taskCompletionRatio,
                        animationSpec = tween(420, easing = FastOutSlowInEasing),
                        label = "task_progress_bar"
                    )
                    LinearProgressIndicator(
                        progress = { animatedTaskRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = palette.emerald,
                        trackColor = palette.elevated
                    )

                    if (totalBlockedApps > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = palette.coral,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "$totalBlockedApps distraction attempt${if (totalBlockedApps == 1) "" else "s"} automatically shielded",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
            }

            // 6. Recent Focus Sessions Log (shown only when sessions exist)
            if (sessions.isNotEmpty()) {
                item(key = "insights_recent_sessions_card") {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent Sessions",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${sessions.size} logged",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }

                            val displayedSessions = remember(sessions) { sessions.take(5) }
                            displayedSessions.forEachIndexed { idx, session ->
                                RecentSessionLogRow(session = session)
                                if (idx < displayedSessions.lastIndex) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SanctuaryStatColumn(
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
            fontSize = 18.sp,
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
private fun InsightSummaryCard(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    subtext: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    GlassObsidianCard(
        modifier = modifier,
        cornerRadius = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Scroll-friendly, zero-lag Rounded Vertical Bar Chart with tap-to-inspect day selection.
 * Uses only `detectTapGestures` so vertical scrolling on the Insights screen is never hijacked.
 */
@Composable
private fun SimpleDailyFocusBarChart(
    points: List<DailyFocusPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val palette = LocalFocusPalette.current
    val fontScale = LocalDensity.current.fontScale

    val rawMax = remember(points) { (points.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(30) }
    val yMax = remember(rawMax) { (ceil(rawMax / 15f).toInt() * 15).coerceAtLeast(30) }
    val yMid = yMax / 2

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "bar_chart_reveal"
    )

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val zeroBarBrush = remember(palette) {
        Brush.verticalGradient(
            listOf(palette.border.copy(alpha = 0.45f), palette.border.copy(alpha = 0.45f))
        )
    }
    val selectedBarBrush = remember(palette) {
        Brush.verticalGradient(listOf(palette.emerald, palette.accent))
    }
    val todayBarBrush = remember(palette) {
        Brush.verticalGradient(listOf(palette.gold, palette.emerald))
    }
    val defaultBarBrush = remember(palette) {
        Brush.verticalGradient(
            listOf(palette.accent.copy(alpha = 0.85f), palette.accentDeep.copy(alpha = 0.85f))
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Y-axis labels
            Column(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf(yMax, yMid, 0).forEach { tick ->
                    Text(
                        text = if (tick >= 60 && tick % 60 == 0) "${tick / 60}h" else "${tick}m",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = (9.5f / fontScale.coerceAtLeast(1f)).coerceIn(8f, 9.5f).sp,
                        color = palette.inkSubtle,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Bar canvas (tap-only — never blocks vertical scroll)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("recharts_trend_canvas")
                    .pointerInput(points.size) {
                        detectTapGestures { tapOffset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val slotW = size.width.toFloat() / points.size.toFloat()
                                val idx = (tapOffset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 8.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

                // 3 horizontal guide lines
                for (i in 0..2) {
                    val y = topPad + chartH * (i / 2f)
                    drawLine(
                        color = palette.border.copy(alpha = if (i == 2) 0.65f else 0.35f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (i == 2) null else dashEffect
                    )
                }

                if (points.isEmpty()) return@Canvas

                val count = points.size
                val slotWidth = w / count.toFloat()
                val barWidth = (slotWidth * if (count <= 7) 0.48f else 0.56f)
                    .coerceIn(7.dp.toPx(), 24.dp.toPx())
                val baselineY = topPad + chartH
                val cornerRadius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

                points.forEachIndexed { idx, pt ->
                    val centerX = slotWidth * idx + slotWidth * 0.5f
                    val isSelected = idx == selectedIndex
                    val ratio = (pt.minutes.toFloat() / yMax.toFloat()).coerceIn(0f, 1f) * animProgress
                    val barH = if (pt.minutes > 0) {
                        (chartH * ratio).coerceAtLeast(6.dp.toPx())
                    } else {
                        4.dp.toPx()
                    }
                    val barLeft = centerX - barWidth * 0.5f
                    val barTop = baselineY - barH

                    // Background track column
                    drawRoundRect(
                        color = if (isSelected) {
                            palette.accent.copy(alpha = 0.12f)
                        } else {
                            palette.elevated.copy(alpha = 0.45f)
                        },
                        topLeft = Offset(barLeft, topPad),
                        size = Size(barWidth, chartH),
                        cornerRadius = cornerRadius
                    )

                    // Value bar
                    val barBrush = when {
                        pt.minutes == 0 -> zeroBarBrush
                        isSelected -> selectedBarBrush
                        pt.isToday -> todayBarBrush
                        else -> defaultBarBrush
                    }

                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barWidth, barH),
                        cornerRadius = cornerRadius
                    )
                }
            }
        }

        // X-axis day labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIndex
                val showLabel = points.size <= 7 || idx % 2 == 1 || idx == points.lastIndex || isSelected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectIndex(idx) }
                        .padding(vertical = 3.dp)
                        .testTag("chart_day_label_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (showLabel) pt.shortDayLabel else "·",
                        fontSize = (9.5f / fontScale.coerceAtLeast(1f)).coerceIn(7.8f, 10f).sp,
                        fontWeight = if (isSelected || pt.isToday) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isSelected -> palette.emerald
                            pt.isToday -> palette.gold
                            else -> palette.inkSecondary
                        },
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSessionLogRow(session: FocusSessionLog) {
    val palette = LocalFocusPalette.current
    val timeText = remember(session.startedAt) {
        SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(Date(session.startedAt))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (session.completedNaturally) {
                            palette.emerald.copy(alpha = 0.16f)
                        } else {
                            palette.coral.copy(alpha = 0.16f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (session.completedNaturally) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.LocalFireDepartment
                    },
                    contentDescription = null,
                    tint = if (session.completedNaturally) palette.emerald else palette.coral,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.taskTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = "${session.actualDurationMinutes}m",
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (session.completedNaturally) palette.emerald else palette.inkPrimary
        )
    }
}

private fun formatCompactMinutes(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

private fun buildDailyFocusPoints(
    sessions: List<FocusSessionLog>,
    todayMinutes: Int,
    todaySessions: Int,
    daysCount: Int
): List<DailyFocusPoint> {
    val result = ArrayList<DailyFocusPoint>(daysCount)
    val shortDayFormat = SimpleDateFormat("EEE", Locale.getDefault())
    val shortDateFormat = SimpleDateFormat("d", Locale.getDefault())
    val fullDateFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    for (offset in (daysCount - 1) downTo 0) {
        val dayCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -offset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = dayCal.timeInMillis
        val dayEnd = (dayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis

        val daySessions = sessions.filter { it.startedAt in dayStart until dayEnd }
        val loggedMinutes = daySessions.sumOf { it.actualDurationMinutes }
        val loggedCompleted = daySessions.count { it.completedNaturally }
        val blockedCount = daySessions.sumOf { it.blockedAppAttempts }

        val minutes = if (offset == 0) maxOf(loggedMinutes, todayMinutes) else loggedMinutes
        val completed = if (offset == 0) maxOf(loggedCompleted, todaySessions) else loggedCompleted

        val shortLabel = if (daysCount <= 7) {
            if (offset == 0) "Today" else shortDayFormat.format(Date(dayStart)).take(3)
        } else {
            if (offset == 0) "Today" else shortDateFormat.format(Date(dayStart))
        }
        val fullLabel = if (offset == 0) {
            "Today"
        } else {
            fullDateFormat.format(Date(dayStart))
        }

        result.add(
            DailyFocusPoint(
                shortDayLabel = shortLabel,
                fullDateLabel = fullLabel,
                minutes = minutes,
                completedSessions = completed,
                blockedAttempts = blockedCount,
                isToday = offset == 0
            )
        )
    }
    return result
}

private fun computeFocusStreakDays(
    sessions: List<FocusSessionLog>,
    todayMinutes: Int
): Int {
    var streak = 0
    for (offset in 0..30) {
        val dayCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -offset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = dayCal.timeInMillis
        val dayEnd = (dayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        val mins = sessions
            .filter { it.startedAt in dayStart until dayEnd }
            .sumOf { it.actualDurationMinutes }
        val effectiveMins = if (offset == 0) maxOf(mins, todayMinutes) else mins
        if (effectiveMins > 0) {
            streak++
        } else if (offset > 0) {
            break
        }
    }
    return streak
}
