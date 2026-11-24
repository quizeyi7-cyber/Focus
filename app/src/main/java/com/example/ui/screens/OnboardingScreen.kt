package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraFront
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.face.OwnerFaceProfile
import com.example.system.PermissionHelper
import com.example.system.RequiredPermissionType
import com.example.system.StrictPermissionStatus
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.FocusBrandBadge
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.FocusUiState

@Composable
fun OnboardingScreen(
    uiState: FocusUiState,
    onRefreshPermissions: () -> Unit,
    onNextStep: () -> Unit,
    onPrevStep: () -> Unit,
    onOwnerFaceEnrolled: (OwnerFaceProfile) -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current

    if (uiState.onboardingStep == 1) {
        BackHandler(enabled = true) { onPrevStep() }
    }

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

    val requestCamera = {
        PermissionHelper.markExternalNavigation()
        cameraLauncher.launch(Manifest.permission.CAMERA)
    }
    val requestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionHelper.markExternalNavigation()
            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val openUsage = {
        PermissionHelper.launchSafe(
            context,
            PermissionHelper.usageAccessIntent(context),
            Settings.ACTION_USAGE_ACCESS_SETTINGS
        )
    }
    val openOverlay = {
        PermissionHelper.launchSafe(
            context,
            PermissionHelper.overlaySettingsIntent(context),
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION
        )
    }
    val openAccessibility = {
        PermissionHelper.launchSafe(
            context,
            PermissionHelper.accessibilitySettingsIntent()
        )
    }
    val openAppInfo = {
        PermissionHelper.launchSafe(
            context,
            PermissionHelper.appInfoSettingsIntent(context)
        )
    }
    val openDnd = {
        PermissionHelper.launchSafe(
            context,
            PermissionHelper.dndPolicySettingsIntent()
        )
    }
    val openAdmin = {
        PermissionHelper.markExternalNavigation()
        try {
            adminLauncher.launch(PermissionHelper.deviceAdminIntent(context))
        } catch (_: Exception) {
        }
    }
    val openBattery = {
        PermissionHelper.launchSafe(
            context,
            PermissionHelper.batteryOptimizationIntent(context),
            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
        )
    }
    val openHomeLauncher = {
        PermissionHelper.markExternalNavigation()
        try {
            homeRoleLauncher.launch(PermissionHelper.requestDefaultHomeLauncherIntent(context))
        } catch (_: Exception) {
            PermissionHelper.launchSafe(context, PermissionHelper.homeSettingsIntent())
        }
    }

    FocusAtmosphereBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(14.dp))

                // Top Step Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (uiState.onboardingStep == 1) {
                            IconButton(
                                onClick = onPrevStep,
                                modifier = Modifier.testTag("onboarding_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to permissions",
                                    tint = palette.inkPrimary
                                )
                            }
                        } else {
                            FocusBrandBadge(size = 42.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Step ${uiState.onboardingStep + 1} of 2 • Strict Setup",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (uiState.permissions.allRequiredGranted) palette.emeraldContainer else palette.elevated,
                        border = BorderStroke(
                            1.dp,
                            if (uiState.permissions.allRequiredGranted) palette.emerald.copy(alpha = 0.55f) else palette.border
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.onboardingStep == 0) {
                        PermissionsSetupStep(
                            permissions = uiState.permissions,
                            onRequestCamera = requestCamera,
                            onRequestPostNotifications = requestNotifications,
                            onOpenUsageAccess = openUsage,
                            onOpenOverlay = openOverlay,
                            onOpenAccessibility = openAccessibility,
                            onOpenAppInfo = openAppInfo,
                            onOpenDndShield = openDnd,
                            onOpenDeviceAdmin = openAdmin,
                            onOpenBatteryUnrestricted = openBattery,
                            onSetDefaultHome = openHomeLauncher,
                            onGrantNextMissing = {
                                when (uiState.permissions.firstMissingRequired()) {
                                    RequiredPermissionType.CAMERA -> requestCamera()
                                    RequiredPermissionType.USAGE_ACCESS -> openUsage()
                                    RequiredPermissionType.OVERLAY -> openOverlay()
                                    RequiredPermissionType.ACCESSIBILITY -> openAccessibility()
                                    RequiredPermissionType.DND_POLICY -> openDnd()
                                    RequiredPermissionType.DEVICE_ADMIN -> openAdmin()
                                    RequiredPermissionType.BATTERY -> openBattery()
                                    RequiredPermissionType.POST_NOTIFICATIONS -> requestNotifications()
                                    null -> onNextStep()
                                }
                            },
                            onContinueToFaceScan = onNextStep
                        )
                    } else {
                        OwnerFaceEnrollmentStep(
                            cameraGranted = uiState.permissions.cameraGranted,
                            onRequestCamera = requestCamera,
                            onOwnerFaceEnrolled = onOwnerFaceEnrolled
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsSetupStep(
    permissions: StrictPermissionStatus,
    onRequestCamera: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenDndShield: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onOpenBatteryUnrestricted: () -> Unit,
    onSetDefaultHome: () -> Unit,
    onGrantNextMissing: () -> Unit,
    onContinueToFaceScan: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val progressAnim by animateFloatAsState(
        targetValue = permissions.coreGrantedCount.toFloat() / permissions.coreTotalCount.coerceAtLeast(1),
        label = "perm_progress"
    )
    val barColor by animateColorAsState(
        targetValue = if (permissions.allRequiredGranted) palette.emerald else palette.accent,
        label = "perm_bar_color"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Enable Required Shields",
                style = MaterialTheme.typography.headlineLarge,
                color = palette.inkPrimary
            )
            Text(
                text = "All required permissions below must be enabled before continuing so Focus can auto-close disallowed apps, prevent force-stop/uninstall, and keep phone calls safe.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )

            Spacer(modifier = Modifier.height(2.dp))

            LinearProgressIndicator(
                progress = { progressAnim },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = barColor,
                trackColor = palette.elevated
            )

            Spacer(modifier = Modifier.height(2.dp))

            PermissionSetupRow(
                icon = Icons.Rounded.CameraFront,
                title = "Camera (Owner Face Lock)",
                subtitle = "Enrolls your 3-angle face & blocks photos during unlock",
                granted = permissions.cameraGranted,
                requiredBadge = "Required",
                testTag = "perm_camera_card",
                onClick = onRequestCamera
            )

            PermissionSetupRow(
                icon = Icons.Rounded.QueryStats,
                title = "Usage Access & Auto-Close",
                subtitle = "Detects & auto-closes disallowed apps, Settings & Clear Data",
                granted = permissions.usageAccessGranted,
                requiredBadge = "Required",
                testTag = "perm_usage_card",
                onClick = onOpenUsageAccess
            )

            PermissionSetupRow(
                icon = Icons.Rounded.Layers,
                title = "Display Over Other Apps",
                subtitle = "Displays the smooth Focus Shield over blocked apps instantly",
                granted = permissions.overlayGranted,
                requiredBadge = "Required",
                testTag = "perm_overlay_card",
                onClick = onOpenOverlay
            )

            PermissionSetupRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Guard (Strict)",
                subtitle = "Auto-closes disallowed apps & blocks Force Stop, Recents & Shade",
                granted = permissions.accessibilityGranted,
                requiredBadge = "Required",
                testTag = "perm_accessibility_card",
                onClick = onOpenAccessibility
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.accessibilityGranted) {
                RestrictedSettingsGuideCard(onOpenAppInfo = onOpenAppInfo)
            }

            PermissionSetupRow(
                icon = Icons.Rounded.NotificationsPaused,
                title = "Call-Safe Do Not Disturb",
                subtitle = "Silences app notifications offline while always allowing phone calls",
                granted = permissions.dndPolicyGranted,
                requiredBadge = "Required",
                testTag = "perm_notification_card",
                onClick = onOpenDndShield
            )

            PermissionSetupRow(
                icon = Icons.Rounded.AdminPanelSettings,
                title = "Uninstall Protection (Admin)",
                subtitle = "Prevents uninstalling Focus during an active study session",
                granted = permissions.deviceAdminActive,
                requiredBadge = "Required",
                testTag = "perm_admin_card",
                onClick = onOpenDeviceAdmin
            )

            PermissionSetupRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Battery Protection (Active Only)",
                subtitle = "Active only during Focus sessions — 0% background drain when idle",
                granted = permissions.batteryUnrestricted,
                requiredBadge = "Required",
                testTag = "perm_battery_card",
                onClick = onOpenBatteryUnrestricted
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionSetupRow(
                    icon = Icons.Rounded.Security,
                    title = "Timer Status Notification",
                    subtitle = "Displays your live countdown & shield status in the status bar",
                    granted = permissions.postNotificationsGranted,
                    requiredBadge = "Required",
                    testTag = "perm_post_notif_card",
                    onClick = onRequestPostNotifications
                )
            }

            PermissionSetupRow(
                icon = Icons.Rounded.Home,
                title = "Default Home Launcher",
                subtitle = "Recommended • Turns Focus into your iOS-style Home screen & locks disallowed apps",
                granted = permissions.isDefaultHomeLauncher,
                requiredBadge = "Recommended",
                testTag = "perm_home_launcher_card",
                onClick = onSetDefaultHome
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Strict Mandatory Gate CTA: Cannot proceed to Face Scan until ALL required permissions are granted
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val allGranted = permissions.allRequiredGranted
            val missingLabel = when (permissions.firstMissingRequired()) {
                RequiredPermissionType.CAMERA -> "Grant Camera"
                RequiredPermissionType.USAGE_ACCESS -> "Enable Usage Access"
                RequiredPermissionType.OVERLAY -> "Enable Display Overlay"
                RequiredPermissionType.ACCESSIBILITY -> "Enable Accessibility Guard"
                RequiredPermissionType.DND_POLICY -> "Enable Call-Safe DND"
                RequiredPermissionType.DEVICE_ADMIN -> "Enable Uninstall Protection"
                RequiredPermissionType.BATTERY -> "Enable Battery Protection"
                RequiredPermissionType.POST_NOTIFICATIONS -> "Allow Notifications"
                null -> "Continue to Face Scan"
            }

            FocusGradientButton(
                text = if (allGranted) {
                    "Continue to Face Scan"
                } else {
                    "$missingLabel (${permissions.remainingRequiredCount} left)"
                },
                onClick = {
                    if (allGranted) onContinueToFaceScan() else onGrantNextMissing()
                },
                accentGradient = if (allGranted) {
                    listOf(palette.emerald, palette.accent)
                } else {
                    listOf(palette.accent, palette.accentDeep)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_continue_button"),
                leadingIcon = {
                    Icon(
                        imageVector = if (allGranted) {
                            Icons.AutoMirrored.Rounded.ArrowForward
                        } else {
                            Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
            if (!allGranted) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "All ${permissions.coreTotalCount} required permissions must be enabled before continuing",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.coral,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun RestrictedSettingsGuideCard(
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.goldContainer.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = palette.gold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Android 13+ Restricted Setting?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
            }
            Text(
                text = "If Accessibility is grayed out, tap Open App Info below, tap the top-right ⋮ menu, and select \"Allow restricted settings\".",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenAppInfo)
                    .testTag("open_app_info_restricted_guide"),
                shape = RoundedCornerShape(12.dp),
                color = palette.gold.copy(alpha = 0.20f),
                border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.50f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = palette.gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open App Info",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun OwnerFaceEnrollmentStep(
    cameraGranted: Boolean,
    onRequestCamera: () -> Unit,
    onOwnerFaceEnrolled: (OwnerFaceProfile) -> Unit
) {
    val palette = LocalFocusPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Enroll Owner Face",
            style = MaterialTheme.typography.headlineLarge,
            color = palette.inkPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Quick 3-angle scan stored 100% offline so YOU cannot stop an active session early. Only another live person + a 6-digit code can unlock.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (cameraGranted) {
            FaceScannerView(
                mode = FaceScanMode.ENROLL_OWNER,
                ownerProfile = null,
                onOwnerEnrolled = onOwnerFaceEnrolled
            )
        } else {
            GlassObsidianCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraFront,
                        contentDescription = null,
                        tint = palette.coral,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Camera permission is required to enroll your multi-angle Owner Face.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    FocusGradientButton(
                        text = "Allow Camera",
                        onClick = onRequestCamera,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_camera_step2_button")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        GlassObsidianCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = palette.emerald,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "100% Offline Biometric Vault — zero internet permissions, zero cloud uploads, and camera stays completely off until you scan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionSetupRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    testTag: String,
    requiredBadge: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (granted) {
            palette.emeraldContainer.copy(alpha = if (palette.isLight) 0.85f else 0.45f)
        } else {
            palette.surface.copy(alpha = 0.92f)
        },
        border = BorderStroke(
            1.dp,
            if (granted) palette.emerald.copy(alpha = 0.50f) else palette.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (granted) palette.emerald.copy(alpha = 0.18f) else palette.accent.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.Check else icon,
                    contentDescription = null,
                    tint = if (granted) palette.emerald else palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    if (requiredBadge != null && !granted) {
                        Text(
                            text = requiredBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (requiredBadge == "Required") palette.coral else palette.accent
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (granted) palette.emerald.copy(alpha = 0.18f) else palette.accent.copy(alpha = 0.20f)
            ) {
                Text(
                    text = if (granted) "Active" else "Enable",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (granted) palette.emerald else palette.inkPrimary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
