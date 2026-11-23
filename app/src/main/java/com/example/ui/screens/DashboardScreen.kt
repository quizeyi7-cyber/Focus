package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraFront
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppIconCache
import com.example.data.InstalledAppInfo
import com.example.data.StudyTask
import com.example.system.PermissionHelper
import com.example.ui.components.DurationStepperUnit
import com.example.ui.components.FocusBrandBadge
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.DeepRoyalViolet
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GoldArrow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder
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
    StudyPreset("25m Pomodoro", 0, 25, 25, 5),
    StudyPreset("50m Deep", 0, 50, 50, 10),
    StudyPreset("1h 30m Exam", 1, 30, 45, 5),
    StudyPreset("2h Marathon", 2, 0, 50, 10)
)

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
    onRefreshPermissions: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onOpenHomeDrawer: () -> Unit,
    onCloseHomeDrawer: () -> Unit,
    onHomeDrawerQueryChange: (String) -> Unit
) {
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val adminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    // Zero-polling end-time calculation (updates automatically whenever user adjusts duration)
    val endTimeLabel = remember(uiState.selectedHours, uiState.selectedMinutes) {
        val endMs = System.currentTimeMillis() + uiState.totalSelectedMinutes * 60_000L
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(endMs))
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            val isTightOrZoomed = maxWidth < 360.dp || fontScale >= 1.32f

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Brand Header + Home Launcher Apps Button + Strict Shield Status Pill
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FocusBrandBadge(size = 44.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PearlInk,
                                maxLines = 1
                            )
                            Text(
                                text = if (uiState.permissions.isDefaultHomeLauncher) {
                                    "Home Launcher • Focus Off"
                                } else {
                                    "Strict Study Sanctuary"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedLavenderInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.permissions.isDefaultHomeLauncher) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable(onClick = onOpenHomeDrawer)
                                    .testTag("home_app_drawer_button"),
                                shape = RoundedCornerShape(20.dp),
                                color = ElevatedIndigoCard,
                                border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.50f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = "Open all apps",
                                        tint = RoyalViolet,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Apps",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PearlInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { showShieldSheet = true }
                                .testTag("shield_status_pill"),
                            shape = RoundedCornerShape(20.dp),
                            color = if (uiState.permissions.isFullyProtected) {
                                EmeraldContainer
                            } else {
                                CoralContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (uiState.permissions.isFullyProtected) {
                                    EmeraldShield.copy(alpha = 0.50f)
                                } else {
                                    CoralFocus.copy(alpha = 0.55f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "Strict protection status",
                                    tint = if (uiState.permissions.isFullyProtected) EmeraldShield else CoralFocus,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.permissions.isFullyProtected) {
                                        "Ready"
                                    } else {
                                        "Shield ${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PearlInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Session Completed Celebration Banner
                AnimatedVisibility(visible = uiState.showCompletionBanner) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = EmeraldContainer.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldShield,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Focus Session Complete!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PearlInk
                                )
                                Text(
                                    text = "You stayed locked in for ${uiState.lastCompletedMinutes} min.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedLavenderInk
                                )
                            }
                            TextButton(onClick = onDismissCompletion) {
                                Text("Nice", color = EmeraldShield, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Hero Focus Duration Card (Glass Obsidian)
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(
                                    text = "SESSION DURATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLavenderInk,
                                    letterSpacing = 1.4.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = PearlInk
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ElevatedIndigoCard,
                                border = BorderStroke(1.dp, SoftIndigoBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = GoldArrow,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Ends $endTimeLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PearlInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Zoom-Resilient Hours & Minutes Steppers
                        if (isTightOrZoomed) {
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
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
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

                        // Quick Study Presets
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(STUDY_PRESETS) { preset ->
                                val selected = uiState.selectedHours == preset.hours &&
                                    uiState.selectedMinutes == preset.minutes
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            onApplyPreset(
                                                preset.hours,
                                                preset.minutes,
                                                preset.workMin,
                                                preset.breakMin
                                            )
                                        }
                                        .testTag("preset_${preset.hours}_${preset.minutes}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) RoyalViolet.copy(alpha = 0.28f) else ElevatedIndigoCard,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) RoyalViolet else SoftIndigoBorder
                                    )
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) PearlInk else MutedLavenderInk,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        // Pomodoro Cycle Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ElevatedIndigoCard.copy(alpha = 0.70f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pomodoro Intervals",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PearlInk
                                )
                                Text(
                                    text = "${uiState.pomodoroWorkMinutes}m focus • ${uiState.pomodoroBreakMinutes}m rest (apps stay locked)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedLavenderInk
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.pomodoroEnabled,
                                onCheckedChange = onTogglePomodoro,
                                modifier = Modifier.testTag("pomodoro_toggle"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = RoyalViolet
                                )
                            )
                        }

                        // Primary Start Focus CTA
                        FocusGradientButton(
                            text = "Start Strict Focus",
                            onClick = { showConfirmStartDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_focus_button"),
                            accentGradient = listOf(RoyalViolet, DeepRoyalViolet, CoralFocus),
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

                // Current Study Goal Selector
                GlassObsidianCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTasksTab)
                        .testTag("dashboard_task_card"),
                    cornerRadius = 22.dp,
                    containerColor = ElevatedIndigoCard
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(GoldArrow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FactCheck,
                                contentDescription = null,
                                tint = GoldArrow,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ACTIVE STUDY GOAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedLavenderInk,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = selectedTask?.title ?: "Tap to add a study task",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PearlInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (activeTasks.size > 1) {
                            TextButton(
                                onClick = {
                                    val currIdx = activeTasks.indexOfFirst { it.id == selectedTask?.id }
                                    val nextTask = activeTasks[(currIdx + 1) % activeTasks.size]
                                    onSelectTask(nextTask.id)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Switch task",
                                    tint = RoyalViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Switch", color = RoyalViolet, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Today's Metrics Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricMiniCard(
                        icon = Icons.Rounded.Bolt,
                        iconTint = RoyalViolet,
                        value = "${todayMinutes}m",
                        label = "Focused",
                        modifier = Modifier.weight(1f)
                    )
                    MetricMiniCard(
                        icon = Icons.Rounded.CheckCircle,
                        iconTint = GoldArrow,
                        value = "$todaySessions",
                        label = "Sessions",
                        modifier = Modifier.weight(1f)
                    )
                    MetricMiniCard(
                        icon = Icons.Rounded.Shield,
                        iconTint = if (uiState.allowedAppsCount > 0) EmeraldShield else CoralFocus,
                        value = if (uiState.allowedAppsCount == 0) "ALL" else "${uiState.allowedAppsCount}",
                        label = if (uiState.allowedAppsCount == 0) "Blocked" else "Allowed",
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenAppsTab)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Default Home Launcher All-Apps Drawer (only shown when Focus mode is OFF)
    if (uiState.isHomeDrawerOpen) {
        HomeAppDrawerOverlay(
            apps = uiState.homeDrawerApps,
            isLoading = uiState.isLoadingHomeDrawer,
            query = uiState.homeDrawerQuery,
            onQueryChange = onHomeDrawerQueryChange,
            onClose = onCloseHomeDrawer,
            onLaunchApp = { pkg ->
                onCloseHomeDrawer()
                PermissionHelper.launchAppPackage(context, pkg)
            },
            onLaunchDialer = {
                onCloseHomeDrawer()
                PermissionHelper.launchDialer(context)
            }
        )
    }

    // Strict Session Start Confirmation Dialog
    if (showConfirmStartDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmStartDialog = false },
            containerColor = DeepIndigoSurface,
            titleContentColor = PearlInk,
            textContentColor = MutedLavenderInk,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = CoralFocus,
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
                            "• All apps, Recents, Notification Shade, Settings, Clear Data, Force Stop & Uninstall are strictly blocked."
                        } else {
                            "• All apps are blocked except your ${uiState.allowedAppsCount} manually allowed study apps. Settings, Force Stop & Uninstall stay locked."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Incoming & active phone calls are always allowed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldShield
                        )
                    }
                    Text(
                        text = "• Your enrolled Owner Face & photos CANNOT stop Focus early. Only another live person + a 6-digit code can unlock.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralFocus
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
                    accentGradient = listOf(RoyalViolet, CoralFocus)
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStartDialog = false }) {
                    Text("Cancel", color = MutedLavenderInk)
                }
            }
        )
    }

    // Strict Permissions & Default Home Launcher Sheet Dialog
    if (showShieldSheet) {
        AlertDialog(
            onDismissRequest = { showShieldSheet = false },
            containerColor = DeepIndigoSurface,
            titleContentColor = PearlInk,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text("Strict Protection Shields", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermissionSetupRow(
                        icon = Icons.Rounded.Home,
                        title = "Default Home Launcher",
                        subtitle = "Locks Home to Focus so disallowed apps cannot open",
                        granted = uiState.permissions.isDefaultHomeLauncher,
                        testTag = "dialog_perm_home_launcher",
                        onClick = {
                            PermissionHelper.markExternalNavigation()
                            if (uiState.permissions.isDefaultHomeLauncher) {
                                PermissionHelper.launchSafe(context, PermissionHelper.homeSettingsIntent())
                            } else {
                                try {
                                    homeRoleLauncher.launch(PermissionHelper.requestDefaultHomeLauncherIntent(context))
                                } catch (_: Exception) {
                                    PermissionHelper.launchSafe(context, PermissionHelper.homeSettingsIntent())
                                }
                            }
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.CameraFront,
                        title = "Camera",
                        subtitle = "Anti-spoof Owner Face Lock",
                        granted = uiState.permissions.cameraGranted,
                        testTag = "dialog_perm_camera",
                        onClick = {
                            PermissionHelper.markExternalNavigation()
                            cameraLauncher.launch(Manifest.permission.CAMERA)
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage Access",
                        subtitle = "Blocks apps, Settings & Clear Data",
                        granted = uiState.permissions.usageAccessGranted,
                        testTag = "dialog_perm_usage",
                        onClick = {
                            PermissionHelper.launchSafe(
                                context,
                                PermissionHelper.usageAccessIntent(context),
                                Settings.ACTION_USAGE_ACCESS_SETTINGS
                            )
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display Overlay",
                        subtitle = "Full-screen Focus block shield",
                        granted = uiState.permissions.overlayGranted,
                        testTag = "dialog_perm_overlay",
                        onClick = {
                            PermissionHelper.launchSafe(
                                context,
                                PermissionHelper.overlaySettingsIntent(context),
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                            )
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Guard",
                        subtitle = "Zero-idle when off; strict anti-tamper during Focus",
                        granted = uiState.permissions.accessibilityGranted,
                        testTag = "dialog_perm_accessibility",
                        onClick = {
                            PermissionHelper.launchSafe(
                                context,
                                PermissionHelper.accessibilitySettingsIntent()
                            )
                        }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.permissions.accessibilityGranted) {
                        RestrictedSettingsGuideCard(
                            onOpenAppInfo = {
                                PermissionHelper.launchSafe(
                                    context,
                                    PermissionHelper.appInfoSettingsIntent(context)
                                )
                            }
                        )
                    }
                    PermissionSetupRow(
                        icon = Icons.Rounded.NotificationsPaused,
                        title = "Call-Safe DND Shield",
                        subtitle = "Silences app alerts while keeping calls active",
                        granted = uiState.permissions.dndPolicyGranted,
                        testTag = "dialog_perm_notif",
                        onClick = {
                            PermissionHelper.launchSafe(
                                context,
                                PermissionHelper.dndPolicySettingsIntent()
                            )
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        title = "Device Admin",
                        subtitle = "Blocks uninstalling Focus",
                        granted = uiState.permissions.deviceAdminActive,
                        testTag = "dialog_perm_admin",
                        onClick = {
                            PermissionHelper.markExternalNavigation()
                            try {
                                adminLauncher.launch(PermissionHelper.deviceAdminIntent(context))
                            } catch (_: Exception) {
                            }
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Battery Protection (Active Only)",
                        subtitle = "Only active during Focus — 0% background usage when off",
                        granted = uiState.permissions.batteryUnrestricted,
                        testTag = "dialog_perm_battery",
                        onClick = {
                            PermissionHelper.launchSafe(
                                context,
                                PermissionHelper.batteryOptimizationIntent(context),
                                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                            )
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showShieldSheet = false }) {
                    Text("Done", color = RoyalViolet, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun HomeAppDrawerOverlay(
    apps: List<InstalledAppInfo>,
    isLoading: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onLaunchDialer: () -> Unit
) {
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianCanvas.copy(alpha = 0.98f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "All Apps",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PearlInk
                    )
                    Text(
                        text = "Focus is off — open any app freely",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedLavenderInk
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onLaunchDialer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = "Open Phone",
                            tint = EmeraldShield
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close apps drawer",
                            tint = PearlInk
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search your apps...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MutedLavenderInk
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = MutedLavenderInk
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RoyalViolet,
                    unfocusedBorderColor = SoftIndigoBorder,
                    focusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.70f),
                    unfocusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.55f),
                    focusedTextColor = PearlInk,
                    unfocusedTextColor = PearlInk
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = RoyalViolet)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        HomeDrawerAppRow(
                            app = app,
                            onClick = { onLaunchApp(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDrawerAppRow(
    app: InstalledAppInfo,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val iconBitmap: ImageBitmap? by produceState(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ElevatedIndigoCard.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, SoftIndigoBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!,
                    contentDescription = "${app.label} icon",
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(RoyalViolet.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = RoyalViolet,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = PearlInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (app.isAllowed) "Allowed during Focus" else app.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (app.isAllowed) EmeraldShield else MutedLavenderInk,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MetricMiniCard(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    GlassObsidianCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        containerColor = ElevatedIndigoCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = PearlInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedLavenderInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

fun formatHoursMinutes(hours: Int, minutes: Int): String {
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h 00m"
        else -> "${minutes} min"
    }
}
