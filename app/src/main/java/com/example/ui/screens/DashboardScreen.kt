package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.StudyTask
import com.example.ui.components.DurationStepperUnit
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.LivingFocusTreeDial
import com.example.ui.components.MiniSanctuaryTreeIcon
import com.example.ui.components.iosSpringClick
import com.example.ui.components.treeStageForElapsedFraction
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.FocusUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean, Minimal, User-Friendly Focus Sanctuary (Main Page):
 * - Focused exclusively on growing your Living Tree and setting Hours & Minutes via +/- buttons
 *   or direct numeric keyboard input — zero visual clutter or unnecessary extra buttons.
 */
@Composable
fun FocusSanctuaryScreen(
    uiState: FocusUiState,
    tasks: List<StudyTask>,
    onStepHours: (Int) -> Unit,
    onStepMinutes: (Int) -> Unit,
    onSetHours: (Int) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onSelectTask: (Long?) -> Unit,
    onDismissCompletion: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onStartFocus: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val fontScale = LocalDensity.current.fontScale

    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showMissingPermDialog by remember { mutableStateOf(false) }

    // Zero-polling time listener for accurate "Ends h:mm a" calculation
    var currentTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                currentTimeMs = System.currentTimeMillis()
            }
        }
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    val totalMins = uiState.totalSelectedMinutes.coerceAtLeast(1)
    val endTimeLabel = remember(currentTimeMs, totalMins) {
        val endMs = currentTimeMs + totalMins * 60_000L
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(endMs))
    }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    // Dynamic 5-Stage Tree Preview based on selected duration
    val previewGrowth = remember(totalMins) {
        when {
            totalMins <= 20 -> 0.12f
            totalMins <= 40 -> 0.30f
            totalMins <= 55 -> 0.52f
            totalMins < 90 -> 0.76f
            else -> 0.96f
        }
    }
    val previewRing = remember(totalMins) { (totalMins / 180f).coerceIn(0.04f, 1f) }
    val previewStage = remember(previewGrowth) { treeStageForElapsedFraction(previewGrowth) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactScreen = maxWidth < 360.dp
        val isLargeScreen = maxWidth >= 600.dp
        val horizontalPad = when {
            isCompactScreen -> 12.dp
            isLargeScreen -> 24.dp
            else -> 18.dp
        }
        val adaptiveDialSize = minOf(maxWidth * 0.52f, maxHeight * 0.28f).coerceIn(148.dp, 206.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLargeScreen) 700.dp else 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPad, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Minimal Top Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    MiniSanctuaryTreeIcon(
                        growth = 1f,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Focus",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Study Sanctuary",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .iosSpringClick(onClick = onOpenSettingsTab)
                        .testTag("focus_header_shield_status"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (uiState.permissions.allRequiredGranted) {
                        palette.emeraldContainer.copy(alpha = 0.78f)
                    } else {
                        palette.coralContainer.copy(alpha = 0.82f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (uiState.permissions.allRequiredGranted) {
                            palette.emerald.copy(alpha = 0.34f)
                        } else {
                            palette.coral.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Shield Permissions Status",
                            tint = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.coral,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.permissions.allRequiredGranted) {
                                "Shield Ready"
                            } else {
                                "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount} Perms"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // 2. Session Completion Celebration Banner (shown only after completing a session)
            AnimatedVisibility(
                visible = uiState.showCompletionBanner,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("completion_celebration_banner"),
                    shape = RoundedCornerShape(18.dp),
                    color = palette.emeraldContainer.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Healthy Tree Planted!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "${uiState.lastCompletedMinutes}m logged • DND turned OFF.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        IconButton(
                            onClick = onDismissCompletion,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss completion banner",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 3. Centerpiece Focus Sanctuary Card (Living Tree + Simple Hours & Minutes +/- with Keyboard Input + Start CTA)
            GlassObsidianCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                accentBorderColor = palette.accent.copy(alpha = 0.42f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Subtle Status Row: Tree Stage Badge & Live End Time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.emeraldContainer.copy(alpha = 0.76f),
                            border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.30f))
                        ) {
                            Text(
                                text = "Stage ${previewStage.stageNumber}/5 • ${previewStage.title}",
                                fontSize = (11f / fontScale.coerceAtLeast(1f)).coerceIn(9.2f, 11.5f).sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.emerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.goldContainer.copy(alpha = 0.56f),
                            border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.34f))
                        ) {
                            Text(
                                text = "Ends $endTimeLabel",
                                fontSize = (11f / fontScale.coerceAtLeast(1f)).coerceIn(9.2f, 11.5f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.gold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Centerpiece Optimized 3D Living Focus Tree Preview
                    LivingFocusTreeDial(
                        elapsedFraction = previewGrowth,
                        ringProgress = previewRing,
                        isBreak = false,
                        cycleNumber = 1,
                        dialSize = adaptiveDialSize,
                        animateAmbience = false,
                        interactiveRing = false
                    )

                    // Simple Hours & Minutes Controls: ONLY +/- and Direct Numeric Keyboard Input
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stackVertically = maxWidth < 310.dp || fontScale >= 1.38f
                            val canDecrementHours = uiState.selectedHours > 0
                            val canIncrementHours = uiState.selectedHours < 12
                            val canDecrementMinutes = totalMins > 1
                            val canIncrementMinutes = totalMins < 12 * 60 + 59

                            if (stackVertically) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    DurationStepperUnit(
                                        value = uiState.selectedHours,
                                        maxValue = 12,
                                        label = "Hours",
                                        onValueCommit = onSetHours,
                                        onDecrement = { onStepHours(-1) },
                                        onIncrement = { onStepHours(1) },
                                        decrementTag = "hours_minus_button",
                                        incrementTag = "hours_plus_button",
                                        inputTag = "hours_number_input",
                                        decrementEnabled = canDecrementHours,
                                        incrementEnabled = canIncrementHours,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    DurationStepperUnit(
                                        value = uiState.selectedMinutes,
                                        maxValue = 59,
                                        label = "Minutes",
                                        onValueCommit = onSetMinutes,
                                        onDecrement = { onStepMinutes(-1) },
                                        onIncrement = { onStepMinutes(1) },
                                        decrementTag = "minutes_minus_button",
                                        incrementTag = "minutes_plus_button",
                                        inputTag = "minutes_number_input",
                                        decrementEnabled = canDecrementMinutes,
                                        incrementEnabled = canIncrementMinutes,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    DurationStepperUnit(
                                        value = uiState.selectedHours,
                                        maxValue = 12,
                                        label = "Hours",
                                        onValueCommit = onSetHours,
                                        onDecrement = { onStepHours(-1) },
                                        onIncrement = { onStepHours(1) },
                                        decrementTag = "hours_minus_button",
                                        incrementTag = "hours_plus_button",
                                        inputTag = "hours_number_input",
                                        decrementEnabled = canDecrementHours,
                                        incrementEnabled = canIncrementHours,
                                        modifier = Modifier.weight(1f)
                                    )
                                    DurationStepperUnit(
                                        value = uiState.selectedMinutes,
                                        maxValue = 59,
                                        label = "Minutes",
                                        onValueCommit = onSetMinutes,
                                        onDecrement = { onStepMinutes(-1) },
                                        onIncrement = { onStepMinutes(1) },
                                        decrementTag = "minutes_minus_button",
                                        incrementTag = "minutes_plus_button",
                                        inputTag = "minutes_number_input",
                                        decrementEnabled = canDecrementMinutes,
                                        incrementEnabled = canIncrementMinutes,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Tap any number to type directly with keyboard",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Primary Start Focus Button
                    FocusGradientButton(
                        text = "Start Focus • ${formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes)}",
                        onClick = {
                            focusManager.clearFocus()
                            if (uiState.permissions.allRequiredGranted) {
                                showConfirmStartDialog = true
                            } else {
                                showMissingPermDialog = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_focus_button"),
                        accentGradient = listOf(palette.emerald, palette.accent, palette.accentDeep),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    )
                }
            }

            // 4. Clean 2-Card Context Strip (Study Task & App Shield)
            val contextCardShape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(contextCardShape)
                        .background(palette.surface.copy(alpha = 0.92f))
                        .border(1.dp, palette.border.copy(alpha = 0.65f), contextCardShape)
                        .iosSpringClick {
                            focusManager.clearFocus()
                            onOpenTasksTab()
                        }
                        .testTag("sanctuary_task_selector"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FactCheck,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "STUDY TASK",
                                fontSize = (9.5f / fontScale.coerceAtLeast(1f)).coerceIn(8f, 9.5f).sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkSecondary,
                                letterSpacing = 0.6.sp,
                                maxLines = 1
                            )
                            Text(
                                text = selectedTask?.title ?: "Select task",
                                fontSize = (12f / fontScale.coerceAtLeast(1f)).coerceIn(10f, 12.5f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (activeTasks.size > 1) {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val currIdx = activeTasks.indexOfFirst { it.id == selectedTask?.id }
                                    val nextTask = activeTasks[(currIdx + 1) % activeTasks.size]
                                    onSelectTask(nextTask.id)
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Switch task",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(contextCardShape)
                        .background(palette.surface.copy(alpha = 0.92f))
                        .border(1.dp, palette.border.copy(alpha = 0.65f), contextCardShape)
                        .iosSpringClick {
                            focusManager.clearFocus()
                            onOpenAppsTab()
                        }
                        .testTag("sanctuary_stats_card"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = palette.emerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "APP SHIELD",
                                fontSize = (9.5f / fontScale.coerceAtLeast(1f)).coerceIn(8f, 9.5f).sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkSecondary,
                                letterSpacing = 0.6.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "${uiState.allowedAppsCount} Allowed • ${uiState.blockedAppsCount} Blocked",
                                fontSize = (11.5f / fontScale.coerceAtLeast(1f)).coerceIn(9.5f, 12f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Manage Shield",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    // Strict Session Start Confirmation Dialog
    if (showConfirmStartDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmStartDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Lock In for ${formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes)}?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "• Allowed study apps stay accessible directly inside Focus; all disallowed apps are strictly blocked and auto-closed.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Incoming & active phone calls and volume controls remain allowed, and Do Not Disturb automatically turns OFF when Focus ends.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Early stop requires ANOTHER live person's face + 6-digit verification code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Lock & Start",
                    onClick = {
                        showConfirmStartDialog = false
                        onStartFocus()
                    },
                    accentGradient = listOf(palette.coral, palette.accent)
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStartDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }

    // Missing Required Permissions Guard Dialog
    if (showMissingPermDialog) {
        AlertDialog(
            onDismissRequest = { showMissingPermDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Enable Missing Permissions",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "${uiState.permissions.remainingRequiredCount} required permission(s) are currently turned off. Open Settings to re-enable them before starting Strict Focus.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Open Settings",
                    onClick = {
                        showMissingPermDialog = false
                        onOpenSettingsTab()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showMissingPermDialog = false }) {
                    Text("Not Now", color = palette.inkSecondary)
                }
            }
        )
    }
}

private fun formatHoursMinutes(hours: Int, minutes: Int): String {
    val safeMins = if (hours == 0 && minutes == 0) 1 else minutes
    return when {
        hours > 0 && safeMins > 0 -> "${hours}h ${safeMins}m"
        hours > 0 -> "${hours}h"
        else -> "${safeMins}m"
    }
}
