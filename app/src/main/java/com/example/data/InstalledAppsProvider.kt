package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.example.system.PermissionHelper
import com.example.system.StudyBrowserFilter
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

    val isExternalBrowser: Boolean
        get() = category == "Browser" || StudyBrowserFilter.isExternalBrowserPackage(packageName, label)

    val searchKey: String = "${label.lowercase()} ${packageName.lowercase()}"
}

/**
 * Hardware-adaptive, low-RAM-safe app icon cache:
 * - Scales LruCache capacity and icon resolution dynamically based on device RAM & ActivityManager.isLowRamDevice.
 * - Uses a bounded concurrency Semaphore(4) during background decoding so flinging a LazyColumn
 *   on 2GB/3GB/4GB devices or budget SoCs never saturates CPU cores or triggers GC pauses.
 */
object AppIconCache {

    @Volatile
    private var isConfigured = false

    @Volatile
    private var iconPixelSize = 68

    private val decodeSemaphore = Semaphore(4)

    private var cache: LruCache<String, ImageBitmap> = LruCache(140)

    private fun ensureConfigured(context: Context) {
        if (isConfigured) return
        synchronized(this) {
            if (isConfigured) return
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRam = am?.isLowRamDevice == true || (am?.memoryClass ?: 128) <= 160
            iconPixelSize = if (isLowRam) 56 else 72
            val maxEntries = if (isLowRam) 96 else 200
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

    private val deviceCachePrefs by lazy {
        context.applicationContext.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_APP_SNAPSHOT_CACHE, Context.MODE_PRIVATE)
    }

    private val credentialCachePrefs
        get() = try {
            context.applicationContext.getSharedPreferences(PREFS_APP_SNAPSHOT_CACHE, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }

    companion object {
        private const val PREFS_APP_SNAPSHOT_CACHE = "focus_shield_apps_snapshot_v1"
        private const val KEY_CACHED_APPS_LINES = "cached_apps_lines"

        // Persistent in-memory label & category cache across refreshes so PackageManager.loadLabel()
        // IPC calls only happen once per package per app process lifetime.
        private val labelAndCategoryCache = ConcurrentHashMap<String, Pair<String, String>>()

        @Volatile
        private var inMemoryAppsSnapshot: List<InstalledAppInfo> = emptyList()
    }

    /**
     * Returns an instant (<1ms) cached snapshot of installed apps from memory or SharedPreferences
     * so cold start and the Shield tab have zero blank delay while PackageManager refreshes in the background.
     */
    fun getCachedAppsSnapshot(allowedPackages: Set<String>): List<InstalledAppInfo> {
        val memory = inMemoryAppsSnapshot
        if (memory.isNotEmpty()) {
            val seenInMem = HashSet<String>(memory.size + allowedPackages.size)
            val updated = ArrayList<InstalledAppInfo>(memory.size + allowedPackages.size)
            for (item in memory) {
                seenInMem.add(item.packageName)
                val isExtBrowser = item.category == "Browser" ||
                    StudyBrowserFilter.isExternalBrowserPackage(item.packageName, item.label)
                updated.add(item.copy(isAllowed = !isExtBrowser && allowedPackages.contains(item.packageName)))
            }
            appendMissingAllowedPackages(allowedPackages, seenInMem, updated)
            return updated.sortedWith(
                compareByDescending<InstalledAppInfo> { it.isAllowed }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            )
        }

        val raw = try {
            deviceCachePrefs.getString(KEY_CACHED_APPS_LINES, null)?.takeIf { it.isNotBlank() }
                ?: credentialCachePrefs?.getString(KEY_CACHED_APPS_LINES, null)
        } catch (_: Exception) {
            null
        }

        val parsed = ArrayList<InstalledAppInfo>(64)
        val seen = HashSet<String>(64)
        if (!raw.isNullOrBlank()) {
            for (line in raw.lineSequence()) {
                val parts = line.split('\t')
                if (parts.size >= 3) {
                    val pkg = parts[0].trim()
                    val label = parts[1].trim()
                    val category = parts[2].trim()
                    if (pkg.isNotBlank() && label.isNotBlank() && seen.add(pkg)) {
                        labelAndCategoryCache.putIfAbsent(pkg, label to category)
                        val isExtBrowser = category == "Browser" ||
                            StudyBrowserFilter.isExternalBrowserPackage(pkg, label)
                        parsed.add(
                            InstalledAppInfo(
                                packageName = pkg,
                                label = label,
                                category = if (isExtBrowser) "Browser" else category,
                                isAllowed = !isExtBrowser && allowedPackages.contains(pkg)
                            )
                        )
                    }
                }
            }
        }

        appendMissingAllowedPackages(allowedPackages, seen, parsed)

        if (parsed.isNotEmpty()) {
            inMemoryAppsSnapshot = parsed
        }
        return parsed.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isAllowed }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
        )
    }

