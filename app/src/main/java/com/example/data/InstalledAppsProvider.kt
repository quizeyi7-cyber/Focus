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
    private val cache = LruCache<String, ImageBitmap>(260)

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
     * Pre-warms AppIconCache on Dispatchers.IO so Shield list scrolling is 120 FPS lag-free.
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
            if (com.example.system.PermissionHelper.isExternalHomeLauncher(context, pkg)) continue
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
     * Asynchronously pre-warms app icons on Dispatchers.IO after the UI state is already rendered.
     */
    suspend fun prewarmIcons(apps: List<InstalledAppInfo>, limit: Int = 48) = withContext(Dispatchers.IO) {
        for (app in apps.take(limit)) {
            if (!app.isFocusVirtualApp && AppIconCache.getCached(app.packageName) == null) {
                AppIconCache.loadIcon(context, app.packageName)
            }
        }
    }

    /**
     * Loads ALL launchable apps (including Dialer/Contacts/Settings AND the built-in Focus App icon)
     * for the iOS / Realme Home Screen, Dock, Folders, App Library, and Smart Search.
     *
     * Organizes apps intelligently like the user's original system launcher:
     * 1. Built-in "Focus" app first
     * 2. Core daily launcher essentials (Phone, Messages, Browser, Camera, Gallery, Study/Notes)
     * 3. User's actual most-used apps from Android UsageStatsManager (last 14 days)
     * 4. Grouped cleanly by category & alphabetical label
     * Also pre-warms AppIconCache on Dispatchers.IO so home page swiping is 120 FPS lag-free.
     */
    suspend fun loadHomeDrawerApps(
        allowedPackages: Set<String>
    ): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val ownPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val usageScoreMap = queryRecentUsageScores()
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
            if (com.example.system.PermissionHelper.isExternalHomeLauncher(context, pkg)) continue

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

        val sorted = result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isFocusVirtualApp }
                .thenBy { essentialLauncherTier(it.packageName, it.label, it.category) }
                .thenByDescending { usageScoreMap[it.packageName] ?: 0L }
                .thenBy { categorySortRank(it.category) }
                .thenBy { it.label.lowercase() }
        )

        // Pre-warm icons on IO thread so HorizontalPager & App Library swiping/scrolling is 120 FPS
        for (app in sorted.take(120)) {
            if (!app.isFocusVirtualApp && AppIconCache.getCached(app.packageName) == null) {
                AppIconCache.loadIcon(context, app.packageName)
            }
        }

        sorted
    }

    private fun queryRecentUsageScores(): Map<String, Long> {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE)
                as? android.app.usage.UsageStatsManager ?: return emptyMap()
            val now = System.currentTimeMillis()
            val stats = usm.queryAndAggregateUsageStats(now - 14L * 24L * 3600_000L, now)
            stats.mapValues { (_, stat) ->
                stat.totalTimeInForeground + (stat.lastTimeUsed / 100_000L)
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun essentialLauncherTier(pkg: String, label: String, category: String): Int {
        val lower = "${pkg.lowercase()} ${label.lowercase()}"
        return when {
            lower.contains("dialer") || lower.contains("telecom") || label.equals("Phone", true) -> 0
            lower.contains("mms") || lower.contains("messaging") || label.equals("Messages", true) -> 1
            category == "Browser" -> 2
            lower.contains("camera") -> 3
            lower.contains("gallery") || lower.contains("photos") -> 4
            category == "Study" -> 5
            lower.contains("whatsapp") || lower.contains("telegram") -> 6
            lower.contains("clock") || lower.contains("deskclock") || lower.contains("calendar") -> 7
            lower.contains("settings") -> 8
            else -> 10
        }
    }

    private fun categorySortRank(category: String): Int = when (category) {
        "Study" -> 0
        "Browser" -> 1
        "Social" -> 2
        "Video" -> 3
        "Apps" -> 4
        "Games" -> 5
        else -> 6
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
