package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.example.data.FocusLockStore

/**
 * Self-healing background watchdog powered by AlarmManager.
 * Ensures FocusMonitorService always stays alive in the background across Doze mode,
 * task swipes, and aggressive OEM battery managers while a Focus session is active.
 */
class FocusWatchdogReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val store = FocusLockStore(context)
        if (!store.isSessionActive()) {
            cancel(context)
            return
        }

        FocusMonitorService.start(context)
        if (store.lockInsideFocusApp) {
            FocusOverlayController.bringFocusToFront(context)
        }
        scheduleNext(context, intervalMs = WATCHDOG_INTERVAL_MS)
    }

    companion object {
        private const val REQUEST_CODE = 7901
        private const val WATCHDOG_INTERVAL_MS = 25_000L

        fun scheduleNext(context: Context, intervalMs: Long = WATCHDOG_INTERVAL_MS) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = createPendingIntent(context)
            val triggerAt = SystemClock.elapsedRealtime() + intervalMs
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
                } else {
                    am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
                }
            } catch (_: Exception) {
            }
        }

        fun cancel(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.cancel(createPendingIntent(context))
            } catch (_: Exception) {
            }
        }

        private fun createPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context.applicationContext, FocusWatchdogReceiver::class.java)
            return PendingIntent.getBroadcast(
                context.applicationContext,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
