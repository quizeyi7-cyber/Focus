package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val category: String,
    val isAllowed: Boolean
) {
    val isBlocked: Boolean
        get() = !isAllowed

    val isFocusVirtualApp: Boolean
        get() = packageName == LauncherPreferencesDataStore.FOCUS_HUB_VIRTUAL_PACKAGE
}

/**
 * Memory-safe, IO-decoded app icon cache with a synchronous in-memory map for instant,
 * lag-free recomposition while paging across Home screens, App Library, and Smart Search.
 */
object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(140)

    fun getCached(packageName: String): ImageBitmap? = cache.get(packageName)

    fun trim() {
        cache.evictAll()
    }

    suspend fun loadIcon(context: Context, packageName: String): ImageBitmap? {
        if (packageName == LauncherPreferencesDataStore.FOCUS_HUB_VIRTUAL_PACKAGE) return null
        cache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = drawable.toBitmap(width = 96, height = 96).asImageBitmap()
                cache.put(packageName, bitmap)
                bitmap
            } catch (_: Exception) {
                null
            }
        }
    }
}

class InstalledAppsProvider(private val context: Context) {

    /**
     * Loads all launchable apps for the Shield Allow/Block list.
     * Excludes Focus itself, Settings, other Home launchers, and phone/keyboard packages.
     */
    suspend fun loadShieldApps(
        allowedPackages: Set<String>
    ): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val ownPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>(resolved.size)

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ownPkg || !seen.add(pkg)) continue
            if (FocusLockStore.isAlwaysAllowedSystemPackage(pkg)) continue
            if (pkg == "com.android.settings") continue

            val label = try {
                info.loadLabel(pm).toString().ifBlank { pkg }
            } catch (_: Exception) {
                pkg
            }

            val category = classifyPackage(pkg, label)
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    category = category,
                    isAllowed = allowedPackages.contains(pkg)
                )
            )
        }

        result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isAllowed }
                .thenBy { it.label.lowercase() }
        )
    }

    /**
     * Loads ALL launchable apps (including Dialer/Contacts/Settings AND the built-in Focus App icon)
     * for the iOS / Realme Home Screen, Dock, App Library, and Smart Search.
     * When the user taps the "Focus" app icon on the Home Screen, it opens the Focus Control Hub
     * where Focus Mode can be configured and enabled.
     */
    suspend fun loadHomeDrawerApps(
        allowedPackages: Set<String>
    ): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val ownPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>(resolved.size + 1)

        // Built-in Focus Sanctuary App Tile (always present on Home Launcher!)
        result.add(
            InstalledAppInfo(
                packageName = LauncherPreferencesDataStore.FOCUS_HUB_VIRTUAL_PACKAGE,
                label = "Focus",
                category = "Study",
                isAllowed = true
            )
        )

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ownPkg || !seen.add(pkg)) continue
            if (pkg.lowercase().contains("launcher")) continue

            val label = try {
                info.loadLabel(pm).toString().ifBlank { pkg }
            } catch (_: Exception) {
                pkg
            }

            val category = classifyPackage(pkg, label)
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    category = category,
                    isAllowed = allowedPackages.contains(pkg) || FocusLockStore.isCallOrKeyboardPackage(pkg)
                )
            )
        }

        // Keep Focus first, then alphabetical by label
        result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isFocusVirtualApp }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun classifyPackage(pkg: String, label: String): String {
        val lower = "${pkg.lowercase()} ${label.lowercase()}"
        return when {
            listOf(
                "instagram", "tiktok", "musically", "snapchat", "facebook", "twitter",
                "reddit", "threads", "pinterest", "discord", "whatsapp", "telegram", "messenger"
            ).any { lower.contains(it) } -> "Social"

            listOf(
                "youtube", "netflix", "twitch", "hulu", "disney", "primevideo",
                "hotstar", "spotify", "vimeo", "reels", "music"
            ).any { lower.contains(it) } -> "Video"

            listOf(
                "game", "pubg", "roblox", "minecraft", "supercell", "clash",
                "genshin", "freefire", "codm", "candycrush", "ea.", "gameloft", "unity"
            ).any { lower.contains(it) } -> "Games"

            listOf(
                "chrome", "browser", "firefox", "opera", "edge", "brave"
            ).any { lower.contains(it) } -> "Browser"

            listOf(
                "docs", "sheets", "drive", "notion", "anki", "quizlet",
                "calculator", "calendar", "notes", "keep", "pdf", "reader", "classroom", "khan"
            ).any { lower.contains(it) } -> "Study"

            else -> "Apps"
        }
    }
}
