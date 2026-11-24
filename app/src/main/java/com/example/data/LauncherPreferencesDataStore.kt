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
    IOS_CUPERTINO("ios_cupertino", "iOS 18 Cupertino", "Deep indigo & dynamic aurora silk"),
    REALME_UI_6("realme_ui_6", "Realme Aquamorphic", "Electric cyan & obsidian glass"),
    AURORA_MESH("aurora_mesh", "Sonoma Sunset", "Warm violet & rose gold mesh"),
    EMERALD_SILK("emerald_silk", "Emerald Horizon", "Bioluminescent mint & forest slate"),
    FROSTED_PEARL("frosted_pearl", "Arctic Pearl", "Clean daylight frosted porcelain");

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
    IOS_SQUIRCLE("ios_squircle", "iOS Squircle", "Apple continuous 26% corners", 26),
    REALME_ROUND("realme_round", "Realme Aquamorphic", "Soft 36% pebble cushion", 36),
    FROSTED_GLASS("frosted_glass", "Frosted Glass", "Translucent specular rim", 28),
    MINIMAL_MONO("minimal_mono", "Minimal Mono", "Tinted monochrome glyph badge", 26);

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
    val hiddenPackages: Set<String> = emptySet(),
    val showHiddenAppsInDrawer: Boolean = false
)

/**
 * Reactive Jetpack DataStore backing Supernova Launcher + Focus customizations:
 * wallpapers, icon packs, icon size, grid columns, app label visibility, drawer layout style
 * (Vertical Grid / A-Z List / Horizontal Pages), hidden apps, multi-page dock favorites,
 * drag/swap custom icon positions, recent apps, Android AppWidget IDs, and Smart / Custom Folders.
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
            hiddenPackages = parseList(prefs[KEY_HIDDEN_PACKAGES]).toSet(),
            showHiddenAppsInDrawer = prefs[KEY_SHOW_HIDDEN_APPS] ?: false
        )
    }

    suspend fun setDrawerStyle(style: SupernovaDrawerStyle) {
        context.launcherDataStore.edit { it[KEY_DRAWER_STYLE] = style.id }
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
        private val KEY_HIDDEN_PACKAGES = stringPreferencesKey("supernova_hidden_packages")
        private val KEY_SHOW_HIDDEN_APPS = booleanPreferencesKey("supernova_show_hidden_apps")
    }
}
