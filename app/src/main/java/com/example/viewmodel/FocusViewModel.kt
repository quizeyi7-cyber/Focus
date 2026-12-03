package com.example.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveSessionSnapshot
import com.example.data.FocusRepository
import com.example.data.FocusSessionLog
import com.example.data.InstalledAppInfo
import com.example.data.StudyTask
import com.example.face.OwnerFaceProfile
import com.example.system.FocusMonitorService
import com.example.system.FocusOverlayController
import com.example.system.FocusWatchdogReceiver
import com.example.system.PermissionHelper
import com.example.system.StrictPermissionStatus
import com.example.ui.components.FocusTreeSpecies
import com.example.ui.theme.FocusAppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.security.SecureRandom

enum class MainTab {
    FOCUS,
    TASKS,
    INSIGHTS,
    APPS,
    SETTINGS
}

enum class AppStatusFilter {
    ALL,
    ALLOWED,
    BLOCKED
}

enum class UnlockStage {
    PEER_FACE_SCAN,
    SIX_DIGIT_CODE
}

data class PomodoroPhaseInfo(
    val isBreak: Boolean,
    val cycleNumber: Int,
    val phaseRemainingMs: Long,
    val phaseTotalMs: Long
)

data class FocusUiState(
    val isOnboardingComplete: Boolean = false,
    val onboardingStep: Int = 0, // 0 = Strict Permissions Gate, 1 = Fast 3-Angle Owner Face Scan
    val hasOwnerFaceEnrolled: Boolean = false,
    val permissions: StrictPermissionStatus = StrictPermissionStatus(),
    val selectedTab: MainTab = MainTab.FOCUS,
    val selectedTheme: FocusAppTheme = FocusAppTheme.EMERALD_FOREST,
    val selectedTreeSpecies: FocusTreeSpecies = FocusTreeSpecies.EMERALD_OAK,

    // Dashboard / Focus Sanctuary session configuration
    val selectedHours: Int = 0,
    val selectedMinutes: Int = 25,
    val pomodoroEnabled: Boolean = false,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val selectedTaskId: Long? = null,

    // Active strict session
    val activeSession: ActiveSessionSnapshot? = null,
    val pomodoroPhase: PomodoroPhaseInfo? = null,
    val showCompletionBanner: Boolean = false,
    val lastCompletedMinutes: Int = 0,

    // Emergency Unlock (Other Person Live Anti-Spoof Face + 6-Digit Code)
    val isEmergencyUnlockOpen: Boolean = false,
    val unlockStage: UnlockStage = UnlockStage.PEER_FACE_SCAN,
    val generatedSixDigitCode: String = "",
    val enteredSixDigits: String = "",
    val unlockErrorMessage: String? = null,
    val ownerFaceRejectedCount: Int = 0,

    // Re-enroll face modal (only available when NOT locked)
    val isReEnrollFaceOpen: Boolean = false,

    // In-Built Focus Study Browser (available in main tab & during active Strict Focus Mode)
    val isActiveFocusBrowserOpen: Boolean = false,
    val studyBrowserInitialUrl: String? = null,

    // Allow-Only App Shield (ALL apps blocked by default; external browsers permanently blocked)
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val appSearchQuery: String = "",
    val selectedAppCategory: String = "All",
    val appStatusFilter: AppStatusFilter = AppStatusFilter.ALL,
    val lockInsideFocusApp: Boolean = true,
    val suppressNotifications: Boolean = true
) {
    val totalSelectedMinutes: Int = selectedHours * 60 + selectedMinutes

    val allowedApps: List<InstalledAppInfo> by lazy(LazyThreadSafetyMode.NONE) {
        installedApps.filter { it.isAllowed }
    }

    val allowedAppsCount: Int by lazy(LazyThreadSafetyMode.NONE) {
        installedApps.count { it.isAllowed }
    }

    val blockedAppsCount: Int
        get() = (installedApps.size - allowedAppsCount).coerceAtLeast(0)
}

class FocusViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val repository = FocusRepository(appContext)
    private val secureRandom = SecureRandom()
    private var sessionTickerJob: Job? = null

    val tasks: StateFlow<List<StudyTask>> = repository.allTasks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentSessions: StateFlow<List<FocusSessionLog>> = repository.recentSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val todayFocusMinutes: StateFlow<Int> = repository.observeTodayFocusMinutes().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val todayCompletedSessions: StateFlow<Int> = repository.observeTodayCompletedSessions().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()
    private var lastPermissionRefreshElapsedMs: Long = 0L
    private var hasScannedFreshAppsInSession: Boolean = false

    init {
        val store = repository.lockStore
        val initialActive = if (store.isSessionActiveFast()) {
            store.getActiveSessionSnapshot().takeIf { it.isActive }
        } else {
            null
        }
        val initialTheme = FocusAppTheme.fromId(store.selectedThemeId)
        val initialTreeSpecies = FocusTreeSpecies.fromId(store.selectedTreeSpeciesId)
        val isOnboarded = store.isOnboardingComplete
        val initialCachedApps = repository.appsProvider.getCachedAppsSnapshot(store.getAllowedPackages())

        // Optimistic initial permission & cached apps state so the first frame renders in <2ms
        // with zero main-thread system binder calls or disk waits.
        val fastInitialPerms = StrictPermissionStatus(
            cameraGranted = true,
            usageAccessGranted = isOnboarded,
            overlayGranted = isOnboarded,
            accessibilityGranted = isOnboarded,
            dndPolicyGranted = isOnboarded,
            deviceAdminActive = isOnboarded,
            postNotificationsGranted = true,
            batteryUnrestricted = isOnboarded
        )
        lastPermissionRefreshElapsedMs = SystemClock.elapsedRealtime()

        val initialPomoEnabled = store.pomodoroEnabledDefault
        val initialWork = store.pomodoroWorkMinutesDefault.coerceIn(5, 120)
        val initialBreak = store.pomodoroBreakMinutesDefault.coerceIn(1, maxBreakMinutesForWork(initialWork))
        if (store.pomodoroBreakMinutesDefault != initialBreak) {
            store.pomodoroBreakMinutesDefault = initialBreak
        }
        val initialTotalMins = if (initialPomoEnabled) {
            maxOf(25, initialWork + initialBreak).coerceIn(6, 12 * 60 + 59)
        } else {
            25
        }

        _uiState.value = FocusUiState(
            isOnboardingComplete = isOnboarded,
            onboardingStep = 0,
            hasOwnerFaceEnrolled = true,
            permissions = fastInitialPerms,
            selectedTheme = initialTheme,
            selectedTreeSpecies = initialTreeSpecies,
            selectedHours = initialTotalMins / 60,
            selectedMinutes = initialTotalMins % 60,
            pomodoroEnabled = initialPomoEnabled,
            pomodoroWorkMinutes = initialWork,
            pomodoroBreakMinutes = initialBreak,
            activeSession = initialActive,
            pomodoroPhase = initialActive?.let { computePomodoroPhase(it) },
            lockInsideFocusApp = true,
            suppressNotifications = store.suppressNotifications,
            installedApps = initialCachedApps,
            isLoadingApps = initialCachedApps.isEmpty()
        )

        if (initialActive != null) {
            startActiveSessionTicker()
        }

        // Background startup pipeline (zero main-thread lag & zero post-open frame drops):
        // 1. Verify actual permissions off the main thread.
        // 2. If cachedApps is already populated from disk, skip heavy PackageManager & Bitmap icon decoding on app open
        //    (deferring full scan until the user opens the Shield tab).
        viewModelScope.launch(Dispatchers.IO) {
            val verifiedPerms = PermissionHelper.checkAll(appContext)
            if (verifiedPerms.allRequiredGranted && !store.isOnboardingComplete) {
                store.isOnboardingComplete = true
            }
            val effectiveOnboarded = store.isOnboardingComplete || verifiedPerms.allRequiredGranted

            _uiState.update { state ->
                if (state.isOnboardingComplete == effectiveOnboarded && state.permissions == verifiedPerms) {
                    state
                } else {
                    state.copy(
                        isOnboardingComplete = effectiveOnboarded,
                        hasOwnerFaceEnrolled = true,
                        permissions = verifiedPerms,
                        onboardingStep = 0
                    )
                }
            }

            if (initialActive != null) {
                PermissionHelper.setFocusHomeLauncherEnabled(appContext, enabled = true)
                FocusMonitorService.start(appContext)
                FocusWatchdogReceiver.scheduleNext(appContext)
            } else {
                PermissionHelper.setFocusHomeLauncherEnabled(appContext, enabled = false)
                FocusMonitorService.stopIfInactive(appContext)
            }

            // Always synchronize allowed apps across Device-Protected prefs, Credential-Protected prefs, and SQLite,
            // then refresh installedApps on Dispatchers.IO so allowed apps are never missing after a device restart.
            val syncedAllowed = repository.syncAndGetAllowedPackages()
            val freshApps = repository.appsProvider.loadShieldApps(syncedAllowed)
            hasScannedFreshAppsInSession = true
            _uiState.update { state ->
                state.copy(
                    installedApps = if (freshApps.isNotEmpty()) freshApps else state.installedApps,
                    isLoadingApps = false
                )
            }
        }
    }

    fun selectTheme(theme: FocusAppTheme) {
        repository.lockStore.selectedThemeId = theme.id
        _uiState.update { it.copy(selectedTheme = theme) }
    }

    fun selectTreeSpecies(species: FocusTreeSpecies) {
        repository.lockStore.selectedTreeSpeciesId = species.id
        _uiState.update { it.copy(selectedTreeSpecies = species) }
    }

    private var permissionRefreshJob: Job? = null

    fun onActivityResumedRefresh() {
        val now = SystemClock.elapsedRealtime()
        val returningFromSettings = PermissionHelper.isReturningFromExternalNavigation(windowMs = 45_000L)
        PermissionHelper.clearExternalNavigationFlag()
        if (!returningFromSettings && now - lastPermissionRefreshElapsedMs < 1_800L) {
            return
        }
        refreshPermissions(includeDelayedRetries = returningFromSettings)
    }

    fun refreshPermissions(includeDelayedRetries: Boolean = true) {
        lastPermissionRefreshElapsedMs = SystemClock.elapsedRealtime()
        permissionRefreshJob?.cancel()
        permissionRefreshJob = viewModelScope.launch(Dispatchers.Default) {
            suspend fun syncPermissionAndSessionState() {
                val perms = PermissionHelper.checkAll(appContext)
                if (perms.allRequiredGranted && !repository.lockStore.isOnboardingComplete) {
                    repository.lockStore.isOnboardingComplete = true
                }
                val isComplete = repository.lockStore.isOnboardingComplete || perms.allRequiredGranted
                val activeSnapshot = repository.lockStore.getActiveSessionSnapshot().takeIf { it.isActive }
                _uiState.update { state ->
                    state.copy(
                        isOnboardingComplete = isComplete,
                        permissions = perms,
                        hasOwnerFaceEnrolled = true,
                        activeSession = activeSnapshot,
                        onboardingStep = 0
                    )
                }
                if (activeSnapshot != null) {
                    PermissionHelper.setFocusHomeLauncherEnabled(appContext, enabled = true)
                    startActiveSessionTicker()
                } else {
                    sessionTickerJob?.cancel()
                    sessionTickerJob = null
                    PermissionHelper.setFocusHomeLauncherEnabled(appContext, enabled = false)
                    FocusOverlayController.forceRemoveAnchor(appContext)
                    FocusWatchdogReceiver.cancel(appContext)
                    FocusMonitorService.turnOffDoNotDisturb(appContext)
                    FocusMonitorService.stopIfInactive(appContext)
                }
            }

            syncPermissionAndSessionState()
            if (includeDelayedRetries) {
                // Re-verify after 350ms when returning from external Settings to catch asynchronous AppOps updates
                delay(350L)
                syncPermissionAndSessionState()
            }
        }
    }

    fun deactivateDeviceAdminForUninstall() {
        if (_uiState.value.activeSession?.isActive == true) return
        viewModelScope.launch(Dispatchers.IO) {
            PermissionHelper.deactivateDeviceAdmin(appContext)
            delay(150L)
            val perms = PermissionHelper.checkAll(appContext)
            _uiState.update { it.copy(permissions = perms) }
        }
    }

    fun completeOnboarding() {
        repository.lockStore.isOnboardingComplete = true
        _uiState.update {
            it.copy(
                isOnboardingComplete = true,
                hasOwnerFaceEnrolled = true,
                onboardingStep = 0
            )
        }
    }

    fun setOnboardingStep(step: Int) {
        if (step >= 1) {
            completeOnboarding()
        }
    }

    fun onOwnerFaceEnrolled(profile: OwnerFaceProfile) {
        repository.lockStore.saveOwnerFaceProfile(profile)
        completeOnboarding()
    }

    fun getOwnerFaceProfile(): OwnerFaceProfile? = repository.lockStore.getOwnerFaceProfile()

    fun selectTab(tab: MainTab) {
        if (_uiState.value.activeSession?.isActive == true) return
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == MainTab.APPS && (!hasScannedFreshAppsInSession || _uiState.value.installedApps.isEmpty())) {
            loadAllApps()
        }
    }

    companion object {
        /**
         * Break time must always be strictly shorter than Focus time (at most half of Focus time, 1..30m)
         * so increasing break time can never overtake or replace focus time.
         */
        fun maxBreakMinutesForWork(workMinutes: Int): Int {
            return (workMinutes / 2).coerceIn(1, 30)
        }
    }

    private fun adjustStateForNewTotalMinutes(state: FocusUiState, rawTotalMinutes: Int): FocusUiState {
        val minTotal = if (state.pomodoroEnabled) 6 else 1
        val clampedTotal = rawTotalMinutes.coerceIn(minTotal, 12 * 60 + 59)
        var nextWork = state.pomodoroWorkMinutes.coerceIn(5, 120)
        var nextBreak = state.pomodoroBreakMinutes.coerceIn(1, maxBreakMinutesForWork(nextWork))

        if (state.pomodoroEnabled && nextWork + nextBreak > clampedTotal) {
            nextBreak = nextBreak.coerceAtMost((clampedTotal / 3).coerceIn(1, 30))
            nextWork = (clampedTotal - nextBreak).coerceIn(5, 120)
            nextBreak = nextBreak.coerceIn(1, maxBreakMinutesForWork(nextWork))
            repository.lockStore.pomodoroWorkMinutesDefault = nextWork
            repository.lockStore.pomodoroBreakMinutesDefault = nextBreak
        }

        return state.copy(
            selectedHours = clampedTotal / 60,
            selectedMinutes = clampedTotal % 60,
            pomodoroWorkMinutes = nextWork,
            pomodoroBreakMinutes = nextBreak
        )
    }

    fun stepHours(delta: Int) {
        _uiState.update { state ->
            val nextH = (state.selectedHours + delta).coerceIn(0, 12)
            val nextM = if (nextH == 0 && state.selectedMinutes == 0) 1 else state.selectedMinutes
            adjustStateForNewTotalMinutes(state, nextH * 60 + nextM)
        }
    }

    fun stepMinutes(delta: Int) {
        _uiState.update { state ->
            val currentTotal = state.selectedHours * 60 + state.selectedMinutes
            adjustStateForNewTotalMinutes(state, currentTotal + delta)
        }
    }

    fun setSelectedHours(hours: Int) {
        _uiState.update { state ->
            val clampedH = hours.coerceIn(0, 12)
            val mins = if (clampedH == 0 && state.selectedMinutes < 1) 1 else state.selectedMinutes
            adjustStateForNewTotalMinutes(state, clampedH * 60 + mins)
        }
    }

    fun setSelectedMinutes(minutes: Int) {
        _uiState.update { state ->
            val clampedM = minutes.coerceIn(0, 59)
            val safeM = if (state.selectedHours == 0 && clampedM < 1) 1 else clampedM
            adjustStateForNewTotalMinutes(state, state.selectedHours * 60 + safeM)
        }
    }

    fun setTotalDurationMinutes(totalMinutes: Int) {
        _uiState.update { state ->
            adjustStateForNewTotalMinutes(state, totalMinutes)
        }
    }

    fun applyDurationPreset(hours: Int, minutes: Int, workMin: Int, breakMin: Int) {
        val safeWork = workMin.coerceIn(5, 120)
        val safeBreak = breakMin.coerceIn(1, maxBreakMinutesForWork(safeWork))
        val targetTotal = maxOf(hours.coerceIn(0, 12) * 60 + minutes.coerceIn(0, 59), safeWork + safeBreak)
            .coerceIn(6, 12 * 60 + 59)
        _uiState.update {
            it.copy(
                selectedHours = targetTotal / 60,
                selectedMinutes = targetTotal % 60,
                pomodoroEnabled = true,
                pomodoroWorkMinutes = safeWork,
                pomodoroBreakMinutes = safeBreak
            )
        }
    }

    fun togglePomodoro(enabled: Boolean) {
        repository.lockStore.pomodoroEnabledDefault = enabled
        _uiState.update { state ->
            if (!enabled) {
                state.copy(pomodoroEnabled = false)
            } else {
                val currentTotal = (state.selectedHours * 60 + state.selectedMinutes).coerceAtLeast(1)
                var safeWork = state.pomodoroWorkMinutes.coerceIn(5, 120)
                var safeBreak = state.pomodoroBreakMinutes.coerceIn(1, maxBreakMinutesForWork(safeWork))
                val nextTotal = if (currentTotal < safeWork) {
                    // User selected a short total focus time before enabling Pomodoro -> adapt work to total time and add break
                    safeWork = currentTotal.coerceIn(5, 120)
                    safeBreak = safeBreak.coerceIn(1, maxBreakMinutesForWork(safeWork))
                    (safeWork + safeBreak).coerceIn(6, 12 * 60 + 59)
                } else if (currentTotal < safeWork + safeBreak) {
                    // Preserve full focus time and add break time on top so break never steals focus time
                    (safeWork + safeBreak).coerceIn(6, 12 * 60 + 59)
                } else {
                    currentTotal
                }
                repository.lockStore.pomodoroWorkMinutesDefault = safeWork
                repository.lockStore.pomodoroBreakMinutesDefault = safeBreak
                state.copy(
                    pomodoroEnabled = true,
                    pomodoroWorkMinutes = safeWork,
                    pomodoroBreakMinutes = safeBreak,
                    selectedHours = nextTotal / 60,
                    selectedMinutes = nextTotal % 60
                )
            }
        }
    }

    fun setPomodoroWorkMinutes(minutes: Int) {
        _uiState.update { state ->
            val clampedWork = minutes.coerceIn(5, 120)
            val clampedBreak = state.pomodoroBreakMinutes.coerceIn(1, maxBreakMinutesForWork(clampedWork))
            val currentTotal = state.selectedHours * 60 + state.selectedMinutes
            val prevCycle = state.pomodoroWorkMinutes + state.pomodoroBreakMinutes
            val minCycle = clampedWork + clampedBreak
            val nextTotal = if (currentTotal < minCycle || currentTotal == prevCycle) {
                minCycle.coerceIn(6, 12 * 60 + 59)
            } else {
                currentTotal
            }
            repository.lockStore.pomodoroWorkMinutesDefault = clampedWork
            repository.lockStore.pomodoroBreakMinutesDefault = clampedBreak
            state.copy(
                pomodoroWorkMinutes = clampedWork,
                pomodoroBreakMinutes = clampedBreak,
                selectedHours = nextTotal / 60,
                selectedMinutes = nextTotal % 60
            )
        }
    }

    fun setPomodoroBreakMinutes(minutes: Int) {
        _uiState.update { state ->
            val clampedWork = state.pomodoroWorkMinutes.coerceIn(5, 120)
            val maxBreak = maxBreakMinutesForWork(clampedWork)
            val clampedBreak = minutes.coerceIn(1, maxBreak)
            val deltaBreak = clampedBreak - state.pomodoroBreakMinutes
            val currentTotal = state.selectedHours * 60 + state.selectedMinutes
            val prevCycle = state.pomodoroWorkMinutes + state.pomodoroBreakMinutes
            val minCycle = clampedWork + clampedBreak
            // Increasing break time adds to total session duration instead of stealing from focus time
            val nextTotal = when {
                currentTotal < minCycle -> minCycle
                currentTotal == prevCycle -> minCycle
                deltaBreak > 0 -> (currentTotal + deltaBreak)
                else -> currentTotal
            }.coerceIn(6, 12 * 60 + 59)

            repository.lockStore.pomodoroBreakMinutesDefault = clampedBreak
            state.copy(
                pomodoroWorkMinutes = clampedWork,
                pomodoroBreakMinutes = clampedBreak,
                selectedHours = nextTotal / 60,
                selectedMinutes = nextTotal % 60
            )
        }
    }

    fun stepPomodoroWorkMinutes(delta: Int) {
        val next = (_uiState.value.pomodoroWorkMinutes + delta).coerceIn(5, 120)
        setPomodoroWorkMinutes(next)
    }

    fun stepPomodoroBreakMinutes(delta: Int) {
        val maxBreak = maxBreakMinutesForWork(_uiState.value.pomodoroWorkMinutes)
        val next = (_uiState.value.pomodoroBreakMinutes + delta).coerceIn(1, maxBreak)
        setPomodoroBreakMinutes(next)
    }

    fun applyPomodoroRhythmPreset(workMin: Int, breakMin: Int) {
        val clampedWork = workMin.coerceIn(5, 120)
        val clampedBreak = breakMin.coerceIn(1, maxBreakMinutesForWork(clampedWork))
        repository.lockStore.pomodoroEnabledDefault = true
        repository.lockStore.pomodoroWorkMinutesDefault = clampedWork
        repository.lockStore.pomodoroBreakMinutesDefault = clampedBreak
        _uiState.update { state ->
            val currentTotal = state.selectedHours * 60 + state.selectedMinutes
            val minCycle = clampedWork + clampedBreak
            val targetTotal = maxOf(currentTotal, minCycle).coerceIn(6, 12 * 60 + 59)
            state.copy(
                selectedHours = targetTotal / 60,
                selectedMinutes = targetTotal % 60,
                pomodoroEnabled = true,
                pomodoroWorkMinutes = clampedWork,
                pomodoroBreakMinutes = clampedBreak
            )
        }
    }

    fun selectTaskForSession(taskId: Long?) {
        _uiState.update { it.copy(selectedTaskId = taskId) }
    }

    fun dismissCompletionBanner() {
        _uiState.update { it.copy(showCompletionBanner = false) }
    }

    fun startFocusSession() {
        val state = _uiState.value
        val totalMinutes = state.totalSelectedMinutes.coerceAtLeast(1)
        val durationMs = totalMinutes * 60_000L
        val selectedTask = tasks.value.firstOrNull { it.id == state.selectedTaskId && !it.isCompleted }
            ?: tasks.value.firstOrNull { !it.isCompleted }

        val taskId = selectedTask?.id ?: -1L
        val taskTitle = selectedTask?.title ?: "Deep Study Session"

        // Instant in-memory snapshot + async disk write via .apply() -> zero UI stutter!
        val snapshot = repository.lockStore.startFocusSession(
            durationMs = durationMs,
            taskId = taskId,
            taskTitle = taskTitle,
            pomodoroEnabled = state.pomodoroEnabled,
            pomodoroWorkMinutes = state.pomodoroWorkMinutes,
            pomodoroBreakMinutes = state.pomodoroBreakMinutes
        )

        _uiState.update {
            it.copy(
                activeSession = snapshot,
                pomodoroPhase = computePomodoroPhase(snapshot),
                showCompletionBanner = false,
                isEmergencyUnlockOpen = false
            )
        }
        startActiveSessionTicker()

        // Offload ForegroundService, Home Launcher component enable & AlarmManager binder IPC off the main thread
        viewModelScope.launch(Dispatchers.IO) {
            PermissionHelper.setFocusHomeLauncherEnabled(appContext, enabled = true)
            com.example.system.FocusGuardAccessibilityService.activeInstance?.activateForSession()
            FocusMonitorService.start(appContext)
            FocusWatchdogReceiver.scheduleNext(appContext)
        }
    }

    // --- Emergency Unlock: Strictly Other Person Live Face + 6-Digit Screen Code ---

    fun openEmergencyUnlock() {
        _uiState.update {
            it.copy(
                isEmergencyUnlockOpen = true,
                unlockStage = UnlockStage.PEER_FACE_SCAN,
                generatedSixDigitCode = "",
                enteredSixDigits = "",
                unlockErrorMessage = null
            )
        }
    }

    fun closeEmergencyUnlock() {
        _uiState.update {
            it.copy(
                isEmergencyUnlockOpen = false,
                unlockStage = UnlockStage.PEER_FACE_SCAN,
                generatedSixDigitCode = "",
                enteredSixDigits = "",
                unlockErrorMessage = null
            )
        }
    }

    fun onOwnerFaceRejectedDuringUnlock() {
        _uiState.update {
            it.copy(
                ownerFaceRejectedCount = it.ownerFaceRejectedCount + 1,
                unlockErrorMessage = "Owner face blocked! Only another live person's face can unlock Focus."
            )
        }
    }

    fun onDifferentPersonFaceVerified() {
        val code = (100000 + secureRandom.nextInt(900000)).toString()
        _uiState.update {
            it.copy(
                unlockStage = UnlockStage.SIX_DIGIT_CODE,
                generatedSixDigitCode = code,
                enteredSixDigits = "",
                unlockErrorMessage = null
            )
        }
    }

    fun onDigitEntered(digit: Char) {
        val current = _uiState.value
        if (current.unlockStage != UnlockStage.SIX_DIGIT_CODE) return
        if (current.enteredSixDigits.length >= 6) return

        val next = current.enteredSixDigits + digit
        _uiState.update { it.copy(enteredSixDigits = next, unlockErrorMessage = null) }

        if (next.length == 6) {
            if (next == current.generatedSixDigitCode) {
                stopFocusByEmergencyUnlock()
            } else {
                val freshCode = (100000 + secureRandom.nextInt(900000)).toString()
                _uiState.update {
                    it.copy(
                        enteredSixDigits = "",
                        generatedSixDigitCode = freshCode,
                        unlockErrorMessage = "Incorrect code. Enter the new 6-digit number shown."
                    )
                }
            }
        }
    }

    fun onDigitBackspace() {
        _uiState.update { state ->
            if (state.enteredSixDigits.isEmpty()) state
            else state.copy(enteredSixDigits = state.enteredSixDigits.dropLast(1))
        }
    }

    fun onDigitClear() {
        _uiState.update { it.copy(enteredSixDigits = "", unlockErrorMessage = null) }
    }

    private fun stopFocusByEmergencyUnlock() {
        sessionTickerJob?.cancel()
        sessionTickerJob = null

        val snapshot = repository.lockStore.getActiveSessionSnapshot()
        repository.lockStore.stopFocusSession()

        // Immediately return UI to Focus Sanctuary with zero main-thread blocking
        _uiState.update {
            it.copy(
                activeSession = null,
                pomodoroPhase = null,
                isEmergencyUnlockOpen = false,
                unlockStage = UnlockStage.PEER_FACE_SCAN,
                generatedSixDigitCode = "",
                enteredSixDigits = "",
                unlockErrorMessage = null
            )
        }

        FocusOverlayController.forceRemoveAnchor(appContext)
        com.example.system.FocusGuardAccessibilityService.activeInstance?.enterDormantMode()

        viewModelScope.launch(Dispatchers.IO) {
            FocusWatchdogReceiver.cancel(appContext)
            FocusMonitorService.turnOffDoNotDisturb(appContext)
            FocusMonitorService.stop(appContext)
            val elapsedMin = ((snapshot.totalDurationMs - snapshot.remainingMs) / 60_000L).toInt().coerceAtLeast(0)
            val plannedMin = (snapshot.totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
            if (elapsedMin > 0) {
                repository.logSession(
                    FocusSessionLog(
                        taskTitle = snapshot.activeTaskTitle,
                        plannedDurationMinutes = plannedMin,
                        actualDurationMinutes = elapsedMin,
                        completedNaturally = false,
                        blockedAppAttempts = snapshot.blockedAppAttempts,
                        blockedNotifications = snapshot.blockedNotifications,
                        startedAt = snapshot.startWallMs,
                        endedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    // --- Simple, Fast Tasks CRUD ---

    fun addTask(title: String, subject: String = "General", estimatedPomodoros: Int = 1, priority: Int = 1) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addTask(title, subject, estimatedPomodoros, priority)
        }
    }

    fun updateTask(task: StudyTask) {
        if (task.title.isBlank()) return
        viewModelScope.launch {
            repository.updateTask(task)
        }
    }

    fun toggleTaskComplete(task: StudyTask) {
        viewModelScope.launch {
            repository.toggleTaskComplete(task)
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
            if (_uiState.value.selectedTaskId == taskId) {
                _uiState.update { it.copy(selectedTaskId = null) }
            }
        }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch {
            repository.deleteCompletedTasks()
        }
    }

    fun launchFocusForTask(task: StudyTask) {
        _uiState.update {
            it.copy(
                selectedTaskId = task.id,
                selectedTab = MainTab.FOCUS
            )
        }
    }

    // --- Allow-Only Shield Apps Loader ---

    fun loadAllApps() {
        hasScannedFreshAppsInSession = true
        viewModelScope.launch(Dispatchers.IO) {
            val allowed = repository.syncAndGetAllowedPackages()
            if (_uiState.value.installedApps.isEmpty()) {
                val cached = repository.appsProvider.getCachedAppsSnapshot(allowed)
                if (cached.isNotEmpty()) {
                    _uiState.update { it.copy(installedApps = cached, isLoadingApps = false) }
                } else {
                    _uiState.update { it.copy(isLoadingApps = true) }
                }
            }
            val shieldApps = repository.appsProvider.loadShieldApps(allowed)
            _uiState.update { state ->
                if (state.installedApps == shieldApps && !state.isLoadingApps) {
                    state
                } else {
                    state.copy(
                        installedApps = shieldApps,
                        isLoadingApps = false
                    )
                }
            }
            repository.appsProvider.prewarmIcons(shieldApps)
        }
    }

    fun toggleAppAllowed(app: InstalledAppInfo) {
        if (_uiState.value.activeSession?.isActive == true) return
        if (app.isFocusVirtualApp || app.isExternalBrowser) return
        val nextAllowed = !app.isAllowed
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map {
                    if (it.packageName == app.packageName) it.copy(isAllowed = nextAllowed) else it
                }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.setAppAllowed(app, nextAllowed)
        }
    }

    fun setCategoryAllowed(category: String, allowed: Boolean) {
        if (_uiState.value.activeSession?.isActive == true) return
        if (category == "Browser") return
        val currentApps = _uiState.value.installedApps
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map {
                    if (it.category == category && !it.isExternalBrowser) {
                        it.copy(isAllowed = allowed)
                    } else {
                        it
                    }
                }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.setCategoryAllowed(currentApps, category, allowed)
        }
    }

    fun openStudyBrowser(initialUrl: String? = null) {
        val store = repository.lockStore
        val isActive = _uiState.value.activeSession?.isActive == true || store.isSessionActiveFast()
        if (isActive) {
            val activeSnapshot = _uiState.value.activeSession?.takeIf { it.isActive }
                ?: store.getActiveSessionSnapshot().takeIf { it.isActive }
            _uiState.update { state ->
                state.copy(
                    activeSession = activeSnapshot ?: state.activeSession,
                    pomodoroPhase = activeSnapshot?.let { computePomodoroPhase(it) } ?: state.pomodoroPhase,
                    isActiveFocusBrowserOpen = true,
                    studyBrowserInitialUrl = initialUrl ?: state.studyBrowserInitialUrl
                )
            }
            if (activeSnapshot != null) {
                startActiveSessionTicker()
            }
        }
    }

    fun closeActiveFocusBrowser() {
        _uiState.update {
            it.copy(
                isActiveFocusBrowserOpen = false,
                studyBrowserInitialUrl = null
            )
        }
    }

    fun blockAllApps() {
        if (_uiState.value.activeSession?.isActive == true) return
        val currentApps = _uiState.value.installedApps
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map { it.copy(isAllowed = false) }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.blockAllApps(currentApps)
        }
    }

    fun setLockInsideFocusApp(enabled: Boolean) {
        if (_uiState.value.activeSession?.isActive == true) return
        repository.lockStore.lockInsideFocusApp = enabled
        _uiState.update { it.copy(lockInsideFocusApp = enabled) }
    }

    fun setSuppressNotifications(enabled: Boolean) {
        if (_uiState.value.activeSession?.isActive == true) return
        repository.lockStore.suppressNotifications = enabled
        _uiState.update { it.copy(suppressNotifications = enabled) }
    }

    fun setAppSearchQuery(query: String) {
        _uiState.update { it.copy(appSearchQuery = query) }
    }

    fun setAppCategoryFilter(category: String) {
        _uiState.update { it.copy(selectedAppCategory = category) }
    }

    fun setAppStatusFilter(filter: AppStatusFilter) {
        _uiState.update { it.copy(appStatusFilter = filter) }
    }

    fun setReEnrollFaceOpen(open: Boolean) {
        if (_uiState.value.activeSession?.isActive == true) return
        _uiState.update { it.copy(isReEnrollFaceOpen = open) }
    }

    // --- On-Demand Active Session Ticker (Zero Idle CPU Overhead) ---

    private fun startActiveSessionTicker() {
        if (sessionTickerJob?.isActive == true) return
        sessionTickerJob = viewModelScope.launch {
            while (isActive) {
                val snapshot = repository.lockStore.getActiveSessionSnapshot()
                val previousSession = _uiState.value.activeSession
                val wasActive = previousSession?.isActive == true
                if (snapshot.isActive) {
                    _uiState.update {
                        it.copy(
                            activeSession = snapshot,
                            pomodoroPhase = computePomodoroPhase(snapshot)
                        )
                    }
                    delay(1_000L)
                } else {
                    repository.lockStore.stopFocusSession()
                    PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
                    FocusOverlayController.forceRemoveAnchor(appContext)
                    com.example.system.FocusGuardAccessibilityService.activeInstance?.enterDormantMode()
                    if (wasActive && previousSession != null) {
                        val completedMin = (previousSession.totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
                        FocusMonitorService.finishCompletedSessionAndExit(
                            context = appContext,
                            snapshot = previousSession
                        )
                        _uiState.update {
                            it.copy(
                                activeSession = null,
                                pomodoroPhase = null,
                                isEmergencyUnlockOpen = false,
                                isActiveFocusBrowserOpen = false,
                                showCompletionBanner = true,
                                lastCompletedMinutes = completedMin
                            )
                        }
                    } else {
                        FocusMonitorService.stopIfInactive(appContext)
                        _uiState.update {
                            it.copy(
                                activeSession = null,
                                pomodoroPhase = null,
                                isEmergencyUnlockOpen = false,
                                isActiveFocusBrowserOpen = false
                            )
                        }
                    }
                    break
                }
            }
        }
    }

    private fun computePomodoroPhase(snapshot: ActiveSessionSnapshot): PomodoroPhaseInfo {
        if (!snapshot.pomodoroEnabled) {
            return PomodoroPhaseInfo(
                isBreak = false,
                cycleNumber = 1,
                phaseRemainingMs = snapshot.remainingMs,
                phaseTotalMs = snapshot.totalDurationMs.coerceAtLeast(1L)
            )
        }
        val workMs = snapshot.pomodoroWorkMinutes.coerceAtLeast(1) * 60_000L
        val breakMs = snapshot.pomodoroBreakMinutes.coerceAtLeast(1) * 60_000L
        val cycleMs = workMs + breakMs
        val elapsedMs = (snapshot.totalDurationMs - snapshot.remainingMs).coerceAtLeast(0L)
        val cycleIndex = (elapsedMs / cycleMs).toInt() + 1
        val posInCycle = elapsedMs % cycleMs

        return if (posInCycle < workMs) {
            PomodoroPhaseInfo(
                isBreak = false,
                cycleNumber = cycleIndex,
                phaseRemainingMs = (workMs - posInCycle).coerceAtMost(snapshot.remainingMs),
                phaseTotalMs = workMs
            )
        } else {
            val posInBreak = posInCycle - workMs
            PomodoroPhaseInfo(
                isBreak = true,
                cycleNumber = cycleIndex,
                phaseRemainingMs = (breakMs - posInBreak).coerceAtMost(snapshot.remainingMs),
                phaseTotalMs = breakMs
            )
        }
    }
}
