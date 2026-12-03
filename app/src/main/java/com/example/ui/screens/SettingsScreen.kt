package com.example.ui.screens

import android.Manifest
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.ui.unit.sp
import com.example.system.PermissionHelper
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
    onSetSuppressNotifications: (Boolean) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit = {},
    onStepPomodoroWork: (Int) -> Unit = {},
    onStepPomodoroBreak: (Int) -> Unit = {},
    onApplyPomodoroPreset: (Int, Int) -> Unit = { _, _ -> },
    onRefreshPermissions: () -> Unit,
    onDeactivateDeviceAdmin: () -> Unit = {}
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showDeactivateAdminDialog by remember { mutableStateOf(false) }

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
        val isMediumScreen = maxWidth in 360.dp..599.dp
        val isLargeScreen = maxWidth >= 600.dp
        val horizontalPad = when {
            isCompactScreen -> 10.dp
            isLargeScreen -> 24.dp
            else -> 16.dp
        }
        val cardInnerPad = when {
            isCompactScreen -> 12.dp
            isLargeScreen -> 20.dp
            else -> 16.dp
        }
        val themeCardWidth = when {
            isCompactScreen -> 120.dp
            isLargeScreen -> 148.dp
            else -> 132.dp
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLargeScreen) 760.dp else 620.dp)
                .padding(horizontal = horizontalPad),
            verticalArrangement = Arrangement.spacedBy(if (isCompactScreen) 10.dp else 14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
        ) {
            // Header
            item(key = "settings_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Themes, Focus Rules & Permissions",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    if (uiState.permissions.allRequiredGranted) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.emeraldContainer.copy(alpha = 0.72f))
                                .border(1.dp, palette.emerald.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = palette.emerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "All Shields Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.emerald,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 1. Theme Studio (5 Curated Themes with Instant Live Switching)
            item(key = "theme_studio_card") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = if (isCompactScreen) 20.dp else 24.dp
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = cardInnerPad),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = cardInnerPad),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCompactScreen) 34.dp else 38.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(if (isCompactScreen) 18.dp else 20.dp)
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
                            contentPadding = PaddingValues(horizontal = cardInnerPad),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(FocusAppTheme.entries) { themeOption ->
                                ThemePreviewSwatchCard(
                                    theme = themeOption,
                                    selected = themeOption == uiState.selectedTheme,
                                    cardWidth = themeCardWidth,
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

            // 2. Focus & Shield Rules Controls
            item(key = "settings_security_controls") {
                GlassObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = if (isCompactScreen) 20.dp else 22.dp
                ) {
                    Column(
                        modifier = Modifier.padding(cardInnerPad),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactScreen) 12.dp else 14.dp)
                    ) {
                        Text(
                            text = "FOCUS & SHIELD RULES",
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
                                Box(
                                    modifier = Modifier
                                        .size(if (isCompactScreen) 32.dp else 36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsPaused,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(if (isCompactScreen) 18.dp else 20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(if (isCompactScreen) 10.dp else 12.dp))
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

                        // Pomodoro Intervals Toggle + Interactive Customizer
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.elevated.copy(alpha = 0.78f))
                                .border(
                                    width = 1.dp,
                                    color = if (uiState.pomodoroEnabled) palette.gold.copy(alpha = 0.45f) else palette.border,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(
                                    horizontal = if (isCompactScreen) 11.dp else 14.dp,
                                    vertical = 12.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val activePresetLabel = remember(
                                uiState.pomodoroWorkMinutes,
                                uiState.pomodoroBreakMinutes
                            ) {
                                when (uiState.pomodoroWorkMinutes to uiState.pomodoroBreakMinutes) {
                                    25 to 5 -> "Classic"
                                    45 to 10 -> "Deep Work"
                                    50 to 10 -> "Academic"
                                    60 to 15 -> "Marathon"
                                    else -> "Custom"
                                }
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
                                    Box(
                                        modifier = Modifier
                                            .size(if (isCompactScreen) 32.dp else 36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (uiState.pomodoroEnabled) palette.gold.copy(alpha = 0.2f)
                                                else palette.surface.copy(alpha = 0.85f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = if (uiState.pomodoroEnabled) palette.gold else palette.inkSecondary,
                                            modifier = Modifier.size(if (isCompactScreen) 18.dp else 20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(if (isCompactScreen) 10.dp else 12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Pomodoro Intervals",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (uiState.pomodoroEnabled) palette.gold.copy(alpha = 0.18f)
                                                        else palette.surface.copy(alpha = 0.85f)
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = activePresetLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (uiState.pomodoroEnabled) palette.gold else palette.inkSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (uiState.pomodoroEnabled) {
                                                "${uiState.pomodoroWorkMinutes}m focus • ${uiState.pomodoroBreakMinutes}m rest rhythm active"
                                            } else {
                                                "Tap any preset below or toggle on (${uiState.pomodoroWorkMinutes}m / ${uiState.pomodoroBreakMinutes}m)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (uiState.pomodoroEnabled) palette.gold else palette.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

                            // Symmetric 2x2 Equal-Width Grid for the 4 Pomodoro Presets (Always accessible for 1-tap selection)
                            val presetRows = remember {
                                listOf(
                                    listOf(Triple(25, 5, "Classic"), Triple(45, 10, "Deep Work")),
                                    listOf(Triple(50, 10, "Academic"), Triple(60, 15, "Marathon"))
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                presetRows.forEach { rowPresets ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowPresets.forEach { (workMin, breakMin, presetTitle) ->
                                            val isMatchingInterval =
                                                uiState.pomodoroWorkMinutes == workMin &&
                                                    uiState.pomodoroBreakMinutes == breakMin
                                            val isSelected = uiState.pomodoroEnabled && isMatchingInterval
                                            val chipShape = RoundedCornerShape(12.dp)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(chipShape)
                                                    .background(
                                                        when {
                                                            isSelected -> palette.gold.copy(alpha = 0.22f)
                                                            isMatchingInterval -> palette.gold.copy(alpha = 0.1f)
                                                            else -> palette.surface.copy(alpha = 0.9f)
                                                        }
                                                    )
                                                    .border(
                                                        width = if (isSelected) 1.5.dp else 1.dp,
                                                        color = when {
                                                            isSelected -> palette.gold
                                                            isMatchingInterval -> palette.gold.copy(alpha = 0.45f)
                                                            else -> palette.border.copy(alpha = 0.7f)
                                                        },
                                                        shape = chipShape
                                                    )
                                                    .iosSpringClick {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onApplyPomodoroPreset(workMin, breakMin)
                                                    }
                                                    .padding(
                                                        horizontal = if (isCompactScreen) 9.dp else 12.dp,
                                                        vertical = 7.dp
                                                    )
                                                    .testTag("pomodoro_preset_${workMin}_${breakMin}"),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = presetTitle,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (isSelected) palette.gold else palette.inkSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${workMin}m / ${breakMin}m",
                                                            fontFamily = JetBrainsMonoFamily,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isSelected) palette.gold else palette.inkPrimary,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.CheckCircle,
                                                            contentDescription = "Selected preset",
                                                            tint = palette.gold,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = uiState.pomodoroEnabled,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                if (isLargeScreen) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            PomodoroIntervalStepperRow(
                                                label = "Focus Cycle",
                                                minutes = uiState.pomodoroWorkMinutes,
                                                minAllowed = 5,
                                                maxAllowed = 120,
                                                accentColor = palette.emerald,
                                                minusTag = "pomodoro_work_minus",
                                                plusTag = "pomodoro_work_plus",
                                                isCompact = false,
                                                onMinus = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onStepPomodoroWork(-5)
                                                },
                                                onPlus = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onStepPomodoroWork(5)
                                                }
                                            )
                                        }
                                        Box(modifier = Modifier.weight(1f)) {
                                            PomodoroIntervalStepperRow(
                                                label = "Forest Rest",
                                                minutes = uiState.pomodoroBreakMinutes,
                                                minAllowed = 1,
                                                maxAllowed = 45,
                                                accentColor = palette.gold,
                                                minusTag = "pomodoro_break_minus",
                                                plusTag = "pomodoro_break_plus",
                                                isCompact = false,
                                                onMinus = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val step = if (uiState.pomodoroBreakMinutes <= 5) -1 else -5
                                                    onStepPomodoroBreak(step)
                                                },
                                                onPlus = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val step = if (uiState.pomodoroBreakMinutes < 5) 1 else 5
                                                    onStepPomodoroBreak(step)
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PomodoroIntervalStepperRow(
                                            label = "Focus Cycle",
                                            minutes = uiState.pomodoroWorkMinutes,
                                            minAllowed = 5,
                                            maxAllowed = 120,
                                            accentColor = palette.emerald,
                                            minusTag = "pomodoro_work_minus",
                                            plusTag = "pomodoro_work_plus",
                                            isCompact = isCompactScreen,
                                            onMinus = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onStepPomodoroWork(-5)
                                            },
                                            onPlus = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onStepPomodoroWork(5)
                                            }
                                        )
                                        PomodoroIntervalStepperRow(
                                            label = "Forest Rest",
                                            minutes = uiState.pomodoroBreakMinutes,
                                            minAllowed = 1,
                                            maxAllowed = 45,
                                            accentColor = palette.gold,
                                            minusTag = "pomodoro_break_minus",
                                            plusTag = "pomodoro_break_plus",
                                            isCompact = isCompactScreen,
                                            onMinus = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val step = if (uiState.pomodoroBreakMinutes <= 5) -1 else -5
                                                onStepPomodoroBreak(step)
                                            },
                                            onPlus = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val step = if (uiState.pomodoroBreakMinutes < 5) 1 else 5
                                                onStepPomodoroBreak(step)
                                            }
                                        )
                                    }
                                }
                                }
                            }
                        }

                        val homeLauncherShape = RoundedCornerShape(16.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(homeLauncherShape)
                                .background(palette.elevated)
                                .border(1.dp, palette.border, homeLauncherShape)
                                .testTag("settings_focus_home_launcher_row")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = if (isCompactScreen) 11.dp else 14.dp,
                                    vertical = 12.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isCompactScreen) 32.dp else 36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.emerald.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = null,
                                        tint = palette.emerald,
                                        modifier = Modifier.size(if (isCompactScreen) 18.dp else 20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(if (isCompactScreen) 10.dp else 12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Focus Mode Home Launcher",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "Active during Focus • Auto-restores System Launcher",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                val badgeShape = RoundedCornerShape(10.dp)
                                Box(
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(palette.emerald.copy(alpha = 0.16f))
                                        .border(1.dp, palette.emerald.copy(alpha = 0.45f), badgeShape)
                                ) {
                                    Text(
                                        text = "Auto",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.emerald,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        if (uiState.permissions.deviceAdminActive) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(homeLauncherShape)
                                    .background(palette.elevated.copy(alpha = 0.72f))
                                    .border(1.dp, palette.border.copy(alpha = 0.65f), homeLauncherShape)
                                    .iosSpringClick { showDeactivateAdminDialog = true }
                                    .testTag("settings_deactivate_admin_row")
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (isCompactScreen) 11.dp else 14.dp,
                                        vertical = 11.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = palette.inkSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Uninstall Protection Active",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Deactivate",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.coral,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Missing Permissions Only (Already-allowed permissions are hidden for a clean, distraction-free UI)
            if (!uiState.permissions.allRequiredGranted) {
                item(key = "settings_permissions_header") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Action Needed: Permissions (${uiState.permissions.remainingRequiredCount})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Enable the missing shield${if (uiState.permissions.remainingRequiredCount == 1) "" else "s"} below to start Focus",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                if (!uiState.permissions.usageAccessGranted) {
                    item(key = "settings_perm_usage", contentType = "permission_row") {
                        PermissionSetupRow(
                            icon = Icons.Rounded.QueryStats,
                            title = "Usage Access",
                            subtitle = "Detects & closes disallowed apps",
                            granted = false,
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
                }

                if (!uiState.permissions.overlayGranted) {
                    item(key = "settings_perm_overlay", contentType = "permission_row") {
                        PermissionSetupRow(
                            icon = Icons.Rounded.Layers,
                            title = "Display Over Other Apps",
                            subtitle = "Instant Focus Shield overlay",
                            granted = false,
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
                }

                if (!uiState.permissions.accessibilityGranted) {
                    item(key = "settings_perm_accessibility", contentType = "permission_row") {
                        PermissionSetupRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Accessibility Guard",
                            subtitle = "Detects app switches only • Zero screen reading or gestures",
                            granted = false,
                            testTag = "settings_perm_accessibility",
                            onClick = {
                                PermissionHelper.launchSafe(context, PermissionHelper.accessibilitySettingsIntent())
                            }
                        )
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        item(key = "settings_restricted_guide", contentType = "restricted_guide") {
                            RestrictedSettingsGuideCard(
                                onOpenAppInfo = {
                                    PermissionHelper.launchSafe(context, PermissionHelper.appInfoSettingsIntent(context))
                                }
                            )
                        }
                    }
                }

                if (!uiState.permissions.dndPolicyGranted) {
                    item(key = "settings_perm_dnd", contentType = "permission_row") {
                        PermissionSetupRow(
                            icon = Icons.Rounded.NotificationsPaused,
                            title = "Call-Safe Do Not Disturb",
                            subtitle = "Silences app alerts while keeping calls",
                            granted = false,
                            testTag = "settings_perm_dnd",
                            onClick = {
                                PermissionHelper.launchSafe(context, PermissionHelper.dndPolicySettingsIntent())
                            }
                        )
                    }
                }

                if (!uiState.permissions.deviceAdminActive) {
                    item(key = "settings_perm_admin", contentType = "permission_row") {
                        PermissionSetupRow(
                            icon = Icons.Rounded.AdminPanelSettings,
                            title = "Device Admin",
                            subtitle = "Prevents uninstall during Focus",
                            granted = false,
                            testTag = "settings_perm_admin",
                            onClick = {
                                PermissionHelper.markExternalNavigation()
                                try {
                                    adminLauncher.launch(PermissionHelper.deviceAdminIntent(context))
                                } catch (_: Exception) {
                                }
                            }
                        )
                    }
                }

                if (!uiState.permissions.batteryUnrestricted) {
                    item(key = "settings_perm_battery", contentType = "permission_row") {
                        PermissionSetupRow(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Battery Protection",
                            subtitle = "Keeps timer reliable while locked",
                            granted = false,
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
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.permissions.postNotificationsGranted) {
                    item(key = "settings_perm_notif", contentType = "permission_row") {
                        PermissionSetupRow(
                            icon = Icons.Rounded.Security,
                            title = "Timer Status Notification",
                            subtitle = "Shows live countdown while locked",
                            granted = false,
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
}

@Composable
private fun ThemePreviewSwatchCard(
    theme: FocusAppTheme,
    selected: Boolean,
    cardWidth: androidx.compose.ui.unit.Dp = 132.dp,
    onClick: () -> Unit
) {
    val preview = paletteForTheme(theme)
    val currentPalette = LocalFocusPalette.current
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .width(cardWidth)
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

@Composable
private fun PomodoroIntervalStepperRow(
    label: String,
    minutes: Int,
    minAllowed: Int,
    maxAllowed: Int,
    accentColor: Color,
    minusTag: String,
    plusTag: String,
    isCompact: Boolean = false,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val rowShape = RoundedCornerShape(12.dp)
    val canDecrement = minutes > minAllowed
    val canIncrement = minutes < maxAllowed
    val buttonSize = if (isCompact) 36.dp else 40.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(palette.surface.copy(alpha = 0.88f))
            .border(1.dp, palette.border.copy(alpha = 0.6f), rowShape)
            .padding(
                horizontal = if (isCompact) 10.dp else 12.dp,
                vertical = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (canDecrement) palette.elevated else palette.elevated.copy(alpha = 0.4f)
                    )
                    .border(
                        1.dp,
                        if (canDecrement) accentColor.copy(alpha = 0.4f) else palette.border.copy(alpha = 0.3f),
                        RoundedCornerShape(10.dp)
                    )
                    .iosSpringClick(enabled = canDecrement, onClick = onMinus)
                    .testTag(minusTag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $label",
                    tint = if (canDecrement) palette.inkPrimary else palette.inkSubtle,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(
                modifier = Modifier.widthIn(min = 42.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${minutes}m",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (canIncrement) palette.elevated else palette.elevated.copy(alpha = 0.4f)
                    )
                    .border(
                        1.dp,
                        if (canIncrement) accentColor.copy(alpha = 0.4f) else palette.border.copy(alpha = 0.3f),
                        RoundedCornerShape(10.dp)
                    )
                    .iosSpringClick(enabled = canIncrement, onClick = onPlus)
                    .testTag(plusTag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $label",
                    tint = if (canIncrement) palette.inkPrimary else palette.inkSubtle,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
