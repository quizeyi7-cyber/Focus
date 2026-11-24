package com.example.system

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import com.example.data.FocusLockStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class DpcActionResult(
    val success: Boolean,
    val message: String
)

/**
 * 100% Offline Device Owner (DPC — Device Policy Controller) & Shizuku 1-Tap Manager:
 *
 * - Provides OS-level app suspension (`DevicePolicyManager.setPackagesSuspended`), uninstall block
 *   (`setUninstallBlocked`), and anti-tamper user restrictions (`DISALLOW_APPS_CONTROL`,
 *   `DISALLOW_UNINSTALL_APPS`) during active Focus sessions.
 * - Supports 1-Tap Device Owner activation directly on the phone via Shizuku (`dpm set-device-owner`)
 *   without a PC or factory reset.
 * - Supports instant 1-Tap Device Owner removal (`clearDeviceOwnerApp` + `removeActiveAdmin`) whenever
 *   Focus mode is OFF so the user is never stuck and can uninstall or update freely.
 */
object FocusDpcController {

    const val SHIZUKU_PACKAGE_NAME = "moe.shizuku.privileged.api"
    const val SHIZUKU_REQUEST_CODE = 4910

    fun getAdminComponent(context: Context): ComponentName {
        return ComponentName(context, FocusDeviceAdminReceiver::class.java)
    }

    fun getActivateCommand(context: Context): String {
        val component = "${context.packageName}/${FocusDeviceAdminReceiver::class.java.name}"
        return "dpm set-device-owner $component"
    }

    fun getAdbActivateCommand(context: Context): String {
        return "adb shell ${getActivateCommand(context)}"
    }

