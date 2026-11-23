package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val category: String,
    val icon: Drawable?,
    val isBlocked: Boolean,
    val isWhitelistedForStudy: Boolean
)

class InstalledAppsProvider(private val context: Context) {

    suspend fun loadLaunchableApps(
        blockedPackages: Set<String>,
        whitelistedPackages: Set<String>
    ): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val ownPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>()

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

            val icon = try {
                info.loadIcon(pm)
            } catch (_: Exception) {
                null
            }

            val category = classifyPackage(pkg, label)
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    category = category,
                    icon = icon,
                    isBlocked = blockedPackages.contains(pkg),
                    isWhitelistedForStudy = whitelistedPackages.contains(pkg)
                )
            )
        }

        result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isBlocked }
                .thenBy { it.label.lowercase() }
        )
    }

    fun isCommonDistraction(packageName: String, label: String): Boolean {
        val cat = classifyPackage(packageName, label)
        return cat == "Social" || cat == "Video" || cat == "Games"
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
                "hotstar", "spotify", "vimeo", "reels"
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
