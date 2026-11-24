package com.example.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveSessionSnapshot
import com.example.data.BuiltInWidgetType
import com.example.data.FocusLockStore
import com.example.data.FocusRepository
import com.example.data.FocusSessionLog
import com.example.data.InstalledAppInfo
import com.example.data.LauncherIconPack
import com.example.data.LauncherIconSize
import com.example.data.LauncherPreferences
import com.example.data.LauncherPreferencesDataStore
import com.example.data.LauncherWallpaperStyle
import com.example.data.LauncherWidgetSize
import com.example.data.StudyTask
import com.example.data.SupernovaDoubleTapAction
import com.example.data.SupernovaDrawerSort
import com.example.data.SupernovaDrawerStyle
import com.example.data.SupernovaSearchBarPosition
import com.example.face.OwnerFaceProfile
import com.example.system.FocusDpcController
import com.example.system.FocusMonitorService
import com.example.system.FocusOverlayController
import com.example.system.FocusWatchdogReceiver
import com.example.system.PermissionHelper
import com.example.system.StrictPermissionStatus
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
    val selectedTheme: FocusAppTheme = FocusAppTheme.GLASS_OBSIDIAN,

    // Main Focus App view (always open by default since Home Launcher is removed)
    val isFocusHubOpen: Boolean = true,
    val isSmartSearchOpen: Boolean = false,
    val isAppLibraryOpen: Boolean = false,
    val isLauncherEditMode: Boolean = false,

    // Dashboard / Focus Hub session configuration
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

    // Device Owner (DPC) & Shizuku 1-Tap status banner
    val isActivatingDpc: Boolean = false,
    val dpcStatusMessage: String? = null,
    val dpcStatusSuccess: Boolean = true,

    // Allow-Only App Shield (ALL apps blocked by default; only manually enabled apps allowed)
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val appSearchQuery: String = "",
    val selectedAppCategory: String = "All",
    val appStatusFilter: AppStatusFilter = AppStatusFilter.ALL,
    val lockInsideFocusApp: Boolean = true,
    val suppressNotifications: Boolean = true,

    // Supernova Home Launcher All-Apps Grid & Customization
    val homeDrawerApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingHomeDrawer: Boolean = false,
    val homeDrawerQuery: String = "",
    val homeSelectedCategory: String = "All",
    val launcherPrefs: LauncherPreferences = LauncherPreferences()
) {
    val totalSelectedMinutes: Int = selectedHours * 60 + selectedMinutes

    val allowedApps: List<InstalledAppInfo> = installedApps.filter { it.isAllowed }

    val allowedAppsCount: Int = allowedApps.size

    val blockedAppsCount: Int = (installedApps.size - allowedAppsCount).coerceAtLeast(0)
}

class FocusViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val repository = FocusRepository(appContext)
    val launcherDataStore = LauncherPreferencesDataStore(appContext)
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
    private var lastPermissionRefreshElapsedMs: Long = 0L

    init {
        val store = repository.lockStore
        val initialActive = store.getActiveSessionSnapshot().takeIf { it.isActive }
        val hasV2Face = store.hasOwnerFaceEnrolled()
        val initialTheme = FocusAppTheme.fromId(store.selectedThemeId)
        val isOnboarded = store.isOnboardingComplete && hasV2Face

        // Optimistic initial permission state if already onboarded so the first UI frame
        // renders in <5ms without waiting for 13 synchronous system binder calls on the main thread
        val fastInitialPerms = if (isOnboarded) {
            StrictPermissionStatus(
                cameraGranted = true,
                usageAccessGranted = true,
                overlayGranted = true,
                accessibilityGranted = true,
                dndPolicyGranted = true,
                deviceAdminActive = true,
                postNotificationsGranted = true,
                batteryUnrestricted = true
            )
        } else {
            PermissionHelper.checkAll(appContext)
        }
        lastPermissionRefreshElapsedMs = SystemClock.elapsedRealtime()

        _uiState.value = FocusUiState(
            isOnboardingComplete = isOnboarded,
            onboardingStep = if (fastInitialPerms.allRequiredGranted && !hasV2Face) 1 else 0,
            hasOwnerFaceEnrolled = hasV2Face,
            permissions = fastInitialPerms,
            selectedTheme = initialTheme,
            activeSession = initialActive,
            pomodoroPhase = initialActive?.let { computePomodoroPhase(it) },
            lockInsideFocusApp = store.lockInsideFocusApp,
            suppressNotifications = store.suppressNotifications
        )

        viewModelScope.launch(Dispatchers.Default) {
            val verifiedPerms = PermissionHelper.checkAll(appContext)
            _uiState.update { state ->
                val safeOnboardingStep = if (state.onboardingStep == 1 && !verifiedPerms.allRequiredGranted) {
                    0
                } else {
                    state.onboardingStep
                }
                state.copy(
                    permissions = verifiedPerms,
                    onboardingStep = safeOnboardingStep
                )
            }
            if (initialActive != null) {
                FocusDpcController.enforceActiveFocusDpcPolicies(appContext)
                FocusMonitorService.start(appContext)
                FocusWatchdogReceiver.scheduleNext(appContext)
            } else {
                FocusWatchdogReceiver.cancel(appContext)
                FocusMonitorService.turnOffDoNotDisturb(appContext)
                FocusDpcController.releaseFocusDpcPolicies(appContext)
                FocusMonitorService.stopIfInactive(appContext)
            }
        }

        if (initialActive != null) {
            startActiveSessionTicker()
        }

        loadAllApps()
    }

    fun selectTheme(theme: FocusAppTheme) {
        repository.lockStore.selectedThemeId = theme.id
        _uiState.update { it.copy(selectedTheme = theme) }
    }

    // --- Supernova Home Launcher Overlays & Customization Actions ---

    fun setFocusHubOpen(open: Boolean, initialTab: MainTab = MainTab.FOCUS) {
        _uiState.update {
            it.copy(
                isFocusHubOpen = open,
                selectedTab = if (open) initialTab else MainTab.FOCUS,
                isSmartSearchOpen = if (open) false else it.isSmartSearchOpen,
                isAppLibraryOpen = if (open) false else it.isAppLibraryOpen,
                isLauncherEditMode = if (open) false else it.isLauncherEditMode
            )
        }
    }

    fun setSmartSearchOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                isSmartSearchOpen = open,
                homeDrawerQuery = if (!open) "" else it.homeDrawerQuery
            )
        }
    }

    fun setAppLibraryOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                isAppLibraryOpen = open,
                homeDrawerQuery = if (!open) "" else it.homeDrawerQuery
            )
        }
    }

    fun setLauncherEditMode(enabled: Boolean) {
        _uiState.update { it.copy(isLauncherEditMode = enabled) }
    }

    fun setWallpaperStyle(style: LauncherWallpaperStyle) {
        viewModelScope.launch { launcherDataStore.setWallpaperStyle(style) }
    }

    fun setIconPack(pack: LauncherIconPack) {
        viewModelScope.launch { launcherDataStore.setIconPack(pack) }
    }

    fun setIconSize(size: LauncherIconSize) {
        viewModelScope.launch { launcherDataStore.setIconSize(size) }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { launcherDataStore.setGridColumns(columns) }
    }

    fun setShowAppLabels(show: Boolean) {
        viewModelScope.launch { launcherDataStore.setShowAppLabels(show) }
    }

    fun setWidgetSize(size: LauncherWidgetSize) {
        viewModelScope.launch { launcherDataStore.setWidgetSize(size) }
    }

    fun toggleBuiltInWidget(widget: BuiltInWidgetType) {
        viewModelScope.launch { launcherDataStore.toggleBuiltInWidget(widget) }
    }

    fun setDrawerStyle(style: SupernovaDrawerStyle) {
        viewModelScope.launch { launcherDataStore.setDrawerStyle(style) }
    }

    fun setDrawerSort(sort: SupernovaDrawerSort) {
        viewModelScope.launch { launcherDataStore.setDrawerSort(sort) }
    }

    fun setSearchBarPosition(position: SupernovaSearchBarPosition) {
        viewModelScope.launch { launcherDataStore.setSearchBarPosition(position) }
    }

    fun setDoubleTapAction(action: SupernovaDoubleTapAction) {
        viewModelScope.launch { launcherDataStore.setDoubleTapAction(action) }
    }

    fun setLockDesktopLayout(locked: Boolean) {
        viewModelScope.launch { launcherDataStore.setLockDesktopLayout(locked) }
    }

    fun setCustomAppLabel(packageName: String, customLabel: String?) {
        viewModelScope.launch { launcherDataStore.setCustomAppLabel(packageName, customLabel) }
    }

    fun toggleHiddenApp(packageName: String) {
        viewModelScope.launch { launcherDataStore.toggleHiddenApp(packageName) }
    }

    fun setHiddenPackagesBatch(packages: Set<String>) {
        viewModelScope.launch { launcherDataStore.setHiddenPackagesBatch(packages) }
    }

    fun setShowHiddenApps(show: Boolean) {
        viewModelScope.launch { launcherDataStore.setShowHiddenApps(show) }
    }

    fun exportSupernovaBackup(): String {
        return launcherDataStore.exportSupernovaBackupString(_uiState.value.launcherPrefs)
    }

    fun importSupernovaBackup(rawBackup: String) {
        viewModelScope.launch {
            launcherDataStore.importSupernovaBackupString(rawBackup)
        }
    }

    fun setShowSmartFolders(show: Boolean) {
        viewModelScope.launch { launcherDataStore.setShowSmartFolders(show) }
    }

    fun createCustomFolder(folderName: String) {
        viewModelScope.launch { launcherDataStore.createCustomFolder(folderName) }
    }

    fun deleteCustomFolder(folderName: String) {
        viewModelScope.launch { launcherDataStore.deleteCustomFolder(folderName) }
    }

    fun assignAppToFolder(packageName: String, folderName: String?) {
        viewModelScope.launch { launcherDataStore.assignAppToFolder(packageName, folderName) }
    }

    fun resetToSmartLauncherOrder() {
        viewModelScope.launch {
            launcherDataStore.setCustomAppOrder(emptyList())
            loadAllApps()
        }
    }

    fun togglePinToDock(packageName: String) {
        val currentDock = resolveDockPackages(_uiState.value.homeDrawerApps, _uiState.value.launcherPrefs.dockPackages)
        viewModelScope.launch {
            launcherDataStore.togglePinToDock(packageName, currentDock)
        }
    }

    fun swapHomeAppOrder(fromPackage: String, toPackage: String) {
        if (fromPackage == toPackage) return
        val currentList = _uiState.value.homeDrawerApps.map { it.packageName }.toMutableList()
        val idxA = currentList.indexOf(fromPackage)
        val idxB = currentList.indexOf(toPackage)
        if (idxA >= 0 && idxB >= 0) {
            val tmp = currentList[idxA]
            currentList[idxA] = currentList[idxB]
            currentList[idxB] = tmp
            _uiState.update { state ->
                state.copy(homeDrawerApps = applyCustomOrder(state.homeDrawerApps, currentList))
            }
            viewModelScope.launch {
                launcherDataStore.setCustomAppOrder(currentList)
            }
        }
    }

    fun moveHomeAppStep(packageName: String, delta: Int) {
        val currentList = _uiState.value.homeDrawerApps.map { it.packageName }.toMutableList()
        val idx = currentList.indexOf(packageName)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, currentList.lastIndex)
        if (target == idx) return
        val item = currentList.removeAt(idx)
        currentList.add(target, item)
        _uiState.update { state ->
            state.copy(homeDrawerApps = applyCustomOrder(state.homeDrawerApps, currentList))
        }
        viewModelScope.launch {
            launcherDataStore.setCustomAppOrder(currentList)
        }
    }

    fun moveHomeAppToPage(packageName: String, targetPageIndex: Int, firstPageCapacity: Int, pageCapacity: Int) {
        val currentList = _uiState.value.homeDrawerApps.map { it.packageName }.toMutableList()
        val idx = currentList.indexOf(packageName)
        if (idx < 0) return
        val item = currentList.removeAt(idx)
        val targetStartIdx = if (targetPageIndex <= 0) {
            0
        } else {
            firstPageCapacity + (targetPageIndex - 1) * pageCapacity
        }.coerceIn(0, currentList.size)
        currentList.add(targetStartIdx, item)
        _uiState.update { state ->
            state.copy(homeDrawerApps = applyCustomOrder(state.homeDrawerApps, currentList))
        }
        viewModelScope.launch {
            launcherDataStore.setCustomAppOrder(currentList)
        }
    }

    fun recordAppLaunched(packageName: String) {
        viewModelScope.launch {
            launcherDataStore.recordRecentLaunch(packageName)
        }
    }

    fun setActiveAppWidgetId(appWidgetId: Int) {
        viewModelScope.launch {
            launcherDataStore.setActiveAppWidgetId(appWidgetId)
        }
    }

    fun resolveDockPackages(
        allApps: List<InstalledAppInfo>,
        savedDock: List<String>
    ): List<String> {
        val validSaved = savedDock.filter { pkg -> allApps.any { it.packageName == pkg } }
        if (validSaved.isNotEmpty()) return validSaved.take(8)

        val result = ArrayList<String>(4)
        // 1. Always pin Focus App in the Supernova Dock by default
        result.add(LauncherPreferencesDataStore.FOCUS_HUB_VIRTUAL_PACKAGE)

        // 2. Pick Phone/Dialer, Browser, and Study/Notes apps if installed
        val candidates = allApps.filter { !it.isFocusVirtualApp }
        candidates.firstOrNull {
            it.packageName.contains("dialer", true) ||
                it.packageName.contains("phone", true) ||
                it.packageName.contains("contacts", true)
        }?.let { result.add(it.packageName) }

        candidates.firstOrNull {
            !result.contains(it.packageName) && it.category == "Browser"
        }?.let { result.add(it.packageName) }

        for (app in candidates) {
            if (result.size >= 4) break
            if (!result.contains(app.packageName)) {
                result.add(app.packageName)
            }
        }
        return result.take(8)
    }

    private fun applyCustomOrder(
        apps: List<InstalledAppInfo>,
        customOrder: List<String>
    ): List<InstalledAppInfo> {
        if (apps.isEmpty() || customOrder.isEmpty()) return apps
        val orderMap = customOrder.withIndex().associate { it.value to it.index }
        return apps.sortedWith(
            compareBy<InstalledAppInfo> { orderMap[it.packageName] ?: Int.MAX_VALUE }
                .thenByDescending { it.isFocusVirtualApp }
                .thenBy { it.label.lowercase() }
        )
    }

    fun onActivityResumedRefresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPermissionRefreshElapsedMs < 600L) {
            return
        }
        refreshPermissions()
    }

    fun refreshPermissions() {
        lastPermissionRefreshElapsedMs = SystemClock.elapsedRealtime()
        viewModelScope.launch(Dispatchers.Default) {
            val perms = PermissionHelper.checkAll(appContext)
            val hasFace = repository.lockStore.hasOwnerFaceEnrolled()
            val activeSnapshot = repository.lockStore.getActiveSessionSnapshot().takeIf { it.isActive }
            _uiState.update { state ->
                val safeOnboardingStep = if (state.onboardingStep == 1 && !perms.allRequiredGranted) {
                    0
                } else {
                    state.onboardingStep
                }
                state.copy(
                    permissions = perms,
                    hasOwnerFaceEnrolled = hasFace,
                    activeSession = activeSnapshot,
                    onboardingStep = safeOnboardingStep
                )
            }
            if (activeSnapshot != null) {
                startActiveSessionTicker()
            } else {
                sessionTickerJob?.cancel()
                sessionTickerJob = null
                FocusWatchdogReceiver.cancel(appContext)
                FocusMonitorService.turnOffDoNotDisturb(appContext)
                FocusDpcController.releaseFocusDpcPolicies(appContext)
                FocusMonitorService.stopIfInactive(appContext)
            }
        }
    }

    fun setOnboardingStep(step: Int) {
        val currentPerms = PermissionHelper.checkAll(appContext)
        _uiState.update { it.copy(permissions = currentPerms) }
        if (step == 1 && !currentPerms.allRequiredGranted) return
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
        _uiState.update {
            it.copy(
                selectedTab = tab,
                isFocusHubOpen = true,
                isSmartSearchOpen = false,
                isAppLibraryOpen = false,
                isLauncherEditMode = false
            )
        }
        if ((tab == MainTab.APPS || tab == MainTab.FOCUS) && _uiState.value.installedApps.isEmpty()) {
            loadAllApps()
        }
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

        FocusDpcController.enforceActiveFocusDpcPolicies(appContext)
        FocusMonitorService.start(appContext)
        FocusWatchdogReceiver.scheduleNext(appContext)
        val snapshot = repository.lockStore.getActiveSessionSnapshot()
        _uiState.update {
            it.copy(
                activeSession = snapshot,
                pomodoroPhase = computePomodoroPhase(snapshot),
                showCompletionBanner = false,
                isEmergencyUnlockOpen = false,
                isFocusHubOpen = true,
                isSmartSearchOpen = false,
                isAppLibraryOpen = false,
                isLauncherEditMode = false
            )
        }
        startActiveSessionTicker()
    }

    // --- Home Screen All-Apps Filters ---

    fun setHomeDrawerQuery(query: String) {
        _uiState.update { it.copy(homeDrawerQuery = query) }
    }

    fun setHomeCategoryFilter(category: String) {
        _uiState.update { it.copy(homeSelectedCategory = category) }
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
        FocusWatchdogReceiver.cancel(appContext)
        FocusMonitorService.turnOffDoNotDisturb(appContext)
        FocusDpcController.releaseFocusDpcPolicies(appContext)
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
                selectedTab = MainTab.FOCUS,
                isFocusHubOpen = true
            )
        }
    }

    // --- Allow-Only Shield & Home Launcher Apps Loader ---

    fun loadAllApps() {
        viewModelScope.launch(Dispatchers.IO) {
            if (_uiState.value.installedApps.isEmpty()) {
                _uiState.update { it.copy(isLoadingApps = true) }
            }
            val allowed = repository.lockStore.getAllowedPackages()
            val shieldApps = repository.appsProvider.loadShieldApps(allowed)
            _uiState.update { state ->
                state.copy(
                    installedApps = shieldApps,
                    isLoadingApps = false,
                    isLoadingHomeDrawer = false
                )
            }
            repository.appsProvider.prewarmIcons(shieldApps)
        }
    }

    fun toggleAppAllowed(app: InstalledAppInfo) {
        if (_uiState.value.activeSession?.isActive == true) return
        if (app.isFocusVirtualApp) return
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
        val currentApps = _uiState.value.installedApps
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map {
                    if (it.category == category) it.copy(isAllowed = allowed) else it
                }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.setCategoryAllowed(currentApps, category, allowed)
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

    // --- Device Owner (DPC) 1-Tap Shizuku Activation & Removal ---

    fun clearDpcStatusMessage() {
        _uiState.update { it.copy(dpcStatusMessage = null) }
    }

    fun activateDeviceOwnerViaShizuku() {
        if (_uiState.value.isActivatingDpc) return

        // If Shizuku is running and permission isn't granted yet, request it and automatically continue
        if (FocusDpcController.isShizukuRunning() && !FocusDpcController.isShizukuPermissionGranted()) {
            _uiState.update {
                it.copy(
                    dpcStatusMessage = "Requesting Shizuku permission... Please tap 'Allow' in the Shizuku dialog.",
                    dpcStatusSuccess = true
                )
            }
            FocusDpcController.requestShizukuPermission { granted ->
                refreshPermissions()
                if (granted) {
                    runShizukuDpcActivation()
                } else {
                    _uiState.update {
                        it.copy(
                            dpcStatusMessage = "Shizuku permission denied. Open the Shizuku app and authorize Focus.",
                            dpcStatusSuccess = false
                        )
                    }
                }
            }
            return
        }

        runShizukuDpcActivation()
    }

    private fun runShizukuDpcActivation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isActivatingDpc = true, dpcStatusMessage = null) }
            val result = FocusDpcController.activateDeviceOwnerViaShizuku(appContext)
            val perms = PermissionHelper.checkAll(appContext)
            _uiState.update {
                it.copy(
                    isActivatingDpc = false,
                    permissions = perms,
                    dpcStatusMessage = result.message,
                    dpcStatusSuccess = result.success
                )
            }
        }
    }

    fun removeDeviceOwnerDpc(alsoRemoveDeviceAdmin: Boolean) {
        if (_uiState.value.activeSession?.isActive == true) return
        val result = FocusDpcController.removeDeviceOwnerAndAdmin(
            context = appContext,
            alsoRemoveDeviceAdmin = alsoRemoveDeviceAdmin
        )
        val perms = PermissionHelper.checkAll(appContext)
        _uiState.update {
            it.copy(
                permissions = perms,
                dpcStatusMessage = result.message,
                dpcStatusSuccess = result.success
            )
        }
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
                    delay(1_000L)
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
                    FocusWatchdogReceiver.cancel(appContext)
                    FocusMonitorService.turnOffDoNotDisturb(appContext)
                    FocusDpcController.releaseFocusDpcPolicies(appContext)
                    FocusMonitorService.stopIfInactive(appContext)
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
