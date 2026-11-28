package com.example.system

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.example.MainActivity
import com.example.data.FocusLockStore

/**
 * High-reliability Foreground Re-Entry Controller & BAL Exemption Manager.
 *
 * Key guarantees to prevent UI touch freezes / stuck buttons on Android 12–15:
 * 1. Zero overlay windows while MainActivity is in the foreground:
 *    The 0x0 BAL anchor is ONLY attached while MainActivity is paused during an active session,
 *    and is removed immediately in [onMainActivityResumed]. This prevents Android's untrusted-touch
 *    occlusion filter or OEM window focus quirks from ever blocking touches inside Focus.
 * 2. Zero Activity intent storms:
 *    Never fires [bringFocusToFront] when [isMainActivityResumed] is already true, and avoids
 *    simultaneous startActivity + PendingIntent.send + FLAG_ACTIVITY_CLEAR_TOP calls that cancel
 *    in-flight Jetpack Compose pointer gestures.
 */
object FocusOverlayController {

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var isMainActivityResumed: Boolean = false

    @Volatile
    private var lastBringToFrontMs: Long = 0L

    @Volatile
    private var lastInterceptedPkg: String? = null

    @Volatile
    private var balAnchorView: View? = null

    @Volatile
    private var bringToFrontRetryRunnable: Runnable? = null

    /**
     * Attaches a 0x0 invisible, non-touchable window ONLY when MainActivity is in the background
     * during an active focus session so Android 10–15 grants Background Activity Launch (BAL)
     * exemption to the process without ever overlapping the screen.
     */
    fun ensureBalExemptionAnchor(context: Context) {
        val appContext = context.applicationContext
        if (isMainActivityResumed) {
            removeAnchorImmediate(appContext)
            return
        }
        val lockStore = FocusLockStore(appContext)
        if (!lockStore.isSessionActiveFast()) {
            removeAnchorImmediate(appContext)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appContext)) {
            return
        }
        if (balAnchorView != null) return

