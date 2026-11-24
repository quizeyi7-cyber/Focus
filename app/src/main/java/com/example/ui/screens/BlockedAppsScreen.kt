package com.example.ui.screens

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppIconCache
import com.example.data.InstalledAppInfo
import com.example.face.OwnerFaceProfile
import com.example.system.PermissionHelper
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.AppStatusFilter
import com.example.viewmodel.FocusUiState

private val APP_CATEGORIES = listOf("All", "Study", "Social", "Video", "Games", "Browser", "Apps")

@Composable
fun BlockedAppsScreen(
    uiState: FocusUiState,
    onToggleAppAllowed: (InstalledAppInfo) -> Unit,
    onSetCategoryAllowed: (String, Boolean) -> Unit,
    onBlockAllApps: () -> Unit,
    onSetLockInsideFocusApp: (Boolean) -> Unit,
    onSetSuppressNotifications: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onStatusFilterChange: (AppStatusFilter) -> Unit,
    onRefreshPermissions: () -> Unit,
    onOpenReEnrollFace: () -> Unit,
    onCloseReEnrollFace: () -> Unit,
    onOwnerFaceReEnrolled: (OwnerFaceProfile) -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

    val filteredApps = remember(
        uiState.installedApps,
        uiState.appSearchQuery,
        uiState.selectedAppCategory,
        uiState.appStatusFilter
    ) {
        uiState.installedApps.filter { app ->
            val matchesQuery = uiState.appSearchQuery.isBlank() ||
                app.label.contains(uiState.appSearchQuery, ignoreCase = true) ||
                app.packageName.contains(uiState.appSearchQuery, ignoreCase = true)
            val matchesCat = uiState.selectedAppCategory == "All" || app.category == uiState.selectedAppCategory
            val matchesStatus = when (uiState.appStatusFilter) {
                AppStatusFilter.ALL -> true
                AppStatusFilter.ALLOWED -> app.isAllowed
                AppStatusFilter.BLOCKED -> app.isBlocked
            }
            matchesQuery && matchesCat && matchesStatus
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
        ) {
            // Header
            item(key = "shield_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "App Shield",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = if (uiState.allowedAppsCount == 0) {
                            "All ${uiState.installedApps.size} apps blocked by default • Turn ON an app to allow it"
                        } else {
                            "${uiState.blockedAppsCount} blocked • ${uiState.allowedAppsCount} manually allowed • Calls always allowed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }

            // Default Home Launcher Card (Locks Home screen so disallowed apps can't open)
            item(key = "home_launcher_card") {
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
                                    if (isHome) palette.emerald.copy(alpha = 0.16f)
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
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isHome) {
                                    "Disallowed apps stay locked out & auto-closed during Focus"
                                } else {
                                    "Locks your Home screen during Focus so disallowed apps cannot open"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick {
                                    PermissionHelper.markExternalNavigation()
                                    if (isHome) {
                                        PermissionHelper.launchSafe(context, PermissionHelper.homeSettingsIntent())
                                    } else {
                                        try {
                                            homeRoleLauncher.launch(
                                                PermissionHelper.requestDefaultHomeLauncherIntent(context)
                                            )
                                        } catch (_: Exception) {
                                            PermissionHelper.launchSafe(context, PermissionHelper.homeSettingsIntent())
                                        }
                                    }
                                }
                                .testTag("shield_default_home_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isHome) palette.emeraldContainer else palette.accent,
                            border = BorderStroke(
                                1.dp,
                                if (isHome) palette.emerald.copy(alpha = 0.55f) else palette.accent
                            )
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

            // Protection Toggles & Quick Actions
            item(key = "shield_controls_card") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ShieldToggleRow(
                            icon = Icons.Rounded.Lock,
                            iconTint = palette.coral,
                            title = "Strict Anti-Tamper Lock",
                            subtitle = "Auto-closes disallowed apps & blocks Settings, Force Stop, Clear Data & Shade",
                            checked = uiState.lockInsideFocusApp,
                            checkedColor = palette.coral,
                            testTag = "lock_inside_focus_toggle",
                            onCheckedChange = onSetLockInsideFocusApp
                        )

                        ShieldToggleRow(
                            icon = Icons.Rounded.NotificationsPaused,
                            iconTint = palette.accent,
                            title = "Call-Safe Do Not Disturb",
                            subtitle = "Silences app alerts while always allowing incoming & active calls",
                            checked = uiState.suppressNotifications,
                            checkedColor = palette.accent,
                            testTag = "suppress_notifications_toggle",
                            onCheckedChange = onSetSuppressNotifications
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .iosSpringClick(onClick = onOpenReEnrollFace)
                                    .testTag("reenroll_owner_face_button"),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FaceRetouchingNatural,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Update Face",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .iosSpringClick {
                                        PermissionHelper.launchSafe(
                                            context,
                                            PermissionHelper.batteryOptimizationIntent(context),
                                            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                                        )
                                    }
                                    .testTag("battery_unrestricted_button"),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.permissions.batteryUnrestricted) {
                                        palette.emerald.copy(alpha = 0.50f)
                                    } else {
                                        palette.border
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BatteryChargingFull,
                                        contentDescription = null,
                                        tint = if (uiState.permissions.batteryUnrestricted) palette.emerald else palette.inkSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.permissions.batteryUnrestricted) "Focus Ready" else "Allow Focus",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Status Segmented Switcher (All | Allowed | Blocked) + Search + Category Chips
            item(key = "allow_status_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.elevated)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusSegmentChip(
                            label = "All (${uiState.installedApps.size})",
                            selected = uiState.appStatusFilter == AppStatusFilter.ALL,
                            selectedColor = palette.accent,
                            onClick = { onStatusFilterChange(AppStatusFilter.ALL) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apps_filter_all")
                        )
                        StatusSegmentChip(
                            label = "Allowed (${uiState.allowedAppsCount})",
                            selected = uiState.appStatusFilter == AppStatusFilter.ALLOWED,
                            selectedColor = palette.emerald,
                            onClick = { onStatusFilterChange(AppStatusFilter.ALLOWED) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apps_filter_allowed")
                        )
                        StatusSegmentChip(
                            label = "Blocked (${uiState.blockedAppsCount})",
                            selected = uiState.appStatusFilter == AppStatusFilter.BLOCKED,
                            selectedColor = palette.coral,
                            onClick = { onStatusFilterChange(AppStatusFilter.BLOCKED) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apps_filter_blocked")
                        )
                    }

                    OutlinedTextField(
                        value = uiState.appSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Search apps to allow or block...",
                                color = palette.inkSubtle
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.inkSecondary
                            )
                        },
                        trailingIcon = {
                            if (uiState.appSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = palette.inkSecondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedContainerColor = palette.surface.copy(alpha = 0.85f),
                            unfocusedContainerColor = palette.elevated.copy(alpha = 0.72f),
                            focusedTextColor = palette.inkPrimary,
                            unfocusedTextColor = palette.inkPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apps_search_input")
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(APP_CATEGORIES) { category ->
                            val selected = category == uiState.selectedAppCategory
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onCategoryFilterChange(category) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) palette.accent else palette.elevated,
                                border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                            ) {
                                Text(
                                    text = category,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else palette.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    // 1-Tap Bulk Action Pill
                    if (uiState.selectedAppCategory != "All" && filteredApps.isNotEmpty()) {
                        val allAllowedInCat = filteredApps.all { it.isAllowed }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetCategoryAllowed(uiState.selectedAppCategory, !allAllowedInCat)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (allAllowedInCat) palette.coralContainer.copy(alpha = 0.72f) else palette.emeraldContainer.copy(alpha = 0.72f),
                            border = BorderStroke(
                                1.dp,
                                if (allAllowedInCat) palette.coral.copy(alpha = 0.48f) else palette.emerald.copy(alpha = 0.48f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (allAllowedInCat) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (allAllowedInCat) palette.coral else palette.emerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (allAllowedInCat) {
                                        "Block all ${uiState.selectedAppCategory} apps (${filteredApps.size})"
                                    } else {
                                        "Allow all ${uiState.selectedAppCategory} apps (${filteredApps.size})"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    } else if (uiState.allowedAppsCount > 0) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBlockAllApps()
                                }
                                .testTag("block_all_apps_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = palette.coralContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = palette.coral,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Block All Apps (Clear ${uiState.allowedAppsCount} allowed)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isLoadingApps) {
                item(key = "apps_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
            } else if (filteredApps.isEmpty()) {
                item(key = "apps_empty") {
                    GlassObsidianCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (uiState.appStatusFilter == AppStatusFilter.ALLOWED) palette.emerald else palette.accent,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = when (uiState.appStatusFilter) {
                                    AppStatusFilter.ALLOWED -> "No apps manually allowed"
                                    AppStatusFilter.BLOCKED -> "No blocked apps match filter"
                                    AppStatusFilter.ALL -> "No matching apps found"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (uiState.appStatusFilter == AppStatusFilter.ALLOWED) {
                                    "Every installed app is blocked during Focus. Switch to All to manually enable any study app."
                                } else {
                                    "Try clearing your search or selecting All categories."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = filteredApps,
                    key = { it.packageName },
                    contentType = { "installed_app_row" }
                ) { app ->
                    InstalledAppAllowRow(
                        app = app,
                        onToggleAllowed = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleAppAllowed(app)
                        }
                    )
                }
            }
        }
    }

    // Re-enroll Multi-Angle Owner Face Full-Screen Modal (strictly unmounted when closed!)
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
                            text = "Fast 3-angle anti-spoof biometric refresh",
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
private fun StatusSegmentChip(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) selectedColor.copy(alpha = if (palette.isLight) 0.18f else 0.28f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) {
                if (palette.isLight) selectedColor else palette.inkPrimary
            } else {
                palette.inkSecondary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShieldToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    checkedColor: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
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
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = checkedColor,
                uncheckedThumbColor = palette.inkSecondary,
                uncheckedTrackColor = palette.elevated,
                uncheckedBorderColor = palette.border
            )
        )
    }
}

/**
 * Unambiguous Allow-Only App Row:
 * - Switch OFF = Blocked during Focus (default for every installed app)
 * - Switch ON (Emerald) = Manually Allowed during Focus
 */
@Composable
private fun InstalledAppAllowRow(
    app: InstalledAppInfo,
    onToggleAllowed: () -> Unit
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

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleAllowed)
            .testTag("app_row_${app.packageName}"),
        shape = RoundedCornerShape(18.dp),
        color = if (app.isAllowed) {
            palette.emeraldContainer.copy(alpha = if (palette.isLight) 0.72f else 0.45f)
        } else {
            palette.surface.copy(alpha = if (palette.isLight) 0.92f else 0.88f)
        },
        border = BorderStroke(
            1.dp,
            if (app.isAllowed) palette.emerald.copy(alpha = 0.55f) else palette.border
        )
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
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (app.isAllowed) "Allowed" else "Blocked",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (app.isAllowed) palette.emerald else palette.coral,
                        maxLines = 1
                    )
                    Text(
                        text = "• ${app.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = app.isAllowed,
                onCheckedChange = { onToggleAllowed() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = palette.emerald,
                    uncheckedThumbColor = palette.inkSecondary,
                    uncheckedTrackColor = palette.elevated,
                    uncheckedBorderColor = palette.border
                )
            )
        }
    }
}
