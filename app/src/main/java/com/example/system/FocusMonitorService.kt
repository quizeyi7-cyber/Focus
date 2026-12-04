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
    private var lastNotifStageNum = -1
    private var lastNotifShieldedTotal = -1
    private var lastNotifMinuteBucket = -1L
    private var cachedEndClockStartWallMs = -1L
    private var cachedEndClockText = ""
    private var cachedMainPendingIntent: PendingIntent? = null
    private var lastWatchdogArmMs = 0L
    private var lastKnownForegroundPkg: String? = null
    private var lastKnownForegroundAtMs = 0L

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
        activeServiceInstance = this
        isServiceRunning = true
        lockStore = FocusLockStore(this)
        createNotificationChannel()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = pm?.isInteractive ?: true
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activeServiceInstance = this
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

        serviceScope.launch(Dispatchers.IO) {
            PermissionHelper.setFocusHomeLauncherEnabled(applicationContext, enabled = true)
            enableCallSafePriorityDnd()
        }
        FocusOverlayController.ensureBalExemptionAnchor(applicationContext)
        FocusWatchdogReceiver.scheduleNext(applicationContext)
        lastWatchdogArmMs = System.currentTimeMillis()
        lastNotifUpdateMs = System.currentTimeMillis()
        startMonitoringLoop()

        // Use START_NOT_STICKY so Android OS never auto-restarts FocusMonitorService in the background
        // after a session completes (FocusWatchdogReceiver & AccessibilityGuard handle active session persistence).
        return START_NOT_STICKY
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
        if (activeServiceInstance === this) {
            activeServiceInstance = null
        }
        isServiceRunning = false
        monitorJob?.cancel()
        unregisterScreenReceiver()
        serviceScope.cancel()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
            nm?.cancel(COMPLETION_NOTIFICATION_ID)
            nm?.cancelAll()
        } catch (_: Exception) {
        }
        if (!isStoppingIntentionally && ::lockStore.isInitialized && lockStore.isSessionActive()) {
            FocusWatchdogReceiver.scheduleNext(applicationContext, intervalMs = 2_000L)
        } else {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            FocusWatchdogReceiver.cancel(applicationContext)
            PermissionHelper.setFocusHomeLauncherEnabled(applicationContext, enabled = false)
            FocusOverlayController.forceRemoveAnchor(applicationContext)
            FocusGuardAccessibilityService.activeInstance?.enterDormantMode()
            turnOffDoNotDisturb(applicationContext)
        }
        super.onDestroy()
    }

    internal fun shutdownCleanly() {
        isStoppingIntentionally = true
        isServiceRunning = false
        if (activeServiceInstance === this) {
            activeServiceInstance = null
        }
        monitorJob?.cancel()
        PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
        FocusWatchdogReceiver.cancel(this)
        PermissionHelper.setFocusHomeLauncherEnabled(applicationContext, enabled = false)
        restoreDoNotDisturb()
        FocusOverlayController.forceRemoveAnchor(applicationContext)
        FocusGuardAccessibilityService.activeInstance?.enterDormantMode()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
            nm?.cancel(COMPLETION_NOTIFICATION_ID)
            nm?.cancelAll()
        } catch (_: Exception) {
        }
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

                // Hardware-optimized notification cadence:
                // Android's native countdown chronometer ticks every second on the SystemUI thread without IPC.
                // We only push a Binder notify() update when the minute bucket, tree stage, or blocked counter changes.
                val currentMinuteBucket = (snapshot.remainingMs / 60_000L)
                val currentShieldedTotal = snapshot.blockedAppAttempts + snapshot.blockedNotifications
                val elapsedMs = (snapshot.totalDurationMs - snapshot.remainingMs).coerceAtLeast(0L)
                val elapsedFraction = (elapsedMs.toFloat() / snapshot.totalDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                val currentStageNum = when {
                    elapsedFraction < 0.15f -> 1
                    elapsedFraction < 0.35f -> 2
                    elapsedFraction < 0.60f -> 3
                    elapsedFraction < 0.85f -> 4
                    else -> 5
                }
                val needsNotifRefresh =
                    (now - lastNotifUpdateMs >= 15_000L) ||
                        currentMinuteBucket != lastNotifMinuteBucket ||
                        currentStageNum != lastNotifStageNum ||
                        currentShieldedTotal != lastNotifShieldedTotal

                if (needsNotifRefresh) {
                    lastNotifUpdateMs = now
                    lastNotifMinuteBucket = currentMinuteBucket
                    lastNotifStageNum = currentStageNum
                    lastNotifShieldedTotal = currentShieldedTotal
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

                // Accessibility Guard handles real-time blocking; periodic 650ms scan catches idle floating windows
                val accessibilityActive = FocusGuardAccessibilityService.activeInstance != null ||
                    PermissionHelper.isAccessibilityServiceEnabled(applicationContext)
                val pollDelayMs = if (accessibilityActive) 650L else 500L
                delay(minOf(pollDelayMs, snapshot.remainingMs.coerceAtLeast(250L)))
            }
        }
    }

    private fun checkForegroundViaUsageStats() {
        if (PermissionHelper.isPhoneCallActiveOrRinging(this)) return
        if (PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L) ||
            PermissionHelper.isInAllowedAppLaunchGrace()
        ) {
            return
        }

        // 1. Trigger Accessibility interactive multi-window / pop-up window scan if service is connected
        val a11y = FocusGuardAccessibilityService.activeInstance
        if (a11y != null && a11y.inspectAndCloseFloatingOrDisallowedWindows(forceScan = true)) {
            return
        }

        if (!PermissionHelper.hasUsageStatsPermission(this)) return

        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val end = System.currentTimeMillis()
        val start = end - 2_800L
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
        } else if (FocusOverlayController.isMainActivitySoloAndFocused()) {
            lastKnownForegroundPkg = packageName
            lastKnownForegroundAtMs = end
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            return
        } else if (end - lastKnownForegroundAtMs > 2_800L) {
            lastKnownForegroundPkg = null
        }

        val activePkg = detectedPkg ?: lastKnownForegroundPkg ?: return
        if (activePkg == packageName) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            return
        }
        if (FocusLockStore.isCallOrKeyboardPackage(activePkg)) return

        // Always allow Truecaller SDK login, Google Credential Manager, Google Lens, Photo Picker,
        // Camera, Print Spooler, and DocumentsUI
        if (FocusLockStore.isAuthOrLoginSdkPackage(activePkg) ||
            FocusLockStore.isGoogleLensOrMediaPickerPackage(activePkg) ||
            FocusLockStore.isCameraPackage(activePkg) ||
            FocusLockStore.isPrintOrDocumentSystemPackage(activePkg)
        ) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(activePkg)
            PermissionHelper.markAllowedAppLaunched(activePkg)
            return
        }

        // 2. Always respect apps manually allowed by the user in Shield first
        if (lockStore.isPackageAllowed(activePkg)) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(activePkg)
            return
        }

        // If MainActivity is solo & focused and no newer external ACTIVITY_RESUMED occurred, do not interrupt
        if (detectedPkg == null && FocusOverlayController.isMainActivitySoloAndFocused()) {
            return
        }

        val isFloatingOverFocus = FocusOverlayController.isMainActivityResumed ||
            (FocusGuardAccessibilityService.activeInstance?.hasDisallowedFloatingOrMultiWindowOnScreen() == true)

        // 3. Block OEM Floating Bars, Smart Sidebars, Edge Panels & Freeform Pop-up Managers
        if (FocusLockStore.isFloatingBarOrMultiWindowPackage(activePkg, detectedClass ?: "")) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            triggerStrictBlock(
                blockedPackage = activePkg,
                title = "Floating Bar & Pop-up Blocked",
                subtitle = "Floating sidebars, edge panels, and pop-up windows are locked during Focus.",
                isFloatingOrMultiWindow = true
            )
            return
        }

        // 4. Strict Anti-Uninstall, Anti-Clear-Data, Anti-Force-Stop & Settings Guard
        if (isProtectedSettingsOrInstaller(activePkg, detectedClass)) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            triggerStrictBlock(
                blockedPackage = activePkg,
                title = "Strict Protection Active",
                subtitle = "Settings, Clear Data, Force Stop & Uninstall are locked until Focus ends.",
                isFloatingOrMultiWindow = isFloatingOverFocus
            )
            return
        }

        // 5. Block any external Home Launcher immediately during active Focus Mode
        if (PermissionHelper.isExternalHomeLauncher(this, activePkg)) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = activePkg,
                isFloatingOrMultiWindow = isFloatingOverFocus
            )
            return
        }

        // 6. Block & auto-close all other apps (including Pop-up Windows / Freeform / Split-Screen apps)
        if (activePkg != "com.android.systemui" && lockStore.shouldBlockPackage(activePkg, packageName)) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            triggerStrictBlock(
                blockedPackage = activePkg,
                title = if (isFloatingOverFocus) "Pop-up App Auto-Closed" else "App Auto-Closed",
                subtitle = "Only manually allowed study apps can open until your Focus session ends.",
                isFloatingOrMultiWindow = isFloatingOverFocus
            )
        }
    }

    private fun triggerStrictBlock(
        blockedPackage: String?,
        title: String,
        subtitle: String,
        isFloatingOrMultiWindow: Boolean = false
    ) {
        val hasExplicitBlockedPkg = !blockedPackage.isNullOrBlank() && blockedPackage != packageName
        if (!isFloatingOrMultiWindow && !hasExplicitBlockedPkg && FocusOverlayController.isMainActivitySoloAndFocused()) {
            return
        }
        val intercepted = FocusOverlayController.interceptDisallowedApp(
            context = this,
            blockedPackage = blockedPackage,
            title = title,
            subtitle = subtitle,
            isFloatingOrMultiWindow = isFloatingOrMultiWindow || FocusOverlayController.isMainActivityResumed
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
        isServiceRunning = false
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        finishCompletedSessionAndExit(applicationContext, snapshot)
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
        val pi = cachedMainPendingIntent ?: run {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ).also { cachedMainPendingIntent = it }
        }

        val remainingMs = snapshot.remainingMs
        val taskTitle = snapshot.activeTaskTitle.ifBlank { "Deep Focus Session" }
        val totalMs = snapshot.totalDurationMs.coerceAtLeast(1L)
        val elapsedMs = (totalMs - remainingMs).coerceAtLeast(0L)
        val elapsedFraction = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        val percentDone = (elapsedFraction * 100f).toInt().coerceIn(0, 100)
        val (stageEmoji, stageTitle, stageNum) = when {
            elapsedFraction < 0.15f -> Triple("🌰", "Seed", "1/5")
            elapsedFraction < 0.35f -> Triple("🌱", "Sprout", "2/5")
            elapsedFraction < 0.60f -> Triple("🌿", "Sapling", "3/5")
            elapsedFraction < 0.85f -> Triple("🌳", "Young Tree", "4/5")
            else -> Triple("🌲", "Fully Grown", "5/5")
        }

        val phaseLabel = if (snapshot.pomodoroEnabled) {
            val workMs = snapshot.pomodoroWorkMinutes.coerceAtLeast(1) * 60_000L
            val breakMs = snapshot.pomodoroBreakMinutes.coerceAtLeast(1) * 60_000L
            val cycleMs = workMs + breakMs
            val cycleNumber = (elapsedMs / cycleMs).toInt() + 1
            val posInCycle = elapsedMs % cycleMs
            if (posInCycle < workMs) {
                "Cycle $cycleNumber • Deep Work"
            } else {
                "Cycle $cycleNumber • Forest Break"
            }
        } else {
            "Focus Sanctuary Active"
        }

        val progressPermille = (elapsedFraction * 1000f).toInt().coerceIn(0, 1000)
        val formatted = formatDuration(remainingMs)
        val expectedEndEpoch = if (snapshot.startWallMs > 0L && snapshot.totalDurationMs > 0L) {
            snapshot.startWallMs + snapshot.totalDurationMs
        } else {
            System.currentTimeMillis() + remainingMs
        }
        val endClockText = if (snapshot.startWallMs == cachedEndClockStartWallMs && cachedEndClockText.isNotEmpty()) {
            cachedEndClockText
        } else {
            java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(expectedEndEpoch))
                .also {
                    cachedEndClockStartWallMs = snapshot.startWallMs
                    cachedEndClockText = it
                }
        }
        val shieldedTotal = snapshot.blockedAppAttempts + snapshot.blockedNotifications
        val shieldSummary = if (shieldedTotal > 0) {
            "🛡️ $shieldedTotal distractions blocked"
        } else {
            "🛡️ Strict App Shield & Call-Safe DND"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setColor(0xFF10B981.toInt())
            .setColorized(false)
            .setContentTitle("$stageEmoji $stageTitle ($percentDone%) • $taskTitle")
            .setContentText("$phaseLabel • Ends $endClockText")
            .setSubText("Stage $stageNum")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("$stageEmoji Focus Tree: $stageTitle ($percentDone% Grown)")
                    .bigText("$taskTitle\n$phaseLabel • $formatted remaining (Ends $endClockText)\n$shieldSummary • Phone calls allowed")
            )
            .setProgress(1000, progressPermille, false)
            .setWhen(expectedEndEpoch)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            .addAction(
                R.mipmap.ic_launcher,
                "Open Sanctuary",
                pi
            )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setChronometerCountDown(true)
        }
        return builder.build()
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

        @Volatile
        var isStoppingIntentionally = false

        @Volatile
        var activeServiceInstance: FocusMonitorService? = null

        fun notifySessionCompletedNaturally(context: Context, taskTitle: String, minutes: Int) {
            val appCtx = context.applicationContext
            if (!PermissionHelper.hasPostNotificationsPermission(appCtx)) return
            try {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val doneChannel = NotificationChannel(
                        COMPLETION_CHANNEL_ID,
                        "Focus Complete",
                        NotificationManager.IMPORTANCE_HIGH
                    )
                    nm.createNotificationChannel(doneChannel)
                }
                val intent = Intent(appCtx, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val pi = PendingIntent.getActivity(
                    appCtx,
                    1,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val cleanTask = taskTitle.ifBlank { "Deep Focus Session" }
                val notif = NotificationCompat.Builder(appCtx, COMPLETION_CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setColor(0xFF10B981.toInt())
                    .setContentTitle("🌲 Healthy Tree Added to Your Forest!")
                    .setContentText("Completed $minutes min on $cleanTask. All apps are now unlocked.")
                    .setSubText("Focus Complete")
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .setBigContentTitle("🌲 Healthy Tree Added to Your Forest!")
                            .bigText("You completed $minutes minutes of deep focus on \"$cleanTask\". Your Focus Tree reached Stage 5/5 and all shielded apps are now unlocked.")
                    )
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(pi)
                    .addAction(
                        R.mipmap.ic_launcher,
                        "View Forest",
                        pi
                    )
                    .build()
                nm.notify(COMPLETION_NOTIFICATION_ID, notif)
            } catch (_: Exception) {
            }
        }

        fun start(context: Context) {
            val appCtx = context.applicationContext
            if (!FocusLockStore(appCtx).isSessionActiveFast()) {
                stop(appCtx)
                return
            }
            isStoppingIntentionally = false
            val intent = Intent(appCtx, FocusMonitorService::class.java).apply {
                action = ACTION_START_SERVICE
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(appCtx, intent)
                } else {
                    appCtx.startService(intent)
                }
            } catch (_: Exception) {
                // Fallback to regular startService if OEM blocks background FGS promotion
                try {
                    appCtx.startService(intent)
                } catch (_: Exception) {
                }
            }
        }

        fun finishCompletedSessionAndExit(
            context: Context,
            snapshot: com.example.data.ActiveSessionSnapshot?
        ) {
            val appCtx = context.applicationContext
            isStoppingIntentionally = true
            isServiceRunning = false
            val store = FocusLockStore(appCtx)
            store.stopFocusSession()
            val claimed = if (snapshot != null && snapshot.startWallMs > 0L) {
                store.claimSessionCompletion(snapshot.startWallMs)
            } else {
                false
            }
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            FocusWatchdogReceiver.cancel(appCtx)
            PermissionHelper.setFocusHomeLauncherEnabled(appCtx, enabled = false)
            FocusOverlayController.forceRemoveAnchor(appCtx)
            FocusGuardAccessibilityService.activeInstance?.enterDormantMode()
            turnOffDoNotDisturb(appCtx, store)

            if (claimed && snapshot != null && snapshot.totalDurationMs > 0L) {
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = FocusDatabase.getInstance(appCtx)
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
                }
            }

            // Immediately shut down the live service instance, detach foreground notification,
            // cancel all notifications, and stop the service so Unrestricted Battery / Accessibility
            // never holds Focus alive in the background.
            try {
                activeServiceInstance?.shutdownCleanly()
            } catch (_: Exception) {
            }
            try {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(NOTIFICATION_ID)
                nm?.cancel(COMPLETION_NOTIFICATION_ID)
                nm?.cancelAll()
            } catch (_: Exception) {
            }
            try {
                appCtx.stopService(Intent(appCtx, FocusMonitorService::class.java))
            } catch (_: Exception) {
            }

            val liveActivity = FocusOverlayController.getMainActivityIfAlive()
            val wasFocusVisible = FocusOverlayController.isMainActivityResumed || liveActivity != null
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

            mainHandler.post {
                if (wasFocusVisible) {
                    try {
                        FocusGuardAccessibilityService.activeInstance?.performGlobalAction(
                            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
                        )
                    } catch (_: Exception) {
                    }
                    PermissionHelper.restoreAndLaunchSystemHomeLauncher(
                        context = liveActivity ?: appCtx,
                        launchSystemHome = true
                    )
                }
                FocusOverlayController.finishMainActivityIfPresent()
                closeBackgroundAppTasks(appCtx)
            }

            // Follow-up sweeps to ensure any Activity/Recents card or notification still transitioning
            // during the Home animation is completely closed and removed.
            mainHandler.postDelayed({
                if (!FocusLockStore(appCtx).isSessionActiveFast()) {
                    try {
                        activeServiceInstance?.shutdownCleanly()
                        appCtx.stopService(Intent(appCtx, FocusMonitorService::class.java))
                    } catch (_: Exception) {
                    }
                    FocusOverlayController.finishMainActivityIfPresent()
                    closeBackgroundAppTasks(appCtx)
                }
            }, 180L)

            mainHandler.postDelayed({
                if (!FocusLockStore(appCtx).isSessionActiveFast()) {
                    try {
                        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                        nm?.cancelAll()
                    } catch (_: Exception) {
                    }
                    FocusOverlayController.finishMainActivityIfPresent()
                    closeBackgroundAppTasks(appCtx)
                    com.example.data.AppIconCache.trim()
                }
            }, 450L)
        }

        fun stop(context: Context, closeTasks: Boolean = false) {
            val appCtx = context.applicationContext
            isStoppingIntentionally = true
            isServiceRunning = false
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            FocusWatchdogReceiver.cancel(appCtx)
            PermissionHelper.setFocusHomeLauncherEnabled(appCtx, enabled = false)
            FocusOverlayController.forceRemoveAnchor(appCtx)
            FocusGuardAccessibilityService.activeInstance?.enterDormantMode()
            turnOffDoNotDisturb(appCtx)
            try {
                activeServiceInstance?.shutdownCleanly()
            } catch (_: Exception) {
            }
            try {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(NOTIFICATION_ID)
                nm?.cancel(COMPLETION_NOTIFICATION_ID)
                nm?.cancelAll()
            } catch (_: Exception) {
            }
            try {
                appCtx.stopService(Intent(appCtx, FocusMonitorService::class.java))
            } catch (_: Exception) {
            }
            if (closeTasks) {
                FocusOverlayController.finishMainActivityIfPresent()
                closeBackgroundAppTasks(appCtx)
            }
        }

        fun stopIfInactive(context: Context) {
            val appCtx = context.applicationContext
            val store = FocusLockStore(appCtx)
            if (!store.isSessionActiveFast()) {
                isStoppingIntentionally = true
                isServiceRunning = false
                PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
                FocusWatchdogReceiver.cancel(appCtx)
                PermissionHelper.setFocusHomeLauncherEnabled(appCtx, enabled = false)
                FocusOverlayController.forceRemoveAnchor(appCtx)
                FocusGuardAccessibilityService.activeInstance?.enterDormantMode()
                turnOffDoNotDisturb(appCtx, store)
                try {
                    activeServiceInstance?.shutdownCleanly()
                } catch (_: Exception) {
                }
                try {
                    val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.cancel(NOTIFICATION_ID)
                    nm?.cancel(COMPLETION_NOTIFICATION_ID)
                    nm?.cancelAll()
                } catch (_: Exception) {
                }
                try {
                    appCtx.stopService(Intent(appCtx, FocusMonitorService::class.java))
                } catch (_: Exception) {
                }
            }
        }

        fun closeBackgroundAppTasks(context: Context) {
            try {
                com.example.data.AppIconCache.trim()
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                am?.appTasks?.forEach { task ->
                    try {
                        task.finishAndRemoveTask()
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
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
