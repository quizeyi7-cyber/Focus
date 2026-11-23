package com.example.system

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.example.data.FocusLockStore

/**
 * Device Administrator receiver that prevents uninstalling Focus while enabled.
 */
class FocusDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val store = FocusLockStore(context)
        return if (store.isSessionActive()) {
            "A strict Focus session is currently active! You cannot disable uninstall protection until the session ends or is unlocked by another person."
        } else {
            "Disabling Focus Device Admin removes uninstall protection during strict focus sessions."
        }
    }
}
