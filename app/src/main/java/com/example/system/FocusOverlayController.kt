package com.example.system

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.data.FocusLockStore

/**
 * High-reliability Foreground Re-Entry Controller, Anti-Floating/Pop-Up Shield & BAL Exemption Manager.
 *
 * Key guarantees for Android 10–16 & all OEM skins (OneUI, HyperOS/MIUI, ColorOS/Realme/OxygenOS, Vivo, Honor):
 * 1. Zero overlay windows while MainActivity is solo & focused in the foreground:
 *    The 0x0 BAL anchor is ONLY attached while MainActivity is paused during an active session,
 *    and is removed immediately when MainActivity is resumed and focused.
 * 2. Anti-Pop-Up & Floating Bar Enforcement (Multi-Resume Safe):
 *    In Android Multi-Window / Freeform Pop-up mode, MainActivity can remain in `onResume` while a
 *    Pop-up Window or Floating Sidebar floats on top of it. We track both [isMainActivityResumed] and
 *    [hasMainActivityWindowFocus] plus interactive window inspection in [FocusGuardAccessibilityService].
 * 3. Self-Clearing Layer-12+ Pop-up Shield Curtain:
 *    When a stubborn OEM Pop-up Window, Chat Bubble, PiP, or Floating Sidebar refuses to close,
 *    a temporary `TYPE_APPLICATION_OVERLAY` shield curtain (strictly above all Freeform/Pop-up windows)
 *    blocks interaction with the floating window while collapsing it, and auto-removes itself the instant
 *    MainActivity is solo again so MainActivity buttons never freeze or get stuck.
 */
object FocusOverlayController {

    const val EXTRA_OPEN_STUDY_BROWSER = "com.example.extra.OPEN_STUDY_BROWSER"

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var isMainActivityResumed: Boolean = false

    @Volatile
    var hasMainActivityWindowFocus: Boolean = false

    @Volatile
    private var lastBringToFrontMs: Long = 0L

    @Volatile
    private var lastInterceptedPkg: String? = null

    @Volatile
    private var balAnchorView: View? = null

    @Volatile
    private var bringToFrontRetryRunnable: Runnable? = null

    /**
     * Returns true ONLY when MainActivity is resumed, has active window input focus, and
     * no disallowed floating/pop-up/split-screen window is detected on screen.
     */
    fun isMainActivitySoloAndFocused(): Boolean {
        if (!isMainActivityResumed || !hasMainActivityWindowFocus) return false
        val a11y = FocusGuardAccessibilityService.activeInstance
        if (a11y != null && a11y.hasDisallowedFloatingOrMultiWindowOnScreen()) {
            return false
        }
        return true
    }