        mainHandler.post {
            if (isMainActivityResumed || balAnchorView != null) return@post
            if (!FocusLockStore(appContext).isSessionActiveFast()) return@post
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appContext)) {
                return@post
            }
            try {
                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val params = WindowManager.LayoutParams(
                    0,
                    0,
                    windowType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSPARENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = 0
                    y = 0
                    alpha = 0f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }

                val view = View(appContext).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    isClickable = false
                    isFocusable = false
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }

                wm.addView(view, params)
                balAnchorView = view
            } catch (_: Exception) {
                balAnchorView = null
            }
        }
    }

    /**
     * Immediately returns the user to the Focus Sanctuary screen whenever a non-allowed app,
     * launcher home screen, recents menu, or settings page is detected during an active session.
     */
    fun interceptDisallowedApp(
        context: Context,
        blockedPackage: String? = null,
        title: String? = null,
        subtitle: String? = null,
        autoHideMs: Long = 1600L,
        performHomeAction: (() -> Unit)? = null,
        performBackAction: (() -> Unit)? = null
    ): Boolean {
        val appContext = context.applicationContext

        // Never re-launch or disrupt MainActivity when it is already resumed in the foreground
        if (isMainActivityResumed) {
            return false
        }

        val lockStore = FocusLockStore(appContext)
        if (!lockStore.isSessionActiveFast()) {
            dismiss(appContext)
            return false
        }

        // Never block active or ringing phone calls
        if (PermissionHelper.isPhoneCallActiveOrRinging(appContext)) {
            return false
        }

        // Respect intentional external navigation (e.g., launching a user-allowed study app)
        if (PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L)) {
            return false
        }

        if (!blockedPackage.isNullOrBlank() &&
            blockedPackage != "external_home_leave" &&
            !isRestrictedSystemSurface(blockedPackage) &&
            isPackageAllowedDuringFocus(appContext, lockStore, blockedPackage)
        ) {
            return false
        }

        ensureBalExemptionAnchor(appContext)

        val now = SystemClock.elapsedRealtime()
        val samePackageRecently =
            blockedPackage != null &&
                blockedPackage == lastInterceptedPkg &&
                (now - lastBringToFrontMs) < 320L

        if (!samePackageRecently && (now - lastBringToFrontMs) >= 160L) {
            lastBringToFrontMs = now
            lastInterceptedPkg = blockedPackage
            bringFocusToFront(appContext)
            scheduleBringToFrontRetry(appContext)
        }
        return true
    }

    /**
     * Legacy compatibility entry point.
     */
    fun showBlockingOverlay(
        context: Context,
        blockedPackage: String? = null,
        onReturnToFocus: (() -> Unit)? = null
    ) {
        val intercepted = interceptDisallowedApp(context, blockedPackage)
        if (intercepted) {
            onReturnToFocus?.invoke()
        }
    }

    /**
     * Called when MainActivity enters `onResume`.
     * Removes any overlay anchor immediately so MainActivity has 100% clean, unoccluded input.
     */
    fun onMainActivityResumed(context: Context? = null) {
        isMainActivityResumed = true
        lastInterceptedPkg = null
        cancelPendingRetries()
        if (context != null) {
            removeAnchorImmediate(context.applicationContext)
        }
    }

    /**
     * Called when MainActivity leaves the foreground (`onPause`).
     * Attaches the 0x0 BAL anchor only while Focus is in the background during an active session.
     */
    fun onMainActivityPaused(context: Context) {
        isMainActivityResumed = false
        val appContext = context.applicationContext
        if (FocusLockStore(appContext).isSessionActiveFast()) {
            ensureBalExemptionAnchor(appContext)
        }
    }

    fun dismiss(context: Context? = null) {
        lastInterceptedPkg = null
        cancelPendingRetries()
        if (context != null) {
            val appContext = context.applicationContext
            if (!FocusLockStore(appContext).isSessionActiveFast()) {
                removeAnchorImmediate(appContext)
            }
        }
    }

    fun forceRemoveAnchor(context: Context) {
        cancelPendingRetries()
        removeAnchorImmediate(context.applicationContext)
    }

    private fun cancelPendingRetries() {
        bringToFrontRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        bringToFrontRetryRunnable = null
    }

    private fun removeAnchorImmediate(appContext: Context) {
        mainHandler.post {
            val existing = balAnchorView ?: return@post
            balAnchorView = null
            try {
                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.removeViewImmediate(existing)
            } catch (_: Exception) {
                try {
                    val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    wm.removeView(existing)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun isPackageAllowedDuringFocus(
        context: Context,
        lockStore: FocusLockStore,
        pkg: String
    ): Boolean {
        if (pkg.isBlank()) return true
        if (pkg == context.packageName) return true
        if (isEssentialSystemOrPhonePackage(context, pkg)) return true
        return lockStore.isPackageAllowed(pkg)
    }

    fun isEssentialSystemOrPhonePackage(context: Context, pkg: String): Boolean {
        val lower = pkg.lowercase()
        if (pkg == "android" ||
            pkg == "com.android.systemui" ||
            lower.contains("incallui") ||
            lower.contains("server.telecom") ||
            lower.contains("telephony") ||
            lower.contains("dialer") ||
            lower.contains("emergency") ||
            lower.contains("cellbroadcast") ||
            lower.contains("inputmethod") ||
            lower.contains("keyboard") ||
            lower.contains("gboard") ||
            lower.contains("latinime") ||
            lower.contains("honeyboard") ||
            lower.contains("swiftkey") ||
            lower.contains("biometric") ||
            lower.contains("permissioncontroller")
        ) {
            return true
        }

        val defaultIme = try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )?.substringBefore('/')
        } catch (_: Exception) {
            null
        }
        return !defaultIme.isNullOrBlank() && pkg == defaultIme
    }

    private fun isRestrictedSystemSurface(pkg: String): Boolean {
        return pkg == "com.android.settings" ||
            pkg == "com.google.android.packageinstaller" ||
            pkg == "com.android.packageinstaller" ||
            pkg == "com.miui.securitycenter" ||
            pkg == "com.coloros.safecenter" ||
            pkg == "com.samsung.android.lool"
    }

    /**
     * Schedules at most 2 gentle follow-up checks in case the blocked app was mid-transition.
     * Aborts immediately as soon as [isMainActivityResumed] is true.
     */
    private fun scheduleBringToFrontRetry(context: Context) {
        val appContext = context.applicationContext
        cancelPendingRetries()

        val retryDelays = longArrayOf(180L, 420L)
        var step = 0

        val runnable = object : Runnable {
            override fun run() {
                if (isMainActivityResumed) {
                    bringToFrontRetryRunnable = null
                    return
                }
                val lockStore = FocusLockStore(appContext)
                if (!lockStore.isSessionActiveFast() ||
                    PermissionHelper.isPhoneCallActiveOrRinging(appContext) ||
                    PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L)
                ) {
                    bringToFrontRetryRunnable = null
                    return
                }
                bringFocusToFront(appContext)
                step++
                if (step < retryDelays.size && !isMainActivityResumed) {
                    mainHandler.postDelayed(this, retryDelays[step])
                } else {
                    bringToFrontRetryRunnable = null
                }
            }
        }
        bringToFrontRetryRunnable = runnable
        mainHandler.postDelayed(runnable, retryDelays[0])
    }

    fun bringFocusToFront(context: Context) {
        if (isMainActivityResumed) return
        val appContext = context.applicationContext

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }

        // 1. Move existing task to front via ActivityManager
        try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (appTask in am.appTasks) {
                appTask.moveToFront()
            }
        } catch (_: Exception) {
        }

        // 2. Single clean startActivity call (prefer AccessibilityService context if available)
        var launched = false
        try {
            val a11yInstance = FocusGuardAccessibilityService.activeInstance
            if (a11yInstance != null) {
                a11yInstance.startActivity(launchIntent)
                launched = true
            }
        } catch (_: Exception) {
        }

        if (!launched) {
            try {
                appContext.startActivity(launchIntent)
                launched = true
            } catch (_: Exception) {
            }
        }

        // 3. Fallback to PendingIntent ONLY if direct startActivity failed
        if (!launched) {
            try {
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    701,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                pendingIntent.send()
            } catch (_: Exception) {
            }
        }
    }
}
