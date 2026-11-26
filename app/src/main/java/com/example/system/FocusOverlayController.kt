package com.example.system

import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.example.MainActivity
import com.example.data.FocusLockStore
import java.util.concurrent.atomic.AtomicLong

/**
 * Direct-Open Focus Shield & Disallowed-App Auto-Close Coordinator.
 *
 * Directly opens the Focus app (MainActivity) in 0ms whenever a disallowed app, external launcher,
 * Recents, or Settings is opened during an active Focus session — without showing an intermediate
 * "Back to Focus" popup screen:
 *
 * 1) Maintains a 1x1 transparent, non-focusable, non-touchable SYSTEM_ALERT_WINDOW anchor while a
 *    Focus session is active so Android 10–15 Background Activity Launch (BAL) & 5-second Home-press
 *    delays are bypassed via AOSP BAL_ALLOW_VISIBLE_WINDOW exemption.
 * 2) Directly brings MainActivity to the foreground using:
 *    - ActivityManager.appTasks.moveToFront()
 *    - Privileged FocusGuardAccessibilityService context startActivity() when connected
 *    - PendingIntent with MODE_BACKGROUND_ACTIVITY_START_ALLOWED on Android 14+ (API 34+)
 * 3) Auto-closes the disallowed app's background process once Focus is in the foreground.
 */