    /**
     * Attaches a 0x0 invisible, non-touchable window ONLY when MainActivity is in the background
     * during an active focus session so Android 10–16 grants Background Activity Launch (BAL)
     * exemption to the process without ever overlapping the screen.
     */
    fun ensureBalExemptionAnchor(context: Context) {
        val appContext = context.applicationContext
        if (isMainActivitySoloAndFocused()) {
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
            if (isMainActivitySoloAndFocused() || balAnchorView != null) return@post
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
     * Immediately returns the user to the Focus Sanctuary screen and collapses any Pop-up Window,
     * Floating Sidebar, Split-Screen, or disallowed app detected during an active session.
     */
    fun interceptDisallowedApp(
        context: Context,
        blockedPackage: String? = null,
        title: String? = null,
        subtitle: String? = null,
        autoHideMs: Long = 1600L,
        isFloatingOrMultiWindow: Boolean = false,
        performHomeAction: (() -> Unit)? = null,
        performBackAction: (() -> Unit)? = null
    ): Boolean {
        val appContext = context.applicationContext

        val hasExplicitExternalBlockedPkg =
            !blockedPackage.isNullOrBlank() &&
                blockedPackage != appContext.packageName &&
                blockedPackage != "task_removed"

        // Only skip when MainActivity is truly solo and focused AND no explicit external app/floating event occurred
        if (!isFloatingOrMultiWindow && !hasExplicitExternalBlockedPkg && isMainActivitySoloAndFocused()) {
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
        if (PermissionHelper.isInAllowedAppLaunchGrace() ||
            PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L)
        ) {
            return false
        }

        // If an allowed study app is currently in the foreground and no explicit disallowed package was detected,
        // do not pull Focus back over the allowed app.
        val currentAllowedFg = PermissionHelper.getCurrentlyAllowedForegroundPackage()
        if (!currentAllowedFg.isNullOrBlank() &&
            (blockedPackage.isNullOrBlank() ||
                blockedPackage == "external_home_leave" ||
                blockedPackage == "floating_window_bypass" ||
                blockedPackage == currentAllowedFg)
        ) {
            return false
        }

        if (!blockedPackage.isNullOrBlank() &&
            blockedPackage != "external_home_leave" &&
            blockedPackage != "floating_window_bypass" &&
            !isRestrictedSystemSurface(blockedPackage) &&
            !FocusLockStore.isFloatingBarOrMultiWindowPackage(blockedPackage) &&
            isPackageAllowedDuringFocus(appContext, lockStore, blockedPackage)
        ) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(blockedPackage)
            return false
        }

        // If MainActivity is still resumed when another disallowed package fires an event,
        // that app is opening as a Floating Window / Pop-up View / Split-Screen / Chat Bubble!
        val floatingDetected = isFloatingOrMultiWindow ||
            (isMainActivityResumed && hasExplicitExternalBlockedPkg) ||
            (isMainActivityResumed && !hasMainActivityWindowFocus) ||
            (FocusGuardAccessibilityService.activeInstance?.hasDisallowedFloatingOrMultiWindowOnScreen() == true) ||
            (!blockedPackage.isNullOrBlank() && FocusLockStore.isFloatingBarOrMultiWindowPackage(blockedPackage))

        if (!blockedPackage.isNullOrBlank() &&
            blockedPackage != appContext.packageName &&
            blockedPackage != "floating_window_bypass" &&
            blockedPackage != "external_home_leave" &&
            blockedPackage != "task_removed" &&
            blockedPackage != "pip_window"
        ) {
            killDisallowedBackgroundProcess(appContext, blockedPackage)
        }

        ensureBalExemptionAnchor(appContext)

        val now = SystemClock.elapsedRealtime()
        val throttleMs = if (floatingDetected) 140L else 180L
        val samePackageRecently =
            !floatingDetected &&
                blockedPackage != null &&
                blockedPackage == lastInterceptedPkg &&
                (now - lastBringToFrontMs) < 260L

        val shouldOpenStudyBrowser =
            !blockedPackage.isNullOrBlank() &&
                StudyBrowserFilter.isExternalBrowserPackage(blockedPackage)

        if (shouldOpenStudyBrowser) {
            pendingOpenStudyBrowserRequest = true
        }

        if (!samePackageRecently && (now - lastBringToFrontMs) >= throttleMs || shouldOpenStudyBrowser) {
            lastBringToFrontMs = now
            lastInterceptedPkg = blockedPackage

            if (floatingDetected) {
                FocusGuardAccessibilityService.activeInstance?.dismissFloatingAndPopUpWindows(blockedPackage)
            }

            performBackAction?.invoke()
            performHomeAction?.invoke()

            if (!isMainActivityResumed || !hasMainActivityWindowFocus || floatingDetected || shouldOpenStudyBrowser) {
                bringFocusToFront(
                    context = appContext,
                    forceFullscreen = floatingDetected,
                    openStudyBrowser = shouldOpenStudyBrowser
                )
                scheduleBringToFrontRetry(
                    context = appContext,
                    forceFullscreen = floatingDetected,
                    blockedPackage = blockedPackage,
                    openStudyBrowser = shouldOpenStudyBrowser
                )
            }
        }
        return true
    }

    @Volatile
    private var pendingOpenStudyBrowserRequest: Boolean = false

    fun consumePendingOpenStudyBrowserRequest(): Boolean {
        if (pendingOpenStudyBrowserRequest) {
            pendingOpenStudyBrowserRequest = false
            return true
        }
        return false
    }

    /**
     * Terminates background/floating processes for disallowed apps so OEM freeform/pop-up windows
     * collapse immediately when Focus re-anchors to full screen.
     */
    fun killDisallowedBackgroundProcess(context: Context, pkg: String?) {
        if (pkg.isNullOrBlank() || pkg == context.packageName || pkg == "android" || pkg == "com.android.systemui") {
            return
        }
        try {
            val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.killBackgroundProcesses(pkg)
        } catch (_: Exception) {
        }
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
     */
    fun onMainActivityResumed(context: Context? = null) {
        isMainActivityResumed = true
        lastInterceptedPkg = null
        cancelPendingRetries()
        if (context != null) {
            val appContext = context.applicationContext
            removeAnchorImmediate(appContext)
        }
    }

    /**
     * Called from `MainActivity.onWindowFocusChanged(hasFocus)`.
     * In Android Multi-Window / Pop-up View / Floating Sidebar mode, MainActivity stays in `onResume`
     * even when a floating pop-up window takes input focus (`hasFocus == false`).
     */
    fun onMainActivityWindowFocusChanged(context: Context, hasFocus: Boolean) {
        hasMainActivityWindowFocus = hasFocus
        val appContext = context.applicationContext
        if (hasFocus) {
            isMainActivityResumed = true
            lastInterceptedPkg = null
            cancelPendingRetries()
            removeAnchorImmediate(appContext)
        } else if (FocusLockStore(appContext).isSessionActiveFast()) {
            ensureBalExemptionAnchor(appContext)
        }
    }

    /**
     * Called when MainActivity leaves the foreground (`onPause`).
     */
    fun onMainActivityPaused(context: Context) {
        isMainActivityResumed = false
        hasMainActivityWindowFocus = false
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
        val appContext = context.applicationContext
        removeAnchorImmediate(appContext)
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
        if (FocusLockStore.isFloatingBarOrMultiWindowPackage(pkg)) return false
        if (isEssentialSystemOrPhonePackage(context, pkg)) return true
        return lockStore.isPackageAllowed(pkg)
    }

    fun isEssentialSystemOrPhonePackage(context: Context, pkg: String): Boolean {
        if (FocusLockStore.isFloatingBarOrMultiWindowPackage(pkg)) return false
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
     * Schedules at most 2 gentle follow-up checks in case the blocked app or floating window was mid-transition.
     * Aborts immediately as soon as [isMainActivitySoloAndFocused] is true.
     */
    private fun scheduleBringToFrontRetry(
        context: Context,
        forceFullscreen: Boolean = false,
        blockedPackage: String? = null,
        openStudyBrowser: Boolean = false
    ) {
        val appContext = context.applicationContext
        cancelPendingRetries()

        val retryDelays = longArrayOf(125L, 290L)
        var step = 0

        val runnable = object : Runnable {
            override fun run() {
                if (isMainActivitySoloAndFocused()) {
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
                if (forceFullscreen) {
                    FocusGuardAccessibilityService.activeInstance?.dismissFloatingAndPopUpWindows(blockedPackage)
                }
                if (!blockedPackage.isNullOrBlank()) {
                    killDisallowedBackgroundProcess(appContext, blockedPackage)
                }
                bringFocusToFront(
                    context = appContext,
                    forceFullscreen = forceFullscreen,
                    openStudyBrowser = openStudyBrowser
                )
                step++
                if (step < retryDelays.size && !isMainActivitySoloAndFocused()) {
                    mainHandler.postDelayed(this, retryDelays[step])
                } else {
                    bringToFrontRetryRunnable = null
                }
            }
        }
        bringToFrontRetryRunnable = runnable
        mainHandler.postDelayed(runnable, retryDelays[0])
    }

    fun bringFocusToFront(
        context: Context,
        forceFullscreen: Boolean = false,
        openStudyBrowser: Boolean = false
    ) {
        if (!forceFullscreen && !openStudyBrowser && isMainActivitySoloAndFocused()) return
        val appContext = context.applicationContext

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            if (forceFullscreen && PermissionHelper.isDefaultHomeLauncher(appContext)) {
                addCategory(Intent.CATEGORY_HOME)
            }
            if (openStudyBrowser) {
                putExtra(EXTRA_OPEN_STUDY_BROWSER, true)
            }
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }

        val launchBundle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                android.app.ActivityOptions.makeBasic()
                    .setLaunchBounds(android.graphics.Rect(0, 0, 0, 0))
                    .toBundle()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        // 1. Move existing task to front via ActivityManager
        try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (appTask in am.appTasks) {
                appTask.moveToFront()
            }
        } catch (_: Exception) {
        }

        // 2. Clean startActivity call (prefer AccessibilityService context if available)
        var launched = false
        try {
            val a11yInstance = FocusGuardAccessibilityService.activeInstance
            if (a11yInstance != null) {
                if (launchBundle != null) {
                    a11yInstance.startActivity(launchIntent, launchBundle)
                } else {
                    a11yInstance.startActivity(launchIntent)
                }
                launched = true
            }
        } catch (_: Exception) {
        }

        if (!launched) {
            try {
                if (launchBundle != null) {
                    appContext.startActivity(launchIntent, launchBundle)
                } else {
                    appContext.startActivity(launchIntent)
                }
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
