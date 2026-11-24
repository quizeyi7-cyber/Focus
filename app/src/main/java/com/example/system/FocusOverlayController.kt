package com.example.system

import android.app.ActivityManager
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
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Unified, glitch-free Focus Shield overlay & disallowed-app auto-close coordinator.
 *
 * Works seamlessly whether Focus IS or IS NOT the Default Home Launcher:
 * 1) Never calls GLOBAL_ACTION_HOME when Focus is not the Default Home Launcher (preventing Android
 *    from opening the external system launcher instead of Focus).
 * 2) Bypasses the intercept cooldown immediately whenever a different disallowed package is detected
 *    so tapping an app from an external launcher is blocked in 0ms.
 * 3) Keeps the full-screen shield overlay locked while MainActivity is not resumed so the user can
 *    never see or tap apps on an external launcher during Focus Mode, then smoothly fades out
 *    once MainActivity resumes.
 * 4) Auto-closes disallowed app processes via ActivityManager.killBackgroundProcesses().
 */
object FocusOverlayController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lastGlobalInterceptElapsedMs = AtomicLong(0L)

    @Volatile
    private var lastInterceptedPkg: String? = null

    @Volatile
    var isMainActivityResumed: Boolean = false

    private var overlayView: View? = null
    private var titleTextView: TextView? = null
    private var subtitleTextView: TextView? = null
    private var autoDismissRunnable: Runnable? = null
    private var bringToFrontRetryRunnable: Runnable? = null

    /**
     * Called from MainActivity.onResume() so any active shield overlay smoothly fades out
     * once Focus is safely back in the foreground.
     */
    fun onMainActivityResumed(context: Context) {
        isMainActivityResumed = true
        bringToFrontRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        bringToFrontRetryRunnable = null
        val appContext = context.applicationContext
        if (overlayView != null) {
            scheduleAutoDismiss(appContext, 380L)
        }
    }

    /**
     * Unified entry point used by AccessibilityGuard, MonitorService & Activity leave-hint.
     * Guarantees instantaneous blocking and auto-closing of disallowed apps and external launchers.
     */
    fun interceptDisallowedApp(
        context: Context,
        blockedPackage: String?,
        title: String,
        subtitle: String,
        autoHideMs: Long = 1400L,
        cooldownMs: Long = 480L,
        performHomeAction: (() -> Unit)? = null,
        performBackAction: (() -> Unit)? = null
    ): Boolean {
        val now = SystemClock.elapsedRealtime()
        val prev = lastGlobalInterceptElapsedMs.get()
        val pkgChanged = !blockedPackage.isNullOrBlank() && blockedPackage != lastInterceptedPkg

        if (!pkgChanged && now - prev < cooldownMs) {
            return false
        }
        lastGlobalInterceptElapsedMs.set(now)
        if (!blockedPackage.isNullOrBlank()) {
            lastInterceptedPkg = blockedPackage
        }

        val appContext = context.applicationContext
        val isFocusDefaultHome = PermissionHelper.isDefaultHomeLauncher(appContext)
        val isExternalLauncher = !blockedPackage.isNullOrBlank() &&
            PermissionHelper.isExternalHomeLauncher(appContext, blockedPackage)

        // 1. Show or smoothly update the full-screen blocking shield FIRST so the user can never
        //    interact with the external launcher or disallowed app underneath.
        showBlockedShield(
            context = appContext,
            title = title,
            subtitle = subtitle,
            autoHideMs = autoHideMs
        )

        // 2. Dismiss the disallowed app cleanly:
        //    - If Focus IS the Default Home Launcher, GLOBAL_ACTION_HOME returns directly to Focus.
        //    - If Focus is NOT the Default Home Launcher, do NOT invoke GLOBAL_ACTION_HOME
        //      (because GLOBAL_ACTION_HOME opens the external system launcher!). Instead, pop the
        //      disallowed app with GLOBAL_ACTION_BACK and bring Focus directly to the front.
        if (isFocusDefaultHome) {
            performHomeAction?.invoke()
        } else if (!isExternalLauncher) {
            performBackAction?.invoke()
        }

        // 3. Bring Focus smoothly to front without window transition flicker
        if (!isMainActivityResumed) {
            if (isFocusDefaultHome && performHomeAction != null) {
                mainHandler.postDelayed({
                    if (!isMainActivityResumed) {
                        bringFocusToFront(appContext)
                    }
                }, 70L)
            } else {
                bringFocusToFront(appContext)
                scheduleBringToFrontRetry(appContext)
            }
        }

        // 4. Auto-close the disallowed app's process right after pushing it out of foreground
        if (!blockedPackage.isNullOrBlank() &&
            blockedPackage != appContext.packageName &&
            blockedPackage != "com.android.systemui"
        ) {
            autoCloseDisallowedPackage(appContext, blockedPackage)
            mainHandler.postDelayed({
                autoCloseDisallowedPackage(appContext, blockedPackage)
            }, 160L)
        }

        return true
    }

    private fun scheduleBringToFrontRetry(appContext: Context) {
        bringToFrontRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        val retryTask = object : Runnable {
            var attempts = 0
            override fun run() {
                if (isMainActivityResumed || attempts >= 4) {
                    bringToFrontRetryRunnable = null
                    return
                }
                attempts++
                if (!PermissionHelper.isPhoneCallActiveOrRinging(appContext)) {
                    bringFocusToFront(appContext)
                }
                mainHandler.postDelayed(this, 320L)
            }
        }
        bringToFrontRetryRunnable = retryTask
        mainHandler.postDelayed(retryTask, 260L)
    }

    /**
     * Immediately terminates background processes of a disallowed app after it has been
     * pushed out of the foreground, ensuring it stays auto-closed during Focus.
     */
    fun autoCloseDisallowedPackage(context: Context, packageName: String) {
        if (packageName.isBlank() || packageName == context.packageName) return
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            am.killBackgroundProcesses(packageName)
        } catch (_: Exception) {
        }
    }

    fun showBlockedShield(
        context: Context,
        title: String,
        subtitle: String,
        autoHideMs: Long = 1400L
    ) {
        val appContext = context.applicationContext
        if (!PermissionHelper.hasOverlayPermission(appContext)) return

        mainHandler.post {
            try {
                // If overlay is already attached, smoothly update text in-place instead of flashing!
                val existingRoot = overlayView
                if (existingRoot != null && existingRoot.isAttachedToWindow) {
                    titleTextView?.text = title
                    subtitleTextView?.text = subtitle
                    existingRoot.animate().cancel()
                    existingRoot.alpha = 1f
                    scheduleAutoDismiss(appContext, autoHideMs)
                    return@post
                }

                dismissInternalImmediate(appContext)
                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    ?: return@post

                val density = appContext.resources.displayMetrics.density
                fun dp(v: Int) = (v * density).roundToInt()

                val root = LinearLayout(appContext).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    isClickable = true
                    isFocusable = true
                    setPadding(dp(32), dp(48), dp(32), dp(48))
                    alpha = 0f
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(
                            Color.parseColor("#FA080814"),
                            Color.parseColor("#FA14122D"),
                            Color.parseColor("#FA1E102C")
                        )
                    )
                }

                val badge = TextView(appContext).apply {
                    text = "FOCUS SHIELD • STRICT LOCK"
                    setTextColor(Color.parseColor("#FFFF5C8A"))
                    textSize = 11.5f
                    letterSpacing = 0.14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(16), dp(8), dp(16), dp(8))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(24).toFloat()
                        setColor(Color.parseColor("#2BFF4D7D"))
                        setStroke(dp(1), Color.parseColor("#66FF4D7D"))
                    }
                }

                val titleView = TextView(appContext).apply {
                    text = title
                    setTextColor(Color.parseColor("#FFF7F6FF"))
                    textSize = 25f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    setPadding(0, dp(22), 0, dp(10))
                }

                val subtitleView = TextView(appContext).apply {
                    text = subtitle
                    setTextColor(Color.parseColor("#FFB4AED8"))
                    textSize = 14.5f
                    gravity = Gravity.CENTER
                    setPadding(dp(12), 0, dp(12), dp(28))
                }

                val returnBtn = Button(appContext).apply {
                    text = "Back to Focus"
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    textSize = 15.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(32), dp(14), dp(32), dp(14))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(
                            Color.parseColor("#FF7C6CFF"),
                            Color.parseColor("#FF4A35E0")
                        )
                    ).apply {
                        cornerRadius = dp(28).toFloat()
                    }
                    setOnClickListener {
                        bringFocusToFront(appContext)
                        mainHandler.postDelayed({
                            if (isMainActivityResumed) {
                                dismiss(appContext)
                            }
                        }, 180L)
                    }
                }

                root.addView(badge)
                root.addView(titleView)
                root.addView(subtitleView)
                root.addView(returnBtn)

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
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.CENTER
                }

                wm.addView(root, params)
                overlayView = root
                titleTextView = titleView
                subtitleTextView = subtitleView

                root.animate()
                    .alpha(1f)
                    .setDuration(110L)
                    .start()

                scheduleAutoDismiss(appContext, autoHideMs)
            } catch (_: Exception) {
            }
        }
    }

    fun dismiss(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post { dismissSmooth(appContext) }
    }

    fun bringFocusToFront(context: Context) {
        if (isMainActivityResumed) return
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun scheduleAutoDismiss(appContext: Context, autoHideMs: Long) {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        val hideTask = object : Runnable {
            override fun run() {
                // Keep the full-screen blocking shield locked if Focus hasn't resumed yet
                // (unless the user is on an active phone call or intentionally inside an allowed app)
                val sessionStillActive = com.example.data.FocusLockStore(appContext).isSessionActiveFast()
                val inAllowedNavigation = PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L)
                val inCall = PermissionHelper.isPhoneCallActiveOrRinging(appContext)
                if (sessionStillActive && !isMainActivityResumed && !inAllowedNavigation && !inCall) {
                    bringFocusToFront(appContext)
                    mainHandler.postDelayed(this, 450L)
                    return
                }
                dismissSmooth(appContext)
            }
        }
        autoDismissRunnable = hideTask
        mainHandler.postDelayed(hideTask, autoHideMs)
    }

    private fun dismissSmooth(appContext: Context) {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
        bringToFrontRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        bringToFrontRetryRunnable = null
        val view = overlayView ?: return
        view.animate().cancel()
        view.animate()
            .alpha(0f)
            .setDuration(120L)
            .withEndAction {
                if (overlayView === view) {
                    dismissInternalImmediate(appContext)
                }
            }
            .start()
    }

    private fun dismissInternalImmediate(appContext: Context) {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
        val view = overlayView ?: return
        overlayView = null
        titleTextView = null
        subtitleTextView = null
        try {
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }
}
