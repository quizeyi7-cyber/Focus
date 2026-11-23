package com.example.system

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.FocusLockStore

/**
 * Suppresses distracting notifications while a Focus session is active, while keeping
 * Focus's own timer notification and essential phone calls untouched.
 */
class FocusNotificationListenerService : NotificationListenerService() {

    private lateinit var lockStore: FocusLockStore

    override fun onListenerConnected() {
        super.onListenerConnected()
        lockStore = FocusLockStore(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!::lockStore.isInitialized) {
            lockStore = FocusLockStore(this)
        }
        if (!lockStore.isSessionActive() || !lockStore.suppressNotifications) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if (FocusLockStore.isAlwaysAllowedSystemPackage(pkg)) return
        if (sbn.isOngoing) return

        val shouldSuppress = lockStore.shouldBlockPackage(pkg, packageName) || lockStore.suppressNotifications
        if (shouldSuppress) {
            try {
                cancelNotification(sbn.key)
                lockStore.incrementBlockedNotifications()
            } catch (_: Exception) {
            }
        }
    }
}
