package com.example.viewmodel

import android.app.Application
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
    APPS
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
    val onboardingStep: Int = 0, // 0 = Strict Permissions, 1 = Multi-Pose Owner Face Scan
    val hasOwnerFaceEnrolled: Boolean = false,
    val permissions: StrictPermissionStatus = StrictPermissionStatus(),
    val selectedTab: MainTab = MainTab.FOCUS,

    // Dashboard session configuration
    val selectedHours: Int = 0,
    val selectedMinutes: Int = 25,
    val pomodoroEnabled: Boolean = true,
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

    // App blocking & Shield preferences
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val appSearchQuery: String = "",
    val selectedAppCategory: String = "All",
    val strictBlockAllMode: Boolean = false,
    val lockInsideFocusApp: Boolean = true,
    val suppressNotifications: Boolean = true
) {
    val totalSelectedMinutes: Int
        get() = selectedHours * 60 + selectedMinutes

    val blockedAppsCount: Int
        get() = installedApps.count { it.isBlocked }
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

    init {
        val store = repository.lockStore
        val initialPerms = PermissionHelper.checkAll(appContext)
        val initialActive = store.getActiveSessionSnapshot().takeIf { it.isActive }
        val hasV2Face = store.hasOwnerFaceEnrolled()

        _uiState.value = FocusUiState(
            isOnboardingComplete = store.isOnboardingComplete && hasV2Face,
            // Never jump straight to camera step unless onboarding already had permissions done & only needs face upgrade
            onboardingStep = if (store.isOnboardingComplete && !hasV2Face && initialPerms.cameraGranted) 1 else 0,
            hasOwnerFaceEnrolled = hasV2Face,
            permissions = initialPerms,
            activeSession = initialActive,
            pomodoroPhase = initialActive?.let { computePomodoroPhase(it) },
            strictBlockAllMode = store.strictBlockAllMode,
            lockInsideFocusApp = store.lockInsideFocusApp,
            suppressNotifications = store.suppressNotifications
        )

        if (initialActive != null) {
            FocusMonitorService.start(appContext)
            FocusWatchdogReceiver.scheduleNext(appContext)
            startActiveSessionTicker()
        }

        loadInstalledApps()
    }

    fun refreshPermissions() {
        val perms = PermissionHelper.checkAll(appContext)
        val hasFace = repository.lockStore.hasOwnerFaceEnrolled()
        val activeSnapshot = repository.lockStore.getActiveSessionSnapshot().takeIf { it.isActive }
        _uiState.update { state ->
            state.copy(
                permissions = perms,
                hasOwnerFaceEnrolled = hasFace,
                activeSession = activeSnapshot ?: state.activeSession?.takeIf { it.isActive && false }
            )
        }
        if (activeSnapshot != null) {
            startActiveSessionTicker()
        }
    }

    fun setOnboardingStep(step: Int) {
        _uiState.update { it.copy(onboardingStep = step.coerceIn(0, 1)) }
    }

    fun onOwnerFaceEnrolled(profile: OwnerFaceProfile) {
        repository.lockStore.saveOwnerFaceProfile(profile)
        repository.lockStore.isOnboardingComplete = true
        _uiState.update {
            it.copy(
                hasOwnerFaceEnrolled = true,
                isOnboardingComplete = true,
                isReEnrollFaceOpen = false
            )
        }
    }

    fun getOwnerFaceProfile(): OwnerFaceProfile? = repository.lockStore.getOwnerFaceProfile()

    fun selectTab(tab: MainTab) {
        if (_uiState.value.activeSession?.isActive == true) return
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setSelectedHours(hours: Int) {
        _uiState.update { state ->
            val clampedH = hours.coerceIn(0, 12)
            val mins = if (clampedH == 0 && state.selectedMinutes < 1) 5 else state.selectedMinutes
            state.copy(selectedHours = clampedH, selectedMinutes = mins)
        }
    }

    fun setSelectedMinutes(minutes: Int) {
        _uiState.update { state ->
            val clampedM = minutes.coerceIn(0, 59)
            val safeM = if (state.selectedHours == 0 && clampedM < 1) 1 else clampedM
            state.copy(selectedMinutes = safeM)
        }
    }

    fun applyDurationPreset(hours: Int, minutes: Int, workMin: Int, breakMin: Int) {
        _uiState.update {
            it.copy(
                selectedHours = hours,
                selectedMinutes = minutes,
                pomodoroEnabled = true,
                pomodoroWorkMinutes = workMin,
                pomodoroBreakMinutes = breakMin
            )
        }
    }

    fun togglePomodoro(enabled: Boolean) {
        _uiState.update { it.copy(pomodoroEnabled = enabled) }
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

        repository.lockStore.startFocusSession(
            durationMs = durationMs,
            taskId = taskId,
            taskTitle = taskTitle,
            pomodoroEnabled = state.pomodoroEnabled,
            pomodoroWorkMinutes = state.pomodoroWorkMinutes,
            pomodoroBreakMinutes = state.pomodoroBreakMinutes
        )

        FocusMonitorService.start(appContext)
        FocusWatchdogReceiver.scheduleNext(appContext)
        val snapshot = repository.lockStore.getActiveSessionSnapshot()
        _uiState.update {
            it.copy(
                activeSession = snapshot,
                pomodoroPhase = computePomodoroPhase(snapshot),
                showCompletionBanner = false,
                isEmergencyUnlockOpen = false
            )
        }
        startActiveSessionTicker()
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
                unlockErrorMessage = "Owner face blocked! Only another person's live face can unlock Focus."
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
        FocusWatchdogReceiver.cancel(appContext)
        FocusMonitorService.stop(appContext)
        FocusOverlayController.dismiss(appContext)

        viewModelScope.launch {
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
    }

    // --- Tasks CRUD ---

    fun addTask(title: String, subject: String, estimatedPomodoros: Int, priority: Int) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addTask(title, subject, estimatedPomodoros, priority)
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

    fun launchFocusForTask(task: StudyTask) {
        _uiState.update {
            it.copy(
                selectedTaskId = task.id,
                selectedTab = MainTab.FOCUS
            )
        }
    }

    // --- Installed Apps & Shield Controls ---

    fun loadInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val store = repository.lockStore
            val initialApps = repository.appsProvider.loadLaunchableApps(
                blockedPackages = store.getBlockedPackages(),
                whitelistedPackages = store.getWhitelistedPackages()
            )
            repository.syncDefaultDistractionsIfEmpty(initialApps)
            val syncedApps = repository.appsProvider.loadLaunchableApps(
                blockedPackages = store.getBlockedPackages(),
                whitelistedPackages = store.getWhitelistedPackages()
            )
            _uiState.update {
                it.copy(
                    installedApps = syncedApps,
                    isLoadingApps = false
                )
            }
        }
    }

    fun toggleAppBlocked(app: InstalledAppInfo) {
        if (_uiState.value.activeSession?.isActive == true) return
        viewModelScope.launch {
            val nextBlocked = !app.isBlocked
            repository.setAppBlocked(app, nextBlocked)
            _uiState.update { state ->
                state.copy(
                    installedApps = state.installedApps.map {
                        if (it.packageName == app.packageName) {
                            it.copy(
                                isBlocked = nextBlocked,
                                isWhitelistedForStudy = if (nextBlocked) false else it.isWhitelistedForStudy
                            )
                        } else it
                    }
                )
            }
        }
    }

    fun toggleAppWhitelisted(app: InstalledAppInfo) {
        if (_uiState.value.activeSession?.isActive == true) return
        viewModelScope.launch {
            val nextWhite = !app.isWhitelistedForStudy
            repository.setAppWhitelisted(app, nextWhite)
            _uiState.update { state ->
                state.copy(
                    installedApps = state.installedApps.map {
                        if (it.packageName == app.packageName) {
                            it.copy(
                                isWhitelistedForStudy = nextWhite,
                                isBlocked = if (nextWhite) false else it.isBlocked
                            )
                        } else it
                    }
                )
            }
        }
    }

    fun toggleCategoryBlocked(category: String, block: Boolean) {
        if (_uiState.value.activeSession?.isActive == true) return
        viewModelScope.launch {
            val currentApps = _uiState.value.installedApps
            repository.blockCategory(currentApps, category, block)
            _uiState.update { state ->
                state.copy(
                    installedApps = state.installedApps.map {
                        if (it.category == category) {
                            it.copy(
                                isBlocked = block,
                                isWhitelistedForStudy = if (block) false else it.isWhitelistedForStudy
                            )
                        } else it
                    }
                )
            }
        }
    }

    fun setStrictBlockAllMode(enabled: Boolean) {
        if (_uiState.value.activeSession?.isActive == true) return
        repository.lockStore.strictBlockAllMode = enabled
        _uiState.update { it.copy(strictBlockAllMode = enabled) }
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
                val wasActive = _uiState.value.activeSession?.isActive == true
                if (snapshot.isActive) {
                    _uiState.update {
                        it.copy(
                            activeSession = snapshot,
                            pomodoroPhase = computePomodoroPhase(snapshot)
                        )
                    }
                    delay(500L)
                } else {
                    if (wasActive) {
                        val completedMin = (_uiState.value.activeSession?.totalDurationMs ?: 0L)
                            .div(60_000L).toInt().coerceAtLeast(1)
                        _uiState.update {
                            it.copy(
                                activeSession = null,
                                pomodoroPhase = null,
                                isEmergencyUnlockOpen = false,
                                showCompletionBanner = true,
                                lastCompletedMinutes = completedMin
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
