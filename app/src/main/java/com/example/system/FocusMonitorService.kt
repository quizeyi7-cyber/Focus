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
 * Persistent foreground service running throughout an active Focus session.
 * Maintains the live timer notification, manages Do Not Disturb, polls UsageStats as an
 * independent fallback blocker, and automatically resumes after device restarts.
 */
class FocusMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var lockStore: FocusLockStore
    private var monitorJob: Job? = null
    private var lastBlockedNotifyMs = 0L

    override fun onCreate() {
        super.onCreate()
        lockStore = FocusLockStore(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            restoreDoNotDisturb()
            FocusOverlayController.dismiss(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val snapshot = lockStore.getActiveSessionSnapshot()
        if (!snapshot.isActive) {
            restoreDoNotDisturb()
            stopSelf()
            return START_NOT_STICKY
        }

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

        enableDoNotDisturbIfPermitted()
        startMonitoringLoop()

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // If user swipes app from recents during active strict focus, keep service & bring Focus back
        if (lockStore.isSessionActive()) {
            start(applicationContext)
            FocusOverlayController.bringFocusToFront(applicationContext)
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            var tickCounter = 0
            while (isActive) {
                val snapshot = lockStore.getActiveSessionSnapshot()
                if (!snapshot.isActive || snapshot.remainingMs <= 0L) {
                    completeSessionNaturally(snapshot.startWallMs, snapshot.totalDurationMs, snapshot.activeTaskTitle, snapshot.blockedAppAttempts, snapshot.blockedNotifications)
                    break
                }

                // Update notification every second
                if (tickCounter % 2 == 0) {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.notify(
                        NOTIFICATION_ID,
                        buildNotification(snapshot.remainingMs, snapshot.activeTaskTitle)
                    )
                }

                // Independent UsageStats foreground app check every 500ms
                checkForegroundViaUsageStats()

                tickCounter++
                delay(500L)
            }
        }
    }

    private fun checkForegroundViaUsageStats() {
        if (!PermissionHelper.hasUsageStatsPermission(this)) return
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val end = System.currentTimeMillis()
        val start = end - 3000L
        var topPackage: String? = null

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
                    topPackage = event.packageName
                }
            }
        } catch (_: Exception) {
            return
        }

        val pkg = topPackage ?: return
        if (lockStore.shouldBlockPackage(pkg, packageName)) {
            val now = System.currentTimeMillis()
            if (now - lastBlockedNotifyMs > 1200L) {
                lastBlockedNotifyMs = now
                lockStore.incrementBlockedAppAttempts()
                FocusOverlayController.showBlockedShield(
                    context = this,
                    title = "Distraction Blocked",
                    subtitle = "Stay locked in until your Focus session completes."
                )
                FocusOverlayController.bringFocusToFront(this)
            }
        }
    }

    private suspend fun completeSessionNaturally(
        startWallMs: Long,
        totalDurationMs: Long,
        taskTitle: String,
        blockedAttempts: Int,
        blockedNotifications: Int
    ) {
        val activeTaskId = lockStore.getActiveSessionSnapshot().activeTaskId
        lockStore.stopFocusSession()
        restoreDoNotDisturb()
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

    private fun enableDoNotDisturbIfPermitted() {
        if (!lockStore.suppressNotifications) return
        if (!PermissionHelper.hasDndPolicyAccess(this)) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (lockStore.previousDndFilter == -1) {
                lockStore.previousDndFilter = nm.currentInterruptionFilter
            }
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } catch (_: Exception) {
        }
    }

    private fun restoreDoNotDisturb() {
        if (!PermissionHelper.hasDndPolicyAccess(this)) return
        val prev = lockStore.previousDndFilter
        if (prev != -1) {
            try {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.setInterruptionFilter(prev)
            } catch (_: Exception) {
            }
            lockStore.previousDndFilter = -1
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
            .setContentText("Studying: $taskTitle — Distractions blocked")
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
