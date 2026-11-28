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
    private var popUpShieldView: View? = null

    @Volatile
    private var popUpShieldShownAtElapsedMs: Long = 0L

    @Volatile
    private var bringToFrontRetryRunnable: Runnable? = null

    @Volatile
    private var popUpShieldMonitorRunnable: Runnable? = null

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
            removePopUpShieldImmediate(appContext)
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

        // Only skip when MainActivity is truly solo and focused with no floating/pop-up window on top
        if (!isFloatingOrMultiWindow && isMainActivitySoloAndFocused()) {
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
            blockedPackage != "floating_window_bypass" &&
            !isRestrictedSystemSurface(blockedPackage) &&
            !FocusLockStore.isFloatingBarOrMultiWindowPackage(blockedPackage) &&
            isPackageAllowedDuringFocus(appContext, lockStore, blockedPackage)
        ) {
            return false
        }

        val floatingDetected = isFloatingOrMultiWindow ||
            (isMainActivityResumed && !hasMainActivityWindowFocus) ||
            (FocusGuardAccessibilityService.activeInstance?.hasDisallowedFloatingOrMultiWindowOnScreen() == true) ||
            (!blockedPackage.isNullOrBlank() && FocusLockStore.isFloatingBarOrMultiWindowPackage(blockedPackage))

        if (!blockedPackage.isNullOrBlank() && blockedPackage != appContext.packageName) {
            killDisallowedBackgroundProcess(appContext, blockedPackage)
        }

        ensureBalExemptionAnchor(appContext)

        val now = SystemClock.elapsedRealtime()
        val throttleMs = if (floatingDetected) 120L else 160L
        val samePackageRecently =
            !floatingDetected &&
                blockedPackage != null &&
                blockedPackage == lastInterceptedPkg &&
                (now - lastBringToFrontMs) < 300L

        if (!samePackageRecently && (now - lastBringToFrontMs) >= throttleMs) {
            lastBringToFrontMs = now
            lastInterceptedPkg = blockedPackage

            if (floatingDetected) {
                FocusGuardAccessibilityService.activeInstance?.dismissFloatingAndPopUpWindows(blockedPackage)
                showPopUpShieldCurtainIfNeeded(
                    appContext = appContext,
                    blockedPackage = blockedPackage,
                    customTitle = title,
                    customSubtitle = subtitle
                )
            }

            bringFocusToFront(appContext, forceFullscreen = floatingDetected)
            scheduleBringToFrontRetry(appContext, forceFullscreen = floatingDetected)
        }
        return true
    }

    /**
     * Terminates background/freeform processes for a blocked package so minimized pop-up windows
     * cannot stay alive floating over Focus.
     */
    fun killDisallowedBackgroundProcess(context: Context, pkg: String?) {
        if (pkg.isNullOrBlank() || pkg == context.packageName || pkg == "android" || pkg == "com.android.systemui") {
            return
        }
        if (FocusLockStore.isCallOrKeyboardPackage(pkg)) return
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.killBackgroundProcesses(pkg)
        } catch (_: Exception) {
        }
    }

    /**
     * Displays a self-clearing Layer-12+ `TYPE_APPLICATION_OVERLAY` shield curtain ONLY while an OEM
     * Pop-up Window, Freeform Window, Split-Screen, or Floating Sidebar is floating on screen.
     * Automatically removes itself as soon as the floating window closes (or within 1100ms) so
     * MainActivity buttons are never stuck behind an overlay.
     */
    private fun showPopUpShieldCurtainIfNeeded(
        appContext: Context,
        blockedPackage: String?,
        customTitle: String? = null,
        customSubtitle: String? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appContext)) {
            return
        }
        mainHandler.post {
            if (!FocusLockStore(appContext).isSessionActiveFast()) {
                removePopUpShieldImmediate(appContext)
                return@post
            }
            popUpShieldShownAtElapsedMs = SystemClock.elapsedRealtime()
            if (popUpShieldView != null) {
                schedulePopUpShieldAutoClear(appContext, blockedPackage)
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
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    windowType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.CENTER
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }

                val dp = appContext.resources.displayMetrics.density
                val root = FrameLayout(appContext).apply {
                    setBackgroundColor(Color.argb(242, 6, 14, 11))
                    isClickable = true
                    isFocusable = false
                }

                val cardBg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 24f * dp
                    setColor(Color.argb(255, 14, 28, 22))
                    setStroke((1.5f * dp).toInt().coerceAtLeast(1), Color.argb(140, 16, 185, 129))
                }

                val card = LinearLayout(appContext).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    background = cardBg
                    val padH = (24 * dp).toInt()
                    val padV = (22 * dp).toInt()
                    setPadding(padH, padV, padH, padV)
                }

                val badgeText = TextView(appContext).apply {
                    text = "🛡️ POP-UP & FLOATING APPS BLOCKED"
                    setTextColor(Color.argb(255, 52, 211, 153))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                }

                val titleView = TextView(appContext).apply {
                    text = customTitle ?: "Floating Window Auto-Closed"
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(0, (10 * dp).toInt(), 0, (6 * dp).toInt())
                }

                val subtitleView = TextView(appContext).apply {
                    text = customSubtitle
                        ?: "Pop-up windows, floating sidebars, and split-screen bypasses are locked until your Focus session ends."
                    setTextColor(Color.argb(215, 209, 250, 229))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, (18 * dp).toInt())
                }

                val btnBg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 16f * dp
                    setColor(Color.argb(255, 16, 185, 129))
                }

                val actionBtn = TextView(appContext).apply {
                    text = "Close Pop-up & Return to Focus"
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    background = btnBg
                    setPadding((20 * dp).toInt(), (12 * dp).toInt(), (20 * dp).toInt(), (12 * dp).toInt())
                    setOnClickListener {
                        FocusGuardAccessibilityService.activeInstance?.forceCollapseAllFloatingWindows(blockedPackage)
                        killDisallowedBackgroundProcess(appContext, blockedPackage)
                        bringFocusToFront(appContext, forceFullscreen = true)
                        removePopUpShieldImmediate(appContext)
                    }
                }

                root.setOnClickListener {
                    FocusGuardAccessibilityService.activeInstance?.forceCollapseAllFloatingWindows(blockedPackage)
                    killDisallowedBackgroundProcess(appContext, blockedPackage)
                    bringFocusToFront(appContext, forceFullscreen = true)
                    removePopUpShieldImmediate(appContext)
                }

                card.addView(badgeText)
                card.addView(titleView)
                card.addView(subtitleView)
                card.addView(actionBtn)

                val cardParams = FrameLayout.LayoutParams(
                    (320 * dp).toInt(),
                    FrameLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.CENTER
                }
                root.addView(card, cardParams)

                wm.addView(root, params)
                popUpShieldView = root
                schedulePopUpShieldAutoClear(appContext, blockedPackage)
            } catch (_: Exception) {
                popUpShieldView = null
            }
        }
    }

    private fun schedulePopUpShieldAutoClear(appContext: Context, blockedPackage: String?) {
        popUpShieldMonitorRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = object : Runnable {
            override fun run() {
                val view = popUpShieldView ?: return
                val lockStore = FocusLockStore(appContext)
                if (!lockStore.isSessionActiveFast()) {
                    removePopUpShieldImmediate(appContext)
                    return
                }
                val a11y = FocusGuardAccessibilityService.activeInstance
                val stillHasFloating = a11y?.hasDisallowedFloatingOrMultiWindowOnScreen() == true
                val elapsed = SystemClock.elapsedRealtime() - popUpShieldShownAtElapsedMs

                if (!stillHasFloating && (isMainActivityResumed || elapsed >= 450L)) {
                    removePopUpShieldImmediate(appContext)
                    return
                }
                if (elapsed >= 900L) {
                    // Auto-clear after 0.9s and trigger post-removal verification scans at +85ms and +240ms
                    // (when the overlay is no longer occluding getWindows()) to immediately re-collapse
                    // any stubborn floating window that is still hovering over MainActivity.
                    a11y?.forceCollapseAllFloatingWindows(blockedPackage)
                    killDisallowedBackgroundProcess(appContext, blockedPackage)
                    bringFocusToFront(appContext, forceFullscreen = true)
                    removePopUpShieldImmediate(appContext, verifyAfterRemoval = true)
                    return
                }
                if (view.isAttachedToWindow) {
                    mainHandler.postDelayed(this, 180L)
                }
            }
        }
        popUpShieldMonitorRunnable = runnable
        mainHandler.postDelayed(runnable, 200L)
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
            val a11y = FocusGuardAccessibilityService.activeInstance
            if (a11y == null || !a11y.hasDisallowedFloatingOrMultiWindowOnScreen()) {
                removePopUpShieldImmediate(appContext)
            }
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
            removeAnchorImmediate(appContext)
            val a11y = FocusGuardAccessibilityService.activeInstance
            if (a11y == null || !a11y.hasDisallowedFloatingOrMultiWindowOnScreen()) {
                removePopUpShieldImmediate(appContext, verifyAfterRemoval = true)
            }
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
            removePopUpShieldImmediate(appContext)
            if (!FocusLockStore(appContext).isSessionActiveFast()) {
                removeAnchorImmediate(appContext)
            }
        }
    }

    fun forceRemoveAnchor(context: Context) {
        cancelPendingRetries()
        val appContext = context.applicationContext
        removeAnchorImmediate(appContext)
        removePopUpShieldImmediate(appContext)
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

    private fun removePopUpShieldImmediate(appContext: Context, verifyAfterRemoval: Boolean = false) {
        popUpShieldMonitorRunnable?.let { mainHandler.removeCallbacks(it) }
        popUpShieldMonitorRunnable = null
        mainHandler.post {
            val existing = popUpShieldView
            popUpShieldView = null
            if (existing != null) {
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
            if (verifyAfterRemoval && FocusLockStore(appContext).isSessionActiveFast()) {
                mainHandler.postDelayed({
                    if (FocusLockStore(appContext).isSessionActiveFast()) {
                        FocusGuardAccessibilityService.activeInstance
                            ?.inspectAndCloseFloatingOrDisallowedWindows(forceScan = true)
                    }
                }, 85L)
                mainHandler.postDelayed({
                    if (FocusLockStore(appContext).isSessionActiveFast()) {
                        FocusGuardAccessibilityService.activeInstance
                            ?.inspectAndCloseFloatingOrDisallowedWindows(forceScan = true)
                    }
                }, 240L)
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
    private fun scheduleBringToFrontRetry(context: Context, forceFullscreen: Boolean = false) {
        val appContext = context.applicationContext
        cancelPendingRetries()

        val retryDelays = longArrayOf(160L, 380L)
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
                bringFocusToFront(appContext, forceFullscreen = forceFullscreen)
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

    fun bringFocusToFront(context: Context, forceFullscreen: Boolean = false) {
        if (!forceFullscreen && isMainActivitySoloAndFocused()) return
        val appContext = context.applicationContext

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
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