object FocusOverlayController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lastGlobalInterceptElapsedMs = AtomicLong(0L)

    @Volatile
    private var lastInterceptedPkg: String? = null

    @Volatile
    var isMainActivityResumed: Boolean = false

    private var balAnchorView: View? = null
    private var bringToFrontRetryRunnable: Runnable? = null

    /**
     * Called from MainActivity.onResume() when Focus is back in the foreground.
     */
    fun onMainActivityResumed(context: Context) {
        isMainActivityResumed = true
        bringToFrontRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        bringToFrontRetryRunnable = null
        val appContext = context.applicationContext
        if (FocusLockStore(appContext).isSessionActiveFast()) {
            ensureBalExemptionAnchor(appContext)
        } else {
            dismiss(appContext)
        }
    }

    /**
     * Ensures a 1x1 transparent, non-touchable, non-focusable overlay anchor is attached during an
     * active Focus session so Android 10+ always permits instant direct launching of MainActivity
     * without any 5-second Home button delay and without displaying any blocking popup UI.
     */
    fun ensureBalExemptionAnchor(context: Context) {
        val appContext = context.applicationContext
        if (!PermissionHelper.hasOverlayPermission(appContext)) return
        mainHandler.post {
            try {
                val existing = balAnchorView
                if (existing != null && existing.isAttachedToWindow) return@post
                removeAnchorImmediate(appContext)

                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    ?: return@post

                val anchor = View(appContext).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    isClickable = false
                    isFocusable = false
                }

                val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val params = WindowManager.LayoutParams(
                    1,
                    1,
                    windowType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = 0
                    y = 0
                }

                wm.addView(anchor, params)
                balAnchorView = anchor
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Unified entry point used by AccessibilityGuard, MonitorService & Activity leave-hint.
     * Directly opens MainActivity (the Focus app) and auto-closes the disallowed app without showing
     * any intermediate "Back to Focus" popup.
     */
    fun interceptDisallowedApp(
        context: Context,
        blockedPackage: String?,
        title: String = "",
        subtitle: String = "",
        autoHideMs: Long = 0L,
        cooldownMs: Long = 220L,
        performHomeAction: (() -> Unit)? = null,
        performBackAction: (() -> Unit)? = null
    ): Boolean {
        val now = SystemClock.elapsedRealtime()
        val prev = lastGlobalInterceptElapsedMs.get()
        val pkgChanged = !blockedPackage.isNullOrBlank() && blockedPackage != lastInterceptedPkg

        if (!pkgChanged && now - prev < cooldownMs) {
            // Even during cooldown, ensure Focus is being brought to front if not resumed
            if (!isMainActivityResumed) {
                bringFocusToFront(context)
            }
            return false
        }
        lastGlobalInterceptElapsedMs.set(now)
        if (!blockedPackage.isNullOrBlank()) {
            lastInterceptedPkg = blockedPackage
        }

        val appContext = context.applicationContext
        ensureBalExemptionAnchor(appContext)

        val isFocusDefaultHome = PermissionHelper.isDefaultHomeLauncher(appContext)

        // 1. If Focus is set as the Default Home Launcher, GLOBAL_ACTION_HOME goes straight to Focus.
        if (isFocusDefaultHome && performHomeAction != null) {
            performHomeAction.invoke()
        }

        // 2. Directly open Focus (MainActivity) immediately using privileged Accessibility/Anchor context
        //    and ActivityManager task reordering (no "Back to Focus" popup!).
        bringFocusToFront(context)
        scheduleBringToFrontRetry(context)

        // 3. Auto-close the disallowed app's process after Focus is brought to the front
        if (!blockedPackage.isNullOrBlank() &&
            blockedPackage != appContext.packageName &&
            blockedPackage != "com.android.systemui" &&
            blockedPackage != "external_home_leave"
        ) {
            mainHandler.postDelayed({
                autoCloseDisallowedPackage(appContext, blockedPackage)
            }, 90L)
            mainHandler.postDelayed({
                autoCloseDisallowedPackage(appContext, blockedPackage)
            }, 240L)
        }

        return true
    }

    private fun scheduleBringToFrontRetry(callerContext: Context) {
        val appContext = callerContext.applicationContext
        bringToFrontRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        val delays = longArrayOf(35L, 95L, 190L, 330L, 520L)
        val retryTask = object : Runnable {
            var attemptIndex = 0
            override fun run() {
                if (isMainActivityResumed || attemptIndex >= delays.size) {
                    bringToFrontRetryRunnable = null
                    return
                }
                val lockStore = FocusLockStore(appContext)
                if (!lockStore.isSessionActiveFast()) {
                    bringToFrontRetryRunnable = null
                    return
                }
                val inAllowedNav = PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L)
                val inCall = PermissionHelper.isPhoneCallActiveOrRinging(appContext)
                if (!inAllowedNav && !inCall) {
                    bringFocusToFront(callerContext)
                }
                val nextDelay = delays[attemptIndex]
                attemptIndex++
                mainHandler.postDelayed(this, nextDelay)
            }
        }
        bringToFrontRetryRunnable = retryTask
        mainHandler.postDelayed(retryTask, delays[0])
    }

    /**
     * Terminates background processes of a disallowed app after Focus has taken the foreground.
     */
    fun autoCloseDisallowedPackage(context: Context, packageName: String) {
        if (packageName.isBlank() || packageName == context.packageName) return
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            am.killBackgroundProcesses(packageName)
        } catch (_: Exception) {
        }
    }

    /**
     * Legacy compatibility entry point: directly opens Focus instead of showing a popup overlay.
     */
    fun showBlockedShield(
        context: Context,
        title: String = "",
        subtitle: String = "",
        autoHideMs: Long = 0L
    ) {
        ensureBalExemptionAnchor(context)
        bringFocusToFront(context)
        scheduleBringToFrontRetry(context)
    }

    fun dismiss(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            bringToFrontRetryRunnable?.let { mainHandler.removeCallbacks(it) }
            bringToFrontRetryRunnable = null
            removeAnchorImmediate(appContext)
        }
    }

    /**
     * Directly opens MainActivity to the foreground using multiple redundant Android mechanisms:
     * 1) ActivityManager.appTasks.moveToFront() for instant zero-latency task elevation
     * 2) Direct startActivity() via privileged FocusGuardAccessibilityService context (if connected) or caller context
     * 3) PendingIntent.send() with MODE_BACKGROUND_ACTIVITY_START_ALLOWED on Android 14+ (API 34+)
     */
    fun bringFocusToFront(context: Context) {
        val appContext = context.applicationContext

        // 1. Move Focus's existing AppTask directly to the front of the window stack
        try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.forEach { task ->
                try {
                    task.moveToFront()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }

        val activityOptionsBundle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        // 2. Prefer launching from the active AccessibilityService context if available
        //    (AccessibilityService has system-level exemption from Android's 5s Home button delay)
        val launchContext: Context = FocusGuardAccessibilityService.activeInstance ?: context
        try {
            if (activityOptionsBundle != null) {
                launchContext.startActivity(launchIntent, activityOptionsBundle)
            } else {
                launchContext.startActivity(launchIntent)
            }
        } catch (_: Exception) {
            try {
                appContext.startActivity(launchIntent)
            } catch (_: Exception) {
            }
        }

        // 3. Also send a high-priority PendingIntent to guarantee immediate foreground resumption
        try {
            val pi = PendingIntent.getActivity(
                appContext,
                9101,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && activityOptionsBundle != null) {
                pi.send(appContext, 0, null, null, null, null, activityOptionsBundle)
            } else {
                pi.send()
            }
        } catch (_: Exception) {
        }
    }

    private fun removeAnchorImmediate(appContext: Context) {
        val view = balAnchorView ?: return
        balAnchorView = null
        try {
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }
}
