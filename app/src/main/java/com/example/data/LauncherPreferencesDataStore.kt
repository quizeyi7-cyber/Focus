package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "focus_ios_launcher_prefs"
)

enum class LauncherWallpaperStyle(
    val id: String,
    val title: String,
    val subtitle: String
) {
    IOS_CUPERTINO("ios_cupertino", "Supernova Cosmos", "Deep indigo & dynamic supernova nebula"),
    REALME_UI_6("realme_ui_6", "Nova Cyber Cyan", "Electric cyan & obsidian night"),
    AURORA_MESH("aurora_mesh", "Ultraviolet Horizon", "Warm violet & magenta mesh"),
    EMERALD_SILK("emerald_silk", "Emerald Nebula", "Bioluminescent mint & slate"),
    FROSTED_PEARL("frosted_pearl", "Daylight Material", "Clean Material You daylight surface");

    companion object {
        fun fromId(id: String?): LauncherWallpaperStyle =
            entries.firstOrNull { it.id == id } ?: IOS_CUPERTINO
    }
}

enum class LauncherIconPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val cornerPercent: Int
) {
    IOS_SQUIRCLE("ios_squircle", "Nova Squircle", "Supernova adaptive 28% squircle", 28),
    REALME_ROUND("realme_round", "Adaptive Circle", "Pure Pixel / Supernova 50% circle", 50),
    FROSTED_GLASS("frosted_glass", "Frosted Badge", "Translucent glass container", 30),
    MINIMAL_MONO("minimal_mono", "Monochrome", "Minimalist monochrome adaptive icons", 32);

    companion object {
        fun fromId(id: String?): LauncherIconPack =
            entries.firstOrNull { it.id == id } ?: IOS_SQUIRCLE
    }
}

