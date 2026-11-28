package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
 * Battery-optimized foreground service that ONLY runs during an active Focus session:
 * - Zero continuous WakeLock (lets CPU enter deep sleep when screen is OFF)
 * - Screen-state aware: pauses UsageStats polling completely while screen is OFF
 * - Adaptive interval: 1500ms fallback when Accessibility Guard is active (6x less CPU),
 *   or 700ms when Accessibility Guard is off
 * - Strict allow-only enforcement: always respects manually Allowed apps & active phone calls
 * - Immediately stops itself and cancels all alarms when Focus ends or is inactive
 */
class FocusMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var lockStore: FocusLockStore
    private var monitorJob: Job? = null
    private var lastBlockedNotifyMs = 0L
    private var lastNotifUpdateMs = 0L
    private var lastWatchdogArmMs = 0L
    private var lastKnownForegroundPkg: String? = null
    private var lastKnownForegroundAtMs = 0L
    private var isStoppingIntentionally = false

    @Volatile
    private var isScreenInteractive = true
    private var screenReceiverRegistered = false

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    lastKnownForegroundPkg = null
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        lockStore = FocusLockStore(this)
        createNotificationChannel()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = pm?.isInteractive ?: true
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            shutdownCleanly()
            return START_NOT_STICKY
        }

        val snapshot = lockStore.getActiveSessionSnapshot()
        if (!snapshot.isActive) {
            shutdownCleanly()
            return START_NOT_STICKY
        }

        isStoppingIntentionally = false
        isServiceRunning = true
        val notification = buildNotification(snapshot)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Some OEMs (Android 12-15) restrict FGS start from background wakeups;
            // keep monitoring loop alive safely without crashing the process.
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Exception) {
            }
        }

        enableCallSafePriorityDnd()
        FocusOverlayController.ensureBalExemptionAnchor(applicationContext)
        FocusWatchdogReceiver.scheduleNext(applicationContext)
        lastWatchdogArmMs = System.currentTimeMillis()
        lastNotifUpdateMs = System.currentTimeMillis()
        startMonitoringLoop()

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (lockStore.isSessionActive()) {
            FocusWatchdogReceiver.scheduleNext(applicationContext, intervalMs = 1_500L)
            start(applicationContext)
            if (!PermissionHelper.isPhoneCallActiveOrRinging(applicationContext)) {
                FocusOverlayController.interceptDisallowedApp(
                    context = applicationContext,
                    blockedPackage = "task_removed"
                )
            }
        } else {
            shutdownCleanly()
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        monitorJob?.cancel()
        unregisterScreenReceiver()
        serviceScope.cancel()
        if (!isStoppingIntentionally && ::lockStore.isInitialized && lockStore.isSessionActive()) {
            FocusWatchdogReceiver.scheduleNext(applicationContext, intervalMs = 2_000L)
        } else {
            turnOffDoNotDisturb(applicationContext)
        }
        super.onDestroy()
    }

    private fun shutdownCleanly() {
        isStoppingIntentionally = true
        isServiceRunning = false
        monitorJob?.cancel()
        FocusWatchdogReceiver.cancel(this)
        restoreDoNotDisturb()
        FocusOverlayController.dismiss(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                this,
                screenStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: Exception) {
        }
        screenReceiverRegistered = false
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                val snapshot = lockStore.getActiveSessionSnapshot()
                if (!snapshot.isActive || snapshot.remainingMs <= 0L) {
                    completeSessionNaturally(snapshot)
                    break
                }

                val now = System.currentTimeMillis()

                // Re-arm watchdog once per minute while active
                if (now - lastWatchdogArmMs >= 60_000L) {
                    lastWatchdogArmMs = now
                    FocusWatchdogReceiver.scheduleNext(applicationContext)
                }

                if (!isScreenInteractive) {
                    // Screen is OFF: zero UsageStats polling, deep battery saver sleep
                    val sleepMs = snapshot.remainingMs.coerceIn(1_000L, 15_000L)
                    delay(sleepMs)
                    continue
                }

                // Update live notification every 5s (or every 1s during the final 60s)
                val notifInterval = if (snapshot.remainingMs <= 60_000L) 1_000L else 5_000L
                if (now - lastNotifUpdateMs >= notifInterval) {
                    lastNotifUpdateMs = now
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.notify(
                        NOTIFICATION_ID,
                        buildNotification(snapshot)
                    )
                    if (lockStore.suppressNotifications) {
                        enforceCallSafeDndStillActive()
                    }
                }

                checkForegroundViaUsageStats()

                // Accessibility Guard handles real-time blocking; UsageStats provides fast backup verification
                val accessibilityActive = FocusGuardAccessibilityService.activeInstance != null ||
                    PermissionHelper.isAccessibilityServiceEnabled(applicationContext)
                val pollDelayMs = if (accessibilityActive) 1_200L else 550L
                delay(minOf(pollDelayMs, snapshot.remainingMs.coerceAtLeast(250L)))
            }
        }
    }

    private fun checkForegroundViaUsageStats() {
        // Never fire foreground interception while MainActivity is already resumed in the foreground
        if (FocusOverlayController.isMainActivityResumed) {
            lastKnownForegroundPkg = packageName
            lastKnownForegroundAtMs = System.currentTimeMillis()
            return
        }
        if (!PermissionHelper.hasUsageStatsPermission(this)) return
        if (PermissionHelper.isPhoneCallActiveOrRinging(this)) return
        if (PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L)) return

        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val end = System.currentTimeMillis()
        val start = end - 2_500L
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
        } else if (end - lastKnownForegroundAtMs > 2_500L) {
            lastKnownForegroundPkg = null
        }

        if (FocusOverlayController.isMainActivityResumed) {
            lastKnownForegroundPkg = packageName
            return
        }

        val activePkg = detectedPkg ?: lastKnownForegroundPkg ?: return
        if (activePkg == packageName) return
        if (FocusLockStore.isCallOrKeyboardPackage(activePkg)) return

        // 1. Strict Anti-Uninstall, Anti-Clear-Data, Anti-Force-Stop & Settings Guard
        if (isProtectedSettingsOrInstaller(activePkg, detectedClass)) {
            triggerStrictBlock(
                blockedPackage = activePkg,
                title = "Strict Protection Active",
                subtitle = "Settings, Clear Data, Force Stop & Uninstall are locked until Focus ends."
            )
            return
        }

        // 2. Block any external Home Launcher immediately during active Focus Mode
        if (PermissionHelper.isExternalHomeLauncher(this, activePkg)) {
            FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = activePkg
            )
            return
        }

        // 3. Always respect apps manually allowed by the user in Shield
        if (lockStore.isPackageAllowed(activePkg)) return

        // 4. Block & auto-close all other apps
        if (activePkg != "com.android.systemui" && lockStore.shouldBlockPackage(activePkg, packageName)) {
            triggerStrictBlock(
                blockedPackage = activePkg,
                title = "App Auto-Closed",
                subtitle = "Only manually allowed study apps can open until your Focus session ends."
            )
        }
    }

    private fun triggerStrictBlock(blockedPackage: String?, title: String, subtitle: String) {
        if (FocusOverlayController.isMainActivityResumed) return
        val intercepted = FocusOverlayController.interceptDisallowedApp(
            context = this,
            blockedPackage = blockedPackage,
            title = title,
            subtitle = subtitle
        )
        if (intercepted) {
            lastBlockedNotifyMs = System.currentTimeMillis()
            lockStore.incrementBlockedAppAttempts()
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

    private suspend fun completeSessionNaturally(snapshot: com.example.data.ActiveSessionSnapshot) {
        isStoppingIntentionally = true
        val claimed = lockStore.claimSessionCompletion(snapshot.startWallMs)
        FocusWatchdogReceiver.cancel(this)
        restoreDoNotDisturb()
        FocusOverlayController.dismiss(this)

        if (claimed && snapshot.totalDurationMs > 0L) {
            try {
                val db = FocusDatabase.getInstance(applicationContext)
                val plannedMin = (snapshot.totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
                db.focusSessionLogDao().insertSessionLog(
                    FocusSessionLog(
                        taskTitle = snapshot.activeTaskTitle,
                        plannedDurationMinutes = plannedMin,
                        actualDurationMinutes = plannedMin,
                        completedNaturally = true,
                        blockedAppAttempts = snapshot.blockedAppAttempts,
                        blockedNotifications = snapshot.blockedNotifications,
                        startedAt = snapshot.startWallMs,
                        endedAt = System.currentTimeMillis()
                    )
                )
                if (snapshot.activeTaskId > 0L) {
                    db.studyTaskDao().incrementTaskPomodoro(snapshot.activeTaskId)
                }
            } catch (_: Exception) {
            }
            showCompletionNotification(
                snapshot.activeTaskTitle,
                (snapshot.totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
            )
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun enableCallSafePriorityDnd() {
        if (!lockStore.suppressNotifications) return
        if (!PermissionHelper.hasDndPolicyAccess(this)) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (lockStore.previousDndFilter == -1) {
                lockStore.previousDndFilter = nm.currentInterruptionFilter
                val prevPolicy = nm.notificationPolicy
                if (prevPolicy != null) {
                    lockStore.savePreviousDndPolicy(
                        categories = prevPolicy.priorityCategories,
                        callSenders = prevPolicy.priorityCallSenders,
                        messageSenders = prevPolicy.priorityMessageSenders,
                        suppressedEffects = prevPolicy.suppressedVisualEffects
                    )
                }
            }
            var categories = NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS or
                NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Critical: Keep MEDIA and SYSTEM audio categories enabled so physical volume buttons
                // can freely increase/decrease volume while DND silences app notification chimes!
                categories = categories or
                    NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or
                    NotificationManager.Policy.PRIORITY_CATEGORY_SYSTEM
            }
            val callSafePolicy = NotificationManager.Policy(
                categories,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED
            )
            nm.notificationPolicy = callSafePolicy
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } catch (_: Exception) {
        }
    }

    private fun enforceCallSafeDndStillActive() {
        if (!lockStore.suppressNotifications) return
        if (!PermissionHelper.hasDndPolicyAccess(this)) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                enableCallSafePriorityDnd()
                lockStore.incrementBlockedNotifications()
            }
        } catch (_: Exception) {
        }
    }

    private fun restoreDoNotDisturb() {
        turnOffDoNotDisturb(this)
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

    private fun buildNotification(snapshot: com.example.data.ActiveSessionSnapshot): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remainingMs = snapshot.remainingMs
        val taskTitle = snapshot.activeTaskTitle
        val totalMs = snapshot.totalDurationMs.coerceAtLeast(1L)
        val elapsedMs = (totalMs - remainingMs).coerceAtLeast(0L)
        val elapsedFraction = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        val stageTitle = when {
            elapsedFraction < 0.15f -> "Seed"
            elapsedFraction < 0.35f -> "Sprout"
            elapsedFraction < 0.60f -> "Sapling"
            elapsedFraction < 0.85f -> "Young Tree"
            else -> "Fully Grown Tree"
        }

        val phaseLabel = if (snapshot.pomodoroEnabled) {
            val workMs = snapshot.pomodoroWorkMinutes.coerceAtLeast(1) * 60_000L
            val breakMs = snapshot.pomodoroBreakMinutes.coerceAtLeast(1) * 60_000L
            val cycleMs = workMs + breakMs
            val cycleNumber = (elapsedMs / cycleMs).toInt() + 1
            val posInCycle = elapsedMs % cycleMs
            if (posInCycle < workMs) {
                "Cycle $cycleNumber Deep Work"
            } else {
                "Cycle $cycleNumber Peaceful Forest Break"
            }
        } else {
            "Deep Focus Sanctuary"
        }

        val progressPermille = (elapsedFraction * 1000f).toInt().coerceIn(0, 1000)
        val formatted = formatDuration(remainingMs)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Focus Tree ($stageTitle) • $formatted left")
            .setContentText("$phaseLabel • $taskTitle • Calls allowed")
            .setSubText(stageTitle)
            .setProgress(1000, progressPermille, false)
            .setOnlyAlertOnce(true)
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
            .setContentTitle("Healthy Tree Added to Your Forest!")
            .setContentText("Completed $minutes min on $taskTitle. Your Focus Tree is fully grown & all apps unlocked.")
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

        @Volatile
        private var isServiceRunning = false

        fun start(context: Context) {
            val intent = Intent(context, FocusMonitorService::class.java).apply {
                action = ACTION_START_SERVICE
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                // Fallback to regular startService if OEM blocks background FGS promotion
                try {
                    context.startService(intent)
                } catch (_: Exception) {
                }
            }
        }

        fun stop(context: Context) {
            turnOffDoNotDisturb(context)
            if (!isServiceRunning) return
            try {
                isServiceRunning = false
                context.stopService(Intent(context, FocusMonitorService::class.java))
            } catch (_: Exception) {
            }
        }

        fun stopIfInactive(context: Context) {
            val store = FocusLockStore(context)
            if (!store.isSessionActiveFast()) {
                turnOffDoNotDisturb(context, store)
                if (isServiceRunning) {
                    try {
                        isServiceRunning = false
                        context.stopService(Intent(context, FocusMonitorService::class.java))
                    } catch (_: Exception) {
                    }
                }
            }
        }

        fun turnOffDoNotDisturb(context: Context, existingStore: FocusLockStore? = null) {
            val store = existingStore ?: FocusLockStore(context)
            // Fast exit if Focus did not modify Do Not Disturb
            if (store.previousDndFilter == -1 && !store.hasPreviousDndPolicy()) {
                return
            }
            if (PermissionHelper.hasDndPolicyAccess(context)) {
                try {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    if (nm != null) {
                        val savedPolicy = store.getPreviousDndPolicy()
                        if (savedPolicy != null) {
                            var restoredCategories = savedPolicy[0]
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                restoredCategories = restoredCategories or
                                    NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or
                                    NotificationManager.Policy.PRIORITY_CATEGORY_SYSTEM
                            }
                            nm.notificationPolicy = NotificationManager.Policy(
                                restoredCategories,
                                savedPolicy[1],
                                savedPolicy[2],
                                savedPolicy[3]
                            )
                        }
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    }
                } catch (_: Exception) {
                }
            }
            store.previousDndFilter = -1
            store.clearPreviousDndPolicy()
        }

        fun ensureVolumeCategoriesUnlocked(context: Context) {
            turnOffDoNotDisturb(context)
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
