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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.LauncherIconPack
import com.example.data.LauncherIconSize
import com.example.data.LauncherWallpaperStyle
import com.example.data.LauncherWidgetSize
import com.example.face.OwnerFaceProfile
import com.example.system.PermissionHelper
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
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
    onSetWallpaperStyle: (LauncherWallpaperStyle) -> Unit,
    onSetIconPack: (LauncherIconPack) -> Unit,
    onSetIconSize: (LauncherIconSize) -> Unit,
    onSetGridColumns: (Int) -> Unit,
    onSetShowAppLabels: (Boolean) -> Unit,
    onSetWidgetSize: (LauncherWidgetSize) -> Unit,
    onSetLockInsideFocusApp: (Boolean) -> Unit,
    onSetSuppressNotifications: (Boolean) -> Unit,
    onRefreshPermissions: () -> Unit,
    onOpenReEnrollFace: () -> Unit,
    onCloseReEnrollFace: () -> Unit,
    onOwnerFaceReEnrolled: (OwnerFaceProfile) -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = uiState.launcherPrefs
    var showAdvancedLauncherSettings by rememberSaveable { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val adminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
        ) {
            // Header
            item(key = "settings_header") {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Themes, Default Home Launcher, Face Vault & Shield Health",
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

            // 1B. Expandable Advanced Home Launcher Personalization (Wallpapers, Icon Packs, Grid Columns, Icon Size, App Labels)
            item(key = "launcher_personalization_card") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showAdvancedLauncherSettings = !showAdvancedLauncherSettings }
                                .testTag("settings_advanced_launcher_toggle"),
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
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Advanced Home Launcher Settings",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${prefs.wallpaperStyle.title} • ${prefs.iconPack.title} • ${prefs.gridColumns}x4 Grid",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                            Icon(
                                imageVector = if (showAdvancedLauncherSettings) {
                                    Icons.Rounded.ExpandLess
                                } else {
                                    Icons.Rounded.ExpandMore
                                },
                                contentDescription = if (showAdvancedLauncherSettings) {
                                    "Collapse advanced launcher settings"
                                } else {
                                    "Expand advanced launcher settings"
                                },
                                tint = palette.inkSecondary
                            )
                        }

                        AnimatedVisibility(visible = showAdvancedLauncherSettings) {
                            Column(
                                modifier = Modifier.padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Wallpapers",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(LauncherWallpaperStyle.entries) { wp ->
                                        val selected = prefs.wallpaperStyle == wp
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .iosSpringClick { onSetWallpaperStyle(wp) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) palette.accent else palette.elevated,
                                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                        ) {
                                            Text(
                                                text = wp.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) Color.White else palette.inkPrimary,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Icon Pack",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(LauncherIconPack.entries) { pack ->
                                        val selected = prefs.iconPack == pack
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .iosSpringClick { onSetIconPack(pack) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) palette.accent else palette.elevated,
                                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                        ) {
                                            Text(
                                                text = pack.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) Color.White else palette.inkPrimary,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Grid Columns", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(4, 5).forEach { cols ->
                                            val selected = prefs.gridColumns == cols
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onSetGridColumns(cols) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (selected) palette.accent else palette.elevated
                                            ) {
                                                Text(
                                                    text = "${cols}x4",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) Color.White else palette.inkSecondary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Icon Size", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LauncherIconSize.entries.forEach { size ->
                                            val selected = prefs.iconSize == size
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onSetIconSize(size) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (selected) palette.accent else palette.elevated
                                            ) {
                                                Text(
                                                    text = size.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) Color.White else palette.inkSecondary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Show Application Names", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                    Switch(
                                        checked = prefs.showAppLabels,
                                        onCheckedChange = onSetShowAppLabels,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = palette.accent
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Default Home Launcher Card
            item(key = "settings_home_launcher") {
                val isHome = uiState.permissions.isDefaultHomeLauncher
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    accentBorderColor = if (isHome) palette.emerald else palette.accent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isHome) palette.emerald.copy(alpha = 0.18f)
                                    else palette.accent.copy(alpha = 0.18f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = if (isHome) palette.emerald else palette.accent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHome) "Default Home Launcher Active" else "Set as Default Home Launcher",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = if (isHome) {
                                    "iOS Home screen active & disallowed apps locked out during Focus"
                                } else {
                                    "Replace system launcher so disallowed apps stay locked from Home"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick {
                                    PermissionHelper.markExternalNavigation()
                                    if (isHome) {
                                        PermissionHelper.launchSafe(context, PermissionHelper.homeSettingsIntent())
                                    } else {
                                        try {
                                            homeRoleLauncher.launch(PermissionHelper.requestDefaultHomeLauncherIntent(context))
                                        } catch (_: Exception) {
                                            PermissionHelper.launchSafe(context, PermissionHelper.homeSettingsIntent())
                                        }
                                    }
                                }
                                .testTag("settings_default_home_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isHome) palette.emeraldContainer else palette.accent
                        ) {
                            Text(
                                text = if (isHome) "Switch" else "Set Home",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isHome) palette.emerald else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // 3. Security & Biometrics Controls
            item(key = "settings_security_controls") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        text = "Strict Anti-Tamper & Auto-Close",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Auto-closes disallowed apps & blocks Settings, Force Stop & Shade",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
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
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Silences app alerts while keeping calls allowed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.suppressNotifications,
                                onCheckedChange = onSetSuppressNotifications,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent
                                )
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .iosSpringClick(onClick = onOpenReEnrollFace)
                                .testTag("settings_reenroll_face_button"),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.elevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FaceRetouchingNatural,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Update Owner Face Biometrics",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Re-scan your 3 angles for fast anti-spoof Owner locking",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Required Permissions Health Checklist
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
                    Text(
                        text = "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount} Active",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.coral
                    )
                }
            }

            item(key = "settings_permissions_list") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionSetupRow(
                        icon = Icons.Rounded.CameraFront,
                        title = "Camera",
                        subtitle = "Fast anti-spoof Face Lock",
                        granted = uiState.permissions.cameraGranted,
                        testTag = "settings_perm_camera",
                        onClick = {
                            PermissionHelper.markExternalNavigation()
                            cameraLauncher.launch(Manifest.permission.CAMERA)
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage Access",
                        subtitle = "Auto-closes disallowed apps & Settings",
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
                    PermissionSetupRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display Over Other Apps",
                        subtitle = "Smooth Focus Shield overlay",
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
                    PermissionSetupRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Guard",
                        subtitle = "0% idle when off • Strict anti-tamper during Focus",
                        granted = uiState.permissions.accessibilityGranted,
                        testTag = "settings_perm_accessibility",
                        onClick = {
                            PermissionHelper.launchSafe(context, PermissionHelper.accessibilitySettingsIntent())
                        }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.permissions.accessibilityGranted) {
                        RestrictedSettingsGuideCard(
                            onOpenAppInfo = {
                                PermissionHelper.launchSafe(context, PermissionHelper.appInfoSettingsIntent(context))
                            }
                        )
                    }
                    PermissionSetupRow(
                        icon = Icons.Rounded.NotificationsPaused,
                        title = "Call-Safe Do Not Disturb",
                        subtitle = "Silences app notifications while keeping calls",
                        granted = uiState.permissions.dndPolicyGranted,
                        testTag = "settings_perm_dnd",
                        onClick = {
                            PermissionHelper.launchSafe(context, PermissionHelper.dndPolicySettingsIntent())
                        }
                    )
                    PermissionSetupRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        title = "Device Admin",
                        subtitle = "Prevents uninstalling Focus during sessions",
                        granted = uiState.permissions.deviceAdminActive,
                        testTag = "settings_perm_admin",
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
                        subtitle = "Zero background activity when Focus is OFF",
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
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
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

            // 5. Offline Privacy, Zero-Background Battery Guarantee & Clean Update Unlocker
            item(key = "settings_privacy_footer") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = palette.emerald,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "100% Offline & Zero-Idle Battery Saver",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "No internet permission, no cloud tracking, and zero background services when Focus mode is off.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }

                        if (uiState.activeSession == null && uiState.permissions.deviceAdminActive) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .iosSpringClick {
                                        PermissionHelper.deactivateDeviceAdmin(context)
                                        onRefreshPermissions()
                                    }
                                    .testTag("settings_unlock_admin_for_update"),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pause Device Admin for Clean APK Update",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = "Temporarily releases Device Admin if replacing an older APK build",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Unlock",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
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
        // Mini iOS screen preview swatch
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
