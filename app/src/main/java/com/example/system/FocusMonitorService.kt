package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.FocusDatabase
import com.example.data.FocusLockStore
import com.example.data.FocusSessionLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Unkillable persistent foreground service enforcing strict, call-safe Focus sessions:
 * - Priority Do Not Disturb: silences distracting app alerts while ALWAYS allowing phone calls & alarms
 * - Always exempts active/ringing phone calls and multi-OEM dialer/InCall screens
 * - 250ms UsageStats guard with fresh foreground resolution (no stale package false positives)
 * - Partial WakeLock + AlarmManager self-healing watchdog + task-removal recovery
 */
class FocusMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var lockStore: FocusLockStore
    private var monitorJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastBlockedNotifyMs = 0L
    private var lastKnownForegroundPkg: String? = null
    private var lastKnownForegroundAtMs = 0L
    private var isStoppingIntentionally = false

    override fun onCreate() {
        super.onCreate()
        lockStore = FocusLockStore(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            isStoppingIntentionally = true
            FocusWatchdogReceiver.cancel(this)
            restoreDoNotDisturb()
            releaseWakeLock()
            FocusOverlayController.dismiss(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val snapshot = lockStore.getActiveSessionSnapshot()
        if (!snapshot.isActive) {
            isStoppingIntentionally = true
            FocusWatchdogReceiver.cancel(this)
            restoreDoNotDisturb()
            releaseWakeLock()
            stopSelf()
            return START_NOT_STICKY
        }

        isStoppingIntentionally = false
        val notification = buildNotification(snapshot.remainingMs, snapshot.activeTaskTitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        acquireWakeLock(snapshot.remainingMs)
        enableCallSafePriorityDnd()
        FocusWatchdogReceiver.scheduleNext(applicationContext)
        startMonitoringLoop()

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (lockStore.isSessionActive()) {
            FocusWatchdogReceiver.scheduleNext(applicationContext, intervalMs = 1_000L)
            start(applicationContext)
            if (!PermissionHelper.isPhoneCallActiveOrRinging(applicationContext)) {
                FocusOverlayController.showBlockedShield(
                    context = applicationContext,
                    title = "Focus Cannot Be Closed",
                    subtitle = "Strict focus protection keeps Focus active until your study session ends.",
                    autoHideMs = 2300L
                )
                FocusOverlayController.bringFocusToFront(applicationContext)
            }
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        if (!isStoppingIntentionally && ::lockStore.isInitialized && lockStore.isSessionActive()) {
            FocusWatchdogReceiver.scheduleNext(applicationContext, intervalMs = 1_500L)
        }
        super.onDestroy()
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            var tickCounter = 0
            while (isActive) {
                val snapshot = lockStore.getActiveSessionSnapshot()
                if (!snapshot.isActive || snapshot.remainingMs <= 0L) {
                    completeSessionNaturally(
                        snapshot.startWallMs,
                        snapshot.totalDurationMs,
                        snapshot.activeTaskTitle,
                        snapshot.blockedAppAttempts,
                        snapshot.blockedNotifications
                    )
                    break
                }

                // Update live notification every 1 second
                if (tickCounter % 4 == 0) {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.notify(
                        NOTIFICATION_ID,
                        buildNotification(snapshot.remainingMs, snapshot.activeTaskTitle)
                    )
                    if (lockStore.suppressNotifications) {
                        enforceCallSafeDndStillActive()
                    }
                }

                // Re-arm watchdog every 20 seconds
                if (tickCounter % 80 == 0) {
                    FocusWatchdogReceiver.scheduleNext(applicationContext)
                }

                checkForegroundViaUsageStats()

                tickCounter++
                delay(250L)
            }
        }
    }

    private fun checkForegroundViaUsageStats() {
        if (!PermissionHelper.hasUsageStatsPermission(this)) return
        // CALL-SAFE GUARANTEE: Never block or overlay while phone is ringing or in a call
        if (PermissionHelper.isPhoneCallActiveOrRinging(this)) return

        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val end = System.currentTimeMillis()
        val start = end - 3500L
        var detectedPkg: String? = null
        var detectedClass: String? = null

        try {
            val events = usm.queryEvents(start, end)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForegroundEvent) {
                    detectedPkg = event.packageName
                    detectedClass = event.className
                }
            }
        } catch (_: Exception) {
            return
        }

        if (detectedPkg != null) {
            lastKnownForegroundPkg = detectedPkg
            lastKnownForegroundAtMs = end
        } else if (end - lastKnownForegroundAtMs > 6000L) {
            // Clear stale foreground cache so returning to Focus never triggers false re-blocks
            lastKnownForegroundPkg = null
        }

        val activePkg = detectedPkg ?: lastKnownForegroundPkg ?: return
        if (activePkg == packageName) return
        if (FocusLockStore.isCallOrKeyboardPackage(activePkg)) return

        // 1. Strict Anti-Uninstall, Anti-Clear-Data, Anti-Force-Stop & Settings Guard
        if (isProtectedSettingsOrInstaller(activePkg, detectedClass)) {
            triggerStrictBlock(
                title = "Strict Protection Active",
                subtitle = "Settings, Clear Data, Force Stop & Uninstall are locked until Focus ends."
            )
            return
        }

        // 2. Strict "Lock Inside Focus App" enforcement
        if (lockStore.lockInsideFocusApp) {
            val isExplicitlyWhitelisted = lockStore.getWhitelistedPackages().contains(activePkg)
            if (!isExplicitlyWhitelisted && activePkg != "com.android.systemui") {
                triggerStrictBlock(
                    title = "Focus Lock Active",
                    subtitle = "You cannot close or leave Focus until your session finishes."
                )
                return
            }
        }

        // 3. Disallowed Apps Blocking
        if (lockStore.shouldBlockPackage(activePkg, packageName)) {
            triggerStrictBlock(
                title = "Distraction Blocked",
                subtitle = "Stay locked in until your Focus session completes."
            )
        }
    }

    private fun triggerStrictBlock(title: String, subtitle: String) {
        val now = System.currentTimeMillis()
        if (now - lastBlockedNotifyMs > 750L) {
            lastBlockedNotifyMs = now
            lockStore.incrementBlockedAppAttempts()
            FocusOverlayController.showBlockedShield(
                context = this,
                title = title,
                subtitle = subtitle,
                autoHideMs = 2300L
            )
            FocusOverlayController.bringFocusToFront(this)
        }
    }

    private fun isProtectedSettingsOrInstaller(pkg: String, className: String?): Boolean {
        val lowerPkg = pkg.lowercase()
        val lowerClass = className?.lowercase() ?: ""
        return lowerPkg == "com.android.settings" ||
            lowerPkg.contains("packageinstaller") ||
            lowerPkg.contains("securitycenter") ||
            lowerPkg.contains("safecenter") ||
            lowerPkg == "com.samsung.android.lool" ||
            lowerPkg == "com.samsung.android.app.settings" ||
            lowerClass.contains("deviceadminadd") ||
            lowerClass.contains("installedappdetails") ||
            lowerClass.contains("uninstaller")
    }

    private fun acquireWakeLock(remainingMs: Long) {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Focus:StrictMonitorWakeLock").apply {
                setReferenceCounted(false)
                acquire((remainingMs + 60_000L).coerceAtMost(12 * 3600_000L))
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            wakeLock = null
        } catch (_: Exception) {
        }
    }

    private suspend fun completeSessionNaturally(
        startWallMs: Long,
        totalDurationMs: Long,
        taskTitle: String,
        blockedAttempts: Int,
        blockedNotifications: Int
    ) {
        isStoppingIntentionally = true
        val activeTaskId = lockStore.getActiveSessionSnapshot().activeTaskId
        lockStore.stopFocusSession()
        FocusWatchdogReceiver.cancel(this)
        restoreDoNotDisturb()
        releaseWakeLock()
        FocusOverlayController.dismiss(this)

        try {
            val db = FocusDatabase.getInstance(applicationContext)
            val plannedMin = (totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
            db.focusSessionLogDao().insertSessionLog(
                FocusSessionLog(
                    taskTitle = taskTitle,
                    plannedDurationMinutes = plannedMin,
                    actualDurationMinutes = plannedMin,
                    completedNaturally = true,
                    blockedAppAttempts = blockedAttempts,
                    blockedNotifications = blockedNotifications,
                    startedAt = startWallMs,
                    endedAt = System.currentTimeMillis()
                )
            )
            if (activeTaskId > 0L) {
                db.studyTaskDao().incrementTaskPomodoro(activeTaskId)
            }
        } catch (_: Exception) {
        }

        showCompletionNotification(taskTitle, (totalDurationMs / 60_000L).toInt().coerceAtLeast(1))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * Enables Call-Safe Priority DND: silences distracting app notifications while ALWAYS allowing
     * incoming phone calls (from anyone), repeat callers, and alarms.
     */
    private fun enableCallSafePriorityDnd() {
        if (!lockStore.suppressNotifications) return
        if (!PermissionHelper.hasDndPolicyAccess(this)) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (lockStore.previousDndFilter == -1) {
                lockStore.previousDndFilter = nm.currentInterruptionFilter
                val prevPolicy = nm.notificationPolicy
                lockStore.savePreviousDndPolicy(
                    categories = prevPolicy.priorityCategories,
                    callSenders = prevPolicy.priorityCallSenders,
                    messageSenders = prevPolicy.priorityMessageSenders,
                    suppressedEffects = prevPolicy.suppressedVisualEffects
                )
            }
            val callSafePolicy = NotificationManager.Policy(
                NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED
            )
            nm.notificationPolicy = callSafePolicy
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } catch (_: Exception) {
        }
    }

    private fun enforceCallSafeDndStillActive() {
        if (!PermissionHelper.hasDndPolicyAccess(this)) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                lockStore.incrementBlockedNotifications()
            }
        } catch (_: Exception) {
        }
    }

    private fun restoreDoNotDisturb() {
        if (!PermissionHelper.hasDndPolicyAccess(this)) return
        val prev = lockStore.previousDndFilter
        if (prev != -1) {
            try {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val savedPolicy = lockStore.getPreviousDndPolicy()
                if (nm != null && savedPolicy != null) {
                    nm.notificationPolicy = NotificationManager.Policy(
                        savedPolicy[0],
                        savedPolicy[1],
                        savedPolicy[2],
                        savedPolicy[3]
                    )
                }
                nm?.setInterruptionFilter(prev)
            } catch (_: Exception) {
            }
            lockStore.previousDndFilter = -1
            lockStore.clearPreviousDndPolicy()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.focus_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.focus_channel_description)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)

            val doneChannel = NotificationChannel(
                COMPLETION_CHANNEL_ID,
                "Focus Complete",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(doneChannel)
        }
    }

    private fun buildNotification(remainingMs: Long, taskTitle: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formatted = formatDuration(remainingMs)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Focus Locked • $formatted remaining")
            .setContentText("Studying: $taskTitle • Calls allowed")
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    private fun showCompletionNotification(taskTitle: String, minutes: Int) {
        if (!PermissionHelper.hasPostNotificationsPermission(this)) return
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, COMPLETION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Focus Session Complete")
            .setContentText("Completed $minutes min on $taskTitle. All apps unlocked.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(COMPLETION_NOTIFICATION_ID, notif)
    }

    companion object {
        private const val CHANNEL_ID = "focus_active_session_channel"
        private const val COMPLETION_CHANNEL_ID = "focus_completion_channel"
        private const val NOTIFICATION_ID = 4101
        private const val COMPLETION_NOTIFICATION_ID = 4102
        const val ACTION_START_SERVICE = "com.quizeyi.focus.ACTION_START_MONITOR"
        const val ACTION_STOP_SERVICE = "com.quizeyi.focus.ACTION_STOP_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context, FocusMonitorService::class.java).apply {
                action = ACTION_START_SERVICE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FocusMonitorService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun formatDuration(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0) {
                String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
    }
}
