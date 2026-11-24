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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.AppIconCache
import com.example.data.InstalledAppInfo
import com.example.data.StudyTask
import com.example.system.PermissionHelper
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
    val hours: Int,
    val minutes: Int,
    val workMin: Int,
    val breakMin: Int
)

private val STUDY_PRESETS = listOf(
    StudyPreset("25m", 0, 25, 25, 5),
    StudyPreset("50m", 0, 50, 50, 10),
    StudyPreset("1h 30m", 1, 30, 45, 5),
    StudyPreset("2h", 2, 0, 50, 10)
)

private val HOME_APP_CATEGORIES = listOf("All", "Study", "Social", "Video", "Games", "Browser", "Apps")

/**
 * Premium Apple iOS-Style Home Launcher & Focus Sanctuary:
 * - Zero-polling Live Clock & Date Hero (updates cleanly via system ACTION_TIME_TICK broadcast)
 * - Frosted Glass Focus Widget Card with 1-tap presets, expandable custom steppers & Start Focus CTA
 * - Beautiful Apple iOS All-Apps Squircle Grid with Spotlight Search, category pills & spring animations
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    uiState: FocusUiState,
    tasks: List<StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    onSetHours: (Int) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onApplyPreset: (Int, Int, Int, Int) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit,
    onSelectTask: (Long?) -> Unit,
    onStartFocus: () -> Unit,
    onDismissCompletion: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onHomeDrawerQueryChange: (String) -> Unit,
    onHomeCategoryFilterChange: (String) -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale

    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showMissingPermDialog by remember { mutableStateOf(false) }
    var showCustomTimerControls by remember { mutableStateOf(false) }

    // Zero-polling iOS Clock powered by Android's native ACTION_TIME_TICK broadcast (0% battery drain!)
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

    val clockLabel = remember(currentTimeMs) {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(currentTimeMs))
    }
    val amPmLabel = remember(currentTimeMs) {
        SimpleDateFormat("a", Locale.getDefault()).format(Date(currentTimeMs))
    }
    val dateLabel = remember(currentTimeMs) {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(currentTimeMs))
    }
    val endTimeLabel = remember(currentTimeMs, uiState.selectedHours, uiState.selectedMinutes) {
        val endMs = currentTimeMs + uiState.totalSelectedMinutes * 60_000L
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(endMs))
    }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    val filteredHomeApps = remember(
        uiState.homeDrawerApps,
        uiState.homeDrawerQuery,
        uiState.homeSelectedCategory
    ) {
        uiState.homeDrawerApps.filter { app ->
            val matchesQuery = uiState.homeDrawerQuery.isBlank() ||
                app.label.contains(uiState.homeDrawerQuery, ignoreCase = true) ||
                app.packageName.contains(uiState.homeDrawerQuery, ignoreCase = true)
            val matchesCat = uiState.homeSelectedCategory == "All" || app.category == uiState.homeSelectedCategory
            matchesQuery && matchesCat
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            val isTightOrZoomed = maxWidth < 360.dp || fontScale >= 1.32f
            val gridColumns = when {
                maxWidth >= 560.dp -> 6
                maxWidth >= 440.dp -> 5
                else -> 4
            }
            val appRows = remember(filteredHomeApps, gridColumns) {
                filteredHomeApps.chunked(gridColumns)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 26.dp)
            ) {
                // 1. Apple iOS Hero Clock, Date & Status Bar
                item(key = "ios_clock_hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.surface.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (uiState.permissions.isDefaultHomeLauncher) Icons.Rounded.Home else Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (uiState.permissions.isDefaultHomeLauncher) "Focus Home" else "Focus Sanctuary",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .iosSpringClick { PermissionHelper.launchDialer(context) }
                                        .testTag("home_quick_phone_pill"),
                                    shape = RoundedCornerShape(18.dp),
                                    color = palette.emeraldContainer.copy(alpha = if (palette.isLight) 0.9f else 0.72f),
                                    border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhoneInTalk,
                                            contentDescription = "Open Phone",
                                            tint = palette.emerald,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Phone",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .iosSpringClick(onClick = onOpenSettingsTab)
                                        .testTag("shield_status_pill"),
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (uiState.permissions.allRequiredGranted) {
                                        palette.emeraldContainer.copy(alpha = if (palette.isLight) 0.9f else 0.72f)
                                    } else {
                                        palette.coralContainer.copy(alpha = 0.85f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (uiState.permissions.allRequiredGranted) {
                                            palette.emerald.copy(alpha = 0.50f)
                                        } else {
                                            palette.coral.copy(alpha = 0.55f)
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = "Protection status",
                                            tint = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.coral,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (uiState.permissions.allRequiredGranted) {
                                                "Ready"
                                            } else {
                                                "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // Crisp Apple-style Lock/Home Clock Display
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dateLabel.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary,
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = clockLabel,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (fontScale >= 1.35f) 42.sp else 54.sp,
                                    color = palette.inkPrimary,
                                    letterSpacing = (-1.5).sp,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = amPmLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Session Complete Celebration Banner
                if (uiState.showCompletionBanner) {
                    item(key = "completion_banner") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = palette.emeraldContainer.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.52f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.emerald,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Focus Session Complete!",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Locked in for ${uiState.lastCompletedMinutes} min.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                TextButton(onClick = onDismissCompletion) {
                                    Text("Nice", color = palette.emerald, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // 3. iOS Frosted Glass Focus Control Widget
                item(key = "ios_focus_widget") {
                    GlassObsidianCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Top row: Duration summary + Ends At + Tune Custom button
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "STRICT FOCUS SESSION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        letterSpacing = 1.3.sp
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 23.sp,
                                            color = palette.inkPrimary
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = palette.gold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Ends $endTimeLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkSecondary
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .iosSpringClick { showCustomTimerControls = !showCustomTimerControls }
                                        .testTag("toggle_custom_duration_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (showCustomTimerControls) palette.accent.copy(alpha = 0.22f) else palette.elevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (showCustomTimerControls) palette.accent else palette.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "Customize duration",
                                            tint = if (showCustomTimerControls) palette.accent else palette.inkSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (showCustomTimerControls) "Hide" else "Custom",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }
                            }

                            // Sleek iOS Quick Duration Chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(STUDY_PRESETS) { preset ->
                                    val selected = uiState.selectedHours == preset.hours &&
                                        uiState.selectedMinutes == preset.minutes
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .iosSpringClick {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onApplyPreset(
                                                    preset.hours,
                                                    preset.minutes,
                                                    preset.workMin,
                                                    preset.breakMin
                                                )
                                            }
                                            .testTag("preset_${preset.hours}_${preset.minutes}"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) palette.accent else palette.elevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accent else palette.border
                                        )
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else palette.inkSecondary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }

                            // Smooth Expandable Custom Hours / Minutes & Pomodoro Controls
                            AnimatedVisibility(
                                visible = showCustomTimerControls,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (isTightOrZoomed) {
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
                                                val next = if (uiState.selectedMinutes % 5 == 0) uiState.selectedMinutes - 5 else uiState.selectedMinutes - 1
                                                onSetMinutes(next.coerceAtLeast(0))
                                            },
                                            onIncrement = {
                                                val next = if (uiState.selectedMinutes % 5 == 0) uiState.selectedMinutes + 5 else uiState.selectedMinutes + 1
                                                onSetMinutes(next.coerceAtMost(55))
                                            },
                                            decrementTag = "minutes_minus_button",
                                            incrementTag = "minutes_plus_button",
                                            modifier = Modifier.fillMaxWidth()
                                        )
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
                                                    val next = if (uiState.selectedMinutes % 5 == 0) uiState.selectedMinutes - 5 else uiState.selectedMinutes - 1
                                                    onSetMinutes(next.coerceAtLeast(0))
                                                },
                                                onIncrement = {
                                                    val next = if (uiState.selectedMinutes % 5 == 0) uiState.selectedMinutes + 5 else uiState.selectedMinutes + 1
                                                    onSetMinutes(next.coerceAtMost(55))
                                                },
                                                decrementTag = "minutes_minus_button",
                                                incrementTag = "minutes_plus_button",
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(palette.elevated.copy(alpha = 0.75f))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Pomodoro Intervals",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.inkPrimary
                                            )
                                            Text(
                                                text = "${uiState.pomodoroWorkMinutes}m focus • ${uiState.pomodoroBreakMinutes}m rest",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkSecondary
                                            )
                                        }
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

                            // Active Task Mini Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(palette.elevated.copy(alpha = 0.72f))
                                    .clickable(onClick = onOpenTasksTab)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("dashboard_task_card"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = selectedTask?.title ?: "Tap to add a study task",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selectedTask != null) palette.inkPrimary else palette.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activeTasks.size > 1) {
                                    IconButton(
                                        onClick = {
                                            val currIdx = activeTasks.indexOfFirst { it.id == selectedTask?.id }
                                            val nextTask = activeTasks[(currIdx + 1) % activeTasks.size]
                                            onSelectTask(nextTask.id)
                                        },
                                        modifier = Modifier.size(30.dp)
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

                            // Primary Start Strict Focus CTA
                            FocusGradientButton(
                                text = "Start Strict Focus",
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
                                accentGradient = listOf(palette.accent, palette.accentDeep, palette.coral),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            )

                            // Compact Today Metrics Strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricPillChip(
                                    icon = Icons.Rounded.Bolt,
                                    tint = palette.accent,
                                    text = "${todayMinutes}m focused",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricPillChip(
                                    icon = Icons.Rounded.CheckCircle,
                                    tint = palette.gold,
                                    text = "$todaySessions done",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricPillChip(
                                    icon = Icons.Rounded.Shield,
                                    tint = if (uiState.allowedAppsCount > 0) palette.emerald else palette.coral,
                                    text = if (uiState.allowedAppsCount == 0) "All locked" else "${uiState.allowedAppsCount} allowed",
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onOpenAppsTab)
                                )
                            }
                        }
                    }
                }

                // 4. Apple iOS App Library Header + Frosted Spotlight Search + Category Pills
                item(key = "ios_apps_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "App Library",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${filteredHomeApps.size} apps • Emerald dot = Allowed during Focus",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }

                        // Frosted iOS Spotlight Search Bar
                        OutlinedTextField(
                            value = uiState.homeDrawerQuery,
                            onValueChange = onHomeDrawerQueryChange,
                            placeholder = { Text("Search apps...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (uiState.homeDrawerQuery.isNotEmpty()) {
                                    IconButton(onClick = { onHomeDrawerQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.border,
                                focusedContainerColor = palette.surface.copy(alpha = 0.88f),
                                unfocusedContainerColor = palette.surface.copy(alpha = 0.72f),
                                focusedTextColor = palette.inkPrimary,
                                unfocusedTextColor = palette.inkPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_spotlight_search")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(HOME_APP_CATEGORIES) { cat ->
                                val selected = uiState.homeSelectedCategory == cat
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .iosSpringClick { onHomeCategoryFilterChange(cat) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) palette.accent else palette.surface.copy(alpha = 0.78f),
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else palette.inkSecondary,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Beautiful Apple iOS Squircle All-Apps Grid
                if (uiState.isLoadingHomeDrawer && uiState.homeDrawerApps.isEmpty()) {
                    item(key = "apps_grid_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    }
                } else if (appRows.isEmpty()) {
                    item(key = "apps_grid_empty") {
                        GlassObsidianCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No matching apps found",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = appRows,
                        key = { row -> row.joinToString("|") { it.packageName } }
                    ) { rowApps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowApps.forEach { app ->
                                IosAppSquircleTile(
                                    app = app,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        PermissionHelper.launchAppPackage(context, app.packageName)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(gridColumns - rowApps.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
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
                        text = if (uiState.allowedAppsCount == 0) {
                            "• All apps, Recents, Notification Shade, Settings, Clear Data, Force Stop & Uninstall are locked & auto-closed."
                        } else {
                            "• All apps are locked & auto-closed except your ${uiState.allowedAppsCount} manually allowed study apps."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = null,
                            tint = palette.emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Incoming & active phone calls stay allowed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.emerald
                        )
                    }
                    Text(
                        text = "• Your enrolled Owner Face & photos CANNOT unlock early. Only another live person + 6-digit code can unlock.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.coral
                    )
                }
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Lock Now",
                    onClick = {
                        showConfirmStartDialog = false
                        onStartFocus()
                    },
                    modifier = Modifier.testTag("confirm_start_focus_button"),
                    accentGradient = listOf(palette.accent, palette.coral)
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStartDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }

    // Missing Required Permissions Guard Dialog (if a permission was disabled later in Android Settings)
    if (showMissingPermDialog) {
        AlertDialog(
            onDismissRequest = { showMissingPermDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Permissions Required",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "${uiState.permissions.remainingRequiredCount} required shield permission(s) are disabled. Enable all required permissions in Settings so Focus can strictly lock & auto-close disallowed apps.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Open Permissions",
                    onClick = {
                        showMissingPermDialog = false
                        onOpenSettingsTab()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showMissingPermDialog = false }) {
                    Text("Later", color = palette.inkSecondary)
                }
            }
        )
    }
}

/**
 * Apple iOS-inspired Squircle App Tile with frosted glass rim, spring press bounce,
 * and subtle emerald Allowed-during-Focus indicator dot.
 */
@Composable
private fun IosAppSquircleTile(
    app: InstalledAppInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val iconBitmap: ImageBitmap? by produceState(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    Column(
        modifier = modifier
            .iosSpringClick(pressedScale = 0.88f, onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("home_app_tile_${app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            val squircle = RoundedCornerShape(17.dp)
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(squircle)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.glassHighlight.copy(alpha = if (palette.isLight) 0.95f else 0.70f),
                                palette.surface.copy(alpha = 0.95f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(
                                palette.specularBorder,
                                palette.border.copy(alpha = 0.55f)
                            )
                        ),
                        squircle
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!,
                        contentDescription = "${app.label} icon",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            if (app.isAllowed) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(palette.canvas)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(palette.emerald)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MetricPillChip(
    icon: ImageVector,
    tint: Color,
    text: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.elevated.copy(alpha = 0.72f))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatHoursMinutes(hours: Int, minutes: Int): String {
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h 00m"
        else -> "${minutes} min"
    }
}
