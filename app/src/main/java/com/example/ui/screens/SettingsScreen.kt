package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraFront
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.sp
import com.example.face.OwnerFaceProfile
import com.example.system.FocusDpcController
import com.example.system.PermissionHelper
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.FocusAppTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import com.example.ui.theme.paletteForTheme
import com.example.viewmodel.FocusUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: FocusUiState,
    onSelectTheme: (FocusAppTheme) -> Unit,
    onSetLockInsideFocusApp: (Boolean) -> Unit,
    onSetSuppressNotifications: (Boolean) -> Unit,
    onRefreshPermissions: () -> Unit,
    onOpenReEnrollFace: () -> Unit,
    onCloseReEnrollFace: () -> Unit,
    onOwnerFaceReEnrolled: (OwnerFaceProfile) -> Unit,
    onActivateDeviceOwnerViaShizuku: () -> Unit = {},
    onRemoveDeviceOwnerDpc: (Boolean) -> Unit = {},
    onClearDpcStatusMessage: () -> Unit = {}
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showShizukuStepsGuide by rememberSaveable { mutableStateOf(false) }
    var showRemoveDpcDialog by remember { mutableStateOf(false) }
    var copiedCommandToast by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val adminLauncher = rememberLauncherForActivityResult(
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
                        text = "Themes, Shizuku Device Owner (DPC), Face Vault & Shield Health",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }

            // 1. Device Owner (DPC) OS-Level App Blocker & 1-Tap Shizuku Manager Card
            item(key = "settings_device_owner_dpc_card") {
                val isDpcActive = uiState.permissions.isDeviceOwnerActive
                val isShizukuRunning = uiState.permissions.isShizukuRunning
                val isShizukuInstalled = uiState.permissions.isShizukuInstalled

                GlassObsidianCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_dpc_shizuku_card"),
                    cornerRadius = 24.dp,
                    accentBorderColor = if (isDpcActive) palette.emerald else palette.accent
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isDpcActive) palette.emerald.copy(alpha = 0.20f)
                                            else palette.accent.copy(alpha = 0.18f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isDpcActive) Icons.Rounded.VerifiedUser else Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = if (isDpcActive) palette.emerald else palette.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Device Owner (DPC) System Lock",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = if (isDpcActive) {
                                            "OS-Level App Suspension Active • Maximum Protection"
                                        } else {
                                            "Optional • Suspends disallowed apps at Android OS level without factory reset"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDpcActive) palette.emerald else palette.inkSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDpcActive) palette.emeraldContainer else palette.elevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isDpcActive) palette.emerald.copy(alpha = 0.6f) else palette.border
                                )
                            ) {
                                Text(
                                    text = if (isDpcActive) "DPC ACTIVE" else "OPTIONAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDpcActive) palette.emerald else palette.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Live Status Chips: Shizuku + Device Admin + Device Owner
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isShizukuRunning) palette.emeraldContainer.copy(alpha = 0.78f) else palette.elevated
                            ) {
                                Text(
                                    text = when {
                                        isShizukuRunning && uiState.permissions.isShizukuPermissionGranted ->
                                            "Shizuku: Connected & Authorized"
                                        isShizukuRunning -> "Shizuku: Running (Tap to Authorize)"
                                        isShizukuInstalled -> "Shizuku: Installed (Start Service)"
                                        else -> "Shizuku: Not Installed"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isShizukuRunning) palette.emerald else palette.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDpcActive) palette.emeraldContainer.copy(alpha = 0.78f) else palette.elevated
                            ) {
                                Text(
                                    text = if (isDpcActive) "OS App Suspension: Ready" else "Standard Shield: Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDpcActive) palette.emerald else palette.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // Status / Feedback Banner from Shizuku Activation or DPC Removal
                        AnimatedVisibility(
                            visible = !uiState.dpcStatusMessage.isNullOrBlank(),
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (uiState.dpcStatusSuccess) {
                                    palette.emeraldContainer.copy(alpha = 0.85f)
                                } else {
                                    palette.coralContainer.copy(alpha = 0.85f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.dpcStatusSuccess) palette.emerald else palette.coral
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (uiState.dpcStatusSuccess) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.Info
                                        },
                                        contentDescription = null,
                                        tint = if (uiState.dpcStatusSuccess) palette.emerald else palette.coral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = uiState.dpcStatusMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onClearDpcStatusMessage,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss message",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Primary Action Buttons: 1-Tap Activate via Shizuku OR 1-Tap Remove Device Owner (DPC)
                        if (!isDpcActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FocusGradientButton(
                                    text = if (uiState.isActivatingDpc) {
                                        "Activating..."
                                    } else {
                                        "Activate with Shizuku"
                                    },
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onActivateDeviceOwnerViaShizuku()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("activate_dpc_shizuku_button"),
                                    accentGradient = listOf(palette.accent, palette.accentDeep),
                                    leadingIcon = {
                                        if (uiState.isActivatingDpc) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Bolt,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                )

                                if (isShizukuInstalled && !isShizukuRunning) {
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                PermissionHelper.launchAppPackage(
                                                    context,
                                                    FocusDpcController.SHIZUKU_PACKAGE_NAME
                                                )
                                            }
                                            .testTag("open_shizuku_app_button"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = palette.elevated,
                                        border = BorderStroke(1.dp, palette.border)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.OpenInNew,
                                                contentDescription = "Open Shizuku",
                                                tint = palette.accent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Shizuku",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.inkPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Device Owner is ACTIVE: Show 1-Tap Remove Device Owner (DPC) button
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .iosSpringClick { showRemoveDpcDialog = true }
                                    .testTag("remove_dpc_device_owner_button"),
                                shape = RoundedCornerShape(16.dp),
                                color = palette.coralContainer.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = palette.coral,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Remove Device Owner",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                }
                            }
                        }

                        // Expandable Easy Setup Guide (No Factory Reset Required) + Copy Command
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showShizukuStepsGuide = !showShizukuStepsGuide }
                                .testTag("toggle_shizuku_guide_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = palette.elevated.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Setup & Removal Guide",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (showShizukuStepsGuide) {
                                            Icons.Rounded.ExpandLess
                                        } else {
                                            Icons.Rounded.ExpandMore
                                        },
                                        contentDescription = null,
                                        tint = palette.inkSecondary
                                    )
                                }

                                AnimatedVisibility(visible = showShizukuStepsGuide) {
                                    Column(
                                        modifier = Modifier.padding(top = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "1. Open the Shizuku app and start it using Wireless Debugging (no PC needed).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                        Text(
                                            text = "2. If Android shows an 'accounts on device' warning, temporarily sign out of Google/OEM accounts in Android Settings → Accounts, tap '1-Tap Activate with Shizuku' above, and immediately sign back into your accounts.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                        Text(
                                            text = "3. While Device Owner is active, Focus suspends disallowed apps at the Android system level during Focus sessions and automatically unsuspends them when Focus ends.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                        Text(
                                            text = "4. To remove Device Owner or uninstall Focus later, simply tap 'Remove Device Owner (DPC)' here anytime while Focus is off.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.emerald,
                                            fontWeight = FontWeight.Medium
                                        )

                                        val adbCmd = remember(context) {
                                            FocusDpcController.getAdbActivateCommand(context)
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(
                                                        ClipData.newPlainText("Focus DPC Command", adbCmd)
                                                    )
                                                    copiedCommandToast = true
                                                }
                                                .testTag("copy_dpc_adb_command_button"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.surface,
                                            border = BorderStroke(1.dp, palette.border)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = adbCmd,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 11.sp,
                                                    color = palette.inkPrimary,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Icon(
                                                    imageVector = if (copiedCommandToast) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy ADB Command",
                                                    tint = if (copiedCommandToast) palette.emerald else palette.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Theme Studio (5 Curated Themes with Instant Live Switching)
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
                                        text = "Silences app alerts while keeping calls allowed & turns OFF when Focus ends",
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

            item(key = "settings_perm_camera", contentType = "permission_row") {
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
            }

            item(key = "settings_perm_usage", contentType = "permission_row") {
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
            }

            item(key = "settings_perm_overlay", contentType = "permission_row") {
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
            }

            item(key = "settings_perm_accessibility", contentType = "permission_row") {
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
                    subtitle = "Silences app notifications while keeping calls",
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
                    title = if (uiState.permissions.isDeviceOwnerActive) {
                        "Device Admin & Device Owner (DPC)"
                    } else {
                        "Device Admin"
                    },
                    subtitle = if (uiState.permissions.isDeviceOwnerActive) {
                        "OS-level app suspension & uninstall protection active"
                    } else {
                        "Prevents uninstalling Focus during sessions"
                    },
                    granted = uiState.permissions.deviceAdminActive || uiState.permissions.isDeviceOwnerActive,
                    testTag = "settings_perm_admin",
                    onClick = {
                        if (uiState.permissions.isDeviceOwnerActive) {
                            showRemoveDpcDialog = true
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

    // Confirm Remove Device Owner (DPC) Dialog
    if (showRemoveDpcDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDpcDialog = false },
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
                    text = "Remove Device Owner (DPC)?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "• Immediately unsuspends all apps and removes OS-level Device Owner restrictions.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Choose 'Remove DPC Only' to keep standard Focus Device Admin, or 'Remove DPC & Admin' if you want to uninstall Focus.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusGradientButton(
                        text = "Remove DPC Only (Keep Focus Admin)",
                        onClick = {
                            showRemoveDpcDialog = false
                            onRemoveDeviceOwnerDpc(false)
                        },
                        accentGradient = listOf(palette.accent, palette.accentDeep)
                    )
                    FocusGradientButton(
                        text = "Remove DPC & Admin (For Uninstall)",
                        onClick = {
                            showRemoveDpcDialog = false
                            onRemoveDeviceOwnerDpc(true)
                        },
                        accentGradient = listOf(palette.coral, palette.accentDeep)
                    )
                    TextButton(
                        onClick = { showRemoveDpcDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Cancel", color = palette.inkSecondary)
                    }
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
