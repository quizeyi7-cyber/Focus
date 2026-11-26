package com.example.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.SharedPreferences
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.FocusLockStore

/**
 * Battery-optimized, glitch-free, call-safe, maximum-strictness Accessibility Guard:
 *
 * ZERO-IDLE DESIGN:
 * - When Focus mode is NOT active, dynamically clears Accessibility eventTypes to 0 via
 *   setServiceInfo() so Android dispatches ZERO events and Focus consumes ZERO background CPU/battery.
 * - The instant a Focus session starts, restores real-time window-state & anti-tamper monitoring.
 *
 * ALLOW-ONLY & AUTO-CLOSE PROTECTION:
 * - Always allows incoming/ongoing phone calls, dialers, emergency screens, keyboards, Focus,
 *   and apps explicitly enabled (Allowed) by the user in Shield.
 * - Instantly dismisses & auto-closes any disallowed app, competing launcher, Recents,
 *   Notification Shade, Settings, Force Stop, Clear Data, Uninstall, Device Admin & Accessibility tampering
 *   via the unified glitch-free FocusOverlayController coordinator.
 */
class FocusGuardAccessibilityService : AccessibilityService() {

    private lateinit var lockStore: FocusLockStore

    @Volatile
    private var sessionActiveCached: Boolean = false

    private var lastShadeDismissMs = 0L
    private var lastServicePingMs = 0L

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
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                info.notificationTimeout = 100L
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

        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastServicePingMs > 45_000L) {
            lastServicePingMs = now
            FocusMonitorService.start(applicationContext)
        }

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        // 1. CALL-SAFE GUARANTEE: Never interfere with active/ringing calls, dialers, or keyboards
        if (FocusLockStore.isCallOrKeyboardPackage(pkg) || PermissionHelper.isPhoneCallActiveOrRinging(this)) {
            return
        }

        val className = event.className?.toString()?.lowercase() ?: ""

        // 2. Block Recents / Overview / Split-Screen / Close-App attempts cleanly in 1 smooth step
        if (isRecentsOrTaskSwitcher(pkg, className)) {
            FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = null,
                title = "Focus Cannot Be Closed",
                subtitle = "Recents, split-screen, and closing Focus stay locked until your timer finishes.",
                autoHideMs = 1400L,
                performHomeAction = { performGlobalAction(GLOBAL_ACTION_HOME) },
                performBackAction = { performGlobalAction(GLOBAL_ACTION_BACK) }
            )
            return
        }

        // 3. Block Notification Shade & Quick Settings pull-down (when not on a call)
        if (pkg == "com.android.systemui" && isNotificationShadeOrQuickSettings(className)) {
            dismissNotificationShadeSafe()
            return
        }

        val isExternalLauncher = PermissionHelper.isExternalHomeLauncher(this, pkg)

        // Ignore noisy content changes outside Settings/PackageInstaller/ExternalLauncher
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            !isSettingsOrInstallerPackage(pkg) &&
            !isExternalLauncher
        ) {
            return
        }

        // 4. Strictly block & auto-close Settings, Force Stop, Clear Data, Uninstall, Admin & Accessibility tampering
        if (isSettingsOrInstallerPackage(pkg)) {
            if (lockStore.lockInsideFocusApp || isTamperScreenDetected(pkg, className)) {
                FocusOverlayController.interceptDisallowedApp(
                    context = this,
                    blockedPackage = pkg,
                    title = "Strict Protection Active",
                    subtitle = "Settings, Force Stop, Clear Data, and Uninstall are locked during Focus.",
                    autoHideMs = 1500L,
                    performHomeAction = { performGlobalAction(GLOBAL_ACTION_HOME) },
                    performBackAction = { performGlobalAction(GLOBAL_ACTION_BACK) }
                )
            }
            return
        }

        // 5. Block external Home Launchers immediately during Focus Mode so disallowed apps can never be opened
        if (isExternalLauncher) {
            FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = pkg,
                title = "Focus Mode Active",
                subtitle = "Home screen is locked during Focus. Open your allowed study apps directly from Focus.",
                autoHideMs = 1350L,
                performHomeAction = { performGlobalAction(GLOBAL_ACTION_HOME) },
                performBackAction = { performGlobalAction(GLOBAL_ACTION_BACK) }
            )
            return
        }

        // 6. Explicitly allowed apps (manually enabled by user in Shield) are ALWAYS allowed
        if (lockStore.isPackageAllowed(pkg)) {
            return
        }

        // 7. Auto-close every non-allowed app smoothly with zero screen-return glitch
        if (pkg != "com.android.systemui" && lockStore.shouldBlockPackage(pkg, packageName)) {
            val intercepted = FocusOverlayController.interceptDisallowedApp(
                context = this,
                blockedPackage = pkg,
                title = "App Auto-Closed",
                subtitle = "Only manually allowed study apps can open until your Focus session ends.",
                autoHideMs = 1450L,
                performHomeAction = { performGlobalAction(GLOBAL_ACTION_HOME) },
                performBackAction = { performGlobalAction(GLOBAL_ACTION_BACK) }
            )
            if (intercepted) {
                lockStore.incrementBlockedAppAttempts()
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    private fun dismissNotificationShadeSafe() {
        val now = System.currentTimeMillis()
        if (now - lastShadeDismissMs < 450L) return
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

    private fun isRecentsOrTaskSwitcher(pkg: String, className: String): Boolean {
        val lowerPkg = pkg.lowercase()
        if (className.contains("recents") ||
            className.contains("overview") ||
            className.contains("taskstack") ||
            className.contains("splitscreen") ||
            className.contains("multitask")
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
