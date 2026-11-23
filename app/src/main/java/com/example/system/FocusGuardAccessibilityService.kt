package com.example.system

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.FocusLockStore

/**
 * Real-time Accessibility guard that instantaneously blocks disallowed apps and protects
 * against uninstallation, clearing app data, force-stopping, revoking Device Admin,
 * disabling Accessibility, or tampering with system date/time while Focus is locked.
 */
class FocusGuardAccessibilityService : AccessibilityService() {

    private lateinit var lockStore: FocusLockStore
    private var lastInterceptTimestampMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        lockStore = FocusLockStore(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::lockStore.isInitialized) {
            lockStore = FocusLockStore(this)
        }
        if (!lockStore.isSessionActive()) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        // 1. Protect against Uninstall / Clear Data / Force Stop / Admin Deactivation / Clock Tamper
        if (isSettingsOrInstallerPackage(pkg)) {
            if (isTamperScreenDetected(pkg, event)) {
                interceptAction(
                    title = "Strict Protection Active",
                    subtitle = "Uninstall, Clear Data, Force Stop, and system overrides are locked during Focus."
                )
            }
            return
        }

        // 2. Block Disallowed Apps instantly
        if (lockStore.shouldBlockPackage(pkg, packageName)) {
            lockStore.incrementBlockedAppAttempts()
            interceptAction(
                title = "App Locked During Focus",
                subtitle = "Stay on track with your study goal. You cannot open disallowed apps until the session ends."
            )
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    private fun interceptAction(title: String, subtitle: String) {
        val now = System.currentTimeMillis()
        if (now - lastInterceptTimestampMs < 650L) return
        lastInterceptTimestampMs = now

        performGlobalAction(GLOBAL_ACTION_BACK)
        performGlobalAction(GLOBAL_ACTION_HOME)

        FocusOverlayController.showBlockedShield(
            context = this,
            title = title,
            subtitle = subtitle
        )
        FocusOverlayController.bringFocusToFront(this)
    }

    private fun isSettingsOrInstallerPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower == "com.android.settings" ||
            lower.contains("packageinstaller") ||
            lower.contains("securitycenter") ||
            lower.contains("safecenter") ||
            lower.contains("permissioncontroller") ||
            lower == "com.samsung.android.lool"
    }

    private fun isTamperScreenDetected(pkg: String, event: AccessibilityEvent): Boolean {
        val className = event.className?.toString()?.lowercase() ?: ""

        // Package installer uninstall dialogs
        if (pkg.lowercase().contains("packageinstaller")) {
            val allText = collectVisibleText(rootInActiveWindow)
            if (allText.contains("focus") || allText.contains("com.quizeyi.focus") || allText.contains("uninstall")) {
                return true
            }
        }

        // Device admin deactivation, app info, accessibility settings, date & time settings
        if (className.contains("deviceadminadd") ||
            className.contains("installedappdetails") ||
            className.contains("accessibility") ||
            className.contains("datetime")
        ) {
            val allText = collectVisibleText(rootInActiveWindow)
            if (allText.contains("focus") ||
                allText.contains("com.quizeyi.focus") ||
                allText.contains("deactivate") ||
                allText.contains("clear storage") ||
                allText.contains("clear data") ||
                allText.contains("force stop") ||
                allText.contains("uninstall") ||
                allText.contains("date") && allText.contains("time")
            ) {
                return true
            }
        }

        val rootText = collectVisibleText(rootInActiveWindow)
        val mentionsApp = rootText.contains("focus") || rootText.contains("com.quizeyi.focus")
        val mentionsDangerousAction = rootText.contains("uninstall") ||
            rootText.contains("clear data") ||
            rootText.contains("clear storage") ||
            rootText.contains("force stop") ||
            rootText.contains("deactivate this device admin") ||
            rootText.contains("deactivate") && rootText.contains("admin") ||
            rootText.contains("use focus") && rootText.contains("accessibility")

        return mentionsApp && mentionsDangerousAction
    }

    private fun collectVisibleText(root: AccessibilityNodeInfo?, maxNodes: Int = 60): String {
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
