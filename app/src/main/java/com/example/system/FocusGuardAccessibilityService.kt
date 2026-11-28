package com.example.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.data.FocusLockStore

/**
 * Battery-optimized, glitch-free, call-safe, maximum-strictness Accessibility Guard with
 * Multi-Window, Freeform Pop-up Window, Chat Bubble, PiP, and OEM Floating Sidebar Protection:
 *
 * ZERO-IDLE DESIGN:
 * - When Focus mode is NOT active, dynamically clears Accessibility eventTypes to 0 via
 *   setServiceInfo() so Android dispatches ZERO events and Focus consumes ZERO background CPU/battery.
 * - The instant a Focus session starts, restores real-time window-state, multi-window, floating-bar
 *   & anti-tamper monitoring.
 *
 * ANTI-POPUP & FLOATING BAR PROTECTION (Android 10–16 & OEM Skins):
 * - Inspects all interactive windows (`getWindows()`) on `TYPE_WINDOWS_CHANGED`, `TYPE_WINDOW_STATE_CHANGED`,
 *   `TYPE_VIEW_CLICKED`, `TYPE_VIEW_FOCUSED`, and `TYPE_WINDOW_CONTENT_CHANGED`.
 * - Detects and collapses OEM Floating Sidebars (Smart Sidebar, Edge Panels, MIUI/HyperOS Video Toolbox,
 *   Vivo Easy Touch / Small Window, Quick Ball, Game Bars), Freeform Pop-up Windows, Split-Screen,
 *   Picture-in-Picture, and Chat Bubbles even when MainActivity remains resumed underneath (Multi-Resume).
 */
class FocusGuardAccessibilityService : AccessibilityService() {

    private lateinit var lockStore: FocusLockStore

    @Volatile
    private var sessionActiveCached: Boolean = false

    private var lastShadeDismissMs = 0L
    private var lastServicePingMs = 0L
    private var lastWindowScanElapsedMs = 0L
    private var lastFloatingCollapseElapsedMs = 0L
    private var consecutiveFloatingBypassCount = 0

    @Volatile
    private var cachedHasDisallowedFloatingWindow: Boolean = false

    @Volatile
    private var cachedFloatingCheckAtElapsedMs: Long = 0L