enum class LauncherIconSize(
    val id: String,
    val title: String,
    val sizeDp: Int
) {
    COMPACT("compact", "Compact", 52),
    STANDARD("standard", "Standard", 58),
    LARGE("large", "Large", 64);

    companion object {
        fun fromId(id: String?): LauncherIconSize =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class LauncherWidgetSize(
    val id: String,
    val title: String
) {
    COMPACT("compact", "Compact"),
    EXPANDED("expanded", "Expanded");

    companion object {
        fun fromId(id: String?): LauncherWidgetSize =
            entries.firstOrNull { it.id == id } ?: EXPANDED
    }
}

enum class BuiltInWidgetType(
    val id: String,
    val title: String
) {
    CLOCK("clock", "Clock"),
    WEATHER("weather", "Weather"),
    CALENDAR("calendar", "Calendar"),
    BATTERY("battery", "Battery"),
    SCREEN_TIME("screen_time", "Screen Time"),
    MUSIC("music", "Music Player")
}

enum class SupernovaDrawerStyle(
    val id: String,
    val title: String
) {
    GRID("grid", "Vertical Grid"),
    LIST("list", "A-Z List"),
    PAGES("pages", "Horizontal Pages");

    companion object {
        fun fromId(id: String?): SupernovaDrawerStyle =
            entries.firstOrNull { it.id == id } ?: GRID
    }
}

enum class SupernovaDrawerSort(
    val id: String,
    val title: String
) {
    SMART("smart", "Smart Usage"),
    AZ("az", "A-Z"),
    ZA("za", "Z-A"),
    FOCUS_FIRST("focus_first", "Focus Allowed");

    companion object {
        fun fromId(id: String?): SupernovaDrawerSort =
            entries.firstOrNull { it.id == id } ?: SMART
    }
}

enum class SupernovaSearchBarPosition(
    val id: String,
    val title: String
) {
    BELOW_DOCK("below_dock", "Below Dock"),
    ABOVE_DOCK("above_dock", "Above Dock"),
    HIDDEN("hidden", "Hidden");

    companion object {
        fun fromId(id: String?): SupernovaSearchBarPosition =
            entries.firstOrNull { it.id == id } ?: BELOW_DOCK
    }
}

enum class SupernovaDoubleTapAction(
    val id: String,
    val title: String
) {
    OPEN_FOCUS("open_focus", "Focus Sanctuary"),
    OPEN_DRAWER("open_drawer", "App Drawer"),
    OPEN_SEARCH("open_search", "Search & Calc"),
    LOCK_DESKTOP("lock_desktop", "Toggle Lock");

    companion object {
        fun fromId(id: String?): SupernovaDoubleTapAction =
            entries.firstOrNull { it.id == id } ?: OPEN_FOCUS
    }
}

enum class SupernovaPageScrollEffect(
    val id: String,
    val title: String
) {
    CLASSIC("classic", "Classic Slide"),
    DEPTH("depth", "Depth Zoom"),
    CUBE("cube", "3D Cube"),
    STACK("stack", "Card Stack");

    companion object {
        fun fromId(id: String?): SupernovaPageScrollEffect =
            entries.firstOrNull { it.id == id } ?: DEPTH
    }
}

enum class SupernovaFolderPreviewStyle(
    val id: String,
    val title: String
) {
    GRID_2X2("grid_2x2", "2×2 Grid"),
    QUAD_CIRCLE("quad_circle", "Supernova Circle"),
    DIAGONAL_STACK("diagonal_stack", "Stack Preview");

    companion object {
        fun fromId(id: String?): SupernovaFolderPreviewStyle =
            entries.firstOrNull { it.id == id } ?: GRID_2X2
    }
}

data class LauncherPreferences(
    val wallpaperStyle: LauncherWallpaperStyle = LauncherWallpaperStyle.IOS_CUPERTINO,
    val iconPack: LauncherIconPack = LauncherIconPack.IOS_SQUIRCLE,
    val iconSize: LauncherIconSize = LauncherIconSize.STANDARD,
    val gridColumns: Int = 4, // 4 or 5
    val showAppLabels: Boolean = true,
    val widgetSize: LauncherWidgetSize = LauncherWidgetSize.EXPANDED,
    val enabledWidgets: Set<String> = BuiltInWidgetType.entries.map { it.id }.toSet(),
    val dockPackages: List<String> = emptyList(),
    val customAppOrder: List<String> = emptyList(),
    val recentPackages: List<String> = emptyList(),
    val activeAppWidgetId: Int = -1,
    val showSmartFolders: Boolean = true,
    val customFolderNames: List<String> = emptyList(),
    val appFolderAssignments: Map<String, String> = emptyMap(),
    val drawerStyle: SupernovaDrawerStyle = SupernovaDrawerStyle.GRID,
    val drawerSort: SupernovaDrawerSort = SupernovaDrawerSort.SMART,
    val searchBarPosition: SupernovaSearchBarPosition = SupernovaSearchBarPosition.BELOW_DOCK,
    val doubleTapAction: SupernovaDoubleTapAction = SupernovaDoubleTapAction.OPEN_FOCUS,
    val pageScrollEffect: SupernovaPageScrollEffect = SupernovaPageScrollEffect.DEPTH,
    val folderPreviewStyle: SupernovaFolderPreviewStyle = SupernovaFolderPreviewStyle.GRID_2X2,
    val showDrawerRecentRow: Boolean = true,
    val privateSpaceUnlocked: Boolean = false,
    val lockDesktopLayout: Boolean = false,
    val customAppLabels: Map<String, String> = emptyMap(),
    val hiddenPackages: Set<String> = emptySet(),
    val showHiddenAppsInDrawer: Boolean = false
)

/**
 * Reactive Jetpack DataStore backing Supernova Launcher + Focus customizations:
 * wallpapers, icon packs, icon size, grid columns, app label visibility, drawer layout style
 * (Vertical Grid / A-Z List / Horizontal Pages), drawer sorting, dock search bar position,
 * double-tap gestures, page scroll transitions, folder preview styles, drawer recent apps row,
 * private space lock, desktop layout lock, per-app custom label renames, hidden apps checklist,
 * multi-page dock favorites, drag/swap custom icon positions, recent apps, Android AppWidget IDs,
 * Smart / Custom Folders, and 100% offline layout backup/restore.
 */
class LauncherPreferencesDataStore(private val context: Context) {

    val preferencesFlow: Flow<LauncherPreferences> = context.launcherDataStore.data.map { prefs ->
        val rawWidgets = prefs[KEY_ENABLED_WIDGETS]
        val enabledSet = if (rawWidgets.isNullOrBlank()) {
            BuiltInWidgetType.entries.map { it.id }.toSet()
        } else {
            rawWidgets.split(",").filter { it.isNotBlank() }.toSet()
        }

        LauncherPreferences(
            wallpaperStyle = LauncherWallpaperStyle.fromId(prefs[KEY_WALLPAPER_STYLE]),
            iconPack = LauncherIconPack.fromId(prefs[KEY_ICON_PACK]),
            iconSize = LauncherIconSize.fromId(prefs[KEY_ICON_SIZE]),
            gridColumns = (prefs[KEY_GRID_COLUMNS] ?: 4).coerceIn(4, 5),
            showAppLabels = prefs[KEY_SHOW_APP_LABELS] ?: true,
            widgetSize = LauncherWidgetSize.fromId(prefs[KEY_WIDGET_SIZE]),
            enabledWidgets = enabledSet,
            dockPackages = parseList(prefs[KEY_DOCK_PACKAGES]),
            customAppOrder = parseList(prefs[KEY_CUSTOM_APP_ORDER]),
            recentPackages = parseList(prefs[KEY_RECENT_PACKAGES]),
            activeAppWidgetId = prefs[KEY_ACTIVE_APP_WIDGET_ID] ?: -1,
            showSmartFolders = prefs[KEY_SHOW_SMART_FOLDERS] ?: true,
            customFolderNames = parseList(prefs[KEY_CUSTOM_FOLDER_NAMES]),
            appFolderAssignments = parseMap(prefs[KEY_APP_FOLDER_ASSIGNMENTS]),
            drawerStyle = SupernovaDrawerStyle.fromId(prefs[KEY_DRAWER_STYLE]),
            drawerSort = SupernovaDrawerSort.fromId(prefs[KEY_DRAWER_SORT]),
            searchBarPosition = SupernovaSearchBarPosition.fromId(prefs[KEY_SEARCH_BAR_POS]),
            doubleTapAction = SupernovaDoubleTapAction.fromId(prefs[KEY_DOUBLE_TAP_ACTION]),
            pageScrollEffect = SupernovaPageScrollEffect.fromId(prefs[KEY_PAGE_SCROLL_EFFECT]),
            folderPreviewStyle = SupernovaFolderPreviewStyle.fromId(prefs[KEY_FOLDER_PREVIEW_STYLE]),
            showDrawerRecentRow = prefs[KEY_SHOW_DRAWER_RECENT_ROW] ?: true,
            privateSpaceUnlocked = prefs[KEY_PRIVATE_SPACE_UNLOCKED] ?: false,
            lockDesktopLayout = prefs[KEY_LOCK_DESKTOP] ?: false,
            customAppLabels = parseMap(prefs[KEY_CUSTOM_APP_LABELS]),
            hiddenPackages = parseList(prefs[KEY_HIDDEN_PACKAGES]).toSet(),
            showHiddenAppsInDrawer = prefs[KEY_SHOW_HIDDEN_APPS] ?: false
        )
    }

    suspend fun setPageScrollEffect(effect: SupernovaPageScrollEffect) {
        context.launcherDataStore.edit { it[KEY_PAGE_SCROLL_EFFECT] = effect.id }
    }

    suspend fun setFolderPreviewStyle(style: SupernovaFolderPreviewStyle) {
        context.launcherDataStore.edit { it[KEY_FOLDER_PREVIEW_STYLE] = style.id }
    }

    suspend fun setShowDrawerRecentRow(show: Boolean) {
        context.launcherDataStore.edit { it[KEY_SHOW_DRAWER_RECENT_ROW] = show }
    }

    suspend fun setPrivateSpaceUnlocked(unlocked: Boolean) {
        context.launcherDataStore.edit { it[KEY_PRIVATE_SPACE_UNLOCKED] = unlocked }
    }

    suspend fun setDrawerStyle(style: SupernovaDrawerStyle) {
        context.launcherDataStore.edit { it[KEY_DRAWER_STYLE] = style.id }
    }

    suspend fun setDrawerSort(sort: SupernovaDrawerSort) {
        context.launcherDataStore.edit { it[KEY_DRAWER_SORT] = sort.id }
    }

    suspend fun setSearchBarPosition(position: SupernovaSearchBarPosition) {
        context.launcherDataStore.edit { it[KEY_SEARCH_BAR_POS] = position.id }
    }

    suspend fun setDoubleTapAction(action: SupernovaDoubleTapAction) {
        context.launcherDataStore.edit { it[KEY_DOUBLE_TAP_ACTION] = action.id }
    }

    suspend fun setLockDesktopLayout(locked: Boolean) {
        context.launcherDataStore.edit { it[KEY_LOCK_DESKTOP] = locked }
    }

    suspend fun setCustomAppLabel(packageName: String, customLabel: String?) {
        context.launcherDataStore.edit { prefs ->
            val map = parseMap(prefs[KEY_CUSTOM_APP_LABELS]).toMutableMap()
            val cleaned = customLabel?.trim()?.replace(":", "")?.replace(";", "")
            if (cleaned.isNullOrBlank()) {
                map.remove(packageName)
            } else {
                map[packageName] = cleaned
            }
            prefs[KEY_CUSTOM_APP_LABELS] = serializeMap(map)
        }
    }

    suspend fun toggleHiddenApp(packageName: String) {
        if (packageName == FOCUS_HUB_VIRTUAL_PACKAGE) return
        context.launcherDataStore.edit { prefs ->
            val current = parseList(prefs[KEY_HIDDEN_PACKAGES]).toMutableSet()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[KEY_HIDDEN_PACKAGES] = current.joinToString(",")
        }
    }

    suspend fun setHiddenPackagesBatch(packages: Set<String>) {
        val filtered = packages.filter { it != FOCUS_HUB_VIRTUAL_PACKAGE && it.isNotBlank() }
        context.launcherDataStore.edit { prefs ->
            prefs[KEY_HIDDEN_PACKAGES] = filtered.joinToString(",")
        }
    }

    suspend fun setShowHiddenApps(show: Boolean) {
        context.launcherDataStore.edit { it[KEY_SHOW_HIDDEN_APPS] = show }
    }

    suspend fun setWallpaperStyle(style: LauncherWallpaperStyle) {
        context.launcherDataStore.edit { it[KEY_WALLPAPER_STYLE] = style.id }
    }

    suspend fun setIconPack(pack: LauncherIconPack) {
        context.launcherDataStore.edit { it[KEY_ICON_PACK] = pack.id }
    }

    suspend fun setIconSize(size: LauncherIconSize) {
        context.launcherDataStore.edit { it[KEY_ICON_SIZE] = size.id }
    }

    suspend fun setGridColumns(columns: Int) {
        context.launcherDataStore.edit { it[KEY_GRID_COLUMNS] = columns.coerceIn(4, 5) }
    }

    suspend fun setShowAppLabels(show: Boolean) {
        context.launcherDataStore.edit { it[KEY_SHOW_APP_LABELS] = show }
    }

    suspend fun setWidgetSize(size: LauncherWidgetSize) {
        context.launcherDataStore.edit { it[KEY_WIDGET_SIZE] = size.id }
    }

    suspend fun toggleBuiltInWidget(widget: BuiltInWidgetType) {
        context.launcherDataStore.edit { prefs ->
            val currentRaw = prefs[KEY_ENABLED_WIDGETS]
            val current = if (currentRaw.isNullOrBlank()) {
                BuiltInWidgetType.entries.map { it.id }.toMutableSet()
            } else {
                currentRaw.split(",").filter { it.isNotBlank() }.toMutableSet()
            }
            if (current.contains(widget.id)) {
                if (current.size > 1) current.remove(widget.id)
            } else {
                current.add(widget.id)
            }
            prefs[KEY_ENABLED_WIDGETS] = current.joinToString(",")
        }
    }

    suspend fun setDockPackages(packages: List<String>) {
        context.launcherDataStore.edit { prefs ->
            prefs[KEY_DOCK_PACKAGES] = packages.distinct().take(8).joinToString(",")
        }
    }

    suspend fun togglePinToDock(packageName: String, currentDock: List<String>) {
        val mutable = currentDock.toMutableList()
        if (mutable.contains(packageName)) {
            mutable.remove(packageName)
        } else {
            if (mutable.size >= 8) {
                mutable.removeAt(mutable.lastIndex)
            }
            mutable.add(packageName)
        }
        setDockPackages(mutable)
    }

    suspend fun setCustomAppOrder(order: List<String>) {
        context.launcherDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_APP_ORDER] = order.distinct().joinToString(",")
        }
    }

    suspend fun recordRecentLaunch(packageName: String) {
        context.launcherDataStore.edit { prefs ->
            val existing = parseList(prefs[KEY_RECENT_PACKAGES]).toMutableList()
            existing.remove(packageName)
            existing.add(0, packageName)
            prefs[KEY_RECENT_PACKAGES] = existing.take(8).joinToString(",")
        }
    }

    suspend fun setActiveAppWidgetId(appWidgetId: Int) {
        context.launcherDataStore.edit { prefs ->
            prefs[KEY_ACTIVE_APP_WIDGET_ID] = appWidgetId
        }
    }

    suspend fun setShowSmartFolders(show: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[KEY_SHOW_SMART_FOLDERS] = show
        }
    }

    suspend fun createCustomFolder(folderName: String) {
        val clean = folderName.trim().replace(",", "").replace(":", "").replace(";", "")
        if (clean.isBlank()) return
        context.launcherDataStore.edit { prefs ->
            val list = parseList(prefs[KEY_CUSTOM_FOLDER_NAMES]).toMutableList()
            if (list.none { it.equals(clean, ignoreCase = true) }) {
                list.add(clean)
                prefs[KEY_CUSTOM_FOLDER_NAMES] = list.joinToString(",")
            }
            prefs[KEY_SHOW_SMART_FOLDERS] = true
        }
    }

    suspend fun deleteCustomFolder(folderName: String) {
        context.launcherDataStore.edit { prefs ->
            val list = parseList(prefs[KEY_CUSTOM_FOLDER_NAMES]).toMutableList()
            list.removeAll { it.equals(folderName, ignoreCase = true) }
            prefs[KEY_CUSTOM_FOLDER_NAMES] = list.joinToString(",")

            val map = parseMap(prefs[KEY_APP_FOLDER_ASSIGNMENTS]).toMutableMap()
            val toRemove = map.filterValues { it.equals(folderName, ignoreCase = true) }.keys
            toRemove.forEach { map.remove(it) }
            prefs[KEY_APP_FOLDER_ASSIGNMENTS] = serializeMap(map)
        }
    }

    suspend fun assignAppToFolder(packageName: String, folderName: String?) {
        context.launcherDataStore.edit { prefs ->
            val map = parseMap(prefs[KEY_APP_FOLDER_ASSIGNMENTS]).toMutableMap()
            if (folderName.isNullOrBlank()) {
                map.remove(packageName)
            } else {
                val clean = folderName.trim().replace(",", "").replace(":", "").replace(";", "")
                map[packageName] = clean
                val folders = parseList(prefs[KEY_CUSTOM_FOLDER_NAMES]).toMutableList()
                val defaultFolders = listOf("Study", "Social", "Video", "Games", "Browser", "Apps")
                if (defaultFolders.none { it.equals(clean, ignoreCase = true) } &&
                    folders.none { it.equals(clean, ignoreCase = true) }
                ) {
                    folders.add(clean)
                    prefs[KEY_CUSTOM_FOLDER_NAMES] = folders.joinToString(",")
                }
            }
            prefs[KEY_APP_FOLDER_ASSIGNMENTS] = serializeMap(map)
        }
    }

    fun exportSupernovaBackupString(current: LauncherPreferences): String {
        return buildString {
            appendLine("SUPERNOVA_BACKUP_V1")
            appendLine("wallpaper=${current.wallpaperStyle.id}")
            appendLine("iconPack=${current.iconPack.id}")
            appendLine("iconSize=${current.iconSize.id}")
            appendLine("gridColumns=${current.gridColumns}")
            appendLine("showAppLabels=${current.showAppLabels}")
            appendLine("showSmartFolders=${current.showSmartFolders}")
            appendLine("drawerStyle=${current.drawerStyle.id}")
            appendLine("drawerSort=${current.drawerSort.id}")
            appendLine("searchBarPosition=${current.searchBarPosition.id}")
            appendLine("doubleTapAction=${current.doubleTapAction.id}")
            appendLine("pageScrollEffect=${current.pageScrollEffect.id}")
            appendLine("folderPreviewStyle=${current.folderPreviewStyle.id}")
            appendLine("showDrawerRecentRow=${current.showDrawerRecentRow}")
            appendLine("lockDesktop=${current.lockDesktopLayout}")
            appendLine("dockPackages=${current.dockPackages.joinToString(",")}")
            appendLine("customAppOrder=${current.customAppOrder.joinToString(",")}")
            appendLine("customFolders=${current.customFolderNames.joinToString(",")}")
            appendLine("folderAssignments=${serializeMap(current.appFolderAssignments)}")
            appendLine("customLabels=${serializeMap(current.customAppLabels)}")
            appendLine("hiddenPackages=${current.hiddenPackages.joinToString(",")}")
        }
    }

    suspend fun importSupernovaBackupString(rawBackup: String): Boolean {
        val lines = rawBackup.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty() || !lines.first().startsWith("SUPERNOVA_BACKUP")) return false
        val kv = LinkedHashMap<String, String>()
        lines.drop(1).forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                kv[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        context.launcherDataStore.edit { prefs ->
            kv["wallpaper"]?.let { prefs[KEY_WALLPAPER_STYLE] = it }
            kv["iconPack"]?.let { prefs[KEY_ICON_PACK] = it }
            kv["iconSize"]?.let { prefs[KEY_ICON_SIZE] = it }
            kv["gridColumns"]?.toIntOrNull()?.let { prefs[KEY_GRID_COLUMNS] = it.coerceIn(4, 5) }
            kv["showAppLabels"]?.toBooleanStrictOrNull()?.let { prefs[KEY_SHOW_APP_LABELS] = it }
            kv["showSmartFolders"]?.toBooleanStrictOrNull()?.let { prefs[KEY_SHOW_SMART_FOLDERS] = it }
            kv["drawerStyle"]?.let { prefs[KEY_DRAWER_STYLE] = it }
            kv["drawerSort"]?.let { prefs[KEY_DRAWER_SORT] = it }
            kv["searchBarPosition"]?.let { prefs[KEY_SEARCH_BAR_POS] = it }
            kv["doubleTapAction"]?.let { prefs[KEY_DOUBLE_TAP_ACTION] = it }
            kv["pageScrollEffect"]?.let { prefs[KEY_PAGE_SCROLL_EFFECT] = it }
            kv["folderPreviewStyle"]?.let { prefs[KEY_FOLDER_PREVIEW_STYLE] = it }
            kv["showDrawerRecentRow"]?.toBooleanStrictOrNull()?.let { prefs[KEY_SHOW_DRAWER_RECENT_ROW] = it }
            kv["lockDesktop"]?.toBooleanStrictOrNull()?.let { prefs[KEY_LOCK_DESKTOP] = it }
            kv["dockPackages"]?.let { prefs[KEY_DOCK_PACKAGES] = it }
            kv["customAppOrder"]?.let { prefs[KEY_CUSTOM_APP_ORDER] = it }
            kv["customFolders"]?.let { prefs[KEY_CUSTOM_FOLDER_NAMES] = it }
            kv["folderAssignments"]?.let { prefs[KEY_APP_FOLDER_ASSIGNMENTS] = it }
            kv["customLabels"]?.let { prefs[KEY_CUSTOM_APP_LABELS] = it }
            kv["hiddenPackages"]?.let { prefs[KEY_HIDDEN_PACKAGES] = it }
        }
        return true
    }

    private fun parseList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    private fun parseMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        raw.split(";").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                result[parts[0]] = parts[1]
            }
        }
        return result
    }

    private fun serializeMap(map: Map<String, String>): String {
        return map.entries.joinToString(";") { "${it.key}:${it.value}" }
    }

    companion object {
        val FOCUS_HUB_VIRTUAL_PACKAGE = "focus.launcher.internal.hub"

        private val KEY_WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style")
        private val KEY_ICON_PACK = stringPreferencesKey("icon_pack")
        private val KEY_ICON_SIZE = stringPreferencesKey("icon_size")
        private val KEY_GRID_COLUMNS = intPreferencesKey("grid_columns")
        private val KEY_SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
        private val KEY_WIDGET_SIZE = stringPreferencesKey("widget_size")
        private val KEY_ENABLED_WIDGETS = stringPreferencesKey("enabled_widgets")
        private val KEY_DOCK_PACKAGES = stringPreferencesKey("dock_packages")
        private val KEY_CUSTOM_APP_ORDER = stringPreferencesKey("custom_app_order")
        private val KEY_RECENT_PACKAGES = stringPreferencesKey("recent_packages")
        private val KEY_ACTIVE_APP_WIDGET_ID = intPreferencesKey("active_app_widget_id")
        private val KEY_SHOW_SMART_FOLDERS = booleanPreferencesKey("show_smart_folders")
        private val KEY_CUSTOM_FOLDER_NAMES = stringPreferencesKey("custom_folder_names")
        private val KEY_APP_FOLDER_ASSIGNMENTS = stringPreferencesKey("app_folder_assignments")
        private val KEY_DRAWER_STYLE = stringPreferencesKey("supernova_drawer_style")
        private val KEY_DRAWER_SORT = stringPreferencesKey("supernova_drawer_sort")
        private val KEY_SEARCH_BAR_POS = stringPreferencesKey("supernova_search_bar_pos")
        private val KEY_DOUBLE_TAP_ACTION = stringPreferencesKey("supernova_double_tap_action")
        private val KEY_PAGE_SCROLL_EFFECT = stringPreferencesKey("supernova_page_scroll_effect")
        private val KEY_FOLDER_PREVIEW_STYLE = stringPreferencesKey("supernova_folder_preview_style")
        private val KEY_SHOW_DRAWER_RECENT_ROW = booleanPreferencesKey("supernova_show_drawer_recent_row")
        private val KEY_PRIVATE_SPACE_UNLOCKED = booleanPreferencesKey("supernova_private_space_unlocked")
        private val KEY_LOCK_DESKTOP = booleanPreferencesKey("supernova_lock_desktop")
        private val KEY_CUSTOM_APP_LABELS = stringPreferencesKey("supernova_custom_app_labels")
        private val KEY_HIDDEN_PACKAGES = stringPreferencesKey("supernova_hidden_packages")
        private val KEY_SHOW_HIDDEN_APPS = booleanPreferencesKey("supernova_show_hidden_apps")
    }
}
