package com.example.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.example.data.FocusLockStore

/**
 * Privacy-Safe, Zero-Screen-Read, Zero-Gesture Accessibility Guard:
 *
 * - Requests ZERO screen-content reading (`canRetrieveWindowContent = false`) and ZERO touch-gesture
 *   injection (`canPerformGestures = false`) so Android and Play Protect trust the service without
 *   "view your screen and perform actions" warnings.
 * - When Focus mode is NOT active, dynamically clears Accessibility `eventTypes` to 0 via
 *   `setServiceInfo()` so Android dispatches zero events and Focus consumes zero background CPU/battery.
 * - During an active Focus session, monitors only `TYPE_WINDOW_STATE_CHANGED` and `TYPE_WINDOWS_CHANGED`
 *   package/class transitions and window bounds to block non-allowed apps, split-screen, and floating windows.
 */
class FocusGuardAccessibilityService : AccessibilityService() {

    private lateinit var lockStore: FocusLockStore

    @Volatile
    private var sessionActiveCached: Boolean = false

    private var lastShadeDismissMs = 0L
    private var lastServicePingMs = 0L
    private var lastWindowScanElapsedMs = 0L
    private var lastFloatingCollapseElapsedMs = 0L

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
        if (active) {
            activateForSession()
        } else {
            enterDormantMode()
        }
    }

    /**
     * Immediately wakes Accessibility monitoring for an active Focus session.
     */
    fun activateForSession() {
        sessionActiveCached = true
        FocusOverlayController.ensureBalExemptionAnchor(this)
        applyPowerAwareServiceInfo(active = true)
    }

    /**
     * Immediately places the Accessibility service into dormant 0-event mode and removes
     * any overlay anchor when Focus mode ends or is inactive.
     */
    fun enterDormantMode() {
        sessionActiveCached = false
        cachedHasDisallowedFloatingWindow = false
        PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
        FocusOverlayController.forceRemoveAnchor(this)
        applyPowerAwareServiceInfo(active = false)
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
                    AccessibilityEvent.TYPE_WINDOWS_CHANGED
                info.packageNames = null
                info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                info.notificationTimeout = 80L
                info.flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            } else {
                // Dormant 0-event state: Android stops dispatching accessibility events while Focus mode is OFF.
                // Keep FEEDBACK_GENERIC so all Android OEMs accept the updated serviceInfo.
                info.eventTypes = 0
                info.packageNames = arrayOf("focus.dormant.no_events")
                info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                info.notificationTimeout = 60_000L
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
        val snapshot = lockStore.getActiveSessionSnapshot()
        if (!snapshot.isActive || snapshot.remainingMs <= 0L) {
            enterDormantMode()
            FocusMonitorService.finishCompletedSessionAndExit(applicationContext, snapshot)
            return
        }

        val now = System.currentTimeMillis()
        if (snapshot.remainingMs > 1_500L && now - lastServicePingMs > 45_000L) {
            lastServicePingMs = now
            FocusMonitorService.start(applicationContext)
        }

        // 1. CALL-SAFE GUARANTEE: Never interfere with active/ringing calls
        if (PermissionHelper.isPhoneCallActiveOrRinging(this)) {
            return
        }

        val type = event.eventType

        // 2. Whenever the window stack changes (Split-Screen, PiP, or Freeform Window), inspect windows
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

        // Allow Truecaller SDK login, Google Credential Manager, Google Lens, Photo Picker, Camera,
        // Print Spooler, and DocumentsUI without triggering false floating-window blocks
        if (FocusLockStore.isAuthOrLoginSdkPackage(pkg) ||
            FocusLockStore.isGoogleLensOrMediaPickerPackage(pkg) ||
            FocusLockStore.isCameraPackage(pkg) ||
            FocusLockStore.isPrintOrDocumentSystemPackage(pkg)
        ) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(pkg)
            PermissionHelper.markAllowedAppLaunched(pkg)
            cachedHasDisallowedFloatingWindow = false
            return
        }

        val className = event.className?.toString()?.lowercase() ?: ""

        // 3. Verify no split-screen or multi-window bypass is active when Focus is foregrounded
        if (pkg == packageName) {
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                if (!PermissionHelper.isInAllowedAppLaunchGrace(windowMs = 3_500L)) {
                    PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
                }
                if (!hasDisallowedFloatingOrMultiWindowOnScreen()) {
                    FocusOverlayController.onMainActivityResumed(applicationContext)
                } else {
                    inspectAndCloseFloatingOrDisallowedWindows(forceScan = true)
                }
            }
            return
        }

        // 4. Explicitly allowed apps (manually enabled by user in Shield) are ALWAYS allowed
        if (lockStore.isPackageAllowed(pkg)) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(pkg)
            cachedHasDisallowedFloatingWindow = false
            return
        }

        // 5. Immediately block & collapse any OEM Floating Bar, Smart Sidebar, Edge Panel, or Pop-up Manager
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

        // 6. Block Recents / Overview / Split-Screen / Multi-Window Task Switchers
        if (isRecentsOrTaskSwitcher(pkg, className)) {
            if (!PermissionHelper.isInAllowedAppLaunchGrace()) {
                dismissFloatingAndPopUpWindows(pkg)
                FocusOverlayController.interceptDisallowedApp(
                    context = this,
                    blockedPackage = null,
                    isFloatingOrMultiWindow = true
                )
            }
            return
        }

        // 7. SystemUI checks: Notification Shade, Quick Settings, Chat Bubbles, PiP & Multi-Window Controls
        if (pkg == "com.android.systemui") {
            if (isNotificationShadeOrQuickSettings(className, type)) {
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
            return
        }

        // 8. Block Settings / PackageInstaller during active Focus session (Strict Anti-Tamper Guard is always enabled by default)
        if (isSettingsOrInstallerPackage(pkg)) {
            if (!PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L)) {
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

        // 9. Block external Home Launchers immediately during Focus Mode
        if (PermissionHelper.isExternalHomeLauncher(this, pkg)) {
            if (!PermissionHelper.isInAllowedAppLaunchGrace() &&
                (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                    !FocusOverlayController.isMainActivitySoloAndFocused())
            ) {
                FocusOverlayController.interceptDisallowedApp(
                    context = this,
                    blockedPackage = pkg
                )
            }
            return
        }

        // 10. Disallowed Third-Party / Built-in App Event
        if (lockStore.shouldBlockPackage(pkg, packageName)) {
            PermissionHelper.setCurrentlyAllowedForegroundPackage(null)
            val isFloatingOverFocus = FocusOverlayController.isMainActivityResumed ||
                type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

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
     * Fast cached check used by [FocusOverlayController] and [FocusMonitorService]
     * to determine whether any disallowed Pop-up Window, Split-Screen, or PiP window
     * is currently visible on the display.
     */
    fun hasDisallowedFloatingOrMultiWindowOnScreen(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - cachedFloatingCheckAtElapsedMs < 85L) {
            return cachedHasDisallowedFloatingWindow
        }
        return scanInteractiveWindowsInternal().hasDisallowedWindow
    }

    /**
     * Checks window bounds / split-screen state and collapses any disallowed floating/pop-up window
     * or split-screen without reading screen text content.
     */
    fun inspectAndCloseFloatingOrDisallowedWindows(forceScan: Boolean = false): Boolean {
        if (!sessionActiveCached) return false
        val now = SystemClock.elapsedRealtime()
        if (!forceScan && now - lastWindowScanElapsedMs < 95L) {
            return cachedHasDisallowedFloatingWindow
        }
        lastWindowScanElapsedMs = now

        if (PermissionHelper.isPhoneCallActiveOrRinging(this) ||
            PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L) ||
            PermissionHelper.isInAllowedAppLaunchGrace()
        ) {
            cachedHasDisallowedFloatingWindow = false
            return false
        }

        val scanResult = scanInteractiveWindowsInternal()
        if (!scanResult.hasDisallowedWindow) {
            return false
        }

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

        if (PermissionHelper.isInAllowedAppLaunchGrace() ||
            PermissionHelper.isReturningFromExternalNavigation(windowMs = 4_500L)
        ) {
            cachedHasDisallowedFloatingWindow = false
            return WindowScanResult(false)
        }

        // If an allowed study app OR an authorized Auth/Truecaller SDK, Google Lens, Photo Picker,
        // Camera, or Print dialog is currently active (even as a translucent bottom-sheet over MainActivity),
        // only check for split-screen divider or PiP so login/lens/picker dialogs are never blocked.
        val allowedFg = PermissionHelper.getCurrentlyAllowedForegroundPackage()
        val isAuthorizedOverlayDialog = !allowedFg.isNullOrBlank() && (
            FocusLockStore.isAuthOrLoginSdkPackage(allowedFg) ||
                FocusLockStore.isGoogleLensOrMediaPickerPackage(allowedFg) ||
                FocusLockStore.isCameraPackage(allowedFg) ||
                FocusLockStore.isPrintOrDocumentSystemPackage(allowedFg)
            )
        if (!allowedFg.isNullOrBlank() && (!FocusOverlayController.isMainActivityResumed || isAuthorizedOverlayDialog)) {
            val windowList = try {
                windows
            } catch (_: Exception) {
                null
            }
            if (windowList != null) {
                val rect = Rect()
                for (win in windowList) {
                    if (win.type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) {
                        cachedHasDisallowedFloatingWindow = true
                        return WindowScanResult(
                            hasDisallowedWindow = true,
                            offendingPackage = "floating_window_bypass",
                            hasSplitScreenDivider = true
                        )
                    }
                    val isPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        try {
                            win.isInPictureInPictureMode
                        } catch (_: Exception) {
                            false
                        }
                    } else false
                    if (isPip) {
                        win.getBoundsInScreen(rect)
                        cachedHasDisallowedFloatingWindow = true
                        return WindowScanResult(
                            hasDisallowedWindow = true,
                            offendingPackage = "pip_window",
                            floatingBounds = Rect(rect)
                        )
                    }
                }
            }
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
        val rect = Rect()

        var hasSplitDivider = false
        var appWindowCount = 0
        var detectedFloatingBounds: Rect? = null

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
            if (isPip) {
                win.getBoundsInScreen(rect)
                cachedHasDisallowedFloatingWindow = true
                return WindowScanResult(
                    hasDisallowedWindow = true,
                    offendingPackage = "pip_window",
                    floatingBounds = Rect(rect)
                )
            }

            if (winType == AccessibilityWindowInfo.TYPE_APPLICATION) {
                win.getBoundsInScreen(rect)
                val winW = rect.width().coerceAtLeast(0)
                val winH = rect.height().coerceAtLeast(0)
                if (winW > 16 && winH > 16) {
                    appWindowCount++
                    val isSubScreenFloatingBounds =
                        winW < (screenW * 0.90f).toInt() &&
                            winH < (screenH * 0.80f).toInt()
                    if (isSubScreenFloatingBounds && FocusOverlayController.isMainActivityResumed) {
                        detectedFloatingBounds = Rect(rect)
                    }
                }
            }
        }

        val hasViolation = hasSplitDivider ||
            (FocusOverlayController.isMainActivityResumed && (appWindowCount > 1 || detectedFloatingBounds != null))
        cachedHasDisallowedFloatingWindow = hasViolation
        return WindowScanResult(
            hasDisallowedWindow = hasViolation,
            offendingPackage = if (hasViolation) "floating_window_bypass" else null,
            hasSplitScreenDivider = hasSplitDivider,
            floatingBounds = detectedFloatingBounds
        )
    }

    /**
     * Collapses OEM Floating Bars, Freeform Pop-up Windows, Chat Bubbles, PiP, and Split-Screen
     * using standard global actions, background process termination, and full-screen re-anchoring.
     */
    fun dismissFloatingAndPopUpWindows(
        targetPkg: String? = null,
        hasSplitScreen: Boolean = false,
        @Suppress("UNUSED_PARAMETER") floatingBounds: Rect? = null
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFloatingCollapseElapsedMs < 180L) return
        lastFloatingCollapseElapsedMs = now

        // 1. Dismiss any Notification Shade / Control Center / Floating Quick Panel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            } catch (_: Exception) {
            }
        }

        // 2. Send BACK to close the active freeform floating window, pop-up view, or chat bubble
        if (!FocusOverlayController.hasMainActivityWindowFocus ||
            hasSplitScreen ||
            cachedHasDisallowedFloatingWindow ||
            (!targetPkg.isNullOrBlank() && targetPkg != packageName)
        ) {
            try {
                performGlobalAction(GLOBAL_ACTION_BACK)
            } catch (_: Exception) {
            }
        }

        // 3. When Focus is the active Default Home Launcher (or split-screen is active),
        // GLOBAL_ACTION_HOME forces OEM window managers (OneUI, HyperOS/MIUI, ColorOS/Realme, Vivo)
        // to collapse all floating/freeform/split-screen windows and return directly to Focus Home
        if (hasSplitScreen || PermissionHelper.isDefaultHomeLauncher(this)) {
            try {
                performGlobalAction(GLOBAL_ACTION_HOME)
            } catch (_: Exception) {
            }
        }

        // 4. Terminate the backgrounded floating app process so the floating surface is destroyed
        if (!targetPkg.isNullOrBlank() && targetPkg != packageName) {
            FocusOverlayController.killDisallowedBackgroundProcess(this, targetPkg)
        }

        // 5. Re-anchor Focus Sanctuary in full-screen bounds
        FocusOverlayController.bringFocusToFront(this, forceFullscreen = true)
    }

    /**
     * Invoked when MainActivity detects multi-window mode.
     */
    fun forceCollapseAllFloatingWindows(targetPkg: String? = null) {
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

    private fun isNotificationShadeOrQuickSettings(className: String, eventType: Int): Boolean {
        if (className.contains("volume") || className.contains("call") || className.contains("phone")) {
            return false
        }
        if (className.contains("notificationshade") ||
            className.contains("shadewindow") ||
            className.contains("quicksettings") ||
            className.contains("qspanel") ||
            className.contains("qsfragment") ||
            className.contains("controlcenter") ||
            className.contains("notificationpanel")
        ) {
            return true
        }
        return eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            className.contains("statusbar")
    }

    private fun isSystemUiFloatingOrMultiWindowSurface(className: String): Boolean {
        if (className.isBlank()) return false
        return className.contains("bubble") ||
            className.contains("pipmenu") ||
            className.contains("pipcontrol") ||
            className.contains("freeform") ||
            className.contains("multiwindow") ||
            className.contains("splitscreen") ||
            className.contains("dockedstackdivider") ||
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

        return className.contains("deviceadmin") ||
            className.contains("installedappdetails") ||
            className.contains("manageapplications") ||
            className.contains("accessibility") ||
            className.contains("datetime") ||
            className.contains("uninstaller") ||
            className.contains("appstorage") ||
            className.contains("applicationsettings") ||
            className.contains("developmentsettings")
    }
}
