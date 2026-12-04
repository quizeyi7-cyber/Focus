package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.example.face.FaceBiometricEngine
import com.example.face.OwnerFaceProfile

data class ActiveSessionSnapshot(
    val isActive: Boolean,
    val startWallMs: Long,
    val endWallMs: Long,
    val totalDurationMs: Long,
    val remainingMs: Long,
    val activeTaskId: Long,
    val activeTaskTitle: String,
    val pomodoroEnabled: Boolean,
    val pomodoroWorkMinutes: Int,
    val pomodoroBreakMinutes: Int,
    val blockedAppAttempts: Int,
    val blockedNotifications: Int
)

/**
 * Direct-Boot-aware persistent store for active strict focus lock state, multi-pose Owner
 * biometric profile, DND restoration state, and allow-only app shield lookups.
 *
 * Performance & Reliability Design:
 * - Process-wide synchronized in-memory caches for active session state, allowed packages,
 *   and owner biometric profile so UI, MonitorService, and AccessibilityGuard always see
 *   instantaneous, consistent state with zero SharedPreferences write storms or main-thread stalls.
 * - Throttled checkpoint persistence (every 15s during active sessions; immediate on start/stop)
 *   eliminates QueuedWork disk-flushing lag and prevents concurrent thread delta double-counting.
 */
class FocusLockStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = run {
        val deviceCtx = appContext.createDeviceProtectedStorageContext()
        deviceCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun registerSessionListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterSessionListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    var isOnboardingComplete: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, value).apply()

    // Always allow-only by default: every app is blocked unless manually enabled by the user
    var strictBlockAllMode: Boolean
        get() = prefs.getBoolean(KEY_STRICT_BLOCK_ALL, true)
        set(value) = prefs.edit().putBoolean(KEY_STRICT_BLOCK_ALL, value).apply()

    // Strict Anti-Tamper Guard is permanently enabled by default
    var lockInsideFocusApp: Boolean
        get() = true
        set(value) = prefs.edit().putBoolean(KEY_LOCK_INSIDE_FOCUS_APP, value).apply()

    var suppressNotifications: Boolean
        get() = prefs.getBoolean(KEY_SUPPRESS_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_SUPPRESS_NOTIFICATIONS, value).apply()

    var pomodoroEnabledDefault: Boolean
        get() = prefs.getBoolean(KEY_DEFAULT_POMODORO_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_DEFAULT_POMODORO_ENABLED, value).apply()

    var pomodoroWorkMinutesDefault: Int
        get() = prefs.getInt(KEY_DEFAULT_POMODORO_WORK_MIN, 25).coerceIn(5, 120)
        set(value) = prefs.edit().putInt(KEY_DEFAULT_POMODORO_WORK_MIN, value.coerceIn(5, 120)).apply()

    var pomodoroBreakMinutesDefault: Int
        get() = prefs.getInt(KEY_DEFAULT_POMODORO_BREAK_MIN, 5).coerceIn(1, 45)
        set(value) = prefs.edit().putInt(KEY_DEFAULT_POMODORO_BREAK_MIN, value.coerceIn(1, 45)).apply()

    var previousDndFilter: Int
        get() = prefs.getInt(KEY_PREV_DND_FILTER, -1)
        set(value) = prefs.edit().putInt(KEY_PREV_DND_FILTER, value).apply()

    var selectedThemeId: String
        get() = prefs.getString(KEY_SELECTED_THEME_ID, "emerald_forest") ?: "emerald_forest"
        set(value) = prefs.edit().putString(KEY_SELECTED_THEME_ID, value).apply()

    var selectedTreeSpeciesId: String
        get() = prefs.getString(KEY_SELECTED_TREE_SPECIES_ID, "emerald_oak") ?: "emerald_oak"
        set(value) = prefs.edit().putString(KEY_SELECTED_TREE_SPECIES_ID, value).apply()

    fun savePreviousDndPolicy(
        categories: Int,
        callSenders: Int,
        messageSenders: Int,
        suppressedEffects: Int
    ) {
        prefs.edit()
            .putBoolean(KEY_HAS_PREV_DND_POLICY, true)
            .putInt(KEY_PREV_DND_CATEGORIES, categories)
            .putInt(KEY_PREV_DND_CALL_SENDERS, callSenders)
            .putInt(KEY_PREV_DND_MSG_SENDERS, messageSenders)
            .putInt(KEY_PREV_DND_SUPPRESSED, suppressedEffects)
            .apply()
    }

    fun hasPreviousDndPolicy(): Boolean {
        return prefs.getBoolean(KEY_HAS_PREV_DND_POLICY, false)
    }

    fun getPreviousDndPolicy(): IntArray? {
        if (!prefs.getBoolean(KEY_HAS_PREV_DND_POLICY, false)) return null
        return intArrayOf(
            prefs.getInt(KEY_PREV_DND_CATEGORIES, 0),
            prefs.getInt(KEY_PREV_DND_CALL_SENDERS, 0),
            prefs.getInt(KEY_PREV_DND_MSG_SENDERS, 0),
            prefs.getInt(KEY_PREV_DND_SUPPRESSED, 0)
        )
    }

    fun clearPreviousDndPolicy() {
        prefs.edit().putBoolean(KEY_HAS_PREV_DND_POLICY, false).apply()
    }

    fun saveOwnerFaceProfile(profile: OwnerFaceProfile) {
        val serializedTemplates = profile.templates.joinToString("|") { vec ->
            vec.joinToString(",") { "%.6f".format(java.util.Locale.US, it) }
        }
        cachedOwnerProfile = profile
        cachedOwnerProfileRaw = serializedTemplates
        prefs.edit()
            .putInt(KEY_OWNER_FACE_VERSION, profile.version)
            .putString(KEY_OWNER_FACE_PROFILE_V2, serializedTemplates)
            .putLong(KEY_OWNER_FACE_ENROLLED_AT, System.currentTimeMillis())
            .apply()
    }

    fun getOwnerFaceProfile(): OwnerFaceProfile? {
        val savedVersion = prefs.getInt(KEY_OWNER_FACE_VERSION, 2)
        if (savedVersion < OwnerFaceProfile.PROFILE_VERSION && !isSessionActiveFast()) {
            return null
        }
        val rawV2 = prefs.getString(KEY_OWNER_FACE_PROFILE_V2, null)
        if (rawV2.isNullOrBlank()) {
            cachedOwnerProfile = null
            cachedOwnerProfileRaw = null
            return null
        }
        val existing = cachedOwnerProfile
        if (existing != null && existing.version == savedVersion && cachedOwnerProfileRaw == rawV2) {
            return existing
        }
        val parsed = try {
            val templates = rawV2.split("|")
                .filter { it.isNotBlank() }
                .map { chunk ->
                    val parts = chunk.split(",")
                    FloatArray(parts.size) { parts[it].toFloat() }
                }
                .filter { it.size == FaceBiometricEngine.TOTAL_DIM }
            if (templates.isNotEmpty()) {
                OwnerFaceProfile(version = savedVersion, templates = templates)
            } else null
        } catch (_: Exception) {
            null
        }
        cachedOwnerProfile = parsed
        cachedOwnerProfileRaw = rawV2
        return parsed
    }

    /**
     * Fast O(1) check that avoids parsing 116-dim float arrays on the UI thread during cold start.
     */
    fun hasOwnerFaceEnrolled(): Boolean {
        if (cachedOwnerProfile != null) return true
        val savedVersion = prefs.getInt(KEY_OWNER_FACE_VERSION, 2)
        if (savedVersion < OwnerFaceProfile.PROFILE_VERSION && !isSessionActiveFast()) {
            return false
        }
        val rawV2 = prefs.getString(KEY_OWNER_FACE_PROFILE_V2, null)
        return !rawV2.isNullOrBlank()
    }

    private val credentialPrefs: SharedPreferences?
        get() = try {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }

    /**
     * Single source of truth for manually allowed apps during Focus.
     * - Dual-persists in both Device-Protected and Credential-Protected SharedPreferences using both
     *   a deterministic newline-delimited string (`KEY_WHITELISTED_PACKAGES_CSV`) and a fresh `HashSet`
     *   (`KEY_WHITELISTED_PACKAGES`) so OEM ROM cleaners or Direct-Boot transitions after a device
     *   restart NEVER lose the user's allowed apps.
     */
    fun setAllowedPackages(packages: Set<String>) {
        val copy = HashSet<String>(packages.size)
        for (pkg in packages) {
            val trimmed = pkg.trim()
            if (trimmed.isNotEmpty() && !com.example.system.StudyBrowserFilter.isExternalBrowserPackage(trimmed)) {
                copy.add(trimmed)
            }
        }
        cachedAllowedPackages = copy
        val csv = copy.sorted().joinToString("\n")
        prefs.edit()
            .putString(KEY_WHITELISTED_PACKAGES_CSV, csv)
            .putStringSet(KEY_WHITELISTED_PACKAGES, HashSet(copy))
            .putBoolean(KEY_WHITELISTED_EXPLICITLY_SAVED, true)
            .apply()
        try {
            credentialPrefs?.edit()
                ?.putString(KEY_WHITELISTED_PACKAGES_CSV, csv)
                ?.putStringSet(KEY_WHITELISTED_PACKAGES, HashSet(copy))
                ?.putBoolean(KEY_WHITELISTED_EXPLICITLY_SAVED, true)
                ?.apply()
        } catch (_: Exception) {
        }
    }

    fun getAllowedPackages(): Set<String> {
        cachedAllowedPackages?.let { return it }
        val merged = HashSet<String>()

        fun collectFrom(sp: SharedPreferences?) {
            if (sp == null) return
            try {
                val csv = sp.getString(KEY_WHITELISTED_PACKAGES_CSV, null)
                if (!csv.isNullOrBlank()) {
                    for (line in csv.lineSequence()) {
                        val pkg = line.trim()
                        if (pkg.isNotEmpty() && !com.example.system.StudyBrowserFilter.isExternalBrowserPackage(pkg)) {
                            merged.add(pkg)
                        }
                    }
                }
                val set = sp.getStringSet(KEY_WHITELISTED_PACKAGES, null)
                if (set != null) {
                    for (raw in set) {
                        val pkg = raw.trim()
                        if (pkg.isNotEmpty() && !com.example.system.StudyBrowserFilter.isExternalBrowserPackage(pkg)) {
                            merged.add(pkg)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        collectFrom(prefs)
        collectFrom(credentialPrefs)

        cachedAllowedPackages = merged
        return merged
    }

    fun wasAllowedPackagesExplicitlyCleared(): Boolean {
        val explicitlySaved = prefs.getBoolean(KEY_WHITELISTED_EXPLICITLY_SAVED, false) ||
            (credentialPrefs?.getBoolean(KEY_WHITELISTED_EXPLICITLY_SAVED, false) == true)
        return explicitlySaved && getAllowedPackages().isEmpty()
    }

    fun isPackageAllowed(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        if (com.example.system.StudyBrowserFilter.isExternalBrowserPackage(packageName)) {
            return false
        }
        if (getAllowedPackages().contains(packageName)) {
            return true
        }
        return false
    }

    // Legacy compatibility aliases delegating cleanly to allowed packages
    fun setWhitelistedPackages(packages: Set<String>) = setAllowedPackages(packages)
    fun getWhitelistedPackages(): Set<String> = getAllowedPackages()

    fun startFocusSession(
        durationMs: Long,
        taskId: Long,
        taskTitle: String,
        pomodoroEnabled: Boolean,
        pomodoroWorkMinutes: Int,
        pomodoroBreakMinutes: Int
    ): ActiveSessionSnapshot {
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val endWall = nowWall + durationMs

        val memState = InMemorySessionState(
            isActive = true,
            startWallMs = nowWall,
            endWallMs = endWall,
            totalDurationMs = durationMs,
            lastElapsedMs = nowElapsed,
            accumulatedMs = 0L,
            activeTaskId = taskId,
            activeTaskTitle = taskTitle,
            pomodoroEnabled = pomodoroEnabled,
            pomodoroWorkMinutes = pomodoroWorkMinutes,
            pomodoroBreakMinutes = pomodoroBreakMinutes,
            blockedAppAttempts = 0,
            blockedNotifications = 0
        )

        synchronized(sessionLock) {
            cachedSessionState = memState
            lastCheckpointPersistElapsedMs = nowElapsed
            lastCompletedSessionStartWallMs = -1L
        }

        // Non-blocking async disk write via .apply() — zero main-thread stutter when tapping Start!
        prefs.edit()
            .putBoolean(KEY_SESSION_ACTIVE, true)
            .putLong(KEY_SESSION_START_WALL, nowWall)
            .putLong(KEY_SESSION_END_WALL, endWall)
            .putLong(KEY_SESSION_TOTAL_MS, durationMs)
            .putLong(KEY_SESSION_START_ELAPSED, nowElapsed)
            .putLong(KEY_SESSION_LAST_ELAPSED, nowElapsed)
            .putLong(KEY_SESSION_ACCUMULATED_MS, 0L)
            .putLong(KEY_ACTIVE_TASK_ID, taskId)
            .putString(KEY_ACTIVE_TASK_TITLE, taskTitle)
            .putBoolean(KEY_POMODORO_ENABLED, pomodoroEnabled)
            .putInt(KEY_POMODORO_WORK_MIN, pomodoroWorkMinutes)
            .putInt(KEY_POMODORO_BREAK_MIN, pomodoroBreakMinutes)
            .putInt(KEY_BLOCKED_APP_ATTEMPTS, 0)
            .putInt(KEY_BLOCKED_NOTIFICATIONS, 0)
            .apply()

        return ActiveSessionSnapshot(
            isActive = true,
            startWallMs = nowWall,
            endWallMs = endWall,
            totalDurationMs = durationMs,
            remainingMs = durationMs,
            activeTaskId = taskId,
            activeTaskTitle = taskTitle,
            pomodoroEnabled = pomodoroEnabled,
            pomodoroWorkMinutes = pomodoroWorkMinutes,
            pomodoroBreakMinutes = pomodoroBreakMinutes,
            blockedAppAttempts = 0,
            blockedNotifications = 0
        )
    }

    fun stopFocusSession() {
        synchronized(sessionLock) {
            cachedSessionState = cachedSessionState?.copy(isActive = false, endWallMs = 0L)
                ?: InMemorySessionState.INACTIVE
        }
        prefs.edit()
            .putBoolean(KEY_SESSION_ACTIVE, false)
            .putLong(KEY_SESSION_END_WALL, 0L)
            .apply()
    }

    /**
     * Atomically claims natural completion for a given session [startWallMs] so MonitorService
     * and ViewModel never double-log the same completed session to Room.
     */
    fun claimSessionCompletion(startWallMs: Long): Boolean {
        if (startWallMs <= 0L) return false
        synchronized(sessionLock) {
            if (lastCompletedSessionStartWallMs == startWallMs) {
                return false
            }
            lastCompletedSessionStartWallMs = startWallMs
            cachedSessionState = InMemorySessionState.INACTIVE
        }
        prefs.edit()
            .putBoolean(KEY_SESSION_ACTIVE, false)
            .putLong(KEY_SESSION_END_WALL, 0L)
            .apply()
        return true
    }

    fun isSessionActiveFast(): Boolean {
        val mem = cachedSessionState
        if (mem != null) return mem.isActive
        return prefs.getBoolean(KEY_SESSION_ACTIVE, false)
    }

    fun isSessionActive(): Boolean {
        if (!isSessionActiveFast()) return false
        return getActiveSessionSnapshot().remainingMs > 0L
    }

    private fun loadOrGetSessionStateLocked(): InMemorySessionState {
        cachedSessionState?.let { return it }
        val active = prefs.getBoolean(KEY_SESSION_ACTIVE, false)
        val loaded = if (!active) {
            InMemorySessionState.INACTIVE
        } else {
            InMemorySessionState(
                isActive = true,
                startWallMs = prefs.getLong(KEY_SESSION_START_WALL, 0L),
                endWallMs = prefs.getLong(KEY_SESSION_END_WALL, 0L),
                totalDurationMs = prefs.getLong(KEY_SESSION_TOTAL_MS, 0L),
                lastElapsedMs = prefs.getLong(KEY_SESSION_LAST_ELAPSED, 0L),
                accumulatedMs = prefs.getLong(KEY_SESSION_ACCUMULATED_MS, 0L),
                activeTaskId = prefs.getLong(KEY_ACTIVE_TASK_ID, -1L),
                activeTaskTitle = prefs.getString(KEY_ACTIVE_TASK_TITLE, "Deep Study") ?: "Deep Study",
                pomodoroEnabled = prefs.getBoolean(KEY_POMODORO_ENABLED, false),
                pomodoroWorkMinutes = prefs.getInt(KEY_POMODORO_WORK_MIN, 25),
                pomodoroBreakMinutes = prefs.getInt(KEY_POMODORO_BREAK_MIN, 5),
                blockedAppAttempts = prefs.getInt(KEY_BLOCKED_APP_ATTEMPTS, 0),
                blockedNotifications = prefs.getInt(KEY_BLOCKED_NOTIFICATIONS, 0)
            )
        }
        cachedSessionState = loaded
        return loaded
    }

    fun getActiveSessionSnapshot(): ActiveSessionSnapshot {
        var shouldPersistCheckpoint = false
        var shouldPersistExpired = false
        var persistElapsed = 0L
        var persistAccumulated = 0L

        val snapshot = synchronized(sessionLock) {
            val state = loadOrGetSessionStateLocked()
            if (!state.isActive || state.totalDurationMs <= 0L) {
                return@synchronized ActiveSessionSnapshot(
                    isActive = false,
                    startWallMs = state.startWallMs,
                    endWallMs = state.endWallMs,
                    totalDurationMs = state.totalDurationMs,
                    remainingMs = 0L,
                    activeTaskId = state.activeTaskId,
                    activeTaskTitle = state.activeTaskTitle,
                    pomodoroEnabled = state.pomodoroEnabled,
                    pomodoroWorkMinutes = state.pomodoroWorkMinutes,
                    pomodoroBreakMinutes = state.pomodoroBreakMinutes,
                    blockedAppAttempts = state.blockedAppAttempts,
                    blockedNotifications = state.blockedNotifications
                )
            }

            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()

            val remainingMs = if (nowElapsed >= state.lastElapsedMs && state.lastElapsedMs > 0L) {
                val delta = nowElapsed - state.lastElapsedMs
                val newAccumulated = (state.accumulatedMs + delta).coerceAtMost(state.totalDurationMs)
                val monotonicRemaining = (state.totalDurationMs - newAccumulated).coerceAtLeast(0L)
                val resolvedRemaining = monotonicRemaining.coerceIn(0L, state.totalDurationMs)
                if (resolvedRemaining <= 0L) {
                    cachedSessionState = state.copy(
                        isActive = false,
                        endWallMs = 0L,
                        lastElapsedMs = nowElapsed,
                        accumulatedMs = state.totalDurationMs
                    )
                    shouldPersistExpired = true
                } else if (delta > 0L) {
                    cachedSessionState = state.copy(
                        lastElapsedMs = nowElapsed,
                        accumulatedMs = newAccumulated
                    )
                    if (nowElapsed - lastCheckpointPersistElapsedMs >= CHECKPOINT_PERSIST_INTERVAL_MS) {
                        lastCheckpointPersistElapsedMs = nowElapsed
                        shouldPersistCheckpoint = true
                        persistElapsed = nowElapsed
                        persistAccumulated = newAccumulated
                    }
                }
                resolvedRemaining
            } else {
                // Device rebooted (elapsedRealtime reset): sync accumulated progress from wall clock
                val elapsedWallSinceStart = (nowWall - state.startWallMs).coerceAtLeast(state.accumulatedMs)
                val syncedAccumulated = elapsedWallSinceStart.coerceAtMost(state.totalDurationMs)
                val resolvedRemaining = (state.totalDurationMs - syncedAccumulated).coerceAtLeast(0L)
                if (resolvedRemaining <= 0L) {
                    cachedSessionState = state.copy(
                        isActive = false,
                        endWallMs = 0L,
                        lastElapsedMs = nowElapsed,
                        accumulatedMs = state.totalDurationMs
                    )
                    shouldPersistExpired = true
                } else {
                    cachedSessionState = state.copy(
                        lastElapsedMs = nowElapsed,
                        accumulatedMs = syncedAccumulated
                    )
                    lastCheckpointPersistElapsedMs = nowElapsed
                    shouldPersistCheckpoint = true
                    persistElapsed = nowElapsed
                    persistAccumulated = syncedAccumulated
                }
                resolvedRemaining
            }

            ActiveSessionSnapshot(
                isActive = state.isActive && remainingMs > 0L,
                startWallMs = state.startWallMs,
                endWallMs = state.endWallMs,
                totalDurationMs = state.totalDurationMs,
                remainingMs = remainingMs,
                activeTaskId = state.activeTaskId,
                activeTaskTitle = state.activeTaskTitle,
                pomodoroEnabled = state.pomodoroEnabled,
                pomodoroWorkMinutes = state.pomodoroWorkMinutes,
                pomodoroBreakMinutes = state.pomodoroBreakMinutes,
                blockedAppAttempts = state.blockedAppAttempts,
                blockedNotifications = state.blockedNotifications
            )
        }

        if (shouldPersistExpired) {
            prefs.edit()
                .putBoolean(KEY_SESSION_ACTIVE, false)
                .putLong(KEY_SESSION_END_WALL, 0L)
                .apply()
        } else if (shouldPersistCheckpoint) {
            prefs.edit()
                .putLong(KEY_SESSION_LAST_ELAPSED, persistElapsed)
                .putLong(KEY_SESSION_ACCUMULATED_MS, persistAccumulated)
                .apply()
        }

        return snapshot
    }

    fun incrementBlockedAppAttempts(): Int {
        val next = synchronized(sessionLock) {
            val state = loadOrGetSessionStateLocked()
            val updated = state.blockedAppAttempts + 1
            cachedSessionState = state.copy(blockedAppAttempts = updated)
            updated
        }
        prefs.edit().putInt(KEY_BLOCKED_APP_ATTEMPTS, next).apply()
        return next
    }

    fun incrementBlockedNotifications(): Int {
        val next = synchronized(sessionLock) {
            val state = loadOrGetSessionStateLocked()
            val updated = state.blockedNotifications + 1
            cachedSessionState = state.copy(blockedNotifications = updated)
            updated
        }
        prefs.edit().putInt(KEY_BLOCKED_NOTIFICATIONS, next).apply()
        return next
    }

    /**
     * Allow-Only Enforcement:
     * Every app (including any external Home Launcher when Focus is not the default Home Launcher)
     * is BLOCKED during an active Focus session UNLESS:
     *  - It is Focus itself
     *  - It is an active phone/dialer/emergency/keyboard/system-UI component
     *  - The user manually enabled (allowed) it in Shield
     */
    fun shouldBlockPackage(packageName: String, ownPackageName: String): Boolean {
        if (!isSessionActive()) return false
        if (packageName.isBlank() || packageName == ownPackageName) return false
        if (com.example.system.StudyBrowserFilter.isExternalBrowserPackage(packageName)) {
            return true
        }
        if (getAllowedPackages().contains(packageName)) return false
        if (com.example.system.PermissionHelper.isExternalHomeLauncher(appContext, packageName)) {
            return true
        }
        if (isCallOrKeyboardPackage(packageName)) return false
        if (isCoreSystemUiOrEssential(packageName)) return false
        return true
    }

    private data class InMemorySessionState(
        val isActive: Boolean,
        val startWallMs: Long,
        val endWallMs: Long,
        val totalDurationMs: Long,
        val lastElapsedMs: Long,
        val accumulatedMs: Long,
        val activeTaskId: Long,
        val activeTaskTitle: String,
        val pomodoroEnabled: Boolean,
        val pomodoroWorkMinutes: Int,
        val pomodoroBreakMinutes: Int,
        val blockedAppAttempts: Int,
        val blockedNotifications: Int
    ) {
        companion object {
            val INACTIVE = InMemorySessionState(
                isActive = false,
                startWallMs = 0L,
                endWallMs = 0L,
                totalDurationMs = 0L,
                lastElapsedMs = 0L,
                accumulatedMs = 0L,
                activeTaskId = -1L,
                activeTaskTitle = "Deep Study",
                pomodoroEnabled = false,
                pomodoroWorkMinutes = 25,
                pomodoroBreakMinutes = 5,
                blockedAppAttempts = 0,
                blockedNotifications = 0
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "focus_strict_lock_store"
        private const val CHECKPOINT_PERSIST_INTERVAL_MS = 15_000L

        private val sessionLock = Any()

        @Volatile
        private var cachedSessionState: InMemorySessionState? = null

        @Volatile
        private var lastCheckpointPersistElapsedMs: Long = 0L

        @Volatile
        private var lastCompletedSessionStartWallMs: Long = -1L

        @Volatile
        private var cachedOwnerProfile: OwnerFaceProfile? = null

        @Volatile
        private var cachedOwnerProfileRaw: String? = null

        @Volatile
        private var cachedAllowedPackages: Set<String>? = null

        const val KEY_SESSION_ACTIVE = "session_active"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        private const val KEY_OWNER_FACE_PROFILE_V2 = "owner_face_profile_v2"
        private const val KEY_OWNER_FACE_VERSION = "owner_face_version"
        private const val KEY_OWNER_FACE_ENROLLED_AT = "owner_face_enrolled_at"
        private const val KEY_STRICT_BLOCK_ALL = "strict_block_all_mode"
        private const val KEY_LOCK_INSIDE_FOCUS_APP = "lock_inside_focus_app"
        private const val KEY_SUPPRESS_NOTIFICATIONS = "suppress_notifications"
        private const val KEY_DEFAULT_POMODORO_ENABLED = "default_pomodoro_enabled"
        private const val KEY_DEFAULT_POMODORO_WORK_MIN = "default_pomodoro_work_min"
        private const val KEY_DEFAULT_POMODORO_BREAK_MIN = "default_pomodoro_break_min"
        private const val KEY_SELECTED_THEME_ID = "selected_theme_id"
        private const val KEY_SELECTED_TREE_SPECIES_ID = "selected_tree_species_id"
        private const val KEY_PREV_DND_FILTER = "previous_dnd_filter"
        private const val KEY_HAS_PREV_DND_POLICY = "has_previous_dnd_policy"
        private const val KEY_PREV_DND_CATEGORIES = "previous_dnd_categories"
        private const val KEY_PREV_DND_CALL_SENDERS = "previous_dnd_call_senders"
        private const val KEY_PREV_DND_MSG_SENDERS = "previous_dnd_msg_senders"
        private const val KEY_PREV_DND_SUPPRESSED = "previous_dnd_suppressed"
        private const val KEY_WHITELISTED_PACKAGES = "whitelisted_packages"
        private const val KEY_WHITELISTED_PACKAGES_CSV = "whitelisted_packages_csv_v2"
        private const val KEY_WHITELISTED_EXPLICITLY_SAVED = "whitelisted_packages_explicitly_saved"
        private const val KEY_SESSION_START_WALL = "session_start_wall"
        private const val KEY_SESSION_END_WALL = "session_end_wall"
        private const val KEY_SESSION_TOTAL_MS = "session_total_ms"
        private const val KEY_SESSION_START_ELAPSED = "session_start_elapsed"
        private const val KEY_SESSION_LAST_ELAPSED = "session_last_elapsed"
        private const val KEY_SESSION_ACCUMULATED_MS = "session_accumulated_ms"
        private const val KEY_ACTIVE_TASK_ID = "active_task_id"
        private const val KEY_ACTIVE_TASK_TITLE = "active_task_title"
        private const val KEY_POMODORO_ENABLED = "pomodoro_enabled"
        private const val KEY_POMODORO_WORK_MIN = "pomodoro_work_min"
        private const val KEY_POMODORO_BREAK_MIN = "pomodoro_break_min"
        private const val KEY_BLOCKED_APP_ATTEMPTS = "blocked_app_attempts"
        private const val KEY_BLOCKED_NOTIFICATIONS = "blocked_notifications"

        private val CALL_AND_TELECOM_PACKAGES = setOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.samsung.android.app.telephonyui",
            "com.miui.incallui",
            "com.android.contacts",
            "com.oneplus.dialer",
            "com.oplus.incallui",
            "com.coloros.incallui",
            "com.vivo.incallui",
            "com.iqoo.incallui",
            "com.asus.dialer",
            "com.nothing.dialer",
            "com.huawei.contacts",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
            "com.truecaller",
            "com.truecaller.partner"
        )

        private val AUTH_AND_LOGIN_SDK_PACKAGES = setOf(
            "com.truecaller",
            "com.truecaller.partner",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.google.android.gsf.login",
            "com.android.credentials",
            "com.google.android.apps.authenticator2",
            "com.microsoft.authenticator",
            "com.samsung.android.samsungpass",
            "com.samsung.android.biometrics.app.setting"
        )

        private val CAMERA_PACKAGES = setOf(
            "com.android.camera",
            "com.android.camera2",
            "com.google.android.GoogleCamera",
            "com.sec.android.app.camera",
            "com.samsung.android.camera",
            "com.oplus.camera",
            "com.coloros.camera",
            "com.oneplus.camera",
            "com.miui.camera",
            "com.android.MtkCamera",
            "com.vivo.camera",
            "com.motorola.camera",
            "com.motorola.camera2",
            "com.motorola.camera3",
            "com.huawei.camera",
            "com.hihonor.camera",
            "com.asus.camera",
            "com.sonyericsson.android.camera",
            "com.sonymobile.camera",
            "com.transsion.camera",
            "com.nothing.camera",
            "org.codeaurora.snapcam",
            "net.sourceforge.opencamera"
        )

        private val ESSENTIAL_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.printspooler",
            "com.android.bips",
            "com.google.android.printservice.recommendation",
            "com.android.printservice.recommendation",
            "com.android.documentsui",
            "com.google.android.documentsui",
            "com.android.externalstorage",
            "com.android.providers.downloads.ui",
            "com.android.providers.downloads",
            "android"
        )

        fun isAuthOrLoginSdkPackage(pkg: String): Boolean {
            if (pkg.isBlank()) return false
            if (AUTH_AND_LOGIN_SDK_PACKAGES.contains(pkg)) return true
            val lower = pkg.lowercase()
            return lower == "com.truecaller" ||
                lower.startsWith("com.truecaller.") ||
                lower.contains("truecaller") ||
                lower == "com.google.android.gms" ||
                lower == "com.google.android.gsf" ||
                lower == "com.android.credentials" ||
                lower == "com.google.android.webview" ||
                lower == "com.android.webview" ||
                lower == "com.samsung.android.samsungpass" ||
                lower == "com.samsung.android.samsungpassautofill" ||
                lower == "com.samsung.android.biometrics.app.setting" ||
                lower.endsWith(".credentialmanager") ||
                lower.contains("credentialmanager")
        }

        fun isGoogleLensOrMediaPickerPackage(pkg: String): Boolean {
            if (pkg.isBlank()) return false
            val lower = pkg.lowercase()
            return lower == "com.google.ar.lens" ||
                lower == "com.google.android.providers.media.module" ||
                lower == "com.android.providers.media.module" ||
                lower == "com.android.providers.media" ||
                lower == "com.google.android.photopicker" ||
                lower == "com.android.photopicker" ||
                lower == "com.android.intentresolver" ||
                lower == "com.android.htmlviewer" ||
                lower == "com.samsung.android.app.galaxyfinder" ||
                lower == "com.samsung.android.visionintelligence" ||
                lower.contains("photopicker") ||
                lower.contains("intentresolver")
        }

        fun isCameraPackage(pkg: String): Boolean {
            if (pkg.isBlank()) return false
            if (CAMERA_PACKAGES.contains(pkg)) return true
            val lower = pkg.lowercase()
            return lower == "com.android.camera" ||
                lower == "com.android.camera2" ||
                lower.endsWith(".camera") ||
                lower.endsWith(".camera2") ||
                lower.endsWith(".camera3") ||
                lower.contains("googlecamera") ||
                lower == "com.sec.android.app.camera"
        }

        fun isPrintOrDocumentSystemPackage(pkg: String): Boolean {
            if (pkg.isBlank()) return false
            val lower = pkg.lowercase()
            return lower == "com.android.printspooler" ||
                lower == "com.android.bips" ||
                lower.contains("printspooler") ||
                lower.contains("printservice") ||
                lower.contains("printplugin") ||
                lower == "com.android.documentsui" ||
                lower == "com.google.android.documentsui" ||
                lower.endsWith(".documentsui") ||
                lower == "com.android.providers.downloads.ui" ||
                lower == "com.android.externalstorage"
        }

        fun shouldBlockPackageStatic(
            lockStore: FocusLockStore,
            packageName: String,
            ownPackageName: String
        ): Boolean = lockStore.shouldBlockPackage(packageName, ownPackageName)

        private val FLOATING_BAR_AND_MULTIWINDOW_PACKAGES = setOf(
            // Xiaomi MIUI / HyperOS Floating Windows, Smart Toolbox, Video Toolbox & Quick Ball
            "com.miui.freeform",
            "com.miui.securityadd",
            "com.miui.touchassistant",
            "com.xiaomi.joyose",
            "com.miui.vpnsdkmanager",
            // Samsung One UI Edge Panels, Multi-Window Tray & Game Booster Floating Bar
            "com.samsung.android.app.cocktailbarservice",
            "com.samsung.android.app.appsedge",
            "com.samsung.android.app.taskedge",
            "com.samsung.android.app.clipboardedge",
            "com.samsung.android.multiwindow",
            "com.samsung.android.game.gametools",
            // Oppo ColorOS / Realme UI / OnePlus OxygenOS Smart Sidebar, Flexible Window & Floating Assistant
            "com.coloros.smartsidebar",
            "com.oplus.smartsidebar",
            "com.coloros.floatassistant",
            "com.oplus.floatassistant",
            "com.coloros.gamespaceui",
            "com.oplus.games",
            "com.oneplus.gamespace",
            // Vivo OriginOS / FuntouchOS Small Window & Easy Touch Floating Bar
            "com.vivo.smartmultiwindow",
            "com.vivo.floatingball",
            "com.vivo.gamecube",
            "com.vivo.upslide",
            // Huawei EMUI / Honor MagicOS Multi-Window Dock & Floating Tasks
            "com.huawei.android.FloatTasks",
            "com.hihonor.android.FloatTasks",
            "com.huawei.android.floattasks",
            "com.hihonor.android.floattasks",
            // Motorola / Asus / Transsion (Infinix / Tecno) Smart Panel & Freeform
            "com.motorola.freeform",
            "com.asus.freeform",
            "com.transsion.smartpanel",
            "com.transsion.multiwindow"
        )

        fun isFloatingBarOrMultiWindowPackage(pkg: String, className: String = ""): Boolean {
            if (pkg.isBlank()) return false
            if (FLOATING_BAR_AND_MULTIWINDOW_PACKAGES.contains(pkg)) return true
            val lowerPkg = pkg.lowercase()
            if (lowerPkg == "com.truecaller" ||
                lowerPkg.startsWith("com.truecaller.") ||
                lowerPkg == "com.google.ar.lens" ||
                lowerPkg == "com.google.android.gms" ||
                lowerPkg == "com.android.credentials"
            ) {
                return false
            }
            val lowerClass = className.lowercase()
            if (lowerPkg.contains("smartsidebar") ||
                lowerPkg.contains("cocktailbar") ||
                lowerPkg.contains("freeform") ||
                lowerPkg.contains("floatassistant") ||
                lowerPkg.contains("floatingball") ||
                lowerPkg.contains("floattasks") ||
                lowerPkg.contains("smartmultiwindow") ||
                lowerPkg.contains("touchassistant") ||
                lowerPkg.contains("smartpanel") ||
                lowerPkg.contains("appsedge") ||
                lowerPkg.contains("taskedge")
            ) {
                return true
            }
            // Note: Do NOT match standard "android.widget.popupwindow" here because normal app dropdowns,
            // Truecaller SDK login dialogs, and browser menus use Android's PopupWindow widget.
            if (lowerClass.isNotEmpty() &&
                !lowerClass.startsWith("android.widget.popupwindow") &&
                (
                    lowerClass.contains("smartsidebar") ||
                        lowerClass.contains("cocktailbar") ||
                        lowerClass.contains("freeform") ||
                        lowerClass.contains("floatingwindow") ||
                        lowerClass.contains("floatwindow") ||
                        lowerClass.contains("popuptask") ||
                        lowerClass.contains("multiwindow") ||
                        lowerClass.contains("splitscreen") ||
                        lowerClass.contains("pipmenu") ||
                        lowerClass.contains("edgepanel") ||
                        lowerClass.contains("smartpanel") ||
                        lowerClass.contains("minilauncher")
                    )
            ) {
                return true
            }
            return false
        }

        fun isCallOrKeyboardPackage(pkg: String): Boolean {
            if (CALL_AND_TELECOM_PACKAGES.contains(pkg)) return true
            val lower = pkg.lowercase()
            return lower.contains("dialer") ||
                lower.contains("telecom") ||
                lower.contains("incallui") ||
                lower.contains("telephony") ||
                lower.contains("callscreen") ||
                lower == "com.android.phone" ||
                lower.contains("emergency") ||
                lower.contains("inputmethod") ||
                lower.contains("keyboard") ||
                lower.contains("honeyboard")
        }

        fun isCoreSystemUiOrEssential(pkg: String): Boolean {
            if (isFloatingBarOrMultiWindowPackage(pkg)) return false
            if (isCallOrKeyboardPackage(pkg)) return true
            if (isAuthOrLoginSdkPackage(pkg)) return true
            if (isGoogleLensOrMediaPickerPackage(pkg)) return true
            if (isCameraPackage(pkg)) return true
            if (isPrintOrDocumentSystemPackage(pkg)) return true
            return ESSENTIAL_SYSTEM_PACKAGES.contains(pkg)
        }

        fun isAlwaysAllowedSystemPackage(pkg: String): Boolean {
            if (isFloatingBarOrMultiWindowPackage(pkg)) return false
            if (isCoreSystemUiOrEssential(pkg)) return true
            if (pkg.lowercase().contains("launcher")) return true
            return false
        }
    }
}