    fun isDeviceOwner(context: Context): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                ?: return false
            dpm.isDeviceOwnerApp(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE_NAME,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE_NAME, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isShizukuRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun isShizukuPermissionGranted(): Boolean {
        return try {
            if (!isShizukuRunning()) return false
            if (Shizuku.isPreV11()) return false
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun requestShizukuPermission(onResult: (Boolean) -> Unit): Boolean {
        return try {
            if (!isShizukuRunning()) {
                onResult(false)
                return false
            }
            if (isShizukuPermissionGranted()) {
                onResult(true)
                return true
            }
            val listener = object : Shizuku.OnRequestPermissionResultListener {
                override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                    if (requestCode == SHIZUKU_REQUEST_CODE) {
                        try {
                            Shizuku.removeRequestPermissionResultListener(this)
                        } catch (_: Throwable) {
                        }
                        onResult(grantResult == PackageManager.PERMISSION_GRANTED)
                    }
                }
            }
            Shizuku.addRequestPermissionResultListener(listener)
            Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            true
        } catch (_: Throwable) {
            onResult(false)
            false
        }
    }

    /**
     * Executes `dpm set-device-owner com.quizeyi.focus/com.example.system.FocusDeviceAdminReceiver`
     * via Shizuku's privileged ADB shell binder without needing a computer or factory reset.
     */
    suspend fun activateDeviceOwnerViaShizuku(context: Context): DpcActionResult = withContext(Dispatchers.IO) {
        if (isDeviceOwner(context)) {
            return@withContext DpcActionResult(
                success = true,
                message = "Device Owner (DPC) is already active!"
            )
        }
        if (!isShizukuRunning()) {
            return@withContext DpcActionResult(
                success = false,
                message = "Shizuku service is not running. Open the Shizuku app and start Wireless Debugging first."
            )
        }
        if (!isShizukuPermissionGranted()) {
            return@withContext DpcActionResult(
                success = false,
                message = "Please grant Shizuku permission to Focus when prompted, then tap Activate again."
            )
        }

        val component = "${context.packageName}/${FocusDeviceAdminReceiver::class.java.name}"
        val cmd = arrayOf("dpm", "set-device-owner", component)

        return@withContext try {
            val newProcessMethod = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply {
                isAccessible = true
            }
            val process = newProcessMethod.invoke(null, cmd, null, null) as Process
            val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = process.waitFor()
            val combinedOutput = listOf(stdout, stderr).filter { it.isNotBlank() }.joinToString("\n")

            if (isDeviceOwner(context) || exitCode == 0 && combinedOutput.contains("Success", ignoreCase = true)) {
                DpcActionResult(
                    success = true,
                    message = "Device Owner (DPC) activated via Shizuku! System-level app suspension is now ready."
                )
            } else if (combinedOutput.contains("account", ignoreCase = true) ||
                combinedOutput.contains("Not allowed to set the device owner", ignoreCase = true)
            ) {
                DpcActionResult(
                    success = false,
                    message = "Android Account Guard: Temporarily sign out of Google/OEM accounts in Android Settings → Accounts, tap Activate via Shizuku, then sign right back into your accounts."
                )
            } else {
                DpcActionResult(
                    success = false,
                    message = if (combinedOutput.isNotBlank()) {
                        "Shizuku output: $combinedOutput"
                    } else {
                        "Activation returned exit code $exitCode. Make sure accounts are temporarily removed during the 5-second activation."
                    }
                )
            }
        } catch (t: Throwable) {
            DpcActionResult(
                success = false,
                message = "Shizuku execution error: ${t.localizedMessage ?: "Unable to invoke dpm set-device-owner"}"
            )
        }
    }

    /**
     * Enforces OS-level Device Owner (DPC) lock when a Focus session is active:
     * 1. Suspends all disallowed launchable apps at the Android system level (`setPackagesSuspended(..., true)`).
     * 2. Blocks uninstallation of Focus (`setUninstallBlocked(..., true)`).
     * 3. Adds user restrictions (`DISALLOW_UNINSTALL_APPS`, `DISALLOW_APPS_CONTROL`) so disallowed apps
     *    cannot be force-stopped or modified while Focus is active.
     */
    fun enforceActiveFocusDpcPolicies(context: Context) {
        if (!isDeviceOwner(context)) return
        val store = FocusLockStore(context)
        if (!store.isSessionActive()) return

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return
        val admin = getAdminComponent(context)

        try {
            // 1. Protect Focus from uninstallation at OS level during active session
            dpm.setUninstallBlocked(admin, context.packageName, true)
        } catch (_: Exception) {
        }

        try {
            // 2. Lock app control (Force Stop / Clear Data / Uninstall) at OS level during active session
            dpm.addUserRestriction(admin, UserManager.DISALLOW_UNINSTALL_APPS)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_APPS_CONTROL)
        } catch (_: Exception) {
        }

        // 3. Suspend all disallowed user-launchable packages at OS level (while keeping Allowed apps,
        //    Phone/Dialer, Keyboards, SystemUI, Shizuku, and Settings safe)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val allowedPackages = store.getAllowedPackages()
                val mainIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val resolved = context.packageManager.queryIntentActivities(mainIntent, 0)
                val toSuspend = HashSet<String>()
                val toUnsuspend = HashSet<String>()

                for (info in resolved) {
                    val pkg = info.activityInfo?.packageName ?: continue
                    if (pkg == context.packageName) continue
                    if (shouldNeverSuspendAtOsLevel(context, pkg)) {
                        toUnsuspend.add(pkg)
                        continue
                    }
                    if (allowedPackages.contains(pkg)) {
                        toUnsuspend.add(pkg)
                    } else {
                        toSuspend.add(pkg)
                    }
                }

                // Also ensure any previously suspended app that is now allowed gets unsuspended
                val previouslySuspended = store.getDpcSuspendedPackages()
                for (prevPkg in previouslySuspended) {
                    if (allowedPackages.contains(prevPkg) || shouldNeverSuspendAtOsLevel(context, prevPkg)) {
                        toUnsuspend.add(prevPkg)
                    }
                }

                if (toUnsuspend.isNotEmpty()) {
                    dpm.setPackagesSuspended(admin, toUnsuspend.toTypedArray(), false)
                }
                if (toSuspend.isNotEmpty()) {
                    dpm.setPackagesSuspended(admin, toSuspend.toTypedArray(), true)
                }

                val updatedSuspended = (previouslySuspended + toSuspend) - toUnsuspend
                store.setDpcSuspendedPackages(updatedSuspended)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Releases all OS-level Device Owner (DPC) restrictions and unsuspends every app immediately
     * when a Focus session ends (naturally, via Emergency Unlock, or before removing Device Owner).
     */
    fun releaseFocusDpcPolicies(context: Context, forceFullSweep: Boolean = false) {
        val store = FocusLockStore(context)
        val tracked = store.getDpcSuspendedPackages()
        if (!forceFullSweep && tracked.isEmpty() && !isDeviceOwner(context)) {
            return
        }

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return
        val admin = getAdminComponent(context)
        val isOwner = try {
            dpm.isDeviceOwnerApp(context.packageName)
        } catch (_: Exception) {
            false
        }

        if (isOwner && (forceFullSweep || tracked.isNotEmpty())) {
            // 1. Unsuspend tracked packages (or all launchable packages on full sweep)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    val allToUnsuspend = if (forceFullSweep) {
                        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_LAUNCHER)
                        }
                        val allLaunchable = context.packageManager
                            .queryIntentActivities(mainIntent, 0)
                            .mapNotNull { it.activityInfo?.packageName }
                            .filter { it != context.packageName }
                        (tracked + allLaunchable).distinct().toTypedArray()
                    } else {
                        tracked.toTypedArray()
                    }
                    if (allToUnsuspend.isNotEmpty()) {
                        dpm.setPackagesSuspended(admin, allToUnsuspend, false)
                    }
                } catch (_: Exception) {
                }
            }

            // 2. Clear user restrictions
            try {
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_UNINSTALL_APPS)
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_APPS_CONTROL)
            } catch (_: Exception) {
            }

            // 3. Unblock uninstall of Focus when no session is active
            try {
                dpm.setUninstallBlocked(admin, context.packageName, false)
            } catch (_: Exception) {
            }
        }

        store.clearDpcSuspendedPackages()
    }

    /**
     * 1-Tap Complete Removal of Device Owner (DPC) & Device Admin when Focus mode is OFF:
     * Unsuspends all apps, clears all user restrictions, clears Device Owner status, and optionally
     * removes active admin so the user can update or uninstall Focus with zero friction.
     */
    fun removeDeviceOwnerAndAdmin(context: Context, alsoRemoveDeviceAdmin: Boolean = false): DpcActionResult {
        val store = FocusLockStore(context)
        if (store.isSessionActive()) {
            return DpcActionResult(
                success = false,
                message = "Cannot remove Device Owner while a Focus session is active."
            )
        }

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return DpcActionResult(false, "DevicePolicyManager unavailable.")
        val admin = getAdminComponent(context)

        // First guarantee all apps are unsuspended and restrictions cleared
        releaseFocusDpcPolicies(context, forceFullSweep = true)

        return try {
            if (dpm.isDeviceOwnerApp(context.packageName)) {
                @Suppress("DEPRECATION")
                dpm.clearDeviceOwnerApp(context.packageName)
            }
            if (alsoRemoveDeviceAdmin && dpm.isAdminActive(admin)) {
                dpm.removeActiveAdmin(admin)
            }
            DpcActionResult(
                success = true,
                message = if (alsoRemoveDeviceAdmin) {
                    "Device Owner (DPC) and Device Admin removed. All apps are unsuspended and Focus can now be uninstalled or updated freely."
                } else {
                    "Device Owner (DPC) removed and all apps unsuspended. Standard Device Admin remains active."
                }
            )
        } catch (e: Exception) {
            DpcActionResult(
                success = false,
                message = "Could not remove Device Owner: ${e.localizedMessage ?: "Unknown error"}"
            )
        }
    }

    /**
     * Never suspend critical system packages, phone/dialer, keyboards, external home launchers,
     * Settings, or Shizuku at the OS PackageManager level (Accessibility & Monitor Guard still
     * auto-close Settings and external launchers during active Focus sessions).
     */
    private fun shouldNeverSuspendAtOsLevel(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName) return true
        if (pkg == SHIZUKU_PACKAGE_NAME) return true
        if (pkg == "com.android.settings" || pkg == "com.android.systemui") return true
        if (FocusLockStore.isCallOrKeyboardPackage(pkg)) return true
        if (FocusLockStore.isCoreSystemUiOrEssential(pkg)) return true
        if (PermissionHelper.isExternalHomeLauncher(context, pkg)) return true
        return false
    }
}
