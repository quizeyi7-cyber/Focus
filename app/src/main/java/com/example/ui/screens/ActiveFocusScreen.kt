package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActiveSessionSnapshot
import com.example.data.AppIconCache
import com.example.data.InstalledAppInfo
import com.example.data.StudyTask
import com.example.system.FocusMonitorService
import com.example.system.PermissionHelper
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.LivingFocusTreeDial
import com.example.ui.components.TreeGrowthStage
import com.example.ui.components.iosSpringClick
import com.example.ui.components.treeStageForElapsedFraction
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.PomodoroPhaseInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveFocusScreen(
    session: ActiveSessionSnapshot,
    pomodoroPhase: PomodoroPhaseInfo?,
    tasks: List<StudyTask>,
    allowedApps: List<InstalledAppInfo>,
    onToggleTaskComplete: (StudyTask) -> Unit,
    onOpenEmergencyUnlock: () -> Unit,
    totalHealthyTrees: Int = 0,
    totalFocusHoursText: String = "0.0h",
    dailyStreakDays: Int = 1
) {
    // Strictly prevent exiting active focus lock with system Back gesture/button
    BackHandler(enabled = true) {
        // Locked — user must wait for completion or complete Peer Live Face + 6-Digit Emergency Unlock
    }

    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    val isBreak = pomodoroPhase?.isBreak == true

    val totalMs = session.totalDurationMs.coerceAtLeast(1L)
    val elapsedMs = (totalMs - session.remainingMs).coerceAtLeast(0L)
    val elapsedFraction = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val ringProgress = if (session.pomodoroEnabled && pomodoroPhase != null && pomodoroPhase.phaseTotalMs > 0L) {
        val phaseElapsed = (pomodoroPhase.phaseTotalMs - pomodoroPhase.phaseRemainingMs).coerceAtLeast(0L)
        (phaseElapsed.toFloat() / pomodoroPhase.phaseTotalMs.toFloat()).coerceIn(0.02f, 1f)
    } else {
        elapsedFraction.coerceIn(0.02f, 1f)
    }

    val currentStage = treeStageForElapsedFraction(elapsedFraction)
    val activeTaskList = tasks.filter { !it.isCompleted }.take(3)

    FocusAtmosphereBackground(isLockedMode = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                val dialDiameter = minOf(maxWidth * 0.65f, maxHeight * 0.33f).coerceIn(148.dp, 260.dp)
                val gridColumns = when {
                    maxWidth < 310.dp || fontScale >= 1.40f -> 3
                    maxWidth >= 520.dp -> 5
                    else -> 4
                }
                val isHoursFormat = session.remainingMs >= 3600_000L
                val timerSp = when {
                    fontScale >= 1.45f -> if (isHoursFormat) 28.sp else 36.sp
                    dialDiameter < 185.dp -> if (isHoursFormat) 30.sp else 38.sp
                    dialDiameter < 220.dp -> if (isHoursFormat) 34.sp else 44.sp
                    else -> if (isHoursFormat) 40.sp else 52.sp
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Status Bar: Strict Lock Pill + Growth Stage Pill + Shielded Counter
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isBreak) palette.emeraldContainer else Color(0xFF0A281E),
                            border = BorderStroke(
                                1.dp,
                                if (isBreak) palette.emerald.copy(alpha = 0.6f) else palette.accent.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isBreak) Icons.Rounded.Park else Icons.Rounded.Lock,
                                    contentDescription = "Strict focus lock active",
                                    tint = if (isBreak) palette.gold else palette.emerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBreak) "PEACEFUL FOREST BREAK" else "STRICT LOCK • GROWING",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    letterSpacing = 0.8.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.42f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Park,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${currentStage.title} • ${session.blockedAppAttempts} shielded",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = session.activeTaskTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = if (isBreak) {
                                "Peaceful Forest Sanctuary • Cycle ${pomodoroPhase?.cycleNumber ?: 1} Rest"
                            } else {
                                "Stage ${currentStage.stageNumber}/5: ${currentStage.title} — ${currentStage.subtitle}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBreak) palette.gold else palette.emerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("active_tree_stage_label")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // 1. Centerpiece 3D Living Focus Tree inside Glowing Emerald Progress Ring
                        LivingFocusTreeDial(
                            elapsedFraction = elapsedFraction,
                            ringProgress = ringProgress,
                            isBreak = isBreak,
                            cycleNumber = pomodoroPhase?.cycleNumber ?: 1,
                            dialSize = dialDiameter
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // 2. Large Countdown Timer Below the Tree + Growth Stages Bar
                        GlassObsidianCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("living_tree_countdown_card"),
                            cornerRadius = 24.dp,
                            accentBorderColor = palette.accent.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = FocusMonitorService.formatDuration(session.remainingMs),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = timerSp,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("active_timer_text")
                                )

                                // Pomodoro Cycle & Calls Allowed Sub-bar
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (session.pomodoroEnabled && pomodoroPhase != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isBreak) palette.gold else palette.accent)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isBreak) {
                                                    "Cycle ${pomodoroPhase.cycleNumber} Rest (${FocusMonitorService.formatDuration(pomodoroPhase.phaseRemainingMs)})"
                                                } else {
                                                    "Cycle ${pomodoroPhase.cycleNumber} Focus (${FocusMonitorService.formatDuration(pomodoroPhase.phaseRemainingMs)})"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.inkSecondary
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhoneInTalk,
                                            contentDescription = null,
                                            tint = palette.emerald,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Calls allowed",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.emerald
                                        )
                                    }
                                }

                                // 5-Stage Tree Evolution Timeline (Seed → Sprout → Sapling → Young Tree → Fully Grown)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TreeGrowthStage.entries.forEach { stage ->
                                        val isReached = currentStage.stageNumber >= stage.stageNumber
                                        val isCurrent = currentStage == stage
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(
                                                        when {
                                                            isCurrent -> Brush.horizontalGradient(
                                                                listOf(palette.accent, palette.emerald, palette.gold)
                                                            )
                                                            isReached -> Brush.horizontalGradient(
                                                                listOf(palette.accentDeep, palette.accent)
                                                            )
                                                            else -> Brush.horizontalGradient(
                                                                listOf(palette.elevated, palette.elevated)
                                                            )
                                                        }
                                                    )
                                            )
                                            Text(
                                                text = when (stage) {
                                                    TreeGrowthStage.SEED -> "Seed"
                                                    TreeGrowthStage.SPROUT -> "Sprout"
                                                    TreeGrowthStage.SAPLING -> "Sapling"
                                                    TreeGrowthStage.YOUNG_TREE -> "Young"
                                                    TreeGrowthStage.FULLY_GROWN -> "Grown"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                color = when {
                                                    isCurrent -> palette.gold
                                                    isReached -> palette.emerald
                                                    else -> palette.inkSubtle
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Personal Forest Live Metrics Strip (Total Trees • Focus Hours • Daily Streak)
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.elevated.copy(alpha = 0.72f))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Park,
                                            contentDescription = null,
                                            tint = palette.emerald,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "$totalHealthyTrees Trees",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = palette.accentSoft,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "$totalFocusHoursText Focused",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = palette.gold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${dailyStreakDays}d Streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.gold
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Allowed Apps Home Launcher Grid (4-Column Rounded-Squircle App Grid)
                        GlassObsidianCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_allowed_apps_launcher_card"),
                            cornerRadius = 24.dp,
                            accentBorderColor = palette.emerald.copy(alpha = 0.42f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = palette.emerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ALLOWED APPS (${allowedApps.size + 1})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary,
                                        letterSpacing = 0.9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val allAllowedSlots = listOf<InstalledAppInfo?>(null) + allowedApps
                                val gridRows = allAllowedSlots.chunked(gridColumns)

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    gridRows.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowItems.forEach { appOrPhone ->
                                                if (appOrPhone == null) {
                                                    AllowedPhoneHomeGridTile(
                                                        onClick = { PermissionHelper.launchDialer(context) },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                } else {
                                                    AllowedAppHomeGridTile(
                                                        app = appOrPhone,
                                                        onClick = {
                                                            PermissionHelper.launchAppPackage(
                                                                context,
                                                                appOrPhone.packageName
                                                            )
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                            repeat((gridColumns - rowItems.size).coerceAtLeast(0)) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Inline Study Checklist
                        if (activeTaskList.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            GlassObsidianCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 22.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "STUDY CHECKLIST",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        letterSpacing = 1.2.sp
                                    )
                                    activeTaskList.forEach { task ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onToggleTaskComplete(task) }
                                                .padding(vertical = 7.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (task.isCompleted) {
                                                    Icons.Rounded.CheckCircle
                                                } else {
                                                    Icons.Rounded.RadioButtonUnchecked
                                                },
                                                contentDescription = "Toggle task completion",
                                                tint = if (task.isCompleted) palette.emerald else palette.accent,
                                                modifier = Modifier.size(21.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.inkPrimary,
                                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Optimized Emergency Stop Button (clean zoom-safe pill)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .iosSpringClick(onClick = onOpenEmergencyUnlock)
                            .testTag("emergency_stop_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = palette.coralContainer.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FaceRetouchingNatural,
                                contentDescription = null,
                                tint = palette.coral,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Emergency Stop",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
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
}

@Composable
private fun AllowedPhoneHomeGridTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val cornerShape = RoundedCornerShape(percent = 28)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("active_phone_shortcut"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(54.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = cornerShape,
                color = palette.emeraldContainer.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.65f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneInTalk,
                        contentDescription = "Open Phone Dialer",
                        tint = palette.emerald,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = "Phone",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AllowedAppHomeGridTile(
    app: InstalledAppInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val cornerShape = RoundedCornerShape(percent = 28)

    val iconBitmap: ImageBitmap? by produceState(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("active_allowed_app_${app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(54.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = cornerShape,
                color = palette.elevated,
                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.55f))
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!,
                        contentDescription = "${app.label} icon",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(cornerShape)
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
