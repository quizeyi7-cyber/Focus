package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FocusLockStore
import com.example.system.FocusOverlayController
import com.example.system.PermissionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Focus", appName)
    }

    @Test
    fun `focus lock store starts and clears session with monotonic remaining time`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FocusLockStore(context)
        store.stopFocusSession()
        assertFalse(store.isSessionActive())

        store.setAllowedPackages(setOf("com.example.calculator"))
        val started = store.startFocusSession(
            durationMs = 25 * 60 * 1000L,
            taskId = 1L,
            taskTitle = "Deep Work",
            pomodoroEnabled = true,
            pomodoroWorkMinutes = 25,
            pomodoroBreakMinutes = 5
        )
        assertTrue(started.isActive)
        assertTrue(store.isSessionActive())

        val snapshot = store.getActiveSessionSnapshot()
        assertTrue(snapshot.isActive)
        assertEquals("Deep Work", snapshot.activeTaskTitle)
        assertTrue(snapshot.remainingMs in 1L..(25 * 60 * 1000L))
        assertTrue(store.shouldBlockPackage("com.example.distraction", context.packageName))
        assertFalse(store.shouldBlockPackage("com.example.calculator", context.packageName))

        store.stopFocusSession()
        assertFalse(store.isSessionActive())
        assertFalse(store.getActiveSessionSnapshot().isActive)
    }

    @Test
    fun `overlay controller restores resumed state when main activity regains window focus`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FocusOverlayController.isMainActivityResumed = false
        FocusOverlayController.onMainActivityWindowFocusChanged(context, hasFocus = true)
        assertTrue(FocusOverlayController.isMainActivityResumed)
    }

    @Test
    fun `permission helper toggles focus home launcher alias cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PermissionHelper.setFocusHomeLauncherEnabled(context, enabled = true)
        PermissionHelper.setFocusHomeLauncherEnabled(context, enabled = false)
        assertFalse(PermissionHelper.isDefaultHomeLauncher(context))
    }
}