    private fun appendMissingAllowedPackages(
        allowedPackages: Set<String>,
        seen: MutableSet<String>,
        target: MutableList<InstalledAppInfo>
    ) {
        if (allowedPackages.isEmpty()) return
        val pm = context.packageManager
        val ownPkg = context.packageName
        for (allowedPkg in allowedPackages) {
            val pkg = allowedPkg.trim()
            if (pkg.isEmpty() || pkg == ownPkg || !seen.add(pkg)) continue
            if (StudyBrowserFilter.isExternalBrowserPackage(pkg)) continue
            val cachedMeta = labelAndCategoryCache[pkg]
            val resolvedLabel: String
            val resolvedCategory: String
            if (cachedMeta != null) {
                resolvedLabel = cachedMeta.first
                resolvedCategory = cachedMeta.second
            } else {
                val appLabel = try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString().trim().ifBlank { pkg }
                } catch (_: Exception) {
                    // Even if PackageManager hasn't finished mounting external/adopted storage right after boot,
                    // preserve the allowed package entry with a clean fallback name so it is never lost!
                    pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }.ifBlank { pkg }
                }
                resolvedLabel = appLabel
                resolvedCategory = classifyPackage(pkg, appLabel)
                labelAndCategoryCache[pkg] = resolvedLabel to resolvedCategory
            }
            if (!StudyBrowserFilter.isExternalBrowserPackage(pkg, resolvedLabel)) {
                target.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        label = resolvedLabel,
                        category = resolvedCategory,
                        isAllowed = true
                    )
                )
            }
        }
    }

    /**
     * Loads all launchable apps for the Shield Allow/Block list.
     * - Uses cached app labels and categories after first scan to avoid repeated PackageManager IPC.
     * - Guarantees all packages in [allowedPackages] are preserved even if PackageManager is still warming up after reboot.
     * - Persists the metadata snapshot to both Device-Protected and Credential-Protected storage.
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
        val seen = HashSet<String>(resolved.size + allowedPackages.size)
        val result = ArrayList<InstalledAppInfo>(resolved.size + allowedPackages.size)

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ownPkg || !seen.add(pkg)) continue
            if (pkg == "com.android.settings") continue
            if (FocusLockStore.isAlwaysAllowedSystemPackage(pkg) && !allowedPackages.contains(pkg)) continue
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

            val isExtBrowser = category == "Browser" ||
                StudyBrowserFilter.isExternalBrowserPackage(pkg, label)
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    category = if (isExtBrowser) "Browser" else category,
                    isAllowed = !isExtBrowser && allowedPackages.contains(pkg)
                )
            )
        }

        // Guarantee any user-allowed package not returned by queryIntentActivities during early boot is preserved
        appendMissingAllowedPackages(allowedPackages, seen, result)

        val sorted = result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isAllowed }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
        )

        val previousCount = inMemoryAppsSnapshot.size
        if (sorted.isNotEmpty() && (previousCount == 0 || sorted.size >= previousCount / 2)) {
            inMemoryAppsSnapshot = sorted
            try {
                val serialized = sorted.joinToString("\n") { app ->
                    val cleanLabel = app.label.replace('\t', ' ').replace('\n', ' ')
                    "${app.packageName}\t$cleanLabel\t${app.category}"
                }
                deviceCachePrefs.edit().putString(KEY_CACHED_APPS_LINES, serialized).apply()
                credentialCachePrefs?.edit()?.putString(KEY_CACHED_APPS_LINES, serialized)?.apply()
            } catch (_: Exception) {
            }
        }

        sorted
    }

    /**
     * Pre-warms the first screenful of icons on Dispatchers.IO so startup and scrolling
     * stay completely smooth even on 2GB/3GB RAM devices.
     */
    suspend fun prewarmIcons(apps: List<InstalledAppInfo>, limit: Int = 24) = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val safeLimit = if (am?.isLowRamDevice == true) 14 else limit
        for (app in apps.take(safeLimit)) {
            if (!app.isFocusVirtualApp && AppIconCache.getCached(app.packageName) == null) {
                AppIconCache.loadIcon(context, app.packageName)
            }
        }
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

            StudyBrowserFilter.isExternalBrowserPackage(pkg, label) || listOf(
                "chrome", "browser", "firefox", "opera", "edge", "brave", "vivaldi", "duckduckgo"
            ).any { lower.contains(it) } -> "Browser"

            listOf(
                "docs", "sheets", "drive", "notion", "anki", "quizlet",
                "calculator", "calendar", "notes", "keep", "pdf", "reader", "classroom", "khan"
            ).any { lower.contains(it) } -> "Study"

            else -> "Apps"
        }
    }
}
