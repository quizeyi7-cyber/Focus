package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock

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
 * Direct-Boot-aware persistent store for active strict focus lock state, owner biometric
 * signature, and fast synchronous blocked-package lookup used by AccessibilityService,
 * NotificationListenerService, MonitorService, and BootCompletedReceiver.
 */
class FocusLockStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = run {
        val deviceCtx = appContext.createDeviceProtectedStorageContext()
        deviceCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var isOnboardingComplete: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, value).apply()

    var strictBlockAllMode: Boolean
        get() = prefs.getBoolean(KEY_STRICT_BLOCK_ALL, false)
        set(value) = prefs.edit().putBoolean(KEY_STRICT_BLOCK_ALL, value).apply()

    var suppressNotifications: Boolean
        get() = prefs.getBoolean(KEY_SUPPRESS_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_SUPPRESS_NOTIFICATIONS, value).apply()

    var previousDndFilter: Int
        get() = prefs.getInt(KEY_PREV_DND_FILTER, -1)
        set(value) = prefs.edit().putInt(KEY_PREV_DND_FILTER, value).apply()

    fun saveOwnerFaceSignature(vector: FloatArray) {
        val serialized = vector.joinToString(",") { "%.6f".format(java.util.Locale.US, it) }
        prefs.edit()
            .putString(KEY_OWNER_FACE_SIGNATURE, serialized)
            .putLong(KEY_OWNER_FACE_ENROLLED_AT, System.currentTimeMillis())
            .commit()
    }

    fun getOwnerFaceSignature(): FloatArray? {
        val raw = prefs.getString(KEY_OWNER_FACE_SIGNATURE, null) ?: return null
        if (raw.isBlank()) return null
        return try {
            val parts = raw.split(",")
            FloatArray(parts.size) { parts[it].toFloat() }
        } catch (_: Exception) {
            null
        }
    }

    fun hasOwnerFaceEnrolled(): Boolean = getOwnerFaceSignature() != null

    fun setBlockedPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_BLOCKED_PACKAGES, packages.toSet()).apply()
    }

    fun getBlockedPackages(): Set<String> {
        return prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
    }

    fun setWhitelistedPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_WHITELISTED_PACKAGES, packages.toSet()).apply()
    }

    fun getWhitelistedPackages(): Set<String> {
        return prefs.getStringSet(KEY_WHITELISTED_PACKAGES, emptySet())?.toSet() ?: emptySet()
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

    fun isSessionActive(): Boolean {
        if (!prefs.getBoolean(KEY_SESSION_ACTIVE, false)) return false
        return getActiveSessionSnapshot().remainingMs > 0L
    }

    /**
     * Computes remaining session duration with anti-clock-manipulation protection and seamless
     * device reboot recovery.
     */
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
                // Same boot cycle: advance monotonic clock to resist system date/time tampering
                val delta = nowElapsed - lastElapsed
                if (delta > 0L) {
                    accumulated += delta
                    prefs.edit()
                        .putLong(KEY_SESSION_LAST_ELAPSED, nowElapsed)
                        .putLong(KEY_SESSION_ACCUMULATED_MS, accumulated)
                        .apply()
                }
                val monotonicRemaining = (totalMs - accumulated).coerceAtLeast(0L)
                // Take the larger remaining value so jumping device clock forward cannot bypass lock
                maxOf(wallRemaining, monotonicRemaining).coerceAtMost(totalMs)
            } else {
                // Device rebooted: elapsedRealtime reset to 0; resume accurately via wall-clock end time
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

    fun shouldBlockPackage(packageName: String, ownPackageName: String): Boolean {
        if (!isSessionActive()) return false
        if (packageName.isBlank() || packageName == ownPackageName) return false
        if (isAlwaysAllowedSystemPackage(packageName)) return false

        return if (strictBlockAllMode) {
            val whitelisted = getWhitelistedPackages()
            !whitelisted.contains(packageName)
        } else {
            getBlockedPackages().contains(packageName)
        }
    }

    companion object {
        private const val PREFS_NAME = "focus_strict_lock_store"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        private const val KEY_OWNER_FACE_SIGNATURE = "owner_face_sig_v1"
        private const val KEY_OWNER_FACE_ENROLLED_AT = "owner_face_enrolled_at"
        private const val KEY_STRICT_BLOCK_ALL = "strict_block_all_mode"
        private const val KEY_SUPPRESS_NOTIFICATIONS = "suppress_notifications"
        private const val KEY_PREV_DND_FILTER = "previous_dnd_filter"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_WHITELISTED_PACKAGES = "whitelisted_packages"
        private const val KEY_SESSION_ACTIVE = "session_active"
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

        private val ESSENTIAL_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.samsung.android.dialer",
            "com.android.incallui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "android"
        )

        fun isAlwaysAllowedSystemPackage(pkg: String): Boolean {
            if (ESSENTIAL_SYSTEM_PACKAGES.contains(pkg)) return true
            if (pkg.contains("inputmethod") || pkg.contains("keyboard") || pkg.contains("launcher")) {
                return true
            }
            return false
        }
    }
}
