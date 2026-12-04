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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QueryStats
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.data.AppIconCache
import com.example.data.FocusSessionLog
import com.example.system.FocusMonitorService
import com.example.system.FocusOverlayController
import com.example.system.FocusWatchdogReceiver
import com.example.system.PermissionHelper
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.screens.ActiveFocusScreen
import com.example.ui.screens.BlockedAppsScreen
import com.example.ui.screens.FocusSanctuaryScreen
import com.example.ui.screens.InsightsScreen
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

    @Volatile
    private var userLeftActivityWhenIdle: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userLeftActivityWhenIdle = false
        FocusOverlayController.onMainActivityCreated(this)
        if (handleHomeIntentWhenFocusInactive(intent)) {
            return
        }
        handleIncomingBrowserUrlIntent(intent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        } else {
                            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        }
                }
            } catch (_: Exception) {
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isLightTheme = uiState.selectedTheme.isLight

            // Only update system bar contrast when theme lightness actually changes
            LaunchedEffect(isLightTheme) {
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
                        if (!viewModel.repository.lockStore.isSessionActiveFast()) {
                            autoCloseBackgroundResourcesAndTask(finishTask = true)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        userLeftActivityWhenIdle = false
        FocusOverlayController.onMainActivityCreated(this)
        setIntent(intent)
        if (handleHomeIntentWhenFocusInactive(intent)) {
            return
        }
        handleIncomingBrowserUrlIntent(intent)
        if (viewModel.repository.lockStore.isSessionActiveFast()) {
            suppressReturnTransition()
        }
    }

    private fun handleIncomingBrowserUrlIntent(intent: Intent?) {
        if (intent == null) return

        val forceOpenStudyBrowser =
            intent.getBooleanExtra(FocusOverlayController.EXTRA_OPEN_STUDY_BROWSER, false) ||
                intent.hasCategory(Intent.CATEGORY_APP_BROWSER) ||
                intent.component?.className?.endsWith("FocusStudyBrowserAlias") == true ||
                intent.action == Intent.ACTION_WEB_SEARCH

        var targetUrl: String? = null
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val scheme = intent.data?.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") {
                    targetUrl = intent.dataString
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                targetUrl = intent.getStringExtra(android.app.SearchManager.QUERY)
            }
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                if (!sharedText.isNullOrBlank()) {
                    val urlMatch = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
                        .find(sharedText)?.value
                    targetUrl = urlMatch ?: sharedText
                }
            }
        }

        if (forceOpenStudyBrowser || !targetUrl.isNullOrBlank()) {
            intent.removeExtra(FocusOverlayController.EXTRA_OPEN_STUDY_BROWSER)
            viewModel.openStudyBrowser(targetUrl)
        }
    }

    private fun handleHomeIntentWhenFocusInactive(intent: Intent?): Boolean {
        val isHomeCategory = intent?.hasCategory(Intent.CATEGORY_HOME) == true &&
            intent.component?.className?.endsWith("FocusHomeLauncherAlias") == true
        val isActive = viewModel.repository.lockStore.isSessionActiveFast()
        if (isHomeCategory && !isActive) {
            PermissionHelper.restoreAndLaunchSystemHomeLauncher(
                context = applicationContext,
                launchSystemHome = true
            )
            autoCloseBackgroundResourcesAndTask(finishTask = true)
            return true
        }
        return false
    }

    override fun onStart() {
        super.onStart()
        userLeftActivityWhenIdle = false
        FocusOverlayController.onMainActivityResumed(this)
    }

    override fun onResume() {
        super.onResume()
        userLeftActivityWhenIdle = false
        FocusOverlayController.onMainActivityResumed(this)
        if (!PermissionHelper.isInAllowedAppLaunchGrace(windowMs = 1_200L)) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
        }
        val active = viewModel.repository.lockStore.isSessionActiveFast()
        val appCtx = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            PermissionHelper.setFocusHomeLauncherEnabled(appCtx, enabled = active)
            if (!active) {
                FocusMonitorService.stopIfInactive(appCtx)
            }
        }
        if (active) {
            suppressReturnTransition()
            if (FocusOverlayController.consumePendingOpenStudyBrowserRequest()) {
                viewModel.openStudyBrowser()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInMultiWindowMode) {
                com.example.system.FocusGuardAccessibilityService.activeInstance
                    ?.forceCollapseAllFloatingWindows(null)
                FocusOverlayController.bringFocusToFront(applicationContext, forceFullscreen = true)
            }
        } else {
            FocusOverlayController.consumePendingOpenStudyBrowserRequest()
        }
        viewModel.onActivityResumedRefresh()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        FocusOverlayController.onMainActivityWindowFocusChanged(this, hasFocus)
        if (hasFocus && viewModel.repository.lockStore.isSessionActiveFast()) {
            if (!PermissionHelper.isInAllowedAppLaunchGrace(windowMs = 1_200L)) {
                PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            }
            if (FocusOverlayController.consumePendingOpenStudyBrowserRequest()) {
                viewModel.openStudyBrowser()
            }
        } else if (!hasFocus && viewModel.repository.lockStore.isSessionActiveFast()) {
            // In Android Multi-Resume, MainActivity stays in onResume() when an OEM Floating Bar,
            // Edge Panel, or Pop-up Freeform Window appears on top, but loses window focus immediately.
            // Do not trigger if the user just tapped an Allowed App or Print/PDF dialog.
            if (PermissionHelper.isInAllowedAppLaunchGrace() ||
                PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L) ||
                PermissionHelper.getCurrentlyAllowedForegroundPackage() != null
            ) {
                return
            }
            window.decorView.postDelayed({
                if (!hasWindowFocus() &&
                    FocusOverlayController.isMainActivityResumed &&
                    viewModel.repository.lockStore.isSessionActiveFast() &&
                    !PermissionHelper.isPhoneCallActiveOrRinging(applicationContext) &&
                    !PermissionHelper.isInAllowedAppLaunchGrace() &&
                    !PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L) &&
                    PermissionHelper.getCurrentlyAllowedForegroundPackage() == null
                ) {
                    com.example.system.FocusGuardAccessibilityService.activeInstance
                        ?.inspectAndCloseFloatingOrDisallowedWindows(forceScan = true)
                }
            }, 90L)
        }
    }

    override fun onMultiWindowModeChanged(
        isInMultiWindowMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        if (isInMultiWindowMode && viewModel.repository.lockStore.isSessionActiveFast()) {
            com.example.system.FocusGuardAccessibilityService.activeInstance
                ?.forceCollapseAllFloatingWindows(null)
            FocusOverlayController.interceptDisallowedApp(
                context = applicationContext,
                blockedPackage = "floating_window_bypass",
                title = "Split-Screen & Pop-up Disabled",
                subtitle = "Focus Sanctuary stays full-screen until your active session finishes.",
                isFloatingOrMultiWindow = true
            )
        }
    }

    override fun onPause() {
        FocusOverlayController.onMainActivityPaused(applicationContext)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        val store = viewModel.repository.lockStore
        if (!store.isSessionActiveFast()) {
            val isOpeningPermissionSettings =
                PermissionHelper.isReturningFromExternalNavigation(windowMs = 60_000L)
            val shouldCloseFromBackground =
                userLeftActivityWhenIdle && !isChangingConfigurations && !isOpeningPermissionSettings
            autoCloseBackgroundResourcesAndTask(finishTask = shouldCloseFromBackground)
            if (!isChangingConfigurations && !isOpeningPermissionSettings) {
                window.decorView.postDelayed({
                    if (!FocusOverlayController.isMainActivityResumed &&
                        !store.isSessionActiveFast() &&
                        !isChangingConfigurations &&
                        !PermissionHelper.isReturningFromExternalNavigation(windowMs = 60_000L)
                    ) {
                        autoCloseBackgroundResourcesAndTask(finishTask = true)
                    }
                }, 350L)
            }
        }
    }

    override fun onDestroy() {
        FocusOverlayController.onMainActivityDestroyed(this)
        val store = viewModel.repository.lockStore
        if (!store.isSessionActiveFast() && !isChangingConfigurations) {
            autoCloseBackgroundResourcesAndTask(finishTask = false)
        }
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        when {
            level >= TRIM_MEMORY_BACKGROUND -> AppIconCache.trim()
            level >= TRIM_MEMORY_RUNNING_LOW -> AppIconCache.trimHalf()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val store = viewModel.repository.lockStore
        if (store.isSessionActiveFast()) {
            FocusOverlayController.onMainActivityPaused(applicationContext)
            FocusMonitorService.start(applicationContext)
            val isOpeningAllowedAppOrCall =
                PermissionHelper.isPhoneCallActiveOrRinging(applicationContext) ||
                    PermissionHelper.isInAllowedAppLaunchGrace() ||
                    PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L) ||
                    PermissionHelper.getCurrentlyAllowedForegroundPackage() != null

            // When Focus is already set as Default Home Launcher, pressing Home routes straight back to Focus,
            // and tapping an Allowed App tile launches that allowed app. Only schedule a fallback intercept
            // when Focus is NOT the Default Home Launcher and the user pressed Home to escape to an external launcher.
            if (!isOpeningAllowedAppOrCall && !PermissionHelper.isDefaultHomeLauncher(applicationContext)) {
                window.decorView.postDelayed({
                    if (!FocusOverlayController.isMainActivityResumed &&
                        store.isSessionActiveFast() &&
                        !PermissionHelper.isPhoneCallActiveOrRinging(applicationContext) &&
                        !PermissionHelper.isInAllowedAppLaunchGrace() &&
                        !PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L) &&
                        PermissionHelper.getCurrentlyAllowedForegroundPackage() == null
                    ) {
                        FocusOverlayController.interceptDisallowedApp(
                            context = applicationContext,
                            blockedPackage = "external_home_leave"
                        )
                    }
                }, 140L)
            }
        } else if (!PermissionHelper.isReturningFromExternalNavigation(windowMs = 60_000L)) {
            // Focus is inactive and user is leaving/minimizing the app -> mark for clean exit
            userLeftActivityWhenIdle = true
            autoCloseBackgroundResourcesAndTask(finishTask = true)
        }
    }

    /**
     * Stops all background services, alarms, overlays, and dormant listeners when Focus is inactive,
     * and optionally removes the activity task from the background / Recents.
     */
    private fun autoCloseBackgroundResourcesAndTask(finishTask: Boolean) {
        val appCtx = applicationContext
        Thread {
            PermissionHelper.setFocusHomeLauncherEnabled(appCtx, enabled = false)
        }.start()
        FocusOverlayController.forceRemoveAnchor(appCtx)
        FocusWatchdogReceiver.cancel(appCtx)
        com.example.system.FocusGuardAccessibilityService.activeInstance?.enterDormantMode()
        FocusMonitorService.stop(appCtx, closeTasks = finishTask)
        AppIconCache.trim()
        if (finishTask) {
            if (!isFinishing) {
                try {
                    finishAndRemoveTask()
                } catch (_: Exception) {
                    finish()
                }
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
    val recentSessions by viewModel.recentSessions.collectAsStateWithLifecycle()
    val todayMinutes by viewModel.todayFocusMinutes.collectAsStateWithLifecycle()
    val todaySessions by viewModel.todayCompletedSessions.collectAsStateWithLifecycle()

    val activeSession = uiState.activeSession

    // 1. Active Strict Focus Mode (highest priority — runs until timer completes, then automatically unlocks & restores System Home Launcher)
    if (activeSession != null && activeSession.isActive) {
        val totalHealthyTrees = remember(recentSessions, todaySessions) {
            maxOf(recentSessions.count { it.completedNaturally }, todaySessions)
        }
        val totalFocusHoursText = remember(recentSessions, todayMinutes) {
            val totalFocusMinutes = maxOf(
                recentSessions.sumOf { it.actualDurationMinutes },
                todayMinutes
            )
            String.format(java.util.Locale.US, "%.1fh", totalFocusMinutes / 60f)
        }
        ActiveFocusScreen(
            session = activeSession,
            pomodoroPhase = uiState.pomodoroPhase,
            tasks = tasks,
            allowedApps = uiState.allowedApps,
            selectedTreeSpecies = uiState.selectedTreeSpecies,
            onToggleTaskComplete = viewModel::toggleTaskComplete,
            totalHealthyTrees = totalHealthyTrees,
            totalFocusHoursText = totalFocusHoursText,
            dailyStreakDays = maxOf(1, todaySessions),
            recentSessions = recentSessions,
            isStudyBrowserOpen = uiState.isActiveFocusBrowserOpen,
            studyBrowserInitialUrl = uiState.studyBrowserInitialUrl,
            onOpenStudyBrowser = { viewModel.openStudyBrowser() },
            onCloseStudyBrowser = viewModel::closeActiveFocusBrowser
        )
        return
    }

    // 2. First-Time Strict Setup (1-Step Permissions Gate — no Face Scan required)
    if (!uiState.isOnboardingComplete) {
        OnboardingScreen(
            uiState = uiState,
            onRefreshPermissions = viewModel::refreshPermissions,
            onCompleteOnboarding = viewModel::completeOnboarding
        )
        return
    }

    // Back press handling inside the Focus App
    BackHandler(enabled = true) {
        when {
            uiState.isReEnrollFaceOpen -> viewModel.setReEnrollFaceOpen(false)
            uiState.selectedTab != MainTab.FOCUS -> viewModel.selectTab(MainTab.FOCUS)
            else -> onExitWhenIdle()
        }
    }

    FocusAtmosphereBackground {
        val navItems = remember {
            listOf(
                Triple(MainTab.FOCUS, "Focus", Icons.Rounded.Home to Icons.Outlined.Home),
                Triple(MainTab.TASKS, "Tasks", Icons.Rounded.FactCheck to Icons.Outlined.FactCheck),
                Triple(MainTab.INSIGHTS, "Insights", Icons.Rounded.QueryStats to Icons.Outlined.QueryStats),
                Triple(MainTab.APPS, "Shield", Icons.Rounded.Shield to Icons.Outlined.Shield),
                Triple(MainTab.SETTINGS, "Settings", Icons.Rounded.Settings to Icons.Outlined.Settings)
            )
        }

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
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.10f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.65f,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "nav_rail_icon_scale"
                                )
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label,
                                            modifier = Modifier.padding(vertical = 1.dp)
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
                            recentSessions = recentSessions,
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
                                    .height(1.dp)
                                    .background(
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            colors = listOf(
                                                palette.emerald.copy(alpha = 0.22f),
                                                palette.gold.copy(alpha = 0.52f),
                                                palette.emerald.copy(alpha = 0.22f)
                                            )
                                        )
                                    )
                            )
                            val density = LocalDensity.current
                            val navLabelFontSize = with(density) {
                                if (fontScale > 1.12f) 10.5.dp.toSp() else 11.5.sp
                            }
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
                                                fontSize = navLabelFontSize,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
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
                            recentSessions = recentSessions,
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
private fun FocusAppTabContent(
    uiState: FocusUiState,
    tasks: List<com.example.data.StudyTask>,
    recentSessions: List<FocusSessionLog>,
    todayMinutes: Int,
    todaySessions: Int,
    viewModel: FocusViewModel
) {
    AnimatedContent(
        targetState = uiState.selectedTab,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            val slideDirection = if (forward) 1 else -1
            (slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                initialOffsetX = { fullWidth -> (fullWidth * 0.08f * slideDirection).toInt() }
            ) + fadeIn(
                animationSpec = tween(durationMillis = 150)
            )).togetherWith(
                slideOutHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    targetOffsetX = { fullWidth -> (-fullWidth * 0.06f * slideDirection).toInt() }
                ) + fadeOut(
                    animationSpec = tween(durationMillis = 110)
                )
            ).using(SizeTransform(clip = false))
        },
        label = "focus_ios_spring_tab_transition"
    ) { tab ->
        when (tab) {
            MainTab.FOCUS -> FocusSanctuaryScreen(
                uiState = uiState,
                tasks = tasks,
                onStepHours = viewModel::stepHours,
                onStepMinutes = viewModel::stepMinutes,
                onSetHours = viewModel::setSelectedHours,
                onSetMinutes = viewModel::setSelectedMinutes,
                onSelectTreeSpecies = viewModel::selectTreeSpecies,
                onTogglePomodoro = viewModel::togglePomodoro,
                onStepPomodoroWork = viewModel::stepPomodoroWorkMinutes,
                onStepPomodoroBreak = viewModel::stepPomodoroBreakMinutes,
                onSetPomodoroWork = viewModel::setPomodoroWorkMinutes,
                onSetPomodoroBreak = viewModel::setPomodoroBreakMinutes,
                onApplyPomodoroPreset = viewModel::applyPomodoroRhythmPreset,
                onSelectTask = viewModel::selectTaskForSession,
                onDismissCompletion = viewModel::dismissCompletionBanner,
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

            MainTab.INSIGHTS -> InsightsScreen(
                sessions = recentSessions,
                tasks = tasks,
                todayMinutes = todayMinutes,
                todaySessions = todaySessions,
                selectedTreeSpecies = uiState.selectedTreeSpecies,
                onOpenTasksTab = { viewModel.selectTab(MainTab.TASKS) },
                onOpenFocusTab = { viewModel.selectTab(MainTab.FOCUS) }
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
                onSetSuppressNotifications = viewModel::setSuppressNotifications,
                onTogglePomodoro = viewModel::togglePomodoro,
                onStepPomodoroWork = viewModel::stepPomodoroWorkMinutes,
                onStepPomodoroBreak = viewModel::stepPomodoroBreakMinutes,
                onApplyPomodoroPreset = viewModel::applyPomodoroRhythmPreset,
                onRefreshPermissions = viewModel::refreshPermissions,
                onDeactivateDeviceAdmin = viewModel::deactivateDeviceAdminForUninstall
            )
        }
    }
}
