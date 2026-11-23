package com.example.system

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import kotlin.math.roundToInt

/**
 * Displays a crisp, non-dismissible full-screen shield overlay over any blocked app or
 * unauthorized settings/uninstall/clear-data attempt while a strict Focus session is active.
 */
object FocusOverlayController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayView: View? = null
    private var autoDismissRunnable: Runnable? = null

    fun showBlockedShield(
        context: Context,
        title: String,
        subtitle: String,
        autoHideMs: Long = 3500L
    ) {
        val appContext = context.applicationContext
        if (!PermissionHelper.hasOverlayPermission(appContext)) return

        mainHandler.post {
            try {
                dismissInternal(appContext)
                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    ?: return@post

                val density = appContext.resources.displayMetrics.density
                fun dp(v: Int) = (v * density).roundToInt()

                val root = LinearLayout(appContext).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(32), dp(48), dp(32), dp(48))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(
                            Color.parseColor("#FA0B0A18"),
                            Color.parseColor("#FA19123B"),
                            Color.parseColor("#FA261036")
                        )
                    )
                }

                val badge = TextView(appContext).apply {
                    text = "STRICT FOCUS SHIELD"
                    setTextColor(Color.parseColor("#FFFF4D7D"))
                    textSize = 12f
                    letterSpacing = 0.16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(16), dp(8), dp(16), dp(8))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(24).toFloat()
                        setColor(Color.parseColor("#33FF4D7D"))
                        setStroke(dp(1), Color.parseColor("#66FF4D7D"))
                    }
                }

                val titleView = TextView(appContext).apply {
                    text = title
                    setTextColor(Color.parseColor("#FFF6F4FF"))
                    textSize = 26f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    setPadding(0, dp(24), 0, dp(12))
                }

                val subtitleView = TextView(appContext).apply {
                    text = subtitle
                    setTextColor(Color.parseColor("#FFB4AED8"))
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setPadding(dp(12), 0, dp(12), dp(32))
                }

                val returnBtn = Button(appContext).apply {
                    text = "Return to Focus"
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(32), dp(16), dp(32), dp(16))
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
                        dismissInternal(appContext)
                        bringFocusToFront(appContext)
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
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.CENTER
                }

                wm.addView(root, params)
                overlayView = root

                val hideTask = Runnable { dismissInternal(appContext) }
                autoDismissRunnable = hideTask
                mainHandler.postDelayed(hideTask, autoHideMs)
            } catch (_: Exception) {
            }
        }
    }

    fun dismiss(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post { dismissInternal(appContext) }
    }

    fun bringFocusToFront(context: Context) {
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun dismissInternal(appContext: Context) {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
        val view = overlayView ?: return
        overlayView = null
        try {
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }
}
