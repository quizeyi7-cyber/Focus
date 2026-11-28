package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.FocusLockStore

/**
 * Automatically and immediately resumes any active Focus session and arms the
 * background watchdog upon device restart, direct boot, or package replacement.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val isResumeTrigger = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"

        if (!isResumeTrigger) return

        val store = FocusLockStore(context)
        val active = store.isSessionActive()
        PermissionHelper.setFocusHomeLauncherEnabled(context, enabled = active)
        if (active) {
            FocusMonitorService.start(context)
            FocusWatchdogReceiver.scheduleNext(context)
            FocusOverlayController.bringFocusToFront(context)
        }
    }
}
