package com.example.system

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.FocusLockStore

/**
 * Maximum-strictness, call-safe, low-overhead real-time Accessibility Guard:
 * 1) NEVER blocks incoming or ongoing phone calls (multi-OEM dialer/InCallUI + AudioManager call check)
 * 2) Blocks Recents / Overview / Split-Screen / Close-App attempts during active Focus
 * 3) Automatically dismisses Notification Shade / Quick Settings pull-downs during Focus (unless on a call)
 * 4) Strictly blocks Android Settings, App Info, Force Stop, Clear Data/Storage, Uninstall,
 *    Device Admin deactivation, Accessibility toggling, Battery restriction, and Date/Time tampering
 * 5) Instantly blocks disallowed apps & enforces Lock-Inside-Focus-App with zero lag
 */
class FocusGuardAccessibilityService : AccessibilityService() {

    private lateinit var lockStore: FocusLockStore
    private var lastInterceptTimestampMs = 0L
    private var lastShadeDismissMs = 0L
    private var lastServicePingMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        lockStore = FocusLockStore(this)
        if (lockStore.isSessionActive()) {
            FocusMonitorService.start(applicationContext)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::lockStore.isInitialized) {
            lockStore = FocusLockStore(this)
        }
        if (!lockStore.isSessionActive()) return

        // Fast-path event type filtering to keep Accessibility overhead near zero
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        // Keep background foreground service alive continuously
        val now = System.currentTimeMillis()
        if (now - lastServicePingMs > 18_000L) {
            lastServicePingMs = now
            FocusMonitorService.start(applicationContext)
        }

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        // 1. CALL-SAFE GUARANTEE: Never interfere with active/ringing phone calls, dialers, or keyboards
        if (FocusLockStore.isCallOrKeyboardPackage(pkg) || PermissionHelper.isPhoneCallActiveOrRinging(this)) {
            return
        }

        val className = event.className?.toString()?.lowercase() ?: ""

        // 2. Block Recents / Overview / Split-Screen / Close-App attempts
        if (isRecentsOrTaskSwitcher(pkg, className)) {
            interceptAction(
                title = "Focus Cannot Be Closed",
                subtitle = "Recents, split-screen, and closing Focus are locked until your session ends.",
                goHomeFirst = false
            )
            return
        }

        // 3. Block Notification Shade & Quick Settings pull-down (when not in a phone call)
        if (pkg == "com.android.systemui" && isNotificationShadeOrQuickSettings(className)) {
            dismissNotificationShadeSafe()
            return
        }

        // Ignore noisy content changes for non-settings packages
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && !isSettingsOrInstallerPackage(pkg)) {
            return
        }

        // 4. Strictly block Settings, Force Stop, Clear Data, Uninstall, Admin & Accessibility tampering
        if (isSettingsOrInstallerPackage(pkg)) {
            if (lockStore.lockInsideFocusApp || isTamperScreenDetected(pkg, className)) {
                interceptAction(
                    title = "Strict Protection Active",
                    subtitle = "Settings, Force Stop, Clear Data, and Uninstall are locked during Focus.",
                    goHomeFirst = true
                )
            }
            return
        }

        // 5. If "Lock Inside Focus App" is enabled, prevent leaving Focus for any non-whitelisted app
        if (lockStore.lockInsideFocusApp) {
            val isExplicitlyWhitelisted = lockStore.getWhitelistedPackages().contains(pkg)
            if (!isExplicitlyWhitelisted && pkg != "com.android.systemui") {
                lockStore.incrementBlockedAppAttempts()
                interceptAction(
                    title = "Focus Lock Active",
                    subtitle = "Stay locked in until your study timer finishes or another person unlocks it.",
                    goHomeFirst = false
                )
                return
            }
        }

        // 6. Block disallowed apps instantly
        if (lockStore.shouldBlockPackage(pkg, packageName)) {
            lockStore.incrementBlockedAppAttempts()
            interceptAction(
                title = "App Locked During Focus",
                subtitle = "Stay on track with your study goal. Blocked apps unlock when Focus completes.",
                goHomeFirst = true
            )
        }
    }

    override fun onInterrupt() {
        // Keep guard active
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

    private fun interceptAction(title: String, subtitle: String, goHomeFirst: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastInterceptTimestampMs < 420L) return
        lastInterceptTimestampMs = now

        performGlobalAction(GLOBAL_ACTION_BACK)
        if (goHomeFirst) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

        FocusOverlayController.showBlockedShield(
            context = this,
            title = title,
            subtitle = subtitle,
            autoHideMs = 2300L
        )
        FocusOverlayController.bringFocusToFront(this)
    }

    private fun isNotificationShadeOrQuickSettings(className: String): Boolean {
        // Allow volume bar, power/emergency dialog, and incoming call heads-up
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

    private fun collectVisibleText(root: AccessibilityNodeInfo?, maxNodes: Int = 55): String {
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
