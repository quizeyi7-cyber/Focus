package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraFront
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.face.OwnerFaceProfile
import com.example.system.PermissionHelper
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.FocusAppTheme
import com.example.ui.theme.LocalFocusPalette
import com.example.ui.theme.paletteForTheme
import com.example.viewmodel.FocusUiState

@Composable
fun SettingsScreen(
    uiState: FocusUiState,
    onSelectTheme: (FocusAppTheme) -> Unit,
    onSetLockInsideFocusApp: (Boolean) -> Unit,
    onSetSuppressNotifications: (Boolean) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit = {},
    onRefreshPermissions: () -> Unit,
    onOpenReEnrollFace: () -> Unit,
    onCloseReEnrollFace: () -> Unit,
    onOwnerFaceReEnrolled: (OwnerFaceProfile) -> Unit,
    onDeactivateDeviceAdmin: () -> Unit = {}
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showDeactivateAdminDialog by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val adminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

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
                .widthIn(max = if (isLargeScreen) 720.dp else 620.dp)
                .padding(horizontal = horizontalPad),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
        ) {
            // Header
            item(key = "settings_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Themes, Biometrics & Shield",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }

            // 1. Theme Studio (5 Curated Themes with Instant Live Switching)
            item(key = "theme_studio_card") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Appearance & Themes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Active: ${uiState.selectedTheme.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(FocusAppTheme.entries) { themeOption ->
                                ThemePreviewSwatchCard(
                                    theme = themeOption,
                                    selected = themeOption == uiState.selectedTheme,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTheme(themeOption)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Security & Biometrics Controls
            item(key = "settings_security_controls") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "SECURITY & BIOMETRICS",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = palette.coral,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Strict Anti-Tamper Guard",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Blocks disallowed apps, Settings & shade",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.lockInsideFocusApp,
                                onCheckedChange = onSetLockInsideFocusApp,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.coral
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsPaused,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Call-Safe Do Not Disturb",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Silences alerts while keeping calls allowed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.suppressNotifications,
                                onCheckedChange = onSetSuppressNotifications,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                    tint = palette.gold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Pomodoro Intervals",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "${uiState.pomodoroWorkMinutes}m focus / ${uiState.pomodoroBreakMinutes}m rest rhythm",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.pomodoroEnabled,
                                onCheckedChange = onTogglePomodoro,
                                modifier = Modifier.testTag("settings_pomodoro_toggle"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.gold
                                )
                            )
                        }

                        val reEnrollShape = RoundedCornerShape(16.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(reEnrollShape)
                                .background(palette.elevated)
                                .border(1.dp, palette.border, reEnrollShape)
                                .iosSpringClick(onClick = onOpenReEnrollFace)
                                .testTag("settings_reenroll_face_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FaceRetouchingNatural,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Update Owner Face",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "3-angle live biometric scan",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                val scanShape = RoundedCornerShape(10.dp)
                                Box(
                                    modifier = Modifier
                                        .clip(scanShape)
                                        .background(palette.accent.copy(alpha = 0.16f))
                                        .border(1.dp, palette.accent.copy(alpha = 0.45f), scanShape)
                                ) {
                                    Text(
                                        text = "Scan",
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

            // 3. Required Permissions Health Checklist
            item(key = "settings_permissions_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Required Permissions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (uiState.permissions.allRequiredGranted) {
                            palette.emeraldContainer
                        } else {
                            palette.coralContainer
                        }
                    ) {
                        Text(
                            text = "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount} Active",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.coral,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            item(key = "settings_perm_camera", contentType = "permission_row") {
                PermissionSetupRow(
                    icon = Icons.Rounded.CameraFront,
                    title = "Camera",
                    subtitle = "Anti-spoof Face Lock verification",
                    granted = uiState.permissions.cameraGranted,
                    testTag = "settings_perm_camera",
                    onClick = {
                        PermissionHelper.markExternalNavigation()
                        cameraLauncher.launch(Manifest.permission.CAMERA)
                    }
                )
            }

            item(key = "settings_perm_usage", contentType = "permission_row") {
                PermissionSetupRow(
                    icon = Icons.Rounded.QueryStats,
                    title = "Usage Access",
                    subtitle = "Detects & closes disallowed apps",
                    granted = uiState.permissions.usageAccessGranted,
                    testTag = "settings_perm_usage",
                    onClick = {
                        PermissionHelper.launchSafe(
                            context,
                            PermissionHelper.usageAccessIntent(context),
                            Settings.ACTION_USAGE_ACCESS_SETTINGS
                        )
                    }
                )
            }

            item(key = "settings_perm_overlay", contentType = "permission_row") {
                PermissionSetupRow(
                    icon = Icons.Rounded.Layers,
                    title = "Display Over Other Apps",
                    subtitle = "Instant Focus Shield overlay",
                    granted = uiState.permissions.overlayGranted,
                    testTag = "settings_perm_overlay",
                    onClick = {
                        PermissionHelper.launchSafe(
                            context,
                            PermissionHelper.overlaySettingsIntent(context),
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                        )
                    }
                )
            }

            item(key = "settings_perm_accessibility", contentType = "permission_row") {
                PermissionSetupRow(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Accessibility Guard",
                    subtitle = "Blocks Settings & shade while active",
                    granted = uiState.permissions.accessibilityGranted,
                    testTag = "settings_perm_accessibility",
                    onClick = {
                        PermissionHelper.launchSafe(context, PermissionHelper.accessibilitySettingsIntent())
                    }
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.permissions.accessibilityGranted) {
                item(key = "settings_restricted_guide", contentType = "restricted_guide") {
                    RestrictedSettingsGuideCard(
                        onOpenAppInfo = {
                            PermissionHelper.launchSafe(context, PermissionHelper.appInfoSettingsIntent(context))
                        }
                    )
                }
            }

            item(key = "settings_perm_dnd", contentType = "permission_row") {
                PermissionSetupRow(
                    icon = Icons.Rounded.NotificationsPaused,
                    title = "Call-Safe Do Not Disturb",
                    subtitle = "Silences app alerts while keeping calls",
                    granted = uiState.permissions.dndPolicyGranted,
                    testTag = "settings_perm_dnd",
                    onClick = {
                        PermissionHelper.launchSafe(context, PermissionHelper.dndPolicySettingsIntent())
                    }
                )
            }

            item(key = "settings_perm_admin", contentType = "permission_row") {
                PermissionSetupRow(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "Device Admin",
                    subtitle = if (uiState.permissions.deviceAdminActive) {
                        "Uninstall protection active"
                    } else {
                        "Prevents uninstall during Focus"
                    },
                    granted = uiState.permissions.deviceAdminActive,
                    testTag = "settings_perm_admin",
                    onClick = {
                        if (uiState.permissions.deviceAdminActive) {
                            showDeactivateAdminDialog = true
                        } else {
                            PermissionHelper.markExternalNavigation()
                            try {
                                adminLauncher.launch(PermissionHelper.deviceAdminIntent(context))
                            } catch (_: Exception) {
                            }
                        }
                    }
                )
            }

            item(key = "settings_perm_battery", contentType = "permission_row") {
                PermissionSetupRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Battery Protection",
                    subtitle = "Keeps timer reliable while locked",
                    granted = uiState.permissions.batteryUnrestricted,
                    testTag = "settings_perm_battery",
                    onClick = {
                        PermissionHelper.launchSafe(
                            context,
                            PermissionHelper.batteryOptimizationIntent(context),
                            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                        )
                    }
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "settings_perm_notif", contentType = "permission_row") {
                    PermissionSetupRow(
                        icon = Icons.Rounded.Security,
                        title = "Timer Status Notification",
                        subtitle = "Shows live countdown while locked",
                        granted = uiState.permissions.postNotificationsGranted,
                        testTag = "settings_perm_notif",
                        onClick = {
                            PermissionHelper.markExternalNavigation()
                            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }
            }
        }
    }

    // Optional 1-Tap Deactivate Device Admin Dialog (when Focus is OFF)
    if (showDeactivateAdminDialog) {
        AlertDialog(
            onDismissRequest = { showDeactivateAdminDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Deactivate Device Admin?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Deactivating Device Admin allows you to uninstall Focus while no session is active. You will need to re-enable it before starting a Focus session.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Deactivate Admin",
                    onClick = {
                        showDeactivateAdminDialog = false
                        onDeactivateDeviceAdmin()
                    },
                    accentGradient = listOf(palette.coral, palette.accentDeep)
                )
            },
            dismissButton = {
                TextButton(onClick = { showDeactivateAdminDialog = false }) {
                    Text("Keep Active", color = palette.inkSecondary)
                }
            }
        )
    }

    // Re-enroll Owner Face Full-Screen Modal
    if (uiState.isReEnrollFaceOpen) {
        BackHandler(enabled = true) { onCloseReEnrollFace() }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = palette.canvas.copy(alpha = 0.98f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update Owner Face",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Fast 3-angle biometric refresh",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    IconButton(
                        onClick = onCloseReEnrollFace,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close face re-enrollment",
                            tint = palette.inkPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                FaceScannerView(
                    mode = FaceScanMode.ENROLL_OWNER,
                    ownerProfile = null,
                    onOwnerEnrolled = onOwnerFaceReEnrolled
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewSwatchCard(
    theme: FocusAppTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val preview = paletteForTheme(theme)
    val currentPalette = LocalFocusPalette.current
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .width(132.dp)
            .iosSpringClick(pressedScale = 0.94f, onClick = onClick)
            .clip(shape)
            .background(if (selected) currentPalette.accent.copy(alpha = 0.14f) else currentPalette.elevated.copy(alpha = 0.72f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) currentPalette.accent else currentPalette.border,
                shape = shape
            )
            .padding(10.dp)
            .testTag("theme_option_${theme.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(preview.canvas, preview.surface, preview.elevated)
                    )
                )
                .border(1.dp, preview.border, RoundedCornerShape(14.dp))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(preview.inkPrimary.copy(alpha = 0.85f))
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(preview.accent)
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(preview.emerald)
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(preview.coral)
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(preview.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected theme",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = theme.displayName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = currentPalette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (theme.isLight) "Light Glass" else "Dark Glass",
                style = MaterialTheme.typography.labelSmall,
                color = currentPalette.inkSecondary,
                maxLines = 1
            )
        }
    }
}
