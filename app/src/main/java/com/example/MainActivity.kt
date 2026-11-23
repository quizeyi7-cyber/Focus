package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.screens.ActiveFocusScreen
import com.example.ui.screens.BlockedAppsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmergencyUnlockOverlay
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.FocusTheme
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.viewmodel.FocusViewModel
import com.example.viewmodel.MainTab

class MainActivity : ComponentActivity() {

    private val viewModel: FocusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            FocusTheme(darkTheme = true) {
                FocusAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }
}

@Composable
private fun FocusAppRoot(viewModel: FocusViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val todayMinutes by viewModel.todayFocusMinutes.collectAsStateWithLifecycle()
    val todaySessions by viewModel.todayCompletedSessions.collectAsStateWithLifecycle()

    val activeSession = uiState.activeSession

    // 1. Active Strict Focus Mode (highest priority — immediately resumes even after reboot!)
    if (activeSession != null && activeSession.isActive) {
        if (uiState.isEmergencyUnlockOpen) {
            EmergencyUnlockOverlay(
                uiState = uiState,
                ownerSignature = viewModel.getOwnerFaceSignature(),
                onClose = viewModel::closeEmergencyUnlock,
                onRefreshPermissions = viewModel::refreshPermissions,
                onOwnerFaceRejected = viewModel::onOwnerFaceRejectedDuringUnlock,
                onDifferentPersonVerified = viewModel::onDifferentPersonFaceVerified,
                onDigitEntered = viewModel::onDigitEntered,
                onBackspace = viewModel::onDigitBackspace,
                onClear = viewModel::onDigitClear
            )
        } else {
            ActiveFocusScreen(
                session = activeSession,
                pomodoroPhase = uiState.pomodoroPhase,
                tasks = tasks,
                onToggleTaskComplete = viewModel::toggleTaskComplete,
                onOpenEmergencyUnlock = viewModel::openEmergencyUnlock
            )
        }
        return
    }

    // 2. First-Time Strict Setup (Permissions + Owner Face Enrollment)
    if (!uiState.isOnboardingComplete || !uiState.hasOwnerFaceEnrolled) {
        OnboardingScreen(
            uiState = uiState,
            onRefreshPermissions = viewModel::refreshPermissions,
            onNextStep = { viewModel.setOnboardingStep(1) },
            onPrevStep = { viewModel.setOnboardingStep(0) },
            onOwnerFaceEnrolled = viewModel::onOwnerFaceEnrolled
        )
        return
    }

    // 3. Main Adaptive Study Workspace (NavigationBar on handheld, NavigationRail on wide screens)
    val navItems = listOf(
        Triple(MainTab.FOCUS, "Focus", Icons.Filled.Timer to Icons.Outlined.Timer),
        Triple(MainTab.TASKS, "Tasks", Icons.Filled.Checklist to Icons.Outlined.Checklist),
        Triple(MainTab.APPS, "Shield", Icons.Filled.Apps to Icons.Outlined.Apps)
    )

    FocusAtmosphereBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp

            if (useNavRail) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavigationRail(
                            containerColor = DeepIndigoSurface.copy(alpha = 0.85f)
                        ) {
                            navItems.forEach { (tab, label, icons) ->
                                val selected = uiState.selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = PearlInk,
                                        indicatorColor = RoyalViolet.copy(alpha = 0.35f),
                                        unselectedIconColor = MutedLavenderInk,
                                        unselectedTextColor = MutedLavenderInk
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }

                        MainTabContent(
                            uiState = uiState,
                            tasks = tasks,
                            todayMinutes = todayMinutes,
                            todaySessions = todaySessions,
                            viewModel = viewModel
                        )
                    }
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        NavigationBar(
                            containerColor = DeepIndigoSurface.copy(alpha = 0.94f),
                            tonalElevation = 0.dp
                        ) {
                            navItems.forEach { (tab, label, icons) ->
                                val selected = uiState.selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = PearlInk,
                                        indicatorColor = RoyalViolet.copy(alpha = 0.32f),
                                        unselectedIconColor = MutedLavenderInk,
                                        unselectedTextColor = MutedLavenderInk
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        MainTabContent(
                            uiState = uiState,
                            tasks = tasks,
                            todayMinutes = todayMinutes,
                            todaySessions = todaySessions,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    uiState: com.example.viewmodel.FocusUiState,
    tasks: List<com.example.data.StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    viewModel: FocusViewModel
) {
    when (uiState.selectedTab) {
        MainTab.FOCUS -> DashboardScreen(
            uiState = uiState,
            tasks = tasks,
            todayMinutes = todayMinutes,
            todaySessions = todaySessions,
            onSetHours = viewModel::setSelectedHours,
            onSetMinutes = viewModel::setSelectedMinutes,
            onApplyPreset = viewModel::applyDurationPreset,
            onTogglePomodoro = viewModel::togglePomodoro,
            onSelectTask = viewModel::selectTaskForSession,
            onStartFocus = viewModel::startFocusSession,
            onDismissCompletion = viewModel::dismissCompletionBanner,
            onRefreshPermissions = viewModel::refreshPermissions,
            onOpenTasksTab = { viewModel.selectTab(MainTab.TASKS) },
            onOpenAppsTab = { viewModel.selectTab(MainTab.APPS) }
        )

        MainTab.TASKS -> TasksScreen(
            tasks = tasks,
            selectedTaskId = uiState.selectedTaskId,
            onAddTask = viewModel::addTask,
            onToggleComplete = viewModel::toggleTaskComplete,
            onDeleteTask = viewModel::deleteTask,
            onFocusTask = viewModel::launchFocusForTask
        )

        MainTab.APPS -> BlockedAppsScreen(
            uiState = uiState,
            onToggleAppBlocked = viewModel::toggleAppBlocked,
            onToggleAppWhitelisted = viewModel::toggleAppWhitelisted,
            onToggleCategoryBlocked = viewModel::toggleCategoryBlocked,
            onSetStrictBlockAllMode = viewModel::setStrictBlockAllMode,
            onSetSuppressNotifications = viewModel::setSuppressNotifications,
            onSearchQueryChange = viewModel::setAppSearchQuery,
            onCategoryFilterChange = viewModel::setAppCategoryFilter,
            onOpenReEnrollFace = { viewModel.setReEnrollFaceOpen(true) },
            onCloseReEnrollFace = { viewModel.setReEnrollFaceOpen(false) },
            onOwnerFaceReEnrolled = viewModel::onOwnerFaceEnrolled
        )
    }
}
