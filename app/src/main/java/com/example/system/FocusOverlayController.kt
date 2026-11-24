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
 * Eliminates screen-return flickering / glitch loops by:
 * 1) Sharing a single atomic intercept cooldown across AccessibilityService, MonitorService & Activity
 * 2) Tracking MainActivity foreground state so Focus is never redundantly re-launched over itself
 * 3) Updating an already-visible shield overlay in-place with smooth alpha fade instead of remove+re-add
 * 4) Using FLAG_ACTIVITY_NO_ANIMATION for crisp, instantaneous returns to Focus
 * 5) Auto-closing disallowed app processes via ActivityManager.killBackgroundProcesses() once dismissed
 */
object FocusOverlayController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lastGlobalInterceptElapsedMs = AtomicLong(0L)

    @Volatile
    var isMainActivityResumed: Boolean = false

    private var overlayView: View? = null
    private var titleTextView: TextView? = null
    private var subtitleTextView: TextView? = null
    private var autoDismissRunnable: Runnable? = null

    /**
     * Unified entry point used by AccessibilityGuard, MonitorService & Activity leave-hint.
     * Guarantees at most one smooth intercept per cooldown window, auto-closes the disallowed app,
     * and returns cleanly to Focus with zero flicker or double-relaunch glitch.
     */
    fun interceptDisallowedApp(
        context: Context,
        blockedPackage: String?,
        title: String,
        subtitle: String,
        autoHideMs: Long = 1650L,
        cooldownMs: Long = 700L,
        performHomeAction: (() -> Unit)? = null
    ): Boolean {
        val now = SystemClock.elapsedRealtime()
        val prev = lastGlobalInterceptElapsedMs.get()
        if (now - prev < cooldownMs) return false
        if (!lastGlobalInterceptElapsedMs.compareAndSet(prev, now)) return false

        val appContext = context.applicationContext

        // 1. Dismiss the disallowed app cleanly to Home in a single step
        performHomeAction?.invoke()

        // 2. Show or smoothly update the shield overlay (zero tear-down flash)
        showBlockedShield(
            context = appContext,
            title = title,
            subtitle = subtitle,
            autoHideMs = autoHideMs
        )

        // 3. Bring Focus smoothly to front without window transition flicker
        //    (if Focus is already the Default Home Launcher and performHomeAction ran,
        //    only reinforce if Focus isn't already resumed after 90ms)
        if (!isMainActivityResumed) {
            if (performHomeAction != null && PermissionHelper.isDefaultHomeLauncher(appContext)) {
                mainHandler.postDelayed({
                    if (!isMainActivityResumed) {
                        bringFocusToFront(appContext)
                    }
                }, 90L)
            } else {
                bringFocusToFront(appContext)
            }
        }

        // 4. Auto-close the disallowed app's process right after pushing it out of foreground
        if (!blockedPackage.isNullOrBlank() &&
            blockedPackage != appContext.packageName &&
            blockedPackage != "com.android.systemui" &&
            !blockedPackage.lowercase().contains("launcher")
        ) {
            mainHandler.postDelayed({
                autoCloseDisallowedPackage(appContext, blockedPackage)
            }, 180L)
        }

        return true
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
        autoHideMs: Long = 1650L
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
                    setPadding(dp(32), dp(48), dp(32), dp(48))
                    alpha = 0f
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(
                            Color.parseColor("#F4080814"),
                            Color.parseColor("#F414122D"),
                            Color.parseColor("#F41E102C")
                        )
                    )
                }

                val badge = TextView(appContext).apply {
                    text = "FOCUS SHIELD • APP CLOSED"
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
                        dismiss(appContext)
                        if (!isMainActivityResumed) {
                            bringFocusToFront(appContext)
                        }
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
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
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
                    .setDuration(140L)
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
        val hideTask = Runnable { dismissSmooth(appContext) }
        autoDismissRunnable = hideTask
        mainHandler.postDelayed(hideTask, autoHideMs)
    }

    private fun dismissSmooth(appContext: Context) {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
        val view = overlayView ?: return
        view.animate().cancel()
        view.animate()
            .alpha(0f)
            .setDuration(140L)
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
