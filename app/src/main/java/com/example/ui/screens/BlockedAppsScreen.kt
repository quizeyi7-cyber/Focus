package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.data.InstalledAppInfo
import com.example.system.PermissionHelper
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.MutedLavenderInk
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
    onSetSuppressNotifications: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onOpenReEnrollFace: () -> Unit,
    onCloseReEnrollFace: () -> Unit,
    onOwnerFaceReEnrolled: (FloatArray) -> Unit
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "App Blocker & Shield",
                style = MaterialTheme.typography.headlineLarge,
                color = PearlInk
            )
            Text(
                text = if (uiState.strictBlockAllMode) {
                    "Strict Whitelist active — all non-study apps blocked"
                } else {
                    "${uiState.blockedAppsCount} disallowed apps selected"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavenderInk
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Strict Shield Controls Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = DeepIndigoSurface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, SoftIndigoBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = CoralFocus,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Block All Except Study Apps",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PearlInk
                                )
                                Text(
                                    text = "Whitelist mode for maximum exam strictness",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedLavenderInk
                                )
                            }
                        }
                        Switch(
                            checked = uiState.strictBlockAllMode,
                            onCheckedChange = onSetStrictBlockAllMode,
                            modifier = Modifier.testTag("strict_block_all_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CoralFocus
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
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = RoyalViolet,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Silence Distracting Notifications",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PearlInk
                                )
                                Text(
                                    text = "Auto-suppresses alerts & enables Priority DND",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedLavenderInk
                                )
                            }
                        }
                        Switch(
                            checked = uiState.suppressNotifications,
                            onCheckedChange = onSetSuppressNotifications,
                            modifier = Modifier.testTag("suppress_notifications_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = RoyalViolet
                            )
                        )
                    }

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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FaceRetouchingNatural,
                                    contentDescription = null,
                                    tint = RoyalViolet,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Update Face",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PearlInk,
                                    maxLines = 1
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
                                        PermissionHelper.batteryOptimizationIntent(context)
                                    )
                                }
                                .testTag("battery_unrestricted_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedIndigoCard,
                            border = BorderStroke(
                                1.dp,
                                if (uiState.permissions.batteryUnrestricted) {
                                    EmeraldShield.copy(alpha = 0.45f)
                                } else {
                                    SoftIndigoBorder
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = if (uiState.permissions.batteryUnrestricted) EmeraldShield else MutedLavenderInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.permissions.batteryUnrestricted) "Always On" else "Keep Alive",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PearlInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search installed apps
            OutlinedTextField(
                value = uiState.appSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search installed apps...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MutedLavenderInk
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RoyalViolet,
                    unfocusedBorderColor = SoftIndigoBorder,
                    focusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.6f),
                    unfocusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.45f),
                    focusedTextColor = PearlInk,
                    unfocusedTextColor = PearlInk
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apps_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category Filter Chips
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
                            color = if (selected) Color.White else MutedLavenderInk,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (!uiState.strictBlockAllMode && uiState.selectedAppCategory != "All" && filteredApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                val allBlockedInCat = filteredApps.all { it.isBlocked }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onToggleCategoryBlocked(uiState.selectedAppCategory, !allBlockedInCat)
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = CoralContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, CoralFocus.copy(alpha = 0.4f))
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (uiState.isLoadingApps) {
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
                    items(filteredApps, key = { it.packageName }) { app ->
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
    }

    // Re-enroll Owner Face Full-Screen Dialog (only accessible when not in active Focus)
    if (uiState.isReEnrollFaceOpen) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xF50A0917)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Update Owner Face",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PearlInk
                    )
                    IconButton(onClick = onCloseReEnrollFace) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close face re-enrollment",
                            tint = PearlInk
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                FaceScannerView(
                    mode = FaceScanMode.ENROLL_OWNER,
                    ownerSignature = null,
                    onOwnerEnrolled = onOwnerFaceReEnrolled
                )
            }
        }
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppInfo,
    strictBlockAllMode: Boolean,
    onToggle: () -> Unit
) {
    val iconBitmap = remember(app.packageName) {
        try {
            app.icon?.toBitmap(96, 96)?.asImageBitmap()
        } catch (_: Exception) {
            null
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
        color = ElevatedIndigoCard.copy(alpha = 0.78f),
        border = BorderStroke(
            1.dp,
            if (!strictBlockAllMode && app.isBlocked) {
                CoralFocus.copy(alpha = 0.42f)
            } else if (strictBlockAllMode && app.isWhitelistedForStudy) {
                EmeraldShield.copy(alpha = 0.45f)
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
                    bitmap = iconBitmap,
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
                        imageVector = Icons.Default.Apps,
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
                    }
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
