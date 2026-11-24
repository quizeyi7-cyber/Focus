package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppIconCache
import com.example.system.FocusMonitorService
import com.example.system.FocusOverlayController
import com.example.system.FocusWatchdogReceiver
import com.example.system.PermissionHelper
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.screens.ActiveFocusScreen
import com.example.ui.screens.BlockedAppsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmergencyUnlockOverlay
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.FocusTheme
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.FocusUiState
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
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isLightTheme = uiState.selectedTheme.isLight

            // Dynamically adapt system status/navigation bar contrast to active theme (dark vs Arctic Frost)
            SideEffect {
                if (isLightTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        )
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    )
                }
            }

            FocusTheme(appTheme = uiState.selectedTheme) {
                FocusAppRoot(
                    uiState = uiState,
                    viewModel = viewModel,
                    onExitWhenIdle = {
                        if (!viewModel.repository.lockStore.isSessionActive() &&
                            !PermissionHelper.isDefaultHomeLauncher(this)
                        ) {
                            finishAndRemoveTask()
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (viewModel.repository.lockStore.isSessionActive()) {
            suppressReturnTransition()
        }
    }

    override fun onResume() {
        super.onResume()
        FocusOverlayController.onMainActivityResumed(this)
        if (viewModel.repository.lockStore.isSessionActive()) {
            suppressReturnTransition()
        }
        PermissionHelper.clearExternalNavigationFlag()
        viewModel.refreshPermissions()
    }

    override fun onPause() {
        FocusOverlayController.isMainActivityResumed = false
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        val store = viewModel.repository.lockStore
        if (!store.isSessionActive()) {
            // Zero background footprint when Focus mode is OFF
            FocusWatchdogReceiver.cancel(applicationContext)
            FocusMonitorService.stopIfInactive(applicationContext)

            // Auto-close cleanly when leaving Focus while Focus mode is NOT enabled
            // (skipped if rotating, returning from Settings/Permissions, or serving as Default Home Launcher)
            if (!isChangingConfigurations &&
                !PermissionHelper.isReturningFromExternalNavigation() &&
                !PermissionHelper.isDefaultHomeLauncher(applicationContext)
            ) {
                finishAndRemoveTask()
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            AppIconCache.trim()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val store = viewModel.repository.lockStore
        if (store.isSessionActive()) {
            FocusOverlayController.isMainActivityResumed = false
            FocusMonitorService.start(applicationContext)
            // Respect active phone calls AND intentional launches of manually allowed study apps
            val isOpeningAllowedAppOrCall =
                PermissionHelper.isPhoneCallActiveOrRinging(applicationContext) ||
                    PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L)

            val isDefaultHome = PermissionHelper.isDefaultHomeLauncher(applicationContext)
            val hasAccessibilityGuard =
                PermissionHelper.isAccessibilityServiceEnabled(applicationContext)

            // When Focus is NOT the default Home Launcher, immediately engage the shield on Home press
            // so the external system launcher can never be used to open disallowed apps!
            if (!isOpeningAllowedAppOrCall && (!isDefaultHome || (store.lockInsideFocusApp && !hasAccessibilityGuard))) {
                FocusOverlayController.interceptDisallowedApp(
                    context = applicationContext,
                    title = "Focus Cannot Be Closed",
                    subtitle = "Strict Lock keeps Focus open until your study timer ends.",
                    blockedPackage = if (!isDefaultHome) "external_home_leave" else null,
                    autoHideMs = 1_400L
                )
            }
        }
    }

    private fun suppressReturnTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}

@Composable
private fun FocusAppRoot(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    onExitWhenIdle: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val todayMinutes by viewModel.todayFocusMinutes.collectAsStateWithLifecycle()
    val todaySessions by viewModel.todayCompletedSessions.collectAsStateWithLifecycle()

    val activeSession = uiState.activeSession

    // 1. Active Strict Focus Mode (highest priority — immediately resumes even after reboot or Home press)
    if (activeSession != null && activeSession.isActive) {
        if (uiState.isEmergencyUnlockOpen) {
            EmergencyUnlockOverlay(
                uiState = uiState,
                ownerProfile = viewModel.getOwnerFaceProfile(),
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
                allowedApps = uiState.allowedApps,
                isDefaultHomeLauncher = uiState.permissions.isDefaultHomeLauncher,
                onToggleTaskComplete = viewModel::toggleTaskComplete,
                onOpenEmergencyUnlock = viewModel::openEmergencyUnlock
            )
        }
        return
    }

    // 2. First-Time Strict Setup (Mandatory Permissions Gate + Fast Multi-Angle Owner Face Enrollment)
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

    // Back press handling when Focus is NOT active
    if (uiState.isFocusHubOpen) {
        BackHandler(enabled = true) {
            when {
                uiState.isReEnrollFaceOpen -> viewModel.setReEnrollFaceOpen(false)
                uiState.selectedTab != MainTab.FOCUS -> viewModel.selectTab(MainTab.FOCUS)
                else -> viewModel.setFocusHubOpen(false)
            }
        }
    } else {
        val hasHomeOverlayOrEditMode = uiState.isSmartSearchOpen ||
            uiState.isAppLibraryOpen ||
            uiState.isLauncherEditMode

        if (hasHomeOverlayOrEditMode) {
            BackHandler(enabled = true) {
                when {
                    uiState.isSmartSearchOpen -> viewModel.setSmartSearchOpen(false)
                    uiState.isAppLibraryOpen -> viewModel.setAppLibraryOpen(false)
                    uiState.isLauncherEditMode -> viewModel.setLauncherEditMode(false)
                }
            }
        } else if (!uiState.permissions.isDefaultHomeLauncher) {
            BackHandler(enabled = true) { onExitWhenIdle() }
        }
    }

    val dockPackages = androidx.compose.runtime.remember(
        uiState.homeDrawerApps,
        uiState.launcherPrefs.dockPackages
    ) {
        viewModel.resolveDockPackages(
            allApps = uiState.homeDrawerApps,
            savedDock = uiState.launcherPrefs.dockPackages
        )
    }

    androidx.compose.animation.AnimatedContent(
        targetState = uiState.isFocusHubOpen,
        transitionSpec = {
            if (targetState) {
                // Opening Focus App from Home Launcher: spring zoom-in + fade
                (androidx.compose.animation.scaleIn(
                    initialScale = 0.91f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.82f,
                        stiffness = 480f
                    )
                ) + androidx.compose.animation.fadeIn(tween(180)))
                    .togetherWith(
                        androidx.compose.animation.scaleOut(
                            targetScale = 1.04f,
                            animationSpec = tween(180)
                        ) + androidx.compose.animation.fadeOut(tween(150))
                    )
            } else {
                // Returning from Focus App to Home Launcher: smooth zoom-out to home
                (androidx.compose.animation.scaleIn(
                    initialScale = 1.03f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.85f,
                        stiffness = 460f
                    )
                ) + androidx.compose.animation.fadeIn(tween(180)))
                    .togetherWith(
                        androidx.compose.animation.scaleOut(
                            targetScale = 0.90f,
                            animationSpec = tween(170)
                        ) + androidx.compose.animation.fadeOut(tween(140))
                    )
            }
        },
        label = "launcher_to_focus_app_transition"
    ) { isFocusAppOpen ->
        if (!isFocusAppOpen) {
            // Pure Android Home Launcher (NO Focus/Tasks/Shield/Settings bottom navigation bar on Home Screen!)
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    DashboardScreen(
                        uiState = uiState,
                        tasks = tasks,
                        todayMinutes = todayMinutes,
                        todaySessions = todaySessions,
                        dockPackages = dockPackages,
                        onSetHours = viewModel::setSelectedHours,
                        onSetMinutes = viewModel::setSelectedMinutes,
                        onApplyPreset = viewModel::applyDurationPreset,
                        onTogglePomodoro = viewModel::togglePomodoro,
                        onSelectTask = viewModel::selectTaskForSession,
                        onStartFocus = viewModel::startFocusSession,
                        onDismissCompletion = viewModel::dismissCompletionBanner,
                        onOpenTasksTab = { viewModel.setFocusHubOpen(true, MainTab.TASKS) },
                        onOpenAppsTab = { viewModel.setFocusHubOpen(true, MainTab.APPS) },
                        onOpenSettingsTab = { viewModel.setFocusHubOpen(true, MainTab.SETTINGS) },
                        onHomeDrawerQueryChange = viewModel::setHomeDrawerQuery,
                        onHomeCategoryFilterChange = viewModel::setHomeCategoryFilter,
                        onSetFocusHubOpen = { open -> viewModel.setFocusHubOpen(open, MainTab.FOCUS) },
                        onSetSmartSearchOpen = viewModel::setSmartSearchOpen,
                        onSetAppLibraryOpen = viewModel::setAppLibraryOpen,
                        onSetLauncherEditMode = viewModel::setLauncherEditMode,
                        onToggleAppAllowed = viewModel::toggleAppAllowed,
                        onTogglePinToDock = viewModel::togglePinToDock,
                        onSwapHomeAppOrder = viewModel::swapHomeAppOrder,
                        onMoveHomeAppStep = viewModel::moveHomeAppStep,
                        onMoveHomeAppToPage = viewModel::moveHomeAppToPage,
                        onRecordAppLaunched = viewModel::recordAppLaunched,
                        onSetWallpaperStyle = viewModel::setWallpaperStyle,
                        onSetIconPack = viewModel::setIconPack,
                        onSetIconSize = viewModel::setIconSize,
                        onSetGridColumns = viewModel::setGridColumns,
                        onSetShowAppLabels = viewModel::setShowAppLabels,
                        onSetWidgetSize = viewModel::setWidgetSize,
                        onToggleBuiltInWidget = viewModel::toggleBuiltInWidget,
                        onSelectTheme = viewModel::selectTheme,
                        onSetActiveAppWidgetId = viewModel::setActiveAppWidgetId,
                        onSetShowSmartFolders = viewModel::setShowSmartFolders,
                        onCreateCustomFolder = viewModel::createCustomFolder,
                        onDeleteCustomFolder = viewModel::deleteCustomFolder,
                        onAssignAppToFolder = viewModel::assignAppToFolder,
                        onResetToSmartLauncherOrder = viewModel::resetToSmartLauncherOrder,
                        onSetDrawerStyle = viewModel::setDrawerStyle,
                        onSetDrawerSort = viewModel::setDrawerSort,
                        onSetSearchBarPosition = viewModel::setSearchBarPosition,
                        onSetDoubleTapAction = viewModel::setDoubleTapAction,
                        onSetLockDesktopLayout = viewModel::setLockDesktopLayout,
                        onSetCustomAppLabel = viewModel::setCustomAppLabel,
                        onToggleHiddenApp = viewModel::toggleHiddenApp,
                        onSetHiddenPackagesBatch = viewModel::setHiddenPackagesBatch,
                        onSetShowHiddenApps = viewModel::setShowHiddenApps,
                        onExportSupernovaBackup = viewModel::exportSupernovaBackup,
                        onImportSupernovaBackup = viewModel::importSupernovaBackup
                    )
                }
            }
        } else {
            FocusAtmosphereBackground {
            // Inside Focus App (4 Tabs: Focus, Tasks, Shield, Settings — only shown when Focus App is opened!)
            val navItems = listOf(
                Triple(MainTab.FOCUS, "Focus", Icons.Rounded.Home to Icons.Outlined.Home),
                Triple(MainTab.TASKS, "Tasks", Icons.Rounded.FactCheck to Icons.Outlined.FactCheck),
                Triple(MainTab.APPS, "Shield", Icons.Rounded.Shield to Icons.Outlined.Shield),
                Triple(MainTab.SETTINGS, "Settings", Icons.Rounded.Settings to Icons.Outlined.Settings)
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 660.dp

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
                                containerColor = palette.navBarSurface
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
                                        label = {
                                            Text(
                                                text = label,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Visible
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = if (palette.isLight) palette.accent else Color.White,
                                            selectedTextColor = if (palette.isLight) palette.accent else palette.inkPrimary,
                                            indicatorColor = palette.accent.copy(alpha = if (palette.isLight) 0.16f else 0.30f),
                                            unselectedIconColor = palette.inkSecondary,
                                            unselectedTextColor = palette.inkSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }

                            FocusAppTabContent(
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
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.8.dp)
                                        .background(palette.border.copy(alpha = 0.50f))
                                )
                                NavigationBar(
                                    containerColor = palette.navBarSurface,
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
                                            label = {
                                                Text(
                                                    text = label,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Visible
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = if (palette.isLight) palette.accent else Color.White,
                                                selectedTextColor = if (palette.isLight) palette.accent else palette.inkPrimary,
                                                indicatorColor = palette.accent.copy(alpha = if (palette.isLight) 0.15f else 0.28f),
                                                unselectedIconColor = palette.inkSecondary,
                                                unselectedTextColor = palette.inkSecondary
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            FocusAppTabContent(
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
    }
}

@Composable
private fun FocusAppTabContent(
    uiState: FocusUiState,
    tasks: List<com.example.data.StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    viewModel: FocusViewModel
) {
    Crossfade(
        targetState = uiState.selectedTab,
        animationSpec = tween(durationMillis = 180),
        label = "focus_app_tab_crossfade"
    ) { tab ->
        when (tab) {
            MainTab.FOCUS -> com.example.ui.screens.FocusSanctuaryScreen(
                uiState = uiState,
                tasks = tasks,
                todayMinutes = todayMinutes,
                todaySessions = todaySessions,
                onReturnToHomeLauncher = { viewModel.setFocusHubOpen(false) },
                onSetHours = viewModel::setSelectedHours,
                onSetMinutes = viewModel::setSelectedMinutes,
                onApplyPreset = viewModel::applyDurationPreset,
                onTogglePomodoro = viewModel::togglePomodoro,
                onSelectTask = viewModel::selectTaskForSession,
                onOpenTasksTab = { viewModel.selectTab(MainTab.TASKS) },
                onOpenAppsTab = { viewModel.selectTab(MainTab.APPS) },
                onOpenSettingsTab = { viewModel.selectTab(MainTab.SETTINGS) },
                onStartFocus = viewModel::startFocusSession
            )

            MainTab.TASKS -> TasksScreen(
                tasks = tasks,
                selectedTaskId = uiState.selectedTaskId,
                onAddTask = viewModel::addTask,
                onUpdateTask = viewModel::updateTask,
                onToggleComplete = viewModel::toggleTaskComplete,
                onDeleteTask = viewModel::deleteTask,
                onClearCompleted = viewModel::clearCompletedTasks,
                onFocusTask = viewModel::launchFocusForTask
            )

            MainTab.APPS -> BlockedAppsScreen(
                uiState = uiState,
                onToggleAppAllowed = viewModel::toggleAppAllowed,
                onSetCategoryAllowed = viewModel::setCategoryAllowed,
                onBlockAllApps = viewModel::blockAllApps,
                onSearchQueryChange = viewModel::setAppSearchQuery,
                onCategoryFilterChange = viewModel::setAppCategoryFilter,
                onStatusFilterChange = viewModel::setAppStatusFilter,
                onOpenSettingsTab = { viewModel.selectTab(MainTab.SETTINGS) }
            )

            MainTab.SETTINGS -> SettingsScreen(
                uiState = uiState,
                onSelectTheme = viewModel::selectTheme,
                onSetWallpaperStyle = viewModel::setWallpaperStyle,
                onSetIconPack = viewModel::setIconPack,
                onSetIconSize = viewModel::setIconSize,
                onSetGridColumns = viewModel::setGridColumns,
                onSetShowAppLabels = viewModel::setShowAppLabels,
                onSetWidgetSize = viewModel::setWidgetSize,
                onSetLockInsideFocusApp = viewModel::setLockInsideFocusApp,
                onSetSuppressNotifications = viewModel::setSuppressNotifications,
                onRefreshPermissions = viewModel::refreshPermissions,
                onOpenReEnrollFace = { viewModel.setReEnrollFaceOpen(true) },
                onCloseReEnrollFace = { viewModel.setReEnrollFaceOpen(false) },
                onOwnerFaceReEnrolled = viewModel::onOwnerFaceEnrolled
            )
        }
    }
}
