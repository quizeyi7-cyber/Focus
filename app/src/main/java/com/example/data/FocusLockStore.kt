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
 * Security model: ALL apps are blocked by default during an active Focus session.
 * Only apps explicitly enabled (allowed) by the user — plus phone calls, keyboards, and Focus —
 * can open during Focus.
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

    var lockInsideFocusApp: Boolean
        get() = prefs.getBoolean(KEY_LOCK_INSIDE_FOCUS_APP, true)
        set(value) = prefs.edit().putBoolean(KEY_LOCK_INSIDE_FOCUS_APP, value).apply()

    var suppressNotifications: Boolean
        get() = prefs.getBoolean(KEY_SUPPRESS_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_SUPPRESS_NOTIFICATIONS, value).apply()

    var previousDndFilter: Int
        get() = prefs.getInt(KEY_PREV_DND_FILTER, -1)
        set(value) = prefs.edit().putInt(KEY_PREV_DND_FILTER, value).apply()

    var selectedThemeId: String
        get() = prefs.getString(KEY_SELECTED_THEME_ID, "glass_obsidian") ?: "glass_obsidian"
        set(value) = prefs.edit().putString(KEY_SELECTED_THEME_ID, value).apply()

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

    @Volatile
    private var cachedOwnerProfile: OwnerFaceProfile? = null

    @Volatile
    private var cachedOwnerProfileRaw: String? = null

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
            .commit()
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

    fun hasOwnerFaceEnrolled(): Boolean = getOwnerFaceProfile() != null

    @Volatile
    private var cachedAllowedPackages: Set<String>? = null

    /**
     * Single source of truth for manually allowed apps during Focus.
     * Caches the immutable set in memory for O(1) zero-allocation lookups and writes via .apply()
     * so toggling apps in the Shield list never stalls the main thread on flash storage I/O.
     */
    fun setAllowedPackages(packages: Set<String>) {
        val copy = HashSet(packages)
        cachedAllowedPackages = copy
        prefs.edit()
            .putStringSet(KEY_WHITELISTED_PACKAGES, copy)
            .apply()
    }

    fun getAllowedPackages(): Set<String> {
        cachedAllowedPackages?.let { return it }
        val stored = prefs.getStringSet(KEY_WHITELISTED_PACKAGES, null)
        val copy = if (stored != null) HashSet(stored) else emptySet()
        cachedAllowedPackages = copy
        return copy
    }

    fun isPackageAllowed(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        if (com.example.system.PermissionHelper.isExternalHomeLauncher(appContext, packageName)) {
            return false
        }
        return getAllowedPackages().contains(packageName)
    }

    // Legacy compatibility aliases delegating cleanly to allowed packages
    fun setWhitelistedPackages(packages: Set<String>) = setAllowedPackages(packages)
    fun getWhitelistedPackages(): Set<String> = getAllowedPackages()

    /**
     * Tracks packages suspended at the OS level via Device Owner (DPC) during an active Focus session
     * so they are guaranteed to be unsuspended when Focus ends.
     */
    fun setDpcSuspendedPackages(packages: Set<String>) {
        prefs.edit()
            .putStringSet(KEY_DPC_SUSPENDED_PACKAGES, HashSet(packages))
            .apply()
    }

    fun getDpcSuspendedPackages(): Set<String> {
        val stored = prefs.getStringSet(KEY_DPC_SUSPENDED_PACKAGES, null) ?: return emptySet()
        return HashSet(stored)
    }

    fun clearDpcSuspendedPackages() {
        if (prefs.contains(KEY_DPC_SUSPENDED_PACKAGES)) {
            prefs.edit().remove(KEY_DPC_SUSPENDED_PACKAGES).apply()
        }
    }

    fun startFocusSession(
        durationMs: Long,
        taskId: Long,
        taskTitle: String,
        pomodoroEnabled: Boolean,
        pomodoroWorkMinutes: Int,
        pomodoroBreakMinutes: Int
    ) {
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        prefs.edit()
            .putBoolean(KEY_SESSION_ACTIVE, true)
            .putLong(KEY_SESSION_START_WALL, nowWall)
            .putLong(KEY_SESSION_END_WALL, nowWall + durationMs)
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
            .commit()
    }

    fun stopFocusSession() {
        prefs.edit()
            .putBoolean(KEY_SESSION_ACTIVE, false)
            .putLong(KEY_SESSION_END_WALL, 0L)
            .commit()
    }

    fun isSessionActiveFast(): Boolean = prefs.getBoolean(KEY_SESSION_ACTIVE, false)

    fun isSessionActive(): Boolean {
        if (!prefs.getBoolean(KEY_SESSION_ACTIVE, false)) return false
        return getActiveSessionSnapshot().remainingMs > 0L
    }

    fun getActiveSessionSnapshot(): ActiveSessionSnapshot {
        val active = prefs.getBoolean(KEY_SESSION_ACTIVE, false)
        val startWall = prefs.getLong(KEY_SESSION_START_WALL, 0L)
        val endWall = prefs.getLong(KEY_SESSION_END_WALL, 0L)
        val totalMs = prefs.getLong(KEY_SESSION_TOTAL_MS, 0L)
        val lastElapsed = prefs.getLong(KEY_SESSION_LAST_ELAPSED, 0L)
        var accumulated = prefs.getLong(KEY_SESSION_ACCUMULATED_MS, 0L)

        val remainingMs = if (!active || totalMs <= 0L) {
            0L
        } else {
            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val wallRemaining = (endWall - nowWall).coerceAtLeast(0L)

            if (nowElapsed >= lastElapsed && lastElapsed > 0L) {
                val delta = nowElapsed - lastElapsed
                if (delta > 0L) {
                    accumulated += delta
                    prefs.edit()
                        .putLong(KEY_SESSION_LAST_ELAPSED, nowElapsed)
                        .putLong(KEY_SESSION_ACCUMULATED_MS, accumulated)
                        .apply()
                }
                val monotonicRemaining = (totalMs - accumulated).coerceAtLeast(0L)
                maxOf(wallRemaining, monotonicRemaining).coerceAtMost(totalMs)
            } else {
                val elapsedWallSinceStart = (nowWall - startWall).coerceAtLeast(accumulated)
                val syncedAccumulated = elapsedWallSinceStart.coerceAtMost(totalMs)
                prefs.edit()
                    .putLong(KEY_SESSION_LAST_ELAPSED, nowElapsed)
                    .putLong(KEY_SESSION_ACCUMULATED_MS, syncedAccumulated)
                    .apply()
                (totalMs - syncedAccumulated).coerceAtLeast(0L)
            }
        }

        return ActiveSessionSnapshot(
            isActive = active && remainingMs > 0L,
            startWallMs = startWall,
            endWallMs = endWall,
            totalDurationMs = totalMs,
            remainingMs = remainingMs,
            activeTaskId = prefs.getLong(KEY_ACTIVE_TASK_ID, -1L),
            activeTaskTitle = prefs.getString(KEY_ACTIVE_TASK_TITLE, "Deep Study") ?: "Deep Study",
            pomodoroEnabled = prefs.getBoolean(KEY_POMODORO_ENABLED, true),
            pomodoroWorkMinutes = prefs.getInt(KEY_POMODORO_WORK_MIN, 25),
            pomodoroBreakMinutes = prefs.getInt(KEY_POMODORO_BREAK_MIN, 5),
            blockedAppAttempts = prefs.getInt(KEY_BLOCKED_APP_ATTEMPTS, 0),
            blockedNotifications = prefs.getInt(KEY_BLOCKED_NOTIFICATIONS, 0)
        )
    }

    fun incrementBlockedAppAttempts(): Int {
        val next = prefs.getInt(KEY_BLOCKED_APP_ATTEMPTS, 0) + 1
        prefs.edit().putInt(KEY_BLOCKED_APP_ATTEMPTS, next).apply()
        return next
    }

    fun incrementBlockedNotifications(): Int {
        val next = prefs.getInt(KEY_BLOCKED_NOTIFICATIONS, 0) + 1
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
        if (com.example.system.PermissionHelper.isExternalHomeLauncher(appContext, packageName)) {
            return true
        }
        if (isCallOrKeyboardPackage(packageName)) return false
        if (isCoreSystemUiOrEssential(packageName)) return false
        return !getAllowedPackages().contains(packageName)
    }

    companion object {
        private const val PREFS_NAME = "focus_strict_lock_store"
        const val KEY_SESSION_ACTIVE = "session_active"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        private const val KEY_OWNER_FACE_PROFILE_V2 = "owner_face_profile_v2"
        private const val KEY_OWNER_FACE_VERSION = "owner_face_version"
        private const val KEY_OWNER_FACE_ENROLLED_AT = "owner_face_enrolled_at"
        private const val KEY_STRICT_BLOCK_ALL = "strict_block_all_mode"
        private const val KEY_LOCK_INSIDE_FOCUS_APP = "lock_inside_focus_app"
        private const val KEY_SUPPRESS_NOTIFICATIONS = "suppress_notifications"
        private const val KEY_SELECTED_THEME_ID = "selected_theme_id"
        private const val KEY_PREV_DND_FILTER = "previous_dnd_filter"
        private const val KEY_HAS_PREV_DND_POLICY = "has_previous_dnd_policy"
        private const val KEY_PREV_DND_CATEGORIES = "previous_dnd_categories"
        private const val KEY_PREV_DND_CALL_SENDERS = "previous_dnd_call_senders"
        private const val KEY_PREV_DND_MSG_SENDERS = "previous_dnd_msg_senders"
        private const val KEY_PREV_DND_SUPPRESSED = "previous_dnd_suppressed"
        private const val KEY_WHITELISTED_PACKAGES = "whitelisted_packages"
        private const val KEY_DPC_SUSPENDED_PACKAGES = "dpc_suspended_packages"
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
            "com.google.android.apps.safetyhub"
        )

        private val ESSENTIAL_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "android"
        )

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
            if (isCallOrKeyboardPackage(pkg)) return true
            return ESSENTIAL_SYSTEM_PACKAGES.contains(pkg)
        }

        fun isAlwaysAllowedSystemPackage(pkg: String): Boolean {
            if (isCoreSystemUiOrEssential(pkg)) return true
            if (pkg.lowercase().contains("launcher")) return true
            return false
        }
    }
}
