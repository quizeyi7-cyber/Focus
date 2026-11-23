package com.example.ui.screens

import android.Manifest
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudyTask
import com.example.system.PermissionHelper
import com.example.ui.components.DurationStepperUnit
import com.example.ui.components.FocusBrandBadge
import com.example.ui.components.FocusGradientButton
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
    onOpenAppsTab: () -> Unit
) {
    val context = LocalContext.current
    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val adminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    val endTimeLabel = remember(uiState.selectedHours, uiState.selectedMinutes) {
        val endMs = System.currentTimeMillis() + uiState.totalSelectedMinutes * 60_000L
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(endMs))
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Minimal Brand Header + Strict Shield Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FocusBrandBadge(size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Focus",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PearlInk
                        )
                        Text(
                            text = "Strict Study Sanctuary",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedLavenderInk
                        )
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
                            EmeraldShield.copy(alpha = 0.45f)
                        } else {
                            CoralFocus.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Strict protection status",
                            tint = if (uiState.permissions.isFullyProtected) EmeraldShield else CoralFocus,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.permissions.isFullyProtected) {
                                "Strict Active"
                            } else {
                                "Shield ${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PearlInk
                        )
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
                            imageVector = Icons.Default.CheckCircle,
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
                            Text("Nice", color = EmeraldShield)
                        }
                    }
                }
            }

            // Hero Focus Duration Card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = DeepIndigoSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, SoftIndigoBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "SELECT DURATION",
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = GoldArrow,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Ends $endTimeLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PearlInk
                                )
                            }
                        }
                    }

                    // Hours & Minutes Selector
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
                                color = if (selected) RoyalViolet.copy(alpha = 0.25f) else ElevatedIndigoCard,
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
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    // Pomodoro Cycle Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ElevatedIndigoCard.copy(alpha = 0.65f))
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
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            }

            // Current Study Goal Selector
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenTasksTab)
                    .testTag("dashboard_task_card"),
                shape = RoundedCornerShape(22.dp),
                color = ElevatedIndigoCard.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, SoftIndigoBorder)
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
                            imageVector = Icons.Default.TaskAlt,
                            contentDescription = null,
                            tint = GoldArrow,
                            modifier = Modifier.size(20.dp)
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
                            maxLines = 1,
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
                            Text("Switch", color = RoyalViolet)
                        }
                    }
                }
            }

            // Minimal Compact Today's Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricMiniCard(
                    icon = Icons.Default.Bolt,
                    iconTint = RoyalViolet,
                    value = "${todayMinutes}m",
                    label = "Focused Today",
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    icon = Icons.Default.CheckCircle,
                    iconTint = GoldArrow,
                    value = "$todaySessions",
                    label = "Sessions",
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    icon = Icons.Default.Block,
                    iconTint = CoralFocus,
                    value = if (uiState.strictBlockAllMode) "ALL" else "${uiState.blockedAppsCount}",
                    label = "Blocked Apps",
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenAppsTab)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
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
                    imageVector = Icons.Default.Lock,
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "• Disallowed apps & distracting notifications will be strictly blocked.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Uninstall, Clear Data, and Force Stop are guarded; rebooting immediately resumes the lock.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Your enrolled Owner Face CANNOT stop Focus early. Only another person's face + a 6-digit code can unlock.",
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

    // Quick Strict Permissions Dialog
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
                        icon = Icons.Default.CameraFront,
                        title = "Camera",
                        subtitle = "Face lock verification",
                        granted = uiState.permissions.cameraGranted,
                        testTag = "dialog_perm_camera",
                        onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                    )
                    PermissionSetupRow(
                        icon = Icons.Default.QueryStats,
                        title = "Usage Access",
                        subtitle = "Foreground app monitor",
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
                        icon = Icons.Default.Layers,
                        title = "Display Overlay",
                        subtitle = "Full-screen block shield",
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
                        icon = Icons.Default.AccessibilityNew,
                        title = "Accessibility Guard",
                        subtitle = "Instant block & anti-clear-data",
                        granted = uiState.permissions.accessibilityGranted,
                        testTag = "dialog_perm_accessibility",
                        onClick = {
                            PermissionHelper.launchSafe(
                                context,
                                PermissionHelper.accessibilitySettingsIntent()
                            )
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Default.NotificationsOff,
                        title = "Notification Shield",
                        subtitle = "Suppress distracting alerts",
                        granted = uiState.permissions.notificationShieldGranted || uiState.permissions.dndPolicyGranted,
                        testTag = "dialog_perm_notif",
                        onClick = {
                            PermissionHelper.launchSafe(
                                context,
                                PermissionHelper.notificationListenerSettingsIntent()
                            )
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Default.AdminPanelSettings,
                        title = "Device Admin",
                        subtitle = "Blocks uninstalling Focus",
                        granted = uiState.permissions.deviceAdminActive,
                        testTag = "dialog_perm_admin",
                        onClick = {
                            try {
                                adminLauncher.launch(PermissionHelper.deviceAdminIntent(context))
                            } catch (_: Exception) {
                            }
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
private fun MetricMiniCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = ElevatedIndigoCard.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, SoftIndigoBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = PearlInk
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedLavenderInk,
                maxLines = 1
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
