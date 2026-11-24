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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.AppStatusFilter
import com.example.viewmodel.FocusUiState

private val APP_CATEGORIES = listOf("All", "Study", "Social", "Video", "Games", "Browser", "Apps")

/**
 * Clean, Focused App Shield Screen (Zero duplicate Settings cards!):
 * Dedicated strictly to managing which applications are Allowed vs. Blocked during Focus Mode.
 * System-level settings (Default Home Launcher, Anti-Tamper Lock, Call-Safe DND, Face Auth,
 * Permissions, and Themes/Customization) live exclusively in the Settings tab.
 */
@Composable
fun BlockedAppsScreen(
    uiState: FocusUiState,
    onToggleAppAllowed: (InstalledAppInfo) -> Unit,
    onSetCategoryAllowed: (String, Boolean) -> Unit,
    onBlockAllApps: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onStatusFilterChange: (AppStatusFilter) -> Unit,
    onOpenSettingsTab: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current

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
            // Header + Quick Link to Settings
            item(key = "shield_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "App Shield",
                            style = MaterialTheme.typography.headlineLarge,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = if (uiState.allowedAppsCount == 0) {
                                "All ${uiState.installedApps.size} apps blocked by default • Turn ON any app to allow it"
                            } else {
                                "${uiState.blockedAppsCount} blocked • ${uiState.allowedAppsCount} manually allowed • Calls always allowed"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .iosSpringClick(onClick = onOpenSettingsTab)
                            .testTag("shield_open_settings_chip"),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Protection Settings",
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Guard Rules",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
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
                    val onToggle = remember(app.packageName, app.isAllowed) {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleAppAllowed(app)
                        }
                    }
                    InstalledAppAllowRow(
                        app = app,
                        onToggleAllowed = onToggle
                    )
                }
            }
        }
    }
}

private val RowOuterShape = RoundedCornerShape(18.dp)
private val IconSquircleShape = RoundedCornerShape(11.dp)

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

/**
 * Hardware-optimized Allow-Only App Row:
 * - Reuses shared shapes, border strokes, and switch colors so fast scrolling on low-RAM or
 *   older GPUs does zero per-frame object churn.
 */
@Composable
private fun InstalledAppAllowRow(
    app: InstalledAppInfo,
    onToggleAllowed: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val cachedInitial = remember(app.packageName) { AppIconCache.getCached(app.packageName) }
    val iconBitmap: ImageBitmap? by produceState(
        initialValue = cachedInitial,
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    val containerColor = remember(app.isAllowed, palette) {
        if (app.isAllowed) {
            palette.emeraldContainer.copy(alpha = if (palette.isLight) 0.72f else 0.45f)
        } else {
            palette.surface.copy(alpha = if (palette.isLight) 0.92f else 0.88f)
        }
    }
    val borderStroke = remember(app.isAllowed, palette) {
        BorderStroke(
            1.dp,
            if (app.isAllowed) palette.emerald.copy(alpha = 0.55f) else palette.border
        )
    }
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = palette.emerald,
        uncheckedThumbColor = palette.inkSecondary,
        uncheckedTrackColor = palette.elevated,
        uncheckedBorderColor = palette.border
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowOuterShape)
            .clickable(onClick = onToggleAllowed)
            .testTag("app_row_${app.packageName}"),
        shape = RowOuterShape,
        color = containerColor,
        border = borderStroke
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bmp = iconBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "${app.label} icon",
                    modifier = Modifier
                        .size(40.dp)
                        .clip(IconSquircleShape)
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
                colors = switchColors
            )
        }
    }
}
