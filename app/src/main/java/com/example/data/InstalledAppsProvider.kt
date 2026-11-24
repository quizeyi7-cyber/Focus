package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.example.system.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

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
 * Hardware-adaptive, low-RAM-safe app icon cache:
 * - Scales LruCache capacity and icon resolution dynamically based on device RAM & ActivityManager.isLowRamDevice.
 * - Uses a bounded concurrency Semaphore(2) during background decoding so flinging a LazyColumn
 *   on 2GB/3GB/4GB devices or budget SoCs never saturates CPU cores or triggers GC pauses.
 */
object AppIconCache {

    @Volatile
    private var isConfigured = false

    @Volatile
    private var iconPixelSize = 68

    private val decodeSemaphore = Semaphore(2)

    private var cache: LruCache<String, ImageBitmap> = LruCache(96)

    private fun ensureConfigured(context: Context) {
        if (isConfigured) return
        synchronized(this) {
            if (isConfigured) return
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRam = am?.isLowRamDevice == true || (am?.memoryClass ?: 128) <= 160
            iconPixelSize = if (isLowRam) 56 else 72
            val maxEntries = if (isLowRam) 72 else 140
            cache = LruCache(maxEntries)
            isConfigured = true
        }
    }

    fun getCached(packageName: String): ImageBitmap? = cache.get(packageName)

    fun trim() {
        cache.evictAll()
    }

    fun trimHalf() {
        cache.trimToSize((cache.maxSize() / 2).coerceAtLeast(16))
    }

    suspend fun loadIcon(context: Context, packageName: String): ImageBitmap? {
        if (packageName == LauncherPreferencesDataStore.FOCUS_HUB_VIRTUAL_PACKAGE) return null
        ensureConfigured(context)
        cache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(packageName)?.let { return@withContext it }
            decodeSemaphore.withPermit {
                cache.get(packageName)?.let { return@withPermit it }
                try {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    val px = iconPixelSize
                    val bitmap = drawable.toBitmap(
                        width = px,
                        height = px,
                        config = Bitmap.Config.ARGB_8888
                    ).asImageBitmap()
                    cache.put(packageName, bitmap)
                    bitmap
                } catch (_: Throwable) {
                    null
                }
            }
        }
    }
}

class InstalledAppsProvider(private val context: Context) {

    companion object {
        // Persistent in-memory label & category cache across refreshes so PackageManager.loadLabel()
        // IPC calls only happen once per package per app process lifetime.
        private val labelAndCategoryCache = ConcurrentHashMap<String, Pair<String, String>>()
    }

    /**
     * Loads all launchable apps for the Shield Allow/Block list.
     * - Uses cached app labels and categories after first scan to avoid repeated PackageManager IPC.
     * - Uses PackageManager flags `0` instead of `MATCH_ALL` so disabled/unexported ghost components
     *   don't slow down budget devices.
     */
    suspend fun loadShieldApps(
        allowedPackages: Set<String>
    ): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val ownPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = try {
            pm.queryIntentActivities(launcherIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }

        val homeLaunchers = PermissionHelper.getInstalledHomeLauncherPackages(context)
        val seen = HashSet<String>(resolved.size)
        val result = ArrayList<InstalledAppInfo>(resolved.size)

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ownPkg || !seen.add(pkg)) continue
            if (pkg == "com.android.settings") continue
            if (FocusLockStore.isAlwaysAllowedSystemPackage(pkg)) continue
            if (homeLaunchers.contains(pkg) || PermissionHelper.isExternalHomeLauncher(context, pkg)) continue

            val cachedMeta = labelAndCategoryCache[pkg]
            val label: String
            val category: String
            if (cachedMeta != null) {
                label = cachedMeta.first
                category = cachedMeta.second
            } else {
                label = try {
                    info.loadLabel(pm).toString().trim().ifBlank { pkg }
                } catch (_: Exception) {
                    pkg
                }
                category = classifyPackage(pkg, label)
                labelAndCategoryCache[pkg] = label to category
            }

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
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
        )
    }

    /**
     * Pre-warms only the first screenful of icons on Dispatchers.IO so startup and scrolling
     * stay completely smooth even on 2GB/3GB RAM devices.
     */
    suspend fun prewarmIcons(apps: List<InstalledAppInfo>, limit: Int = 20) = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val safeLimit = if (am?.isLowRamDevice == true) 12 else limit
        for (app in apps.take(safeLimit)) {
            if (!app.isFocusVirtualApp && AppIconCache.getCached(app.packageName) == null) {
                AppIconCache.loadIcon(context, app.packageName)
            }
        }
    }

    suspend fun loadHomeDrawerApps(
        allowedPackages: Set<String>
    ): List<InstalledAppInfo> = loadShieldApps(allowedPackages)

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
