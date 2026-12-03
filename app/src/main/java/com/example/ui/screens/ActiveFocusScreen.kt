package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.data.FocusSessionLog
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.FocusTreeSpecies
import com.example.ui.components.ForestAnimalType
import com.example.ui.components.ForestEcosystemSnapshot
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.InteractiveForest3DViewport
import com.example.ui.components.LivingFocusTreeDial
import com.example.ui.components.TreeGrowthStage
import com.example.ui.components.computeForestEcosystemSnapshot
import com.example.ui.components.iosSpringClick
import com.example.ui.components.treeStageForElapsedFraction
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.PomodoroPhaseInfo
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveFocusScreen(
    session: ActiveSessionSnapshot,
    pomodoroPhase: PomodoroPhaseInfo?,
    tasks: List<StudyTask>,
    allowedApps: List<InstalledAppInfo>,
    onToggleTaskComplete: (StudyTask) -> Unit,
    selectedTreeSpecies: FocusTreeSpecies = FocusTreeSpecies.EMERALD_OAK,
    isStudyBrowserOpen: Boolean = false,
    studyBrowserInitialUrl: String? = null,
    onOpenStudyBrowser: () -> Unit = {},
    onCloseStudyBrowser: () -> Unit = {},
    onOpenEmergencyUnlock: () -> Unit = {},
    totalHealthyTrees: Int = 0,
    totalFocusHoursText: String = "0.0h",
    dailyStreakDays: Int = 1,
    recentSessions: List<FocusSessionLog> = emptyList()
) {
    // Strictly prevent exiting active focus lock with system Back gesture/button
    BackHandler(enabled = !isStudyBrowserOpen) {
        // Locked until Focus timer completes
    }

    if (isStudyBrowserOpen) {
        StudyBrowserScreen(
            initialUrl = studyBrowserInitialUrl,
            isFullscreenOverlay = true,
            onCloseOverlay = onCloseStudyBrowser
        )
        return
    }

    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    val isBreak = pomodoroPhase?.isBreak == true

    // Ensure Focus Home Launcher alias is enabled while active and track default home status off the main thread
    var isDefaultHome by remember { mutableStateOf(true) }
    LaunchedEffect(session.isActive) {
        val defaultHomeStatus = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            PermissionHelper.setFocusHomeLauncherEnabled(context, enabled = true)
            PermissionHelper.isDefaultHomeLauncher(context)
        }
        isDefaultHome = defaultHomeStatus
    }
    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultHome = PermissionHelper.isDefaultHomeLauncher(context)
    }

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
    val growthPercent = remember(elapsedFraction) {
        (elapsedFraction * 100f).toInt().coerceIn(0, 100)
    }
    val expectedEndLabel = remember(session.startWallMs, session.totalDurationMs) {
        val endEpoch = if (session.startWallMs > 0L && session.totalDurationMs > 0L) {
            session.startWallMs + session.totalDurationMs
        } else {
            System.currentTimeMillis() + session.remainingMs
        }
        java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
            .format(java.util.Date(endEpoch))
    }
    val activeTaskList = remember(tasks) { tasks.filter { !it.isCompleted }.take(3) }
    val hasDialer = remember(context) { PermissionHelper.hasDialerApp(context) }
    val hasCamera = remember(context) { PermissionHelper.hasCameraApp(context) }

    // Always include Google Study Browser + Phone (if device has dialer) + Camera + user-allowed study apps
    val studyBrowserVirtualApp = remember {
        InstalledAppInfo(
            packageName = STUDY_BROWSER_SLOT_PKG,
            label = "Google Study",
            category = "Study",
            isAllowed = true
        )
    }
    val cameraVirtualApp = remember {
        InstalledAppInfo(
            packageName = CAMERA_SLOT_PKG,
            label = "Camera",
            category = "Study",
            isAllowed = true
        )
    }
    val allAllowedSlots = remember(hasDialer, hasCamera, allowedApps, studyBrowserVirtualApp, cameraVirtualApp) {
        val slots = ArrayList<InstalledAppInfo?>(allowedApps.size + 3)
        slots.add(studyBrowserVirtualApp)
        if (hasDialer) {
            slots.add(null)
        }
        if (hasCamera) {
            slots.add(cameraVirtualApp)
        }
        slots.addAll(allowedApps.filter { !it.isExternalBrowser })
        slots
    }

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
                    .widthIn(max = 700.dp)
            ) {
                val isCompactScreen = maxWidth < 360.dp
                val isLargeScreen = maxWidth >= 600.dp
                val horizontalPad = when {
                    isCompactScreen -> 12.dp
                    isLargeScreen -> 24.dp
                    else -> 18.dp
                }
                val dialDiameter = minOf(maxWidth * 0.62f, maxHeight * 0.32f).coerceIn(144.dp, 248.dp)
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
                        .padding(horizontal = horizontalPad, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Status Bar: Concise Strict Lock Pill + Growth % + Shielded Counter
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.emeraldContainer.copy(alpha = 0.82f),
                            border = BorderStroke(
                                1.dp,
                                (if (isBreak) palette.gold else palette.emerald).copy(alpha = 0.40f)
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
                                    text = if (isBreak) "Forest Break • Ends $expectedEndLabel" else "Focus Active • Ends $expectedEndLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.surface.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.34f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${session.blockedAppAttempts} shielded",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false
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
                                "Cycle ${pomodoroPhase?.cycleNumber ?: 1} Forest Rest • ${session.pomodoroWorkMinutes}m / ${session.pomodoroBreakMinutes}m"
                            } else {
                                "Stage ${currentStage.stageNumber}/5 • ${currentStage.title} ($growthPercent% Grown)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isBreak) palette.gold else palette.emerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("active_tree_stage_label")
                        )

                        Text(
                            text = currentStage.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // 1. Centerpiece 3D Living Focus Tree OR Swipe-to-Reveal 3D Forest Land
                        val haptics = LocalHapticFeedback.current
                        var show3DForestInFocus by remember { mutableStateOf(false) }
                        var activeTreeTapGeneration by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                        var activeTreeReactionText by remember { mutableStateOf("") }
                        LaunchedEffect(activeTreeTapGeneration) {
                            if (activeTreeTapGeneration > 0) {
                                kotlinx.coroutines.delay(2400L)
                                activeTreeTapGeneration = 0
                            }
                        }

                        val activeForestEcosystem = remember(recentSessions, totalHealthyTrees) {
                            val baseSnap = computeForestEcosystemSnapshot(
                                sessions = recentSessions,
                                todayMinutes = 25,
                                todaySessions = maxOf(1, totalHealthyTrees)
                            )
                            val displayTrees = maxOf(1, baseSnap.healthyTrees)
                            baseSnap.copy(
                                healthyTrees = displayTrees,
                                unlockedAnimals = ForestAnimalType.entries.filter { displayTrees >= it.requiredTrees }
                            )
                        }

                        // Compact Pill Switcher: "3D Tree" <-> "3D Forest (Swipe)"
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surface.copy(alpha = 0.85f))
                                .border(1.dp, palette.border.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(false to "3D Tree", true to "3D Forest").forEach { (isForestMode, label) ->
                                val selected = show3DForestInFocus == isForestMode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            if (selected) palette.emerald.copy(alpha = 0.24f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (selected) 1.dp else 0.dp,
                                            color = if (selected) palette.emerald.copy(alpha = 0.65f) else Color.Transparent,
                                            shape = RoundedCornerShape(11.dp)
                                        )
                                        .iosSpringClick {
                                            if (show3DForestInFocus != isForestMode) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                show3DForestInFocus = isForestMode
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                        .testTag(if (isForestMode) "active_focus_3d_forest_toggle" else "active_focus_3d_tree_toggle"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) palette.emerald else palette.inkSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        AnimatedContent(
                            targetState = show3DForestInFocus,
                            transitionSpec = {
                                val dir = if (targetState) 1 else -1
                                (slideInHorizontally { w -> (w * 0.18f * dir).toInt() } + fadeIn())
                                    .togetherWith(slideOutHorizontally { w -> (-w * 0.18f * dir).toInt() } + fadeOut())
                            },
                            label = "active_focus_tree_forest_swipe"
                        ) { isForestView ->
                            if (isForestView) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    InteractiveForest3DViewport(
                                        ecosystem = activeForestEcosystem,
                                        primarySpecies = selectedTreeSpecies,
                                        viewportHeight = maxOf(216.dp, dialDiameter)
                                    )
                                    Text(
                                        text = "Drag to rotate 360° • Pinch or tap +/- to zoom • Tap 3D Tree to return",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                // Swipe horizontally across the 3D Tree area to reveal the 3D Forest Land!
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pointerInput(Unit) {
                                            var dragSumX = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = { dragSumX = 0f },
                                                onHorizontalDrag = { change, dragAmount ->
                                                    dragSumX += dragAmount
                                                    if (abs(dragSumX) > 42.dp.toPx()) {
                                                        change.consume()
                                                        dragSumX = 0f
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        show3DForestInFocus = true
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    LivingFocusTreeDial(
                                        elapsedFraction = elapsedFraction,
                                        ringProgress = ringProgress,
                                        isBreak = isBreak,
                                        cycleNumber = pomodoroPhase?.cycleNumber ?: 1,
                                        dialSize = dialDiameter,
                                        species = selectedTreeSpecies,
                                        onTreeTapped = {
                                            activeTreeReactionText = if (isBreak) {
                                                "Moonlit fireflies dancing • Swipe tree for 3D Forest"
                                            } else {
                                                "${selectedTreeSpecies.displayName} • Hold for birds & fruits or swipe for 3D Forest"
                                            }
                                            activeTreeTapGeneration++
                                        },
                                        onTreeLongPressed = {
                                            activeTreeReactionText =
                                                "Songbirds soaring & ripe sanctuary fruits falling!"
                                            activeTreeTapGeneration++
                                        }
                                    )
                                }
                            }
                        }

                        if (activeTreeTapGeneration > 0 && !show3DForestInFocus && activeTreeReactionText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = selectedTreeSpecies.badgeAccent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, selectedTreeSpecies.badgeAccent.copy(alpha = 0.50f))
                            ) {
                                Text(
                                    text = activeTreeReactionText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = selectedTreeSpecies.badgeAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }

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

                                // Pomodoro Cycle Sub-bar (only when Pomodoro is active)
                                if (session.pomodoroEnabled && pomodoroPhase != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (isBreak) palette.gold else palette.accent)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isBreak) {
                                                "Cycle ${pomodoroPhase.cycleNumber} Rest • ${FocusMonitorService.formatDuration(pomodoroPhase.phaseRemainingMs)}"
                                            } else {
                                                "Cycle ${pomodoroPhase.cycleNumber} Focus • ${FocusMonitorService.formatDuration(pomodoroPhase.phaseRemainingMs)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkSecondary
                                        )
                                    }
                                }

                                // 5-Stage Tree Evolution Timeline (Seed → Sprout → Sapling → Young → Grown)
                                val currentStageBrush = remember(palette) {
                                    Brush.horizontalGradient(listOf(palette.accent, palette.emerald, palette.gold))
                                }
                                val reachedStageBrush = remember(palette) {
                                    Brush.horizontalGradient(listOf(palette.accentDeep, palette.accent))
                                }
                                val upcomingStageBrush = remember(palette) {
                                    Brush.horizontalGradient(listOf(palette.elevated, palette.elevated))
                                }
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
                                                            isCurrent -> currentStageBrush
                                                            isReached -> reachedStageBrush
                                                            else -> upcomingStageBrush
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
                                                fontSize = (10f / fontScale.coerceAtLeast(1f)).coerceIn(8.2f, 10.5f).sp,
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
                            }
                        }

                        // Allowed Apps Home Launcher Grid (Hardware-aware Phone slot + Allowed Study Apps)
                        if (allAllowedSlots.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            GlassObsidianCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("active_allowed_apps_launcher_card"),
                                cornerRadius = 24.dp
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
                                            text = "ALLOWED APPS (${allAllowedSlots.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary,
                                            letterSpacing = 0.9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    val gridRows = remember(allAllowedSlots, gridColumns) {
                                        allAllowedSlots.chunked(gridColumns)
                                    }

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
                                                    when {
                                                        appOrPhone == null -> {
                                                            AllowedPhoneHomeGridTile(
                                                                onClick = { PermissionHelper.launchDialer(context) },
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                        appOrPhone.packageName == STUDY_BROWSER_SLOT_PKG -> {
                                                            AllowedStudyBrowserGridTile(
                                                                onClick = onOpenStudyBrowser,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                        appOrPhone.packageName == CAMERA_SLOT_PKG -> {
                                                            AllowedCameraHomeGridTile(
                                                                onClick = { PermissionHelper.launchCamera(context) },
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                        else -> {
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
                                                }
                                                repeat((gridColumns - rowItems.size).coerceAtLeast(0)) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }

                                    // 1-Tap Default Focus Home Launcher Activation Pill (if not yet set as default Home)
                                    if (!isDefaultHome) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .iosSpringClick {
                                                    PermissionHelper.markExternalNavigation()
                                                    try {
                                                        homeRoleLauncher.launch(
                                                            PermissionHelper.requestDefaultHomeLauncherIntent(context)
                                                        )
                                                    } catch (_: Exception) {
                                                        PermissionHelper.launchSafe(
                                                            context,
                                                            PermissionHelper.homeSettingsIntent()
                                                        )
                                                    }
                                                }
                                                .testTag("active_set_focus_home_launcher_button"),
                                            shape = RoundedCornerShape(14.dp),
                                            color = palette.emeraldContainer.copy(alpha = 0.72f),
                                            border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.45f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Home,
                                                    contentDescription = null,
                                                    tint = palette.emerald,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Set as Focus Home Launcher (Auto-Restores on Finish)",
                                                    style = MaterialTheme.typography.labelSmall,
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

                    // Clean Automatic Completion Footer Badge (No Face Emergency Stop — unlocks automatically when focus completes)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("strict_completion_lock_badge"),
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.32f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.emerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Unlocks automatically when timer completes",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkSecondary,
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

private const val STUDY_BROWSER_SLOT_PKG = "focus.internal.study.browser"
private const val CAMERA_SLOT_PKG = "focus.internal.system.camera"
private val HomeGridTileOuterShape = RoundedCornerShape(14.dp)
private val HomeGridIconSquircleShape = RoundedCornerShape(percent = 28)

@Composable
private fun AllowedCameraHomeGridTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current

    Column(
        modifier = modifier
            .clip(HomeGridTileOuterShape)
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("active_camera_shortcut"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(HomeGridIconSquircleShape)
                .background(palette.gold.copy(alpha = 0.2f))
                .border(1.dp, palette.gold.copy(alpha = 0.65f), HomeGridIconSquircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = "Open Camera",
                tint = palette.gold,
                modifier = Modifier.size(25.dp)
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = "Camera",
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
private fun AllowedStudyBrowserGridTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current

    Column(
        modifier = modifier
            .clip(HomeGridTileOuterShape)
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("active_study_browser_shortcut"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(HomeGridIconSquircleShape)
                .background(palette.accent.copy(alpha = 0.22f))
                .border(1.dp, palette.accent.copy(alpha = 0.65f), HomeGridIconSquircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = "Open Focus Study Browser",
                tint = palette.accent,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = "Google Study",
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
private fun AllowedPhoneHomeGridTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current

    Column(
        modifier = modifier
            .clip(HomeGridTileOuterShape)
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("active_phone_shortcut"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(HomeGridIconSquircleShape)
                .background(palette.emeraldContainer.copy(alpha = 0.88f))
                .border(1.dp, palette.emerald.copy(alpha = 0.65f), HomeGridIconSquircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PhoneInTalk,
                contentDescription = "Open Phone Dialer",
                tint = palette.emerald,
                modifier = Modifier.size(26.dp)
            )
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
    val cachedInitial = remember(app.packageName) { AppIconCache.getCached(app.packageName) }

    val iconBitmap: ImageBitmap? by produceState(
        initialValue = cachedInitial,
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    Column(
        modifier = modifier
            .clip(HomeGridTileOuterShape)
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("active_allowed_app_${app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(HomeGridIconSquircleShape)
                .background(palette.elevated)
                .border(1.dp, palette.emerald.copy(alpha = 0.55f), HomeGridIconSquircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!,
                    contentDescription = "${app.label} icon",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(HomeGridIconSquircleShape)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )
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
