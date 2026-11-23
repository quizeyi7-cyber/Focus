package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.system.PermissionHelper
import com.example.system.StrictPermissionStatus
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.FocusBrandBadge
import com.example.ui.components.FocusGradientButton
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder
import com.example.viewmodel.FocusUiState

@Composable
fun OnboardingScreen(
    uiState: FocusUiState,
    onRefreshPermissions: () -> Unit,
    onNextStep: () -> Unit,
    onPrevStep: () -> Unit,
    onOwnerFaceEnrolled: (FloatArray) -> Unit
) {
    val context = LocalContext.current

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val adminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { onRefreshPermissions() }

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
                    .widthIn(max = 580.dp)
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(14.dp))

                // Top Step Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.onboardingStep == 1) {
                            IconButton(
                                onClick = onPrevStep,
                                modifier = Modifier.testTag("onboarding_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to permissions",
                                    tint = PearlInk
                                )
                            }
                        } else {
                            FocusBrandBadge(size = 42.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Column {
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.titleLarge,
                                color = PearlInk
                            )
                            Text(
                                text = "Step ${uiState.onboardingStep + 1} of 2 • Strict Setup",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedLavenderInk
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ElevatedIndigoCard,
                        border = BorderStroke(1.dp, SoftIndigoBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = if (uiState.permissions.isFullyProtected) EmeraldShield else RoyalViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PearlInk
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    targetState = uiState.onboardingStep,
                    label = "onboarding_step",
                    modifier = Modifier.weight(1f)
                ) { step ->
                    if (step == 0) {
                        PermissionsSetupStep(
                            permissions = uiState.permissions,
                            onRequestCamera = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                            onRequestPostNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenUsageAccess = {
                                PermissionHelper.launchSafe(
                                    context,
                                    PermissionHelper.usageAccessIntent(context),
                                    Settings.ACTION_USAGE_ACCESS_SETTINGS
                                )
                            },
                            onOpenOverlay = {
                                PermissionHelper.launchSafe(
                                    context,
                                    PermissionHelper.overlaySettingsIntent(context),
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                                )
                            },
                            onOpenAccessibility = {
                                PermissionHelper.launchSafe(
                                    context,
                                    PermissionHelper.accessibilitySettingsIntent()
                                )
                            },
                            onOpenNotificationShield = {
                                PermissionHelper.launchSafe(
                                    context,
                                    PermissionHelper.notificationListenerSettingsIntent()
                                )
                            },
                            onOpenDeviceAdmin = {
                                try {
                                    adminLauncher.launch(PermissionHelper.deviceAdminIntent(context))
                                } catch (_: Exception) {
                                }
                            },
                            onContinueToFaceScan = onNextStep
                        )
                    } else {
                        OwnerFaceEnrollmentStep(
                            cameraGranted = uiState.permissions.cameraGranted,
                            onRequestCamera = { cameraLauncher.launch(Manifest.permission.CAMERA) },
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
    onOpenNotificationShield: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onContinueToFaceScan: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Lock Out Distractions",
                style = MaterialTheme.typography.headlineLarge,
                color = PearlInk
            )
            Text(
                text = "Enable strict Android shields so disallowed apps, notifications, uninstall, and clear-data cannot break your focus.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedLavenderInk
            )

            Spacer(modifier = Modifier.height(4.dp))

            LinearProgressIndicator(
                progress = { permissions.coreGrantedCount.toFloat() / permissions.coreTotalCount },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (permissions.isFullyProtected) EmeraldShield else RoyalViolet,
                trackColor = ElevatedIndigoCard
            )

            Spacer(modifier = Modifier.height(6.dp))

            PermissionSetupRow(
                icon = Icons.Default.CameraFront,
                title = "Camera (Owner Face Lock)",
                subtitle = "Required to enroll your face and prevent self-unlock",
                granted = permissions.cameraGranted,
                requiredBadge = "Required",
                testTag = "perm_camera_card",
                onClick = onRequestCamera
            )

            PermissionSetupRow(
                icon = Icons.Default.QueryStats,
                title = "Usage Access",
                subtitle = "Detects foreground apps across all Android versions",
                granted = permissions.usageAccessGranted,
                testTag = "perm_usage_card",
                onClick = onOpenUsageAccess
            )

            PermissionSetupRow(
                icon = Icons.Default.Layers,
                title = "Display Over Other Apps",
                subtitle = "Instantly shows Focus Shield over blocked apps",
                granted = permissions.overlayGranted,
                testTag = "perm_overlay_card",
                onClick = onOpenOverlay
            )

            PermissionSetupRow(
                icon = Icons.Default.AccessibilityNew,
                title = "Accessibility Guard",
                subtitle = "Blocks apps, Clear Data, Force Stop & Uninstall attempts",
                granted = permissions.accessibilityGranted,
                testTag = "perm_accessibility_card",
                onClick = onOpenAccessibility
            )

            PermissionSetupRow(
                icon = Icons.Default.NotificationsOff,
                title = "Notification Shield",
                subtitle = "Silences distracting app notifications while studying",
                granted = permissions.notificationShieldGranted || permissions.dndPolicyGranted,
                testTag = "perm_notification_card",
                onClick = onOpenNotificationShield
            )

            PermissionSetupRow(
                icon = Icons.Default.AdminPanelSettings,
                title = "Uninstall Protection (Device Admin)",
                subtitle = "Prevents uninstalling Focus during an active session",
                granted = permissions.deviceAdminActive,
                testTag = "perm_admin_card",
                onClick = onOpenDeviceAdmin
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.postNotificationsGranted) {
                PermissionSetupRow(
                    icon = Icons.Default.Shield,
                    title = "Timer Status Notification",
                    subtitle = "Shows your live Pomodoro countdown in the status bar",
                    granted = false,
                    testTag = "perm_post_notif_card",
                    onClick = onRequestPostNotifications
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FocusGradientButton(
                text = if (permissions.cameraGranted) {
                    "Continue to Face Scan"
                } else {
                    "Grant Camera to Continue"
                },
                onClick = {
                    if (permissions.cameraGranted) onContinueToFaceScan() else onRequestCamera()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_continue_button"),
                leadingIcon = {
                    Icon(
                        imageVector = if (permissions.cameraGranted) {
                            Icons.AutoMirrored.Filled.ArrowForward
                        } else {
                            Icons.Default.CameraFront
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
            if (!permissions.isFullyProtected && permissions.cameraGranted) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tip: Enable all 6 shields for unbreakable app & uninstall lock",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedLavenderInk,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun OwnerFaceEnrollmentStep(
    cameraGranted: Boolean,
    onRequestCamera: () -> Unit,
    onOwnerFaceEnrolled: (FloatArray) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Enroll Owner Face",
            style = MaterialTheme.typography.headlineLarge,
            color = PearlInk,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Your face is saved privately on-device to prevent YOU from stopping an active Focus session early. Only another person's face + a 6-digit code can unlock early.",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedLavenderInk,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        if (cameraGranted) {
            FaceScannerView(
                mode = FaceScanMode.ENROLL_OWNER,
                ownerSignature = null,
                onOwnerEnrolled = onOwnerFaceEnrolled
            )
        } else {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ElevatedIndigoCard,
                border = BorderStroke(1.dp, SoftIndigoBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraFront,
                        contentDescription = null,
                        tint = CoralFocus,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Camera permission is required to enroll your Owner Face.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PearlInk,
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

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ElevatedIndigoCard.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, SoftIndigoBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = EmeraldShield,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "100% On-Device Biometric Signature — zero cloud uploads, works completely offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavenderInk
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (granted) EmeraldContainer.copy(alpha = 0.45f) else ElevatedIndigoCard.copy(alpha = 0.85f),
        border = BorderStroke(
            1.dp,
            if (granted) EmeraldShield.copy(alpha = 0.4f) else SoftIndigoBorder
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
                        if (granted) EmeraldShield.copy(alpha = 0.18f) else RoyalViolet.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (granted) Icons.Default.Check else icon,
                    contentDescription = null,
                    tint = if (granted) EmeraldShield else RoyalViolet,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PearlInk
                    )
                    if (requiredBadge != null && !granted) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = requiredBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = CoralFocus
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavenderInk
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (granted) EmeraldShield.copy(alpha = 0.18f) else RoyalViolet.copy(alpha = 0.22f)
            ) {
                Text(
                    text = if (granted) "Active" else "Enable",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (granted) EmeraldShield else PearlInk,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
