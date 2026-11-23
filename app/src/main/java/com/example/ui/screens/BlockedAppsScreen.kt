package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppIconCache
import com.example.data.InstalledAppInfo
import com.example.face.OwnerFaceProfile
import com.example.system.PermissionHelper
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.GlassObsidianCard
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder
import com.example.viewmodel.FocusUiState

private val APP_CATEGORIES = listOf("All", "Social", "Video", "Games", "Browser", "Study")

@Composable
fun BlockedAppsScreen(
    uiState: FocusUiState,
    onToggleAppBlocked: (InstalledAppInfo) -> Unit,
    onToggleAppWhitelisted: (InstalledAppInfo) -> Unit,
    onToggleCategoryBlocked: (String, Boolean) -> Unit,
    onSetStrictBlockAllMode: (Boolean) -> Unit,
    onSetLockInsideFocusApp: (Boolean) -> Unit,
    onSetSuppressNotifications: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onOpenReEnrollFace: () -> Unit,
    onCloseReEnrollFace: () -> Unit,
    onOwnerFaceReEnrolled: (OwnerFaceProfile) -> Unit
) {
    val context = LocalContext.current

    val filteredApps = remember(uiState.installedApps, uiState.appSearchQuery, uiState.selectedAppCategory) {
        uiState.installedApps.filter { app ->
            val matchesQuery = uiState.appSearchQuery.isBlank() ||
                app.label.contains(uiState.appSearchQuery, ignoreCase = true) ||
                app.packageName.contains(uiState.appSearchQuery, ignoreCase = true)
            val matchesCat = uiState.selectedAppCategory == "All" || app.category == uiState.selectedAppCategory
            matchesQuery && matchesCat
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
            contentPadding = PaddingValues(top = 14.dp, bottom = 20.dp)
        ) {
            item(key = "shield_header") {
                Column {
                    Text(
                        text = "App Blocker & Shield",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PearlInk
                    )
                    Text(
                        text = if (uiState.strictBlockAllMode) {
                            "Strict Whitelist active — all non-study apps blocked (calls always allowed)"
                        } else {
                            "${uiState.blockedAppsCount} disallowed apps selected • Calls always allowed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedLavenderInk
                    )
                }
            }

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
                            iconTint = CoralFocus,
                            title = "Lock Inside Focus (No Closing)",
                            subtitle = "Blocks leaving, Recents, Notification Shade, Settings & Force Stop",
                            checked = uiState.lockInsideFocusApp,
                            checkedColor = CoralFocus,
                            testTag = "lock_inside_focus_toggle",
                            onCheckedChange = onSetLockInsideFocusApp
                        )

                        ShieldToggleRow(
                            icon = Icons.Rounded.VerifiedUser,
                            iconTint = CoralFocus,
                            title = "Block All Except Study Apps",
                            subtitle = "Whitelist mode for maximum exam strictness",
                            checked = uiState.strictBlockAllMode,
                            checkedColor = CoralFocus,
                            testTag = "strict_block_all_toggle",
                            onCheckedChange = onSetStrictBlockAllMode
                        )

                        ShieldToggleRow(
                            icon = Icons.Rounded.NotificationsPaused,
                            iconTint = RoyalViolet,
                            title = "Call-Safe Do Not Disturb",
                            subtitle = "Silences distracting alerts while always allowing phone calls",
                            checked = uiState.suppressNotifications,
                            checkedColor = RoyalViolet,
                            testTag = "suppress_notifications_toggle",
                            onCheckedChange = onSetSuppressNotifications
                        )

                        // Quick Action Pills: Re-enroll Owner Face + Unrestricted Battery
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenReEnrollFace)
                                    .testTag("reenroll_owner_face_button"),
                                shape = RoundedCornerShape(14.dp),
                                color = ElevatedIndigoCard,
                                border = BorderStroke(1.dp, SoftIndigoBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FaceRetouchingNatural,
                                        contentDescription = null,
                                        tint = RoyalViolet,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Update Face",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PearlInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        PermissionHelper.launchSafe(
                                            context,
                                            PermissionHelper.batteryOptimizationIntent(context),
                                            android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                                        )
                                    }
                                    .testTag("battery_unrestricted_button"),
                                shape = RoundedCornerShape(14.dp),
                                color = ElevatedIndigoCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.permissions.batteryUnrestricted) {
                                        EmeraldShield.copy(alpha = 0.50f)
                                    } else {
                                        SoftIndigoBorder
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
                                        tint = if (uiState.permissions.batteryUnrestricted) EmeraldShield else MutedLavenderInk,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.permissions.batteryUnrestricted) "Always On" else "Keep Alive",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PearlInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "search_and_categories") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uiState.appSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search installed apps...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MutedLavenderInk
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RoyalViolet,
                            unfocusedBorderColor = SoftIndigoBorder,
                            focusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.65f),
                            unfocusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.50f),
                            focusedTextColor = PearlInk,
                            unfocusedTextColor = PearlInk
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
                                color = if (selected) RoyalViolet else ElevatedIndigoCard,
                                border = BorderStroke(1.dp, if (selected) RoyalViolet else SoftIndigoBorder)
                            ) {
                                Text(
                                    text = category,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else MutedLavenderInk,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    if (!uiState.strictBlockAllMode && uiState.selectedAppCategory != "All" && filteredApps.isNotEmpty()) {
                        val allBlockedInCat = filteredApps.all { it.isBlocked }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onToggleCategoryBlocked(uiState.selectedAppCategory, !allBlockedInCat)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = CoralContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, CoralFocus.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = if (allBlockedInCat) {
                                    "Unblock all ${uiState.selectedAppCategory} apps"
                                } else {
                                    "Block all ${uiState.selectedAppCategory} apps (${filteredApps.size})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PearlInk,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                            )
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
                        CircularProgressIndicator(color = RoyalViolet)
                    }
                }
            } else {
                items(
                    items = filteredApps,
                    key = { it.packageName },
                    contentType = { "installed_app_row" }
                ) { app ->
                    InstalledAppRow(
                        app = app,
                        strictBlockAllMode = uiState.strictBlockAllMode,
                        onToggle = {
                            if (uiState.strictBlockAllMode) {
                                onToggleAppWhitelisted(app)
                            } else {
                                onToggleAppBlocked(app)
                            }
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
            color = ObsidianCanvas.copy(alpha = 0.97f)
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
                            color = PearlInk
                        )
                        Text(
                            text = "3-angle biometric refresh for accurate blocking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedLavenderInk
                        )
                    }
                    IconButton(
                        onClick = onCloseReEnrollFace,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close face re-enrollment",
                            tint = PearlInk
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
                    color = PearlInk
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavenderInk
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
                checkedTrackColor = checkedColor
            )
        )
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppInfo,
    strictBlockAllMode: Boolean,
    onToggle: () -> Unit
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

    val isChecked = if (strictBlockAllMode) app.isWhitelistedForStudy else app.isBlocked
    val statusText = if (strictBlockAllMode) {
        if (app.isWhitelistedForStudy) "Allowed for study" else "Blocked"
    } else {
        if (app.isBlocked) "Blocked during Focus" else app.category
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(18.dp),
        color = ElevatedIndigoCard.copy(alpha = 0.82f),
        border = BorderStroke(
            1.dp,
            if (!strictBlockAllMode && app.isBlocked) {
                CoralFocus.copy(alpha = 0.45f)
            } else if (strictBlockAllMode && app.isWhitelistedForStudy) {
                EmeraldShield.copy(alpha = 0.48f)
            } else {
                SoftIndigoBorder
            }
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
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        strictBlockAllMode && app.isWhitelistedForStudy -> EmeraldShield
                        !strictBlockAllMode && app.isBlocked -> CoralFocus
                        else -> MutedLavenderInk
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = isChecked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = if (strictBlockAllMode) EmeraldShield else CoralFocus
                )
            )
        }
    }
}