    private val sessionPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == FocusLockStore.KEY_SESSION_ACTIVE) {
            syncPowerMode()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        lockStore = FocusLockStore(this)
        lockStore.registerSessionListener(sessionPrefListener)
        syncPowerMode()
        if (sessionActiveCached) {
            FocusOverlayController.ensureBalExemptionAnchor(this)
            FocusMonitorService.start(applicationContext)
        }
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        if (::lockStore.isInitialized) {
            lockStore.unregisterSessionListener(sessionPrefListener)
        }
        super.onDestroy()
    }

    private fun syncPowerMode() {
        val active = if (::lockStore.isInitialized) lockStore.isSessionActive() else false
        sessionActiveCached = active
        if (active) {
            FocusOverlayController.ensureBalExemptionAnchor(this)
        } else {
            cachedHasDisallowedFloatingWindow = false
            consecutiveFloatingBypassCount = 0
            FocusOverlayController.dismiss(this)
        }
        applyPowerAwareServiceInfo(active)
    }

    companion object {
        @Volatile
        var activeInstance: FocusGuardAccessibilityService? = null
    }

    private fun applyPowerAwareServiceInfo(active: Boolean) {
        try {
            val info = serviceInfo ?: AccessibilityServiceInfo()
            if (active) {
                info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_CLICKED or
                    AccessibilityEvent.TYPE_VIEW_FOCUSED
                info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                info.notificationTimeout = 80L
                info.flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            } else {
                // Dormant low-power state: Android stops waking Focus while Focus mode is OFF
                info.eventTypes = 0
                info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                info.notificationTimeout = 1000L
                info.flags = 0
            }
            serviceInfo = info
        } catch (_: Exception) {
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!sessionActiveCached || event == null) return
        if (!::lockStore.isInitialized) {
            lockStore = FocusLockStore(this)
        }
        if (!lockStore.isSessionActive()) {
            syncPowerMode()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastServicePingMs > 45_000L) {
            lastServicePingMs = now
            FocusMonitorService.start(applicationContext)
        }

        // 1. CALL-SAFE GUARANTEE: Never interfere with active/ringing calls
        if (PermissionHelper.isPhoneCallActiveOrRinging(this)) {
            return
        }

        val type = event.eventType

        // 2. Whenever the window stack changes (e.g., Pop-up Window, Freeform Window, Split-Screen,
        //    Picture-in-Picture, or OEM Floating Sidebar appears), immediately scan interactive windows.
        if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            inspectAndCloseFloatingOrDisallowedWindows(forceScan = true)
            return
        }

        val pkg = event.packageName?.toString() ?: run {
            inspectAndCloseFloatingOrDisallowedWindows(forceScan = false)
            return
        }

        if (FocusLockStore.isCallOrKeyboardPackage(pkg)) {
            return
        }

        val className = event.className?.toString()?.lowercase() ?: ""

        // 3. Always scan for floating/pop-up windows even if an event originates from Focus or another window
        if (pkg == packageName) {
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                if (!hasDisallowedFloatingOrMultiWindowOnScreen()) {
                    FocusOverlayController.onMainActivityResumed(applicationContext)
                } else {
                    inspectAndCloseFloatingOrDisallowedWindows(forceScan = true)
                }
            }
            return
        }

        // 4. Immediately block & collapse any OEM Floating Bar, Smart Sidebar, Edge Panel,
        //    Quick Ball, Game Toolbar, or Freeform Pop-up Manager on ANY event type!
        if (FocusLockStore.isFloatingBarOrMultiWindowPackage(pkg, className)) {
            cachedHasDisallowedFloatingWindow = true
            dismissFloatingAndPopUpWindows(pkg)
            val intercepted = FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = pkg,
                title = "Floating Bar & Pop-up Blocked",
                subtitle = "Floating sidebars, edge panels, and pop-up windows are locked during Focus.",
                isFloatingOrMultiWindow = true
            )
            if (intercepted) {
                lockStore.incrementBlockedAppAttempts()
            }
            return
        }

        // 5. Block Recents / Overview / Split-Screen / Multi-Window / Freeform Task Switchers
        if (isRecentsOrTaskSwitcher(pkg, className)) {
            FocusOverlayController.isMainActivityResumed = false
            dismissFloatingAndPopUpWindows(pkg)
            FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = null,
                isFloatingOrMultiWindow = true
            )
            return
        }

        // 6. SystemUI checks: Notification Shade, Quick Settings, Chat Bubbles, PiP & Multi-Window Controls
        if (pkg == "com.android.systemui") {
            if (isNotificationShadeOrQuickSettings(className)) {
                dismissNotificationShadeSafe()
                return
            }
            if (isSystemUiFloatingOrMultiWindowSurface(className)) {
                cachedHasDisallowedFloatingWindow = true
                dismissFloatingAndPopUpWindows(pkg)
                FocusOverlayController.interceptDisallowedApp(
                    context = this,
                    blockedPackage = "floating_window_bypass",
                    title = "Pop-up & Split-Screen Blocked",
                    subtitle = "Floating bubbles, split-screen, and pop-up windows are disabled during Focus.",
                    isFloatingOrMultiWindow = true
                )
                return
            }
            // Also scan interactive windows in case SystemUI just spawned a freeform/bubble container
            inspectAndCloseFloatingOrDisallowedWindows(forceScan = false)
            return
        }

        // 7. Strictly block & auto-close Settings, Force Stop, Clear Data, Uninstall, Admin & Accessibility tampering
        if (isSettingsOrInstallerPackage(pkg)) {
            if (!PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L) &&
                (lockStore.lockInsideFocusApp || isTamperScreenDetected(pkg, className))
            ) {
                val isFloating = FocusOverlayController.isMainActivityResumed
                if (isFloating) {
                    dismissFloatingAndPopUpWindows(pkg)
                }
                FocusOverlayController.interceptDisallowedApp(
                    context = this,
                    blockedPackage = pkg,
                    isFloatingOrMultiWindow = isFloating
                )
            }
            return
        }

        // 8. Block external Home Launchers immediately during Focus Mode
        if (PermissionHelper.isExternalHomeLauncher(this, pkg)) {
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                type == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                !FocusOverlayController.isMainActivitySoloAndFocused()
            ) {
                FocusOverlayController.isMainActivityResumed = false
                FocusOverlayController.interceptDisallowedApp(
                    context = this,
                    blockedPackage = pkg
                )
            }
            return
        }

        // 9. Explicitly allowed apps (manually enabled by user in Shield) are ALWAYS allowed
        if (lockStore.isPackageAllowed(pkg)) {
            return
        }

        // 10. Disallowed Third-Party / Built-in App Event!
        //     CRITICAL FIX FOR POP-UP WINDOWS:
        //     Do NOT ignore TYPE_WINDOW_CONTENT_CHANGED, TYPE_VIEW_CLICKED, or TYPE_VIEW_FOCUSED
        //     from a disallowed package when MainActivity is resumed! If a disallowed package is
        //     emitting UI events while MainActivity is resumed, that app is running in a Pop-up /
        //     Freeform Floating Window or Split-Screen on top of MainActivity!
        if (lockStore.shouldBlockPackage(pkg, packageName)) {
            val isFloatingOverFocus = FocusOverlayController.isMainActivityResumed ||
                type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                FocusOverlayController.isMainActivityResumed = false
            }

            if (isFloatingOverFocus) {
                cachedHasDisallowedFloatingWindow = true
                dismissFloatingAndPopUpWindows(pkg)
            }

            val intercepted = FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = pkg,
                title = if (isFloatingOverFocus) "Pop-up App Auto-Closed" else "App Auto-Closed",
                subtitle = "Only manually allowed study apps can open until your Focus session ends.",
                isFloatingOrMultiWindow = isFloatingOverFocus
            )
            if (intercepted) {
                lockStore.incrementBlockedAppAttempts()
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    /**
     * Fast cached check + interactive window scan used by [FocusOverlayController] and [FocusMonitorService]
     * to determine whether any disallowed Pop-up Window, Floating Sidebar, Split-Screen, or PiP window
     * is currently visible on the display.
     */
    fun hasDisallowedFloatingOrMultiWindowOnScreen(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - cachedFloatingCheckAtElapsedMs < 75L) {
            return cachedHasDisallowedFloatingWindow
        }
        return scanInteractiveWindowsInternal().hasDisallowedWindow
    }

    /**
     * Scans all interactive windows via `getWindows()` and immediately collapses any disallowed
     * floating/pop-up window, split-screen, or floating sidebar.
     */
    fun inspectAndCloseFloatingOrDisallowedWindows(forceScan: Boolean = false): Boolean {
        if (!sessionActiveCached) return false
        val now = SystemClock.elapsedRealtime()
        if (!forceScan && now - lastWindowScanElapsedMs < 90L) {
            return cachedHasDisallowedFloatingWindow
        }
        lastWindowScanElapsedMs = now

        if (PermissionHelper.isPhoneCallActiveOrRinging(this) ||
            PermissionHelper.isReturningFromExternalNavigation(windowMs = 3_500L)
        ) {
            cachedHasDisallowedFloatingWindow = false
            return false
        }

        val scanResult = scanInteractiveWindowsInternal()
        if (!scanResult.hasDisallowedWindow) {
            consecutiveFloatingBypassCount = 0
            return false
        }

        consecutiveFloatingBypassCount++
        val offendingPkg = scanResult.offendingPackage
        dismissFloatingAndPopUpWindows(
            targetPkg = offendingPkg,
            hasSplitScreen = scanResult.hasSplitScreenDivider,
            floatingBounds = scanResult.floatingBounds
        )

        val intercepted = FocusOverlayController.interceptDisallowedApp(
            context = this,
            blockedPackage = offendingPkg ?: "floating_window_bypass",
            title = "Pop-up & Floating Apps Blocked",
            subtitle = "Pop-up windows, floating sidebars, and split-screen apps are locked during Focus.",
            isFloatingOrMultiWindow = true
        )
        if (intercepted) {
            lockStore.incrementBlockedAppAttempts()
        }
        return true
    }

    private data class WindowScanResult(
        val hasDisallowedWindow: Boolean,
        val offendingPackage: String? = null,
        val hasSplitScreenDivider: Boolean = false,
        val floatingBounds: Rect? = null
    )

    private fun scanInteractiveWindowsInternal(): WindowScanResult {
        val now = SystemClock.elapsedRealtime()
        cachedFloatingCheckAtElapsedMs = now

        if (!::lockStore.isInitialized) {
            lockStore = FocusLockStore(this)
        }
        if (!lockStore.isSessionActiveFast()) {
            cachedHasDisallowedFloatingWindow = false
            return WindowScanResult(false)
        }

        val windowList = try {
            windows
        } catch (_: Exception) {
            null
        }
        if (windowList.isNullOrEmpty()) {
            cachedHasDisallowedFloatingWindow = false
            return WindowScanResult(false)
        }

        val dm = resources.displayMetrics
        val screenW = dm.widthPixels.coerceAtLeast(1)
        val screenH = dm.heightPixels.coerceAtLeast(1)
        val statusBarMaxY = (64f * dm.density).toInt()
        val navBarMinY = screenH - (84f * dm.density).toInt()
        val rect = Rect()

        var hasSplitDivider = false
        var focusWindowVisible = false
        var disallowedPkgFound: String? = null
        var detectedFloatingBounds: Rect? = null
        var focusWindowIsPartialBounds = false
        var visibleAppWindowCount = 0
        var unattributedFloatingAppRect: Rect? = null

        for (win in windowList) {
            val winType = win.type
            if (winType == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                continue
            }
            if (winType == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) {
                hasSplitDivider = true
                continue
            }

            val isPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    win.isInPictureInPictureMode
                } catch (_: Exception) {
                    false
                }
            } else {
                false
            }

            win.getBoundsInScreen(rect)
            val winW = rect.width().coerceAtLeast(0)
            val winH = rect.height().coerceAtLeast(0)
            if (winW <= 8 || winH <= 8) {
                // Ignore 0x0 BAL anchor or invisible 1px edge sensor
                continue
            }

            val isFloatingBounds = winW < (screenW * 0.94f).toInt() || winH < (screenH * 0.88f).toInt()
            if (winType == AccessibilityWindowInfo.TYPE_APPLICATION && winW > 64 && winH > 64) {
                visibleAppWindowCount++
            }

            val rootNode = try {
                win.root
            } catch (_: Exception) {
                null
            }
            val winPkg = rootNode?.packageName?.toString() ?: ""

            if (winPkg == packageName) {
                focusWindowVisible = true
                if (isFloatingBounds && winType == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    // Focus itself was forced into Split-Screen or Freeform Pop-up View!
                    focusWindowIsPartialBounds = true
                    detectedFloatingBounds = Rect(rect)
                }
                continue
            }

            if (winPkg.isBlank()) {
                if (isPip) {
                    disallowedPkgFound = "pip_window"
                    detectedFloatingBounds = Rect(rect)
                    break
                }
                // On MIUI/HyperOS, ColorOS/Realme, Vivo, and OneUI, an unfocused floating window
                // hovering over Focus can have win.root == null (blank package).
                if (winType == AccessibilityWindowInfo.TYPE_APPLICATION &&
                    winW > 70 &&
                    winH > 70 &&
                    isFloatingBounds
                ) {
                    unattributedFloatingAppRect = Rect(rect)
                }
                continue
            }

            if (FocusLockStore.isCallOrKeyboardPackage(winPkg)) {
                continue
            }

            // 1. Check if this window is an OEM Floating Bar / Smart Sidebar / Edge Panel / Freeform Host
            if (FocusLockStore.isFloatingBarOrMultiWindowPackage(winPkg)) {
                tryClickFloatingWindowCloseButton(rootNode)
                disallowedPkgFound = winPkg
                detectedFloatingBounds = Rect(rect)
                break
            }

            // 2. Inspect SystemUI windows: ignore top status bar and bottom navigation bar,
            //    but inspect floating caption bars, chat bubbles, PiP controls & floating sidebars!
            if (winPkg == "com.android.systemui") {
                val isStatusBar = rect.top <= 4 && rect.bottom <= statusBarMaxY
                val isNavBar = rect.bottom >= screenH - 4 && rect.top >= navBarMinY
                if (isPip) {
                    tryClickFloatingWindowCloseButton(rootNode)
                    disallowedPkgFound = winPkg
                    detectedFloatingBounds = Rect(rect)
                    break
                }
                if (!isStatusBar && !isNavBar && isFloatingBounds && rootNode != null) {
                    val clickedCaptionClose = tryClickFloatingWindowCloseButton(rootNode)
                    val sysText = collectVisibleText(rootNode, maxNodes = 28)
                    val isSysFloatingSurface = clickedCaptionClose ||
                        sysText.contains("pop-up") ||
                        sysText.contains("floating") ||
                        sysText.contains("freeform") ||
                        sysText.contains("split screen") ||
                        sysText.contains("small window") ||
                        sysText.contains("mini window") ||
                        sysText.contains("smart sidebar") ||
                        sysText.contains("bubble")
                    if (isSysFloatingSurface) {
                        disallowedPkgFound = "systemui_floating_window"
                        detectedFloatingBounds = Rect(rect)
                        break
                    }
                }
                continue
            }

            // 3. External Home Launcher visible alongside or over Focus
            if (PermissionHelper.isExternalHomeLauncher(this, winPkg)) {
                if (focusWindowVisible || isFloatingBounds) {
                    disallowedPkgFound = winPkg
                    detectedFloatingBounds = Rect(rect)
                    break
                }
                continue
            }

            // 4. Settings / PackageInstaller visible
            if (isSettingsOrInstallerPackage(winPkg)) {
                if (lockStore.lockInsideFocusApp || isFloatingBounds) {
                    tryClickFloatingWindowCloseButton(rootNode)
                    disallowedPkgFound = winPkg
                    detectedFloatingBounds = Rect(rect)
                    break
                }
                continue
            }

            // 5. Any disallowed app window (whether full-screen, split-screen, freeform pop-up, or PiP)
            if (!lockStore.isPackageAllowed(winPkg) && lockStore.shouldBlockPackage(winPkg, packageName)) {
                tryClickFloatingWindowCloseButton(rootNode)
                disallowedPkgFound = winPkg
                detectedFloatingBounds = Rect(rect)
                break
            }
        }

        // Catch unfocused OEM floating windows where win.root was null while Focus is also visible
        if (disallowedPkgFound == null &&
            unattributedFloatingAppRect != null &&
            (focusWindowVisible || FocusOverlayController.isMainActivityResumed || visibleAppWindowCount > 1)
        ) {
            disallowedPkgFound = "unfocused_floating_window"
            detectedFloatingBounds = unattributedFloatingAppRect
        }

        val hasViolation = disallowedPkgFound != null || hasSplitDivider || focusWindowIsPartialBounds
        cachedHasDisallowedFloatingWindow = hasViolation
        return WindowScanResult(
            hasDisallowedWindow = hasViolation,
            offendingPackage = disallowedPkgFound,
            hasSplitScreenDivider = hasSplitDivider || focusWindowIsPartialBounds,
            floatingBounds = detectedFloatingBounds
        )
    }

    /**
     * Searches an OEM Freeform / Pop-up window's AccessibilityNodeInfo hierarchy for a close, exit,
     * or dismiss button (e.g., MIUI/HyperOS freeform close, OneUI pop-up header close, ColorOS flexible
     * window close, Vivo small window close) and clicks it directly.
     */
    private fun tryClickFloatingWindowCloseButton(root: AccessibilityNodeInfo?, maxNodes: Int = 44): Boolean {
        if (root == null) return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var handleNodeFallback: AccessibilityNodeInfo? = null

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++

            val viewId = node.viewIdResourceName?.lowercase() ?: ""
            val desc = node.contentDescription?.toString()?.lowercase() ?: ""
            val text = node.text?.toString()?.lowercase() ?: ""

            val isCloseActionNode =
                viewId.contains("freeform_close") ||
                    viewId.contains("popup_close") ||
                    viewId.contains("close_window") ||
                    viewId.contains("close_btn") ||
                    viewId.contains("miui_freeform") ||
                    viewId.contains("btn_close") ||
                    viewId.contains("iv_close") ||
                    viewId.contains("pip_close") ||
                    viewId.contains("dismiss") ||
                    viewId.contains("remove_target") ||
                    desc == "close" ||
                    desc == "close app" ||
                    desc.contains("close pop-up") ||
                    desc.contains("close floating") ||
                    desc.contains("close window") ||
                    desc.contains("exit floating") ||
                    desc.contains("exit split") ||
                    desc.contains("dismiss") ||
                    text == "close"

            if (isCloseActionNode && node.isClickable) {
                try {
                    if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        return true
                    }
                } catch (_: Exception) {
                }
            }

            if (handleNodeFallback == null &&
                node.isClickable &&
                (viewId.contains("caption_handle") ||
                    viewId.contains("freeform_header") ||
                    viewId.contains("mw_handle") ||
                    desc.contains("window options") ||
                    desc.contains("pop-up options"))
            ) {
                handleNodeFallback = node
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        // On Samsung One UI Pop-up View, tapping the top handle pill expands the Close (X) button
        if (handleNodeFallback != null) {
            try {
                handleNodeFallback.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            } catch (_: Exception) {
            }
        }
        return false
    }

    /**
     * Dispatches an upward dismiss fling gesture on a stubborn OEM floating window's bottom handle bar
     * (closes MIUI/HyperOS, ColorOS/Realme/OnePlus, and Vivo floating windows).
     */
    private fun dispatchFloatingWindowDismissGesture(bounds: Rect?) {
        if (bounds == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        if (bounds.width() < 60 || bounds.height() < 60) return
        try {
            val dm = resources.displayMetrics
            val screenW = dm.widthPixels.coerceAtLeast(1)
            val screenH = dm.heightPixels.coerceAtLeast(1)
            val startX = bounds.centerX().toFloat().coerceIn(24f, screenW - 24f)
            val startY = (bounds.bottom - 10f * dm.density).coerceIn(40f, screenH - 20f)
            val endY = 16f.coerceAtMost(startY - 40f)
            if (startY <= endY + 20f) return

            val path = android.graphics.Path().apply {
                moveTo(startX, startY)
                lineTo(startX, endY)
            }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0L, 125L)
            val gesture = android.accessibilityservice.GestureDescription.Builder()
                .addStroke(stroke)
                .build()
            dispatchGesture(gesture, null, null)
        } catch (_: Exception) {
        }
    }

    /**
     * Actively collapses OEM Floating Bars, Freeform Pop-up Windows, Chat Bubbles, PiP, and Split-Screen.
     */
    fun dismissFloatingAndPopUpWindows(
        targetPkg: String? = null,
        hasSplitScreen: Boolean = false,
        floatingBounds: Rect? = null
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFloatingCollapseElapsedMs < 130L) return
        lastFloatingCollapseElapsedMs = now

        if (!targetPkg.isNullOrBlank() && targetPkg != packageName) {
            FocusOverlayController.killDisallowedBackgroundProcess(this, targetPkg)
        }

        // 1. Dismiss any floating shade/bubble container on Android 12+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            } catch (_: Exception) {
            }
        }

        // 2. Send BACK action to close any focused Floating Sidebar, Edge Panel, or Pop-up Window
        try {
            performGlobalAction(GLOBAL_ACTION_BACK)
        } catch (_: Exception) {
        }

        // 3. Fling-dismiss stubborn OEM floating window if bounds are known and it survived first pass
        if (floatingBounds != null && consecutiveFloatingBypassCount >= 2) {
            dispatchFloatingWindowDismissGesture(floatingBounds)
        }

        // 4. If Split-Screen is active or a persistent freeform pop-up window survived the first check,
        //    send GLOBAL_ACTION_HOME to force the OEM WindowManager to collapse freeform/split-screen stacks,
        //    then immediately re-anchor Focus full-screen.
        if (hasSplitScreen || consecutiveFloatingBypassCount >= 2) {
            try {
                performGlobalAction(GLOBAL_ACTION_HOME)
            } catch (_: Exception) {
            }
            if (!targetPkg.isNullOrBlank() && targetPkg != packageName) {
                FocusOverlayController.killDisallowedBackgroundProcess(this, targetPkg)
            }
            FocusOverlayController.bringFocusToFront(this, forceFullscreen = true)
        }
    }

    /**
     * Invoked when the user taps the Pop-up Shield Curtain or when MainActivity detects multi-window mode.
     */
    fun forceCollapseAllFloatingWindows(targetPkg: String? = null) {
        consecutiveFloatingBypassCount = 2
        dismissFloatingAndPopUpWindows(targetPkg = targetPkg, hasSplitScreen = true)
    }

    private fun dismissNotificationShadeSafe() {
        val now = System.currentTimeMillis()
        if (now - lastShadeDismissMs < 400L) return
        lastShadeDismissMs = now
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        } else {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun isNotificationShadeOrQuickSettings(className: String): Boolean {
        if (className.contains("volume") || className.contains("call") || className.contains("phone")) {
            return false
        }
        return className.contains("notificationshade") ||
            className.contains("shadewindow") ||
            className.contains("statusbar") ||
            className.contains("quicksettings") ||
            className.contains("qspanel") ||
            className.contains("qsfragment") ||
            className.contains("controlcenter") ||
            className.contains("notificationpanel")
    }

    private fun isSystemUiFloatingOrMultiWindowSurface(className: String): Boolean {
        if (className.isBlank()) return false
        return className.contains("bubble") ||
            className.contains("pipmenu") ||
            className.contains("pipcontrol") ||
            className.contains("freeform") ||
            className.contains("multiwindow") ||
            className.contains("splitscreen") ||
            className.contains("DockedStackDivider".lowercase()) ||
            className.contains("captionview") ||
            className.contains("floatingmenu")
    }

    private fun isRecentsOrTaskSwitcher(pkg: String, className: String): Boolean {
        val lowerPkg = pkg.lowercase()
        if (className.contains("recents") ||
            className.contains("overview") ||
            className.contains("taskstack") ||
            className.contains("splitscreen") ||
            className.contains("multitask") ||
            className.contains("freeform")
        ) {
            return true
        }
        if (lowerPkg == "com.android.systemui" &&
            (className.contains("recents") || className.contains("recent"))
        ) {
            return true
        }
        return false
    }

    private fun isSettingsOrInstallerPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower == "com.android.settings" ||
            lower.contains("packageinstaller") ||
            lower.contains("securitycenter") ||
            lower.contains("safecenter") ||
            lower.contains("permissioncontroller") ||
            lower == "com.samsung.android.lool" ||
            lower == "com.samsung.android.app.settings" ||
            lower.contains("appmanager") ||
            lower.contains("miui.cleanmaster") ||
            lower.contains("coloros.phonemanager") ||
            lower.contains("oplus.phonemanager")
    }

    private fun isTamperScreenDetected(pkg: String, className: String): Boolean {
        if (pkg.lowercase().contains("packageinstaller")) return true

        if (className.contains("deviceadmin") ||
            className.contains("installedappdetails") ||
            className.contains("manageapplications") ||
            className.contains("accessibility") ||
            className.contains("datetime") ||
            className.contains("uninstaller") ||
            className.contains("appstorage") ||
            className.contains("applicationsettings") ||
            className.contains("developmentsettings")
        ) {
            return true
        }

        val rootText = collectVisibleText(rootInActiveWindow)
        return rootText.contains("uninstall") ||
            rootText.contains("clear data") ||
            rootText.contains("clear storage") ||
            rootText.contains("force stop") ||
            rootText.contains("deactivate") ||
            rootText.contains("device admin") ||
            rootText.contains("accessibility") ||
            rootText.contains("usage access") ||
            rootText.contains("display over") ||
            (rootText.contains("date") && rootText.contains("time"))
    }

    private fun collectVisibleText(root: AccessibilityNodeInfo?, maxNodes: Int = 50): String {
        if (root == null) return ""
        val sb = StringBuilder()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++
            node.text?.let {
                if (it.isNotBlank()) sb.append(it).append(' ')
            }
            node.contentDescription?.let {
                if (it.isNotBlank()) sb.append(it).append(' ')
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return sb.toString().lowercase()
    }
}
