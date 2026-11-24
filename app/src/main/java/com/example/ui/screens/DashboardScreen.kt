package com.example.ui.screens

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import com.example.data.AppIconCache
import com.example.data.BuiltInWidgetType
import com.example.data.InstalledAppInfo
import com.example.data.LauncherIconPack
import com.example.data.LauncherIconSize
import com.example.data.LauncherPreferences
import com.example.data.LauncherWallpaperStyle
import com.example.data.LauncherWidgetSize
import com.example.data.StudyTask
import com.example.data.SupernovaDoubleTapAction
import com.example.data.SupernovaDrawerSort
import com.example.data.SupernovaDrawerStyle
import com.example.data.SupernovaSearchBarPosition
import com.example.system.PermissionHelper
import com.example.ui.components.CompactTopWeatherPill
import com.example.ui.components.DurationStepperUnit
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.FocusAppTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.FocusUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class StudyPreset(
    val label: String,
    val hours: Int,
    val minutes: Int,
    val workMin: Int,
    val breakMin: Int
)

private val STUDY_PRESETS = listOf(
    StudyPreset("25m", 0, 25, 25, 5),
    StudyPreset("50m", 0, 50, 50, 10),
    StudyPreset("1h 30m", 1, 30, 45, 5),
    StudyPreset("2h", 2, 0, 50, 10)
)

private val HOME_APP_CATEGORIES = listOf("All", "Study", "Social", "Video", "Games", "Browser", "Apps")
private const val LAUNCHER_APPWIDGET_HOST_ID = 2048

private class RootCoordinateHolder(
    var origin: Offset = Offset.Zero,
    var bounds: Rect? = null,
    var widthPx: Float = 1080f
)

data class LauncherFolderGroup(
    val name: String,
    val apps: List<InstalledAppInfo>,
    val isCustom: Boolean
)

/**
 * Pure 120 FPS Android / Realme UI 6 / iOS 18 Inspired Home Launcher:
 * - Clean top clock, date & weather section (NO upper "Ready" button clutter).
 * - Multi-layered live aurora mesh wallpaper canvas with smooth page-scroll parallax.
 * - Real Hold-and-Move (`detectDragGesturesAfterLongPress`) app reordering across grid slots,
 *   across pages, into folders, or into the Floating Glass Dock.
 * - Silky-smooth GPU page transitions, animated page indicator pills, and spring-animated
 *   Folder Popup, Smart Search, and App Library overlays.
 */
@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun DashboardScreen(
    uiState: FocusUiState,
    tasks: List<StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    dockPackages: List<String>,
    onSetHours: (Int) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onApplyPreset: (Int, Int, Int, Int) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit,
    onSelectTask: (Long?) -> Unit,
    onStartFocus: () -> Unit,
    onDismissCompletion: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onHomeDrawerQueryChange: (String) -> Unit,
    onHomeCategoryFilterChange: (String) -> Unit,
    onSetFocusHubOpen: (Boolean) -> Unit,
    onSetSmartSearchOpen: (Boolean) -> Unit,
    onSetAppLibraryOpen: (Boolean) -> Unit,
    onSetLauncherEditMode: (Boolean) -> Unit,
    onToggleAppAllowed: (InstalledAppInfo) -> Unit,
    onTogglePinToDock: (String) -> Unit,
    onSwapHomeAppOrder: (String, String) -> Unit,
    onMoveHomeAppStep: (String, Int) -> Unit,
    onMoveHomeAppToPage: (String, Int, Int, Int) -> Unit,
    onRecordAppLaunched: (String) -> Unit,
    onSetWallpaperStyle: (LauncherWallpaperStyle) -> Unit,
    onSetIconPack: (LauncherIconPack) -> Unit,
    onSetIconSize: (LauncherIconSize) -> Unit,
    onSetGridColumns: (Int) -> Unit,
    onSetShowAppLabels: (Boolean) -> Unit,
    onSetWidgetSize: (LauncherWidgetSize) -> Unit,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onSelectTheme: (FocusAppTheme) -> Unit,
    onSetActiveAppWidgetId: (Int) -> Unit,
    onSetShowSmartFolders: (Boolean) -> Unit,
    onCreateCustomFolder: (String) -> Unit,
    onDeleteCustomFolder: (String) -> Unit,
    onAssignAppToFolder: (String, String?) -> Unit,
    onResetToSmartLauncherOrder: () -> Unit,
    onSetDrawerStyle: (SupernovaDrawerStyle) -> Unit = {},
    onSetDrawerSort: (SupernovaDrawerSort) -> Unit = {},
    onSetSearchBarPosition: (SupernovaSearchBarPosition) -> Unit = {},
    onSetDoubleTapAction: (SupernovaDoubleTapAction) -> Unit = {},
    onSetLockDesktopLayout: (Boolean) -> Unit = {},
    onSetCustomAppLabel: (String, String?) -> Unit = { _, _ -> },
    onToggleHiddenApp: (String) -> Unit = {},
    onSetHiddenPackagesBatch: (Set<String>) -> Unit = {},
    onSetShowHiddenApps: (Boolean) -> Unit = {},
    onExportSupernovaBackup: () -> String = { "" },
    onImportSupernovaBackup: (String) -> Unit = {}
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val scope = rememberCoroutineScope()
    val prefs = uiState.launcherPrefs

    var selectedEditPackage by remember { mutableStateOf<String?>(null) }
    var activeFolderName by remember { mutableStateOf<String?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderTitle by remember { mutableStateOf("") }
    var assignFolderTargetApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var renameTargetApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var showHiddenAppsChecklistDialog by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var backupPayloadText by remember { mutableStateOf("") }
    var showSupernovaSettingsModal by remember { mutableStateOf(false) }

    // Hold-and-Move (Long-Press & Drag) Non-Reactive Layout Maps (Zero recomposition & zero bounds math on page swipe!)
    val tileCoordsMap = remember { HashMap<String, androidx.compose.ui.layout.LayoutCoordinates>(64) }
    val folderBoundsInRoot = remember { HashMap<String, Rect>(12) }
    val rootHolder = remember { RootCoordinateHolder() }

    var draggingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var dragFingerInRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredFolderTarget by remember { mutableStateOf<String?>(null) }
    var isDockHovered by remember { mutableStateOf(false) }
    var lastLiveSwapAtMs by remember { mutableLongStateOf(0L) }
    var lastEdgePageFlipAtMs by remember { mutableLongStateOf(0L) }
    var quickMenuForPackage by remember { mutableStateOf<String?>(null) }
    val isDraggingActive = draggingApp != null

    // Native Android AppWidgetHost for hosting real system Android widgets on Home Page 1
    val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }
    val appWidgetHost = remember(context) { AppWidgetHost(context.applicationContext, LAUNCHER_APPWIDGET_HOST_ID) }

    DisposableEffect(appWidgetHost) {
        try {
            appWidgetHost.startListening()
        } catch (_: Exception) {
        }
        onDispose {
            try {
                appWidgetHost.stopListening()
            } catch (_: Exception) {
            }
        }
    }

    val widgetPickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (result.resultCode == Activity.RESULT_OK && widgetId != -1) {
            val info = appWidgetManager.getAppWidgetInfo(widgetId)
            if (info != null) {
                onSetActiveAppWidgetId(widgetId)
            }
        } else if (widgetId != -1) {
            try {
                appWidgetHost.deleteAppWidgetId(widgetId)
            } catch (_: Exception) {
            }
        }
    }

    fun launchSystemWidgetPicker() {
        try {
            PermissionHelper.markExternalNavigation()
            val appWidgetId = appWidgetHost.allocateAppWidgetId()
            val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            widgetPickLauncher.launch(pickIntent)
        } catch (_: Exception) {
        }
    }

    // Zero-polling Clock powered by Android's native ACTION_TIME_TICK broadcast
    var currentTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                currentTimeMs = System.currentTimeMillis()
            }
        }
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    val clockLabel = remember(currentTimeMs) {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(currentTimeMs))
    }
    val dateLabel = remember(currentTimeMs) {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(currentTimeMs))
    }

    // Visible Home Workspace apps (filters out user-hidden packages from the main Home Grid; Focus app stays pinned)
    val visibleHomeApps = remember(uiState.homeDrawerApps, prefs.hiddenPackages) {
        if (prefs.hiddenPackages.isEmpty()) {
            uiState.homeDrawerApps
        } else {
            uiState.homeDrawerApps.filter { app ->
                app.isFocusVirtualApp || !prefs.hiddenPackages.contains(app.packageName)
            }
        }
    }

    // Build Smart + Custom Folders
    val folderGroups = remember(
        visibleHomeApps,
        prefs.customFolderNames,
        prefs.appFolderAssignments
    ) {
        buildLauncherFolders(
            allApps = visibleHomeApps,
            customFolders = prefs.customFolderNames,
            assignments = prefs.appFolderAssignments
        )
    }

    val columns = prefs.gridColumns.coerceIn(4, 5)
    val firstPageRowsCount = if (prefs.showSmartFolders && folderGroups.isNotEmpty()) 3 else 4
    val firstPageCapacity = columns * firstPageRowsCount
    val appsPerPage = columns * 4

    val firstPageApps = remember(visibleHomeApps, firstPageCapacity) {
        visibleHomeApps.take(firstPageCapacity)
    }
    val remainingAppPages = remember(visibleHomeApps, firstPageCapacity, appsPerPage) {
        val rest = visibleHomeApps.drop(firstPageCapacity)
        if (rest.isEmpty()) emptyList() else rest.chunked(appsPerPage)
    }
    val totalPages = 1 + remainingAppPages.size
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPages })

    fun handleAppClick(app: InstalledAppInfo) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (uiState.isLauncherEditMode) {
            val currentSelected = selectedEditPackage
            if (currentSelected == null) {
                selectedEditPackage = app.packageName
            } else if (currentSelected == app.packageName) {
                selectedEditPackage = null
            } else {
                onSwapHomeAppOrder(currentSelected, app.packageName)
                selectedEditPackage = null
            }
            return
        }
        if (selectedEditPackage != null) {
            val fromPkg = selectedEditPackage!!
            selectedEditPackage = null
            onSwapHomeAppOrder(fromPkg, app.packageName)
            return
        }
        if (app.isFocusVirtualApp) {
            onSetFocusHubOpen(true)
        } else {
            onRecordAppLaunched(app.packageName)
            PermissionHelper.launchAppPackage(context, app.packageName)
        }
    }

    // Hold-and-Move Live Drag Handler (works like Realme Launcher / Pixel Launcher / iOS)
    val edgeThresholdPx = with(density) { 38.dp.toPx() }
    fun handleHoldDragMove(dragged: InstalledAppInfo, fingerRootPos: Offset) {
        dragFingerInRoot = fingerRootPos
        val now = SystemClock.elapsedRealtime()

        // 1. Check if hovering over a Folder tile
        val matchedFolder = folderBoundsInRoot.entries.firstOrNull { (_, rect) ->
            rect.contains(fingerRootPos)
        }?.key
        if (matchedFolder != hoveredFolderTarget) {
            hoveredFolderTarget = matchedFolder
            if (matchedFolder != null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        // 2. Check if hovering over the Floating Glass Dock
        val overDock = rootHolder.bounds?.contains(fingerRootPos) == true
        if (overDock != isDockHovered) {
            isDockHovered = overDock
            if (overDock) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        // 3. Auto-flip Home Page when dragging near left/right screen edge
        if (totalPages > 1 && now - lastEdgePageFlipAtMs > 650L) {
            if (fingerRootPos.x < edgeThresholdPx && pagerState.currentPage > 0) {
                lastEdgePageFlipAtMs = now
                val prevPage = pagerState.currentPage - 1
                onMoveHomeAppToPage(dragged.packageName, prevPage, firstPageCapacity, appsPerPage)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch { pagerState.animateScrollToPage(prevPage) }
                return
            } else if (fingerRootPos.x > (rootHolder.widthPx - edgeThresholdPx) &&
                pagerState.currentPage < totalPages - 1
            ) {
                lastEdgePageFlipAtMs = now
                val nextPage = pagerState.currentPage + 1
                onMoveHomeAppToPage(dragged.packageName, nextPage, firstPageCapacity, appsPerPage)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch { pagerState.animateScrollToPage(nextPage) }
                return
            }
        }

        // 4. Live reorder / swap when dragging over another app slot on the Home Grid
        if (matchedFolder == null && !overDock && now - lastLiveSwapAtMs > 155L) {
            val hoveredEntry = tileCoordsMap.entries.firstOrNull { (pkg, coords) ->
                pkg != dragged.packageName && coords.isAttached && coords.boundsInRoot().contains(fingerRootPos)
            }
            if (hoveredEntry != null) {
                lastLiveSwapAtMs = now
                onSwapHomeAppOrder(dragged.packageName, hoveredEntry.key)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    fun handleHoldDragRelease(dragged: InstalledAppInfo, totalDragDistancePx: Float) {
        val folderDrop = hoveredFolderTarget
        val dockDrop = isDockHovered
        draggingApp = null
        hoveredFolderTarget = null
        isDockHovered = false

        // Stationary long-press (< 18px movement) opens the App Quick-Action Menu
        if (totalDragDistancePx < 18f) {
            quickMenuForPackage = dragged.packageName
            return
        }

        // Dropped onto a Folder tile
        if (folderDrop != null && !dragged.isFocusVirtualApp) {
            onAssignAppToFolder(dragged.packageName, folderDrop)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }

        // Dropped onto the Floating Glass Dock
        if (dockDrop && !dockPackages.contains(dragged.packageName)) {
            onTogglePinToDock(dragged.packageName)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val dockApps = remember(uiState.homeDrawerApps, dockPackages) {
        dockPackages.mapNotNull { pkg ->
            uiState.homeDrawerApps.firstOrNull { it.packageName == pkg }
        }
    }

    val selectedEditApp = remember(selectedEditPackage, uiState.homeDrawerApps) {
        selectedEditPackage?.let { pkg ->
            uiState.homeDrawerApps.firstOrNull { it.packageName == pkg }
        }
    }

    val verticalSwipeThresholdPx = with(density) { 54.dp.toPx() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootHolder.widthPx = coords.size.width.toFloat().coerceAtLeast(360f)
            }
            .pointerInput(isDraggingActive) {
                if (isDraggingActive) return@pointerInput
                var verticalDragSum = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        verticalDragSum = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (triggered) return@detectVerticalDragGestures
                        verticalDragSum += dragAmount
                        if (verticalDragSum < -verticalSwipeThresholdPx) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAppLibraryOpen(true)
                        } else if (verticalDragSum > verticalSwipeThresholdPx) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetSmartSearchOpen(true)
                        }
                    }
                )
            }
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = {
                    if (uiState.isLauncherEditMode && selectedEditPackage != null) {
                        selectedEditPackage = null
                    }
                },
                onDoubleClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    when (prefs.doubleTapAction) {
                        SupernovaDoubleTapAction.OPEN_FOCUS -> onSetFocusHubOpen(true)
                        SupernovaDoubleTapAction.OPEN_DRAWER -> onSetAppLibraryOpen(true)
                        SupernovaDoubleTapAction.OPEN_SEARCH -> onSetSmartSearchOpen(true)
                        SupernovaDoubleTapAction.LOCK_DESKTOP -> onSetLockDesktopLayout(!prefs.lockDesktopLayout)
                    }
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    showSupernovaSettingsModal = true
                }
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        // Multi-layered Android / Realme / iOS Live Mesh Wallpaper with Draw-Phase Page-Swipe Parallax
        LauncherWallpaperBackdrop(
            style = prefs.wallpaperStyle,
            isLight = palette.isLight,
            pageOffsetProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Realme Launcher Edit Mode Bar (Only appears when holding/editing home screen)
            AnimatedVisibility(
                visible = uiState.isLauncherEditMode || selectedEditApp != null || draggingApp != null,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                RealmeLauncherEditToolbar(
                    selectedApp = draggingApp ?: selectedEditApp,
                    isDraggingLive = draggingApp != null,
                    totalPages = totalPages,
                    currentPage = pagerState.currentPage,
                    showSmartFolders = prefs.showSmartFolders,
                    hasActiveWidget = prefs.activeAppWidgetId != -1,
                    onMoveLeft = {
                        selectedEditApp?.let { onMoveHomeAppStep(it.packageName, -1) }
                    },
                    onMoveRight = {
                        selectedEditApp?.let { onMoveHomeAppStep(it.packageName, 1) }
                    },
                    onMoveToPage = { targetPage ->
                        selectedEditApp?.let { app ->
                            onMoveHomeAppToPage(app.packageName, targetPage, firstPageCapacity, appsPerPage)
                            scope.launch { pagerState.animateScrollToPage(targetPage) }
                        }
                    },
                    onAssignFolder = {
                        selectedEditApp?.let { assignFolderTargetApp = it }
                    },
                    onCreateFolder = {
                        newFolderTitle = ""
                        showCreateFolderDialog = true
                    },
                    onToggleFolders = { onSetShowSmartFolders(!prefs.showSmartFolders) },
                    onAddOrRemoveWidget = {
                        if (prefs.activeAppWidgetId != -1) {
                            try {
                                appWidgetHost.deleteAppWidgetId(prefs.activeAppWidgetId)
                            } catch (_: Exception) {
                            }
                            onSetActiveAppWidgetId(-1)
                        } else {
                            launchSystemWidgetPicker()
                        }
                    },
                    onAutoOrganize = {
                        onResetToSmartLauncherOrder()
                        selectedEditPackage = null
                    },
                    onClearSelection = {
                        selectedEditPackage = null
                        onSetLauncherEditMode(false)
                    }
                )
            }

            // Ultra-Smooth 120 FPS HorizontalPager with GPU Page Depth & Fade Animation
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = draggingApp == null,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val pageRowsOnThisPage = if (pageIndex == 0) {
                    remember(firstPageApps, columns) { firstPageApps.chunked(columns) }
                } else {
                    val pageApps = remainingAppPages.getOrNull(pageIndex - 1).orEmpty()
                    remember(pageApps, columns) { pageApps.chunked(columns) }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pageOffset = (
                                (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                            ).let { abs(it) }.coerceIn(0f, 1f)
                            val scale = lerp(1f, 0.93f, pageOffset)
                            scaleX = scale
                            scaleY = scale
                            alpha = lerp(1f, 0.68f, pageOffset)
                        }
                        .padding(top = 8.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pageIndex == 0) {
                        // 1. Authentic Supernova Launcher "At a Glance" Header (Left-aligned date, live clock & Focus Shield button)
                        SupernovaAtAGlanceHeader(
                            dateLabel = dateLabel,
                            clockLabel = clockLabel,
                            todayMinutes = todayMinutes,
                            allowedAppsCount = uiState.allowedAppsCount,
                            onOpenFocusSanctuary = { onSetFocusHubOpen(true) },
                            onOpenSupernovaSettings = { showSupernovaSettingsModal = true }
                        )

                        // Native Android AppWidget Host Slot (if user added an Android system widget)
                        if (prefs.activeAppWidgetId != -1) {
                            AndroidSystemWidgetHostCard(
                                appWidgetId = prefs.activeAppWidgetId,
                                appWidgetManager = appWidgetManager,
                                appWidgetHost = appWidgetHost,
                                onReplaceWidget = { launchSystemWidgetPicker() },
                                onRemoveWidget = {
                                    try {
                                        appWidgetHost.deleteAppWidgetId(prefs.activeAppWidgetId)
                                    } catch (_: Exception) {
                                    }
                                    onSetActiveAppWidgetId(-1)
                                }
                            )
                        }

                        // Completion Celebration Banner if a session just finished
                        AnimatedVisibility(
                            visible = uiState.showCompletionBanner,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = palette.emeraldContainer.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.52f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = palette.emerald,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Focus Session Complete!",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = "Locked in for ${uiState.lastCompletedMinutes} min.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    TextButton(onClick = onDismissCompletion) {
                                        Text("Nice", color = palette.emerald, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // 2. Smart & Custom Folders Row (Realme / iOS Frosted 2x2 Mini-Icon Folders)
                        if (prefs.showSmartFolders && folderGroups.isNotEmpty()) {
                            val displayedFolders = remember(folderGroups, columns) {
                                folderGroups.take(columns)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                displayedFolders.forEach { folder ->
                                    LauncherFolderTile(
                                        folder = folder,
                                        prefs = prefs,
                                        isDropTargetHighlighted = hoveredFolderTarget == folder.name,
                                        trackDragBounds = isDraggingActive && pagerState.currentPage == 0,
                                        onClick = { activeFolderName = folder.name },
                                        onPositionedInRoot = { rect ->
                                            folderBoundsInRoot[folder.name] = rect
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat((columns - displayedFolders.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Applications Grid Rows (supports real Hold-and-Move dragging across grid, folders & pages!)
                    pageRowsOnThisPage.forEach { rowApps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowApps.forEach { app ->
                                LauncherAppIconTile(
                                    app = app,
                                    prefs = prefs,
                                    isEditMode = uiState.isLauncherEditMode,
                                    isSwapSelected = selectedEditPackage == app.packageName,
                                    isBeingDragged = draggingApp?.packageName == app.packageName,
                                    isPinnedInDock = dockPackages.contains(app.packageName),
                                    showQuickMenu = quickMenuForPackage == app.packageName,
                                    onDismissQuickMenu = {
                                        if (quickMenuForPackage == app.packageName) {
                                            quickMenuForPackage = null
                                        }
                                    },
                                    onClick = { handleAppClick(app) },
                                    onCoordsUpdated = { coords ->
                                        tileCoordsMap[app.packageName] = coords
                                    },
                                    onHoldDragStart = if (prefs.lockDesktopLayout) null else { startFingerInRoot ->
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        quickMenuForPackage = null
                                        draggingApp = app
                                        dragFingerInRoot = startFingerInRoot
                                    },
                                    onHoldDragMove = if (prefs.lockDesktopLayout) null else { fingerInRoot ->
                                        handleHoldDragMove(app, fingerInRoot)
                                    },
                                    onHoldDragEnd = if (prefs.lockDesktopLayout) null else { totalDistancePx ->
                                        handleHoldDragRelease(app, totalDistancePx)
                                    },
                                    onToggleAllowed = { onToggleAppAllowed(app) },
                                    onTogglePinDock = { onTogglePinToDock(app.packageName) },
                                    onStartSwap = {
                                        if (!prefs.lockDesktopLayout) {
                                            selectedEditPackage = app.packageName
                                            onSetLauncherEditMode(true)
                                        }
                                    },
                                    onMoveStep = { delta ->
                                        if (!prefs.lockDesktopLayout) {
                                            onMoveHomeAppStep(app.packageName, delta)
                                        }
                                    },
                                    onAssignFolder = {
                                        if (!prefs.lockDesktopLayout) {
                                            assignFolderTargetApp = app
                                        }
                                    },
                                    onRenameApp = {
                                        renameTargetApp = app
                                        renameInputText = prefs.customAppLabels[app.packageName] ?: app.label
                                    },
                                    isHiddenInLauncher = prefs.hiddenPackages.contains(app.packageName),
                                    onToggleHidden = { onToggleHiddenApp(app.packageName) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat((columns - rowApps.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Supernova Bottom Zone: Swipe-Up Indicator + Page Dots + Multi-Page Dock + Persistent Supernova Search Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Swipe-Up Handle & Page Indicator Dots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalPages) { index ->
                        val isCurrent = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (isCurrent) 20.dp else 6.dp,
                            animationSpec = spring(
                                dampingRatio = 0.74f,
                                stiffness = 500f
                            ),
                            label = "page_dot_width"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (isCurrent) {
                                palette.accent
                            } else {
                                palette.inkSecondary.copy(alpha = 0.36f)
                            },
                            animationSpec = tween(180),
                            label = "page_dot_color"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                }
                        )
                    }
                }

                // Supernova Search Bar Above Dock (when configured to ABOVE_DOCK)
                if (prefs.searchBarPosition == SupernovaSearchBarPosition.ABOVE_DOCK) {
                    SupernovaPersistentDockSearchBar(
                        isEditMode = uiState.isLauncherEditMode,
                        onOpenSearch = { onSetSmartSearchOpen(true) },
                        onOpenFocusSanctuary = { onSetFocusHubOpen(true) },
                        onOpenAppDrawer = { onSetAppLibraryOpen(true) },
                        onOpenSupernovaSettings = { showSupernovaSettingsModal = true }
                    )
                }

                // Supernova Multi-Page Dock (Clean frameless adaptive dock icons; up to 2 pages of 4 favorite apps)
                SupernovaMultiPageDock(
                    dockApps = dockApps,
                    prefs = prefs,
                    isDropTargetHighlighted = isDockHovered,
                    onAppClick = { handleAppClick(it) },
                    onPositionedInRoot = { rect -> rootHolder.bounds = rect },
                    modifier = Modifier.fillMaxWidth()
                )

                // Signature Supernova Persistent Bottom Dock Search Bar (Default: BELOW_DOCK)
                if (prefs.searchBarPosition == SupernovaSearchBarPosition.BELOW_DOCK) {
                    SupernovaPersistentDockSearchBar(
                        isEditMode = uiState.isLauncherEditMode,
                        onOpenSearch = { onSetSmartSearchOpen(true) },
                        onOpenFocusSanctuary = { onSetFocusHubOpen(true) },
                        onOpenAppDrawer = { onSetAppLibraryOpen(true) },
                        onOpenSupernovaSettings = { showSupernovaSettingsModal = true }
                    )
                }
            }
        }

        // Floating 120 FPS Ghost Icon rendered under the user's finger during Hold-and-Move
        val currentDragged = draggingApp
        if (currentDragged != null) {
            FloatingDraggedAppGhost(
                app = currentDragged,
                prefs = prefs,
                fingerInRoot = dragFingerInRoot
            )
        }
    }

    // --- Spring-Animated Open Folder Popup Overlay ---
    val activeFolder = remember(activeFolderName, folderGroups) {
        activeFolderName?.let { name -> folderGroups.firstOrNull { it.name == name } }
    }
    var lastOpenedFolder by remember { mutableStateOf<LauncherFolderGroup?>(null) }
    if (activeFolder != null) {
        lastOpenedFolder = activeFolder
    }

    AnimatedVisibility(
        visible = activeFolder != null,
        enter = scaleIn(
            initialScale = 0.85f,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = 520f)
        ) + fadeIn(tween(150)),
        exit = scaleOut(
            targetScale = 0.88f,
            animationSpec = tween(150)
        ) + fadeOut(tween(140))
    ) {
        val folderToRender = activeFolder ?: lastOpenedFolder
        if (folderToRender != null) {
            LauncherFolderPopupOverlay(
                folder = folderToRender,
                prefs = prefs,
                onDismiss = { activeFolderName = null },
                onAppClick = { app ->
                    activeFolderName = null
                    handleAppClick(app)
                },
                onRemoveFromFolder = { app ->
                    onAssignAppToFolder(app.packageName, null)
                },
                onDeleteFolder = if (folderToRender.isCustom) {
                    {
                        onDeleteCustomFolder(folderToRender.name)
                        activeFolderName = null
                    }
                } else null
            )
        }
    }

    // --- Assign App to Folder Dialog ---
    if (assignFolderTargetApp != null) {
        val targetApp = assignFolderTargetApp!!
        val folderNames = remember(folderGroups) {
            (folderGroups.map { it.name } + listOf("Study", "Social", "Video", "Games", "Tools")).distinct()
        }
        AlertDialog(
            onDismissRequest = { assignFolderTargetApp = null },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Move \"${targetApp.label}\" to Folder",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    folderNames.forEach { folderName ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onAssignAppToFolder(targetApp.packageName, folderName)
                                    assignFolderTargetApp = null
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.elevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                assignFolderTargetApp = null
                                newFolderTitle = ""
                                showCreateFolderDialog = true
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.accent)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "+ Create New Folder",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignFolderTargetApp = null }) {
                    Text("Close", color = palette.inkSecondary)
                }
            }
        )
    }

    // --- Create Custom Folder Dialog ---
    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "New Home Folder",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = newFolderTitle,
                    onValueChange = { newFolderTitle = it },
                    placeholder = { Text("Folder name (e.g. Exam Prep, Work)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Create Folder",
                    onClick = {
                        if (newFolderTitle.isNotBlank()) {
                            val createdName = newFolderTitle.trim()
                            onCreateCustomFolder(createdName)
                            selectedEditApp?.let { app ->
                                onAssignAppToFolder(app.packageName, createdName)
                            }
                        }
                        showCreateFolderDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }

    // --- Spring-Animated Supernova Search + Offline Math Calculator Overlay ---
    AnimatedVisibility(
        visible = uiState.isSmartSearchOpen,
        enter = slideInVertically(
            initialOffsetY = { -it / 5 },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
        ) + fadeIn(tween(160)),
        exit = slideOutVertically(
            targetOffsetY = { -it / 6 },
            animationSpec = tween(150)
        ) + fadeOut(tween(140))
    ) {
        SupernovaSearchOverlay(
            uiState = uiState,
            prefs = prefs,
            onQueryChange = onHomeDrawerQueryChange,
            onDismiss = { onSetSmartSearchOpen(false) },
            onAppClick = { app ->
                onSetSmartSearchOpen(false)
                handleAppClick(app)
            }
        )
    }

    // --- Spring-Animated Supernova 3-Mode App Drawer (Grid / A-Z List / Horizontal Pages) ---
    AnimatedVisibility(
        visible = uiState.isAppLibraryOpen,
        enter = slideInVertically(
            initialOffsetY = { it / 3 },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
        ) + fadeIn(tween(170)),
        exit = slideOutVertically(
            targetOffsetY = { it / 3 },
            animationSpec = tween(160)
        ) + fadeOut(tween(150))
    ) {
        SupernovaAppDrawerOverlay(
            uiState = uiState,
            prefs = prefs,
            dockPackages = dockPackages,
            onQueryChange = onHomeDrawerQueryChange,
            onCategoryChange = onHomeCategoryFilterChange,
            onSetDrawerStyle = onSetDrawerStyle,
            onSetDrawerSort = onSetDrawerSort,
            onToggleHiddenApp = onToggleHiddenApp,
            onSetShowHiddenApps = onSetShowHiddenApps,
            onOpenHiddenAppsChecklist = { showHiddenAppsChecklistDialog = true },
            onRenameApp = { app ->
                renameTargetApp = app
                renameInputText = prefs.customAppLabels[app.packageName] ?: app.label
            },
            onDismiss = { onSetAppLibraryOpen(false) },
            onAppClick = { app ->
                onSetAppLibraryOpen(false)
                handleAppClick(app)
            },
            onToggleAllowed = onToggleAppAllowed,
            onTogglePinDock = onTogglePinToDock,
            onAssignFolder = { assignFolderTargetApp = it }
        )
    }

    // --- Supernova Per-App Custom Label Rename Dialog ---
    if (renameTargetApp != null) {
        val targetApp = renameTargetApp!!
        AlertDialog(
            onDismissRequest = { renameTargetApp = null },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Rename \"${targetApp.label}\"",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = renameInputText,
                        onValueChange = { renameInputText = it },
                        placeholder = { Text(targetApp.label) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Leave blank or tap Reset to restore original app name.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Save Label",
                    onClick = {
                        val trimmed = renameInputText.trim()
                        if (trimmed.isEmpty() || trimmed == targetApp.label) {
                            onSetCustomAppLabel(targetApp.packageName, null)
                        } else {
                            onSetCustomAppLabel(targetApp.packageName, trimmed)
                        }
                        renameTargetApp = null
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onSetCustomAppLabel(targetApp.packageName, null)
                            renameTargetApp = null
                        }
                    ) {
                        Text("Reset", color = palette.coral)
                    }
                    TextButton(onClick = { renameTargetApp = null }) {
                        Text("Cancel", color = palette.inkSecondary)
                    }
                }
            }
        )
    }

    // --- Supernova Unified Hidden Apps Checklist Dialog ---
    if (showHiddenAppsChecklistDialog) {
        var tempHiddenSet by remember(prefs.hiddenPackages) {
            mutableStateOf(prefs.hiddenPackages)
        }
        val hideableApps = remember(uiState.homeDrawerApps) {
            uiState.homeDrawerApps
                .filter { !it.isFocusVirtualApp }
                .sortedBy { (prefs.customAppLabels[it.packageName] ?: it.label).lowercase() }
        }
        AlertDialog(
            onDismissRequest = { showHiddenAppsChecklistDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Supernova Hidden Apps (${tempHiddenSet.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(hideableApps, key = { it.packageName }) { app ->
                        val isHidden = tempHiddenSet.contains(app.packageName)
                        val customName = prefs.customAppLabels[app.packageName] ?: app.label
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    tempHiddenSet = if (isHidden) {
                                        tempHiddenSet - app.packageName
                                    } else {
                                        tempHiddenSet + app.packageName
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isHidden) palette.gold.copy(alpha = 0.16f) else palette.elevated,
                            border = BorderStroke(
                                1.dp,
                                if (isHidden) palette.gold else palette.border
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = customName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = app.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                Icon(
                                    imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = if (isHidden) palette.gold else palette.emerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Apply (${tempHiddenSet.size} Hidden)",
                    onClick = {
                        onSetHiddenPackagesBatch(tempHiddenSet)
                        showHiddenAppsChecklistDialog = false
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (tempHiddenSet.isNotEmpty()) {
                        TextButton(onClick = { tempHiddenSet = emptySet() }) {
                            Text("Unhide All", color = palette.emerald)
                        }
                    }
                    TextButton(onClick = { showHiddenAppsChecklistDialog = false }) {
                        Text("Cancel", color = palette.inkSecondary)
                    }
                }
            }
        )
    }

    // --- 100% Offline Supernova Backup & Restore Layout Dialog ---
    if (showBackupRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showBackupRestoreDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Supernova Offline Backup & Restore",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Copy this offline layout snapshot or paste a previously saved Supernova backup string:",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    OutlinedTextField(
                        value = backupPayloadText,
                        onValueChange = { backupPayloadText = it },
                        minLines = 5,
                        maxLines = 8,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supernova_backup_input")
                    )
                }
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Restore Backup",
                    onClick = {
                        if (backupPayloadText.isNotBlank()) {
                            onImportSupernovaBackup(backupPayloadText)
                        }
                        showBackupRestoreDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showBackupRestoreDialog = false }) {
                    Text("Close", color = palette.inkSecondary)
                }
            }
        )
    }

    // --- Supernova Launcher Home Settings & Customization Sheet ---
    AnimatedVisibility(
        visible = showSupernovaSettingsModal,
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
        ) + fadeIn(tween(150)),
        exit = slideOutVertically(
            targetOffsetY = { it / 2 },
            animationSpec = tween(150)
        ) + fadeOut(tween(140))
    ) {
        SupernovaHomeSettingsOverlay(
            prefs = prefs,
            isEditMode = uiState.isLauncherEditMode,
            hasActiveWidget = prefs.activeAppWidgetId != -1,
            onDismiss = { showSupernovaSettingsModal = false },
            onSetGridColumns = onSetGridColumns,
            onSetIconPack = onSetIconPack,
            onSetIconSize = onSetIconSize,
            onSetShowAppLabels = onSetShowAppLabels,
            onSetDrawerStyle = onSetDrawerStyle,
            onSetDrawerSort = onSetDrawerSort,
            onSetSearchBarPosition = onSetSearchBarPosition,
            onSetDoubleTapAction = onSetDoubleTapAction,
            onSetLockDesktopLayout = onSetLockDesktopLayout,
            onSetWallpaperStyle = onSetWallpaperStyle,
            onSetShowSmartFolders = onSetShowSmartFolders,
            onSetShowHiddenApps = onSetShowHiddenApps,
            onOpenHiddenAppsChecklist = {
                showSupernovaSettingsModal = false
                showHiddenAppsChecklistDialog = true
            },
            onOpenBackupRestore = {
                backupPayloadText = onExportSupernovaBackup()
                showSupernovaSettingsModal = false
                showBackupRestoreDialog = true
            },
            onCreateFolder = {
                showSupernovaSettingsModal = false
                newFolderTitle = ""
                showCreateFolderDialog = true
            },
            onAddOrRemoveWidget = {
                showSupernovaSettingsModal = false
                if (prefs.activeAppWidgetId != -1) {
                    try {
                        appWidgetHost.deleteAppWidgetId(prefs.activeAppWidgetId)
                    } catch (_: Exception) {
                    }
                    onSetActiveAppWidgetId(-1)
                } else {
                    launchSystemWidgetPicker()
                }
            },
            onAutoOrganize = {
                onResetToSmartLauncherOrder()
                showSupernovaSettingsModal = false
            },
            onToggleEditMode = {
                val next = !uiState.isLauncherEditMode
                onSetLauncherEditMode(next)
                showSupernovaSettingsModal = false
            },
            onOpenFocusSanctuary = {
                showSupernovaSettingsModal = false
                onSetFocusHubOpen(true)
            }
        )
    }
}

/**
 * Supernova Launcher "At a Glance" Top Header (Left-aligned Pixel / Lawnchair / Supernova style)
 */
@Composable
private fun SupernovaAtAGlanceHeader(
    dateLabel: String,
    clockLabel: String,
    todayMinutes: Int,
    allowedAppsCount: Int,
    onOpenFocusSanctuary: () -> Unit,
    onOpenSupernovaSettings: () -> Unit
) {
    val palette = LocalFocusPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenFocusSanctuary)
                .padding(vertical = 4.dp, horizontal = 4.dp)
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = clockLabel,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.accent
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
                Text(
                    text = "Supernova Offline • ${todayMinutes}m focused • $allowedAppsCount allowed",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right-side Quick Focus Sanctuary Launch Pill
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .iosSpringClick(onClick = onOpenFocusSanctuary)
                .testTag("supernova_focus_glance_pill"),
            shape = RoundedCornerShape(20.dp),
            color = palette.surface.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(palette.accent, palette.coral))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
            }
        }
    }
}

/**
 * Supernova Persistent Bottom Dock Search Bar (Nova / Supernova / Lawnchair signature bottom search pill)
 */
@Composable
private fun SupernovaPersistentDockSearchBar(
    isEditMode: Boolean,
    onOpenSearch: () -> Unit,
    onOpenFocusSanctuary: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onOpenSupernovaSettings: () -> Unit
) {
    val palette = LocalFocusPalette.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color.Black.copy(alpha = 0.25f)
            ),
        shape = RoundedCornerShape(28.dp),
        color = palette.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, palette.specularBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Search & Calculator Trigger
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
                    .testTag("home_spotlight_trigger"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Supernova Search & Calculator",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = "Search apps or calculate...",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Quick Focus Sanctuary Icon Button
            Surface(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .iosSpringClick(onClick = onOpenFocusSanctuary),
                shape = CircleShape,
                color = palette.accent.copy(alpha = 0.16f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Focus Shield Sanctuary",
                        tint = palette.accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Supernova App Drawer Button
            Surface(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .iosSpringClick(onClick = onOpenAppDrawer)
                    .testTag("open_app_library_pill"),
                shape = CircleShape,
                color = palette.elevated
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = "Open Supernova App Drawer",
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Supernova Launcher Settings Button
            Surface(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .iosSpringClick(onClick = onOpenSupernovaSettings)
                    .testTag("home_realme_edit_button"),
                shape = CircleShape,
                color = if (isEditMode) palette.accent else palette.elevated
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Supernova Home Settings",
                        tint = if (isEditMode) Color.White else palette.inkSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

/**
 * Supernova Launcher Settings & Home Customization Overlay (Opened on Long-Press Home Screen or Gear Icon)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupernovaHomeSettingsOverlay(
    prefs: LauncherPreferences,
    isEditMode: Boolean,
    hasActiveWidget: Boolean,
    onDismiss: () -> Unit,
    onSetGridColumns: (Int) -> Unit,
    onSetIconPack: (LauncherIconPack) -> Unit,
    onSetIconSize: (LauncherIconSize) -> Unit,
    onSetShowAppLabels: (Boolean) -> Unit,
    onSetDrawerStyle: (SupernovaDrawerStyle) -> Unit,
    onSetDrawerSort: (SupernovaDrawerSort) -> Unit,
    onSetSearchBarPosition: (SupernovaSearchBarPosition) -> Unit,
    onSetDoubleTapAction: (SupernovaDoubleTapAction) -> Unit,
    onSetLockDesktopLayout: (Boolean) -> Unit,
    onSetWallpaperStyle: (LauncherWallpaperStyle) -> Unit,
    onSetShowSmartFolders: (Boolean) -> Unit,
    onSetShowHiddenApps: (Boolean) -> Unit,
    onOpenHiddenAppsChecklist: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onCreateFolder: () -> Unit,
    onAddOrRemoveWidget: () -> Unit,
    onAutoOrganize: () -> Unit,
    onToggleEditMode: () -> Unit,
    onOpenFocusSanctuary: () -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }
    val palette = LocalFocusPalette.current

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss),
        color = palette.canvas.copy(alpha = 0.88f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(18.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            GlassObsidianCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .clickable(enabled = false) {},
                cornerRadius = 28.dp,
                accentBorderColor = palette.accent.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 580.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Supernova Launcher Settings",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "100% Offline • Zero Network Permissions • Focus Modified",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.emerald
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Supernova Settings",
                                tint = palette.inkPrimary
                            )
                        }
                    }

                    // Quick Desktop Actions Row
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            EditActionChip(
                                label = if (prefs.lockDesktopLayout) "Desktop Locked" else "Lock Desktop",
                                icon = Icons.Rounded.Lock,
                                highlighted = prefs.lockDesktopLayout,
                                onClick = { onSetLockDesktopLayout(!prefs.lockDesktopLayout) }
                            )
                        }
                        item {
                            EditActionChip(
                                label = if (isEditMode) "Exit Swap Mode" else "Edit / Swap Icons",
                                icon = Icons.Rounded.Edit,
                                highlighted = isEditMode,
                                onClick = onToggleEditMode
                            )
                        }
                        item {
                            EditActionChip(
                                label = "+ New Folder",
                                icon = Icons.Rounded.CreateNewFolder,
                                onClick = onCreateFolder
                            )
                        }
                        item {
                            EditActionChip(
                                label = if (hasActiveWidget) "Remove Widget" else "+ Android Widget",
                                icon = Icons.Rounded.Widgets,
                                highlighted = hasActiveWidget,
                                onClick = onAddOrRemoveWidget
                            )
                        }
                        item {
                            EditActionChip(
                                label = "Hidden Apps (${prefs.hiddenPackages.size})",
                                icon = Icons.Rounded.VisibilityOff,
                                highlighted = prefs.hiddenPackages.isNotEmpty(),
                                onClick = onOpenHiddenAppsChecklist
                            )
                        }
                        item {
                            EditActionChip(
                                label = "Backup & Restore",
                                icon = Icons.Rounded.FactCheck,
                                onClick = onOpenBackupRestore
                            )
                        }
                        item {
                            EditActionChip(
                                label = "Auto-Sort Home",
                                icon = Icons.Rounded.AutoAwesome,
                                onClick = onAutoOrganize
                            )
                        }
                        item {
                            EditActionChip(
                                label = "Focus Sanctuary",
                                icon = Icons.Rounded.Shield,
                                onClick = onOpenFocusSanctuary
                            )
                        }
                    }

                    // 1. App Drawer Layout Style (Grid | A-Z List | Pages) + Sort Mode
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "APP DRAWER LAYOUT & SORTING",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            letterSpacing = 0.9.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SupernovaDrawerStyle.entries.forEach { style ->
                                val selected = prefs.drawerStyle == style
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetDrawerStyle(style) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accent else palette.elevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                ) {
                                    Text(
                                        text = style.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else palette.inkPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SupernovaDrawerSort.entries) { sortMode ->
                                val selected = prefs.drawerSort == sortMode
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetDrawerSort(sortMode) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accent else palette.elevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                ) {
                                    Text(
                                        text = sortMode.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else palette.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 2. Search Bar Placement & Double-Tap Gesture
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DOCK SEARCH BAR PLACEMENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            letterSpacing = 0.9.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SupernovaSearchBarPosition.entries.forEach { pos ->
                                val selected = prefs.searchBarPosition == pos
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetSearchBarPosition(pos) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accent else palette.elevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                ) {
                                    Text(
                                        text = pos.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else palette.inkPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DOUBLE-TAP HOME GESTURE",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            letterSpacing = 0.9.sp
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SupernovaDoubleTapAction.entries) { action ->
                                val selected = prefs.doubleTapAction == action
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetDoubleTapAction(action) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accent else palette.elevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                ) {
                                    Text(
                                        text = action.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else palette.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Desktop Grid Columns & Icon Size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "HOME GRID",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                letterSpacing = 0.9.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(4, 5).forEach { cols ->
                                    val selected = prefs.gridColumns == cols
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSetGridColumns(cols) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) palette.accent else palette.elevated,
                                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                    ) {
                                        Text(
                                            text = "${cols}×4",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else palette.inkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1.4f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ICON SIZE",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                letterSpacing = 0.9.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LauncherIconSize.entries.forEach { size ->
                                    val selected = prefs.iconSize == size
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSetIconSize(size) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) palette.accent else palette.elevated,
                                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                    ) {
                                        Text(
                                            text = size.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else palette.inkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Adaptive Icon Shape (Nova Squircle | Adaptive Circle | Frosted | Mono)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ADAPTIVE ICON SHAPE",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            letterSpacing = 0.9.sp
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LauncherIconPack.entries) { pack ->
                                val selected = prefs.iconPack == pack
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetIconPack(pack) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accent else palette.elevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                ) {
                                    Text(
                                        text = pack.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else palette.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 5. Supernova Wallpaper Theme
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "SUPERNOVA WALLPAPER",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            letterSpacing = 0.9.sp
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LauncherWallpaperStyle.entries) { wp ->
                                val selected = prefs.wallpaperStyle == wp
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetWallpaperStyle(wp) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accent else palette.elevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                ) {
                                    Text(
                                        text = wp.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else palette.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 6. Toggles: Show App Labels, Smart Folders, Show Hidden Apps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditActionChip(
                            label = if (prefs.showAppLabels) "Labels: ON" else "Labels: OFF",
                            icon = null,
                            highlighted = prefs.showAppLabels,
                            onClick = { onSetShowAppLabels(!prefs.showAppLabels) }
                        )
                        EditActionChip(
                            label = if (prefs.showSmartFolders) "Folders: ON" else "Folders: OFF",
                            icon = Icons.Rounded.Folder,
                            highlighted = prefs.showSmartFolders,
                            onClick = { onSetShowSmartFolders(!prefs.showSmartFolders) }
                        )
                        EditActionChip(
                            label = if (prefs.showHiddenAppsInDrawer) {
                                "Hidden Vault: ON (${prefs.hiddenPackages.size})"
                            } else {
                                "Hidden Vault: OFF (${prefs.hiddenPackages.size})"
                            },
                            icon = if (prefs.showHiddenAppsInDrawer) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            highlighted = prefs.showHiddenAppsInDrawer,
                            onClick = { onSetShowHiddenApps(!prefs.showHiddenAppsInDrawer) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Multi-layered GPU Wallpaper Canvas with smooth horizontal page-swipe parallax.
 * Caches native RadialGradient shaders via drawWithCache and translates the canvas during draw
 * so swiping across Home pages allocates ZERO native shader objects per frame!
 */
@Composable
private fun LauncherWallpaperBackdrop(
    style: LauncherWallpaperStyle,
    isLight: Boolean,
    pageOffsetProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val baseBrush = remember(style, isLight) { wallpaperBrush(style, isLight) }
    val primaryOrbColor = remember(style, isLight, palette) {
        if (isLight || style == LauncherWallpaperStyle.FROSTED_PEARL) {
            Color(0xFF96B7FF).copy(alpha = 0.36f)
        } else {
            when (style) {
                LauncherWallpaperStyle.IOS_CUPERTINO -> Color(0xFF7B61FF).copy(alpha = 0.32f)
                LauncherWallpaperStyle.REALME_UI_6 -> Color(0xFF00B4D8).copy(alpha = 0.28f)
                LauncherWallpaperStyle.AURORA_MESH -> Color(0xFFD946EF).copy(alpha = 0.30f)
                LauncherWallpaperStyle.EMERALD_SILK -> Color(0xFF10B981).copy(alpha = 0.28f)
                LauncherWallpaperStyle.FROSTED_PEARL -> Color(0xFF96B7FF).copy(alpha = 0.36f)
            }
        }
    }
    val secondaryOrbColor = remember(style, isLight, palette) {
        if (isLight || style == LauncherWallpaperStyle.FROSTED_PEARL) {
            Color(0xFFC4B5FD).copy(alpha = 0.30f)
        } else {
            when (style) {
                LauncherWallpaperStyle.IOS_CUPERTINO -> Color(0xFFFF4D7D).copy(alpha = 0.22f)
                LauncherWallpaperStyle.REALME_UI_6 -> Color(0xFF6366F1).copy(alpha = 0.25f)
                LauncherWallpaperStyle.AURORA_MESH -> Color(0xFF6366F1).copy(alpha = 0.26f)
                LauncherWallpaperStyle.EMERALD_SILK -> Color(0xFF06B6D4).copy(alpha = 0.22f)
                LauncherWallpaperStyle.FROSTED_PEARL -> Color(0xFFC4B5FD).copy(alpha = 0.30f)
            }
        }
    }

    Box(
        modifier = modifier
            .background(baseBrush)
            .drawWithCache {
                val orb1Base = Offset(size.width * 0.22f, size.height * 0.18f)
                val orb1Radius = (size.minDimension * 0.72f).coerceAtLeast(1f)
                val orb1Brush = Brush.radialGradient(
                    colors = listOf(primaryOrbColor, Color.Transparent),
                    center = orb1Base,
                    radius = orb1Radius
                )

                val orb2Base = Offset(size.width * 0.82f, size.height * 0.46f)
                val orb2Radius = (size.minDimension * 0.65f).coerceAtLeast(1f)
                val orb2Brush = Brush.radialGradient(
                    colors = listOf(secondaryOrbColor, Color.Transparent),
                    center = orb2Base,
                    radius = orb2Radius
                )

                val orb3Base = Offset(size.width * 0.34f, size.height * 0.82f)
                val orb3Radius = (size.minDimension * 0.60f).coerceAtLeast(1f)
                val orb3Brush = Brush.radialGradient(
                    colors = listOf(primaryOrbColor.copy(alpha = 0.18f), Color.Transparent),
                    center = orb3Base,
                    radius = orb3Radius
                )

                onDrawBehind {
                    val pageOffset = pageOffsetProvider()
                    val parallaxShiftX = -pageOffset * size.width * 0.12f

                    withTransform({ translate(left = parallaxShiftX, top = 0f) }) {
                        drawCircle(
                            brush = orb1Brush,
                            radius = orb1Radius,
                            center = orb1Base
                        )
                    }
                    withTransform({ translate(left = parallaxShiftX * 0.75f, top = 0f) }) {
                        drawCircle(
                            brush = orb2Brush,
                            radius = orb2Radius,
                            center = orb2Base
                        )
                    }
                    withTransform({ translate(left = parallaxShiftX * 0.5f, top = 0f) }) {
                        drawCircle(
                            brush = orb3Brush,
                            radius = orb3Radius,
                            center = orb3Base
                        )
                    }
                }
            }
    )
}

/**
 * Floating 120 FPS Elevated Ghost Icon rendered under the user's finger during Hold-and-Move
 */
@Composable
private fun FloatingDraggedAppGhost(
    app: InstalledAppInfo,
    prefs: LauncherPreferences,
    fingerInRoot: Offset
) {
    val palette = LocalFocusPalette.current
    val density = LocalDensity.current
    val iconBoxDp = prefs.iconSize.sizeDp.dp
    val halfSizePx = with(density) { (iconBoxDp / 2).toPx() }
    val cornerShape = RoundedCornerShape(percent = prefs.iconPack.cornerPercent)
    val iconBitmap = remember(app.packageName) { AppIconCache.getCached(app.packageName) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = fingerInRoot.x - halfSizePx
                translationY = fingerInRoot.y - halfSizePx * 1.25f
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .size(iconBoxDp)
                    .graphicsLayer {
                        scaleX = 1.18f
                        scaleY = 1.18f
                    }
                    .shadow(18.dp, cornerShape),
                shape = cornerShape,
                color = if (app.isFocusVirtualApp) Color.Transparent else palette.elevated,
                border = BorderStroke(2.dp, palette.gold)
            ) {
                if (app.isFocusVirtualApp) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(palette.accent, palette.accentDeep, palette.coral)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(iconBoxDp * 0.48f)
                        )
                    }
                } else if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.label,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(cornerShape)
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.label,
                            tint = palette.accent,
                            modifier = Modifier.size(iconBoxDp * 0.46f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Realme UI 6.0 Inspired Home Screen Edit Toolbar
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealmeLauncherEditToolbar(
    selectedApp: InstalledAppInfo?,
    isDraggingLive: Boolean,
    totalPages: Int,
    currentPage: Int,
    showSmartFolders: Boolean,
    hasActiveWidget: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onMoveToPage: (Int) -> Unit,
    onAssignFolder: () -> Unit,
    onCreateFolder: () -> Unit,
    onToggleFolders: () -> Unit,
    onAddOrRemoveWidget: () -> Unit,
    onAutoOrganize: () -> Unit,
    onClearSelection: () -> Unit
) {
    val palette = LocalFocusPalette.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .testTag("realme_edit_toolbar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selectedApp != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isDraggingLive) {
                            "Dragging \"${selectedApp.label}\" • Move over any icon, folder, dock, or screen edge"
                        } else {
                            "Moving \"${selectedApp.label}\" • Hold & drag any icon or tap to swap"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        modifier = Modifier.clickable(onClick = onClearSelection)
                    )
                }

                if (!isDraggingLive) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            EditActionChip(
                                label = "◄ Left",
                                icon = null,
                                onClick = onMoveLeft
                            )
                        }
                        item {
                            EditActionChip(
                                label = "Right ►",
                                icon = null,
                                onClick = onMoveRight
                            )
                        }
                        items(totalPages) { pageIdx ->
                            EditActionChip(
                                label = "Page ${pageIdx + 1}",
                                icon = null,
                                highlighted = pageIdx == currentPage,
                                onClick = { onMoveToPage(pageIdx) }
                            )
                        }
                        if (!selectedApp.isFocusVirtualApp) {
                            item {
                                EditActionChip(
                                    label = "To Folder",
                                    icon = Icons.Rounded.Folder,
                                    onClick = onAssignFolder
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Home Screen Edit • Hold & drag any app to move",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        modifier = Modifier.clickable(onClick = onClearSelection)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        EditActionChip(
                            label = "+ Folder",
                            icon = Icons.Rounded.CreateNewFolder,
                            onClick = onCreateFolder
                        )
                    }
                    item {
                        EditActionChip(
                            label = if (hasActiveWidget) "Remove Widget" else "+ Android Widget",
                            icon = Icons.Rounded.Widgets,
                            highlighted = hasActiveWidget,
                            onClick = onAddOrRemoveWidget
                        )
                    }
                    item {
                        EditActionChip(
                            label = "Auto-Organize",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = onAutoOrganize
                        )
                    }
                    item {
                        EditActionChip(
                            label = if (showSmartFolders) "Folders: ON" else "Folders: OFF",
                            icon = Icons.Rounded.Folder,
                            highlighted = showSmartFolders,
                            onClick = onToggleFolders
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) palette.accent else palette.elevated,
        border = BorderStroke(1.dp, if (highlighted) palette.accent else palette.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) Color.White else palette.accent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) Color.White else palette.inkPrimary
            )
        }
    }
}

/**
 * Native Android System Widget Host Card (`AppWidgetHostView`)
 */
@Composable
private fun AndroidSystemWidgetHostCard(
    appWidgetId: Int,
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    onReplaceWidget: () -> Unit,
    onRemoveWidget: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val widgetInfo = remember(appWidgetId) {
        try {
            appWidgetManager.getAppWidgetInfo(appWidgetId)
        } catch (_: Exception) {
            null
        }
    }

    if (widgetInfo == null) return

    GlassObsidianCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_android_appwidget_card"),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ANDROID WIDGET",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    letterSpacing = 0.8.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onReplaceWidget)
                    )
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.coral,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onRemoveWidget)
                    )
                }
            }
            AndroidView(
                factory = { ctx ->
                    appWidgetHost.createView(ctx.applicationContext, appWidgetId, widgetInfo).apply {
                        setAppWidget(appWidgetId, widgetInfo)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 180.dp)
            )
        }
    }
}

/**
 * Supernova Circular / Adaptive 2x2 Mini-Icon Folder Bubble (Supports Hold-and-Drop!)
 */
@Composable
private fun LauncherFolderTile(
    folder: LauncherFolderGroup,
    prefs: LauncherPreferences,
    isDropTargetHighlighted: Boolean = false,
    trackDragBounds: Boolean = false,
    onClick: () -> Unit,
    onPositionedInRoot: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val iconBoxDp = prefs.iconSize.sizeDp.dp
    val cornerShape = remember(prefs.iconPack.cornerPercent) {
        RoundedCornerShape(percent = prefs.iconPack.cornerPercent.coerceAtLeast(36))
    }
    val previewApps = remember(folder.apps) { folder.apps.take(4) }
    val scale by animateFloatAsState(
        targetValue = if (isDropTargetHighlighted) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "folder_drop_scale"
    )

    Column(
        modifier = modifier
            .then(
                if (trackDragBounds && onPositionedInRoot != null) {
                    Modifier.onGloballyPositioned { coords ->
                        onPositionedInRoot(coords.boundsInRoot())
                    }
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("home_folder_${folder.name}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(iconBoxDp),
            shape = cornerShape,
            color = if (isDropTargetHighlighted) {
                palette.accent.copy(alpha = 0.32f)
            } else {
                palette.surface.copy(alpha = 0.64f)
            },
            border = BorderStroke(
                width = if (isDropTargetHighlighted) 2.dp else 1.dp,
                color = if (isDropTargetHighlighted) palette.gold else palette.accent.copy(alpha = 0.35f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (colIdx in 0..1) {
                            val itemIdx = rowIdx * 2 + colIdx
                            val miniApp = previewApps.getOrNull(itemIdx)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (miniApp != null) {
                                    MiniFolderAppIcon(app = miniApp, size = 19.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (prefs.showAppLabels) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MiniFolderAppIcon(
    app: InstalledAppInfo,
    size: Dp
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    var iconBitmap by remember(app.packageName) {
        mutableStateOf(AppIconCache.getCached(app.packageName))
    }
    LaunchedEffect(app.packageName) {
        if (iconBitmap == null && !app.isFocusVirtualApp) {
            iconBitmap = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    if (app.isFocusVirtualApp) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(size * 0.75f)
        )
    } else if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap!!,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(4.dp))
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(size * 0.7f)
        )
    }
}

/**
 * Frosted Glass Folder Popup Sheet
 */
@Composable
private fun LauncherFolderPopupOverlay(
    folder: LauncherFolderGroup,
    prefs: LauncherPreferences,
    onDismiss: () -> Unit,
    onAppClick: (InstalledAppInfo) -> Unit,
    onRemoveFromFolder: (InstalledAppInfo) -> Unit,
    onDeleteFolder: (() -> Unit)?
) {
    BackHandler(enabled = true) { onDismiss() }
    val palette = LocalFocusPalette.current
    val rows = remember(folder.apps) { folder.apps.chunked(4) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss),
        color = palette.canvas.copy(alpha = 0.88f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(22.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassObsidianCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clickable(enabled = false) {},
                cornerRadius = 28.dp,
                accentBorderColor = palette.specularBorder
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "${folder.apps.size} apps • Tap to launch",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        if (onDeleteFolder != null) {
                            IconButton(onClick = onDeleteFolder) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete Folder",
                                    tint = palette.coral
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Folder",
                                tint = palette.inkPrimary
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rows.forEach { rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowApps.forEach { app ->
                                    LauncherAppIconTile(
                                        app = app,
                                        prefs = prefs,
                                        isEditMode = false,
                                        isSwapSelected = false,
                                        isPinnedInDock = false,
                                        onClick = { onAppClick(app) },
                                        onToggleAllowed = {},
                                        onTogglePinDock = {},
                                        onStartSwap = {},
                                        onMoveStep = {},
                                        onAssignFolder = { onRemoveFromFolder(app) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat((4 - rowApps.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private class TileLayoutRef(
    var coords: androidx.compose.ui.layout.LayoutCoordinates? = null
)

/**
 * 120 FPS Rounded-Square Application Icon Tile with Native Hold-and-Move (`detectDragGesturesAfterLongPress`),
 * zero-subcomposition Box container, and zero per-frame coordinate calculations while swiping pages.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherAppIconTile(
    app: InstalledAppInfo,
    prefs: LauncherPreferences,
    isEditMode: Boolean,
    isSwapSelected: Boolean,
    isBeingDragged: Boolean = false,
    isPinnedInDock: Boolean,
    showQuickMenu: Boolean = false,
    onDismissQuickMenu: (() -> Unit)? = null,
    onClick: () -> Unit,
    onCoordsUpdated: ((androidx.compose.ui.layout.LayoutCoordinates) -> Unit)? = null,
    onHoldDragStart: ((Offset) -> Unit)? = null,
    onHoldDragMove: ((Offset) -> Unit)? = null,
    onHoldDragEnd: ((Float) -> Unit)? = null,
    onToggleAllowed: () -> Unit,
    onTogglePinDock: () -> Unit,
    onStartSwap: () -> Unit,
    onMoveStep: (Int) -> Unit,
    onAssignFolder: () -> Unit,
    onRenameApp: (() -> Unit)? = null,
    isHiddenInLauncher: Boolean = false,
    onToggleHidden: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var localContextMenu by remember { mutableStateOf(false) }
    val isMenuExpanded = showQuickMenu || localContextMenu
    val displayLabel = prefs.customAppLabels[app.packageName] ?: app.label

    fun closeMenu() {
        localContextMenu = false
        onDismissQuickMenu?.invoke()
    }

    val layoutRef = remember { TileLayoutRef() }
    val currentOnHoldDragStart by rememberUpdatedState(onHoldDragStart)
    val currentOnHoldDragMove by rememberUpdatedState(onHoldDragMove)
    val currentOnHoldDragEnd by rememberUpdatedState(onHoldDragEnd)

    var iconBitmap by remember(app.packageName) {
        mutableStateOf(AppIconCache.getCached(app.packageName))
    }
    LaunchedEffect(app.packageName) {
        if (iconBitmap == null && !app.isFocusVirtualApp) {
            iconBitmap = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    val tileScale by animateFloatAsState(
        targetValue = when {
            isBeingDragged -> 0.86f
            isSwapSelected -> 1.08f
            isEditMode -> 0.96f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "app_tile_scale"
    )
    val tileAlpha by animateFloatAsState(
        targetValue = if (isBeingDragged) 0.32f else 1f,
        animationSpec = tween(120),
        label = "app_tile_alpha"
    )

    val iconBoxDp = prefs.iconSize.sizeDp.dp
    val cornerShape = remember(prefs.iconPack.cornerPercent) {
        RoundedCornerShape(percent = prefs.iconPack.cornerPercent)
    }
    val monoColorFilter = remember(prefs.iconPack) {
        if (prefs.iconPack == LauncherIconPack.MINIMAL_MONO) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else null
    }
    val focusTileBrush = remember(palette) {
        Brush.linearGradient(listOf(palette.accent, palette.accentDeep, palette.coral))
    }

    Box(
        modifier = if (onCoordsUpdated != null || onHoldDragStart != null) {
            modifier.onGloballyPositioned { coords ->
                layoutRef.coords = coords
                onCoordsUpdated?.invoke(coords)
            }
        } else {
            modifier
        },
        contentAlignment = Alignment.TopCenter
    ) {
        val gestureModifier = if (onHoldDragStart != null && onHoldDragMove != null && onHoldDragEnd != null) {
            Modifier
                .clickable(onClick = onClick)
                .pointerInput(app.packageName) {
                    var currentFingerLocal = Offset.Zero
                    var accumulatedDistancePx = 0f
                    var originAtDragStart = Offset.Zero
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            currentFingerLocal = startOffset
                            accumulatedDistancePx = 0f
                            val liveCoords = layoutRef.coords
                            originAtDragStart = if (liveCoords != null && liveCoords.isAttached) {
                                liveCoords.positionInRoot()
                            } else {
                                Offset.Zero
                            }
                            currentOnHoldDragStart?.invoke(originAtDragStart + startOffset)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            currentFingerLocal += dragAmount
                            accumulatedDistancePx += dragAmount.getDistance()
                            val liveCoords = layoutRef.coords
                            if (liveCoords != null && liveCoords.isAttached) {
                                originAtDragStart = liveCoords.positionInRoot()
                            }
                            currentOnHoldDragMove?.invoke(originAtDragStart + currentFingerLocal)
                        },
                        onDragEnd = {
                            currentOnHoldDragEnd?.invoke(accumulatedDistancePx)
                        },
                        onDragCancel = {
                            currentOnHoldDragEnd?.invoke(accumulatedDistancePx)
                        }
                    )
                }
        } else {
            Modifier.combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    localContextMenu = true
                }
            )
        }

        // Supernova Frameless Adaptive Icon Rendering (No heavy dark box behind every app icon unless Frosted Badge is selected)
        val useFrostedContainer = prefs.iconPack == LauncherIconPack.FROSTED_GLASS
        val showEditBorder = isSwapSelected || isEditMode
        val editBorderColor = if (isSwapSelected) palette.gold else palette.accent.copy(alpha = 0.75f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = tileScale
                    scaleY = tileScale
                    alpha = tileAlpha
                }
                .clip(RoundedCornerShape(16.dp))
                .then(gestureModifier)
                .padding(vertical = 3.dp, horizontal = 2.dp)
                .testTag("home_app_${app.packageName}"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(iconBoxDp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(
                            elevation = if (app.isFocusVirtualApp || useFrostedContainer) 6.dp else 3.dp,
                            shape = cornerShape,
                            ambientColor = Color.Black.copy(alpha = 0.35f)
                        )
                        .clip(cornerShape)
                        .then(
                            when {
                                app.isFocusVirtualApp -> Modifier.background(focusTileBrush)
                                useFrostedContainer -> Modifier.background(palette.surface.copy(alpha = 0.76f))
                                else -> Modifier
                            }
                        )
                        .then(
                            if (showEditBorder) {
                                Modifier.border(2.dp, editBorderColor, cornerShape)
                            } else if (app.isFocusVirtualApp || useFrostedContainer) {
                                Modifier.border(1.dp, palette.specularBorder, cornerShape)
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (app.isFocusVirtualApp) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Open Focus App",
                            tint = Color.White,
                            modifier = Modifier.size(iconBoxDp * 0.48f)
                        )
                    } else if (iconBitmap != null) {
                        val imgPad = if (useFrostedContainer) 6.dp else 0.dp
                        Image(
                            bitmap = iconBitmap!!,
                            contentDescription = app.label,
                            colorFilter = monoColorFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(imgPad)
                                .clip(cornerShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.surface.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = app.label,
                                tint = palette.accent,
                                modifier = Modifier.size(iconBoxDp * 0.46f)
                            )
                        }
                    }
                }

                if (app.isAllowed) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(1.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (app.isFocusVirtualApp) palette.gold else palette.emerald)
                            .border(1.2.dp, palette.canvas, CircleShape)
                    )
                }
            }

            if (prefs.showAppLabels) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (app.isFocusVirtualApp) FontWeight.Bold else FontWeight.Medium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (isMenuExpanded) {
            DropdownMenu(
                expanded = true,
                onDismissRequest = { closeMenu() },
                modifier = Modifier.background(palette.surface)
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (app.isFocusVirtualApp) "Open Focus App" else "Open $displayLabel",
                            color = palette.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (app.isFocusVirtualApp) Icons.Rounded.Lock else Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = palette.accent
                        )
                    },
                    onClick = {
                        closeMenu()
                        onClick()
                    }
                )

                if (!app.isFocusVirtualApp) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (app.isAllowed) "Block during Focus Mode" else "Allow during Focus Mode",
                                color = if (app.isAllowed) palette.coral else palette.emerald
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (app.isAllowed) palette.coral else palette.emerald
                            )
                        },
                        onClick = {
                            closeMenu()
                            onToggleAllowed()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Move to Folder...", color = palette.inkPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = palette.accent
                            )
                        },
                        onClick = {
                            closeMenu()
                            onAssignFolder()
                        }
                    )
                }

                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isPinnedInDock) "Remove from Floating Dock" else "Pin to Floating Dock",
                            color = palette.inkPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = palette.accent
                        )
                    },
                    onClick = {
                        closeMenu()
                        onTogglePinDock()
                    }
                )

                DropdownMenuItem(
                    text = { Text("Edit Home / Move Across Pages", color = palette.inkPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = palette.gold
                        )
                    },
                    onClick = {
                        closeMenu()
                        onStartSwap()
                    }
                )

                DropdownMenuItem(
                    text = { Text("Move Left in Grid", color = palette.inkPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = palette.inkSecondary
                        )
                    },
                    onClick = {
                        closeMenu()
                        onMoveStep(-1)
                    }
                )

                DropdownMenuItem(
                    text = { Text("Move Right in Grid", color = palette.inkPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = palette.inkSecondary
                        )
                    },
                    onClick = {
                        closeMenu()
                        onMoveStep(1)
                    }
                )

                if (!app.isFocusVirtualApp) {
                    if (onRenameApp != null) {
                        DropdownMenuItem(
                            text = { Text("Rename App Label...", color = palette.inkPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = palette.accent
                                )
                            },
                            onClick = {
                                closeMenu()
                                onRenameApp()
                            }
                        )
                    }

                    if (onToggleHidden != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isHiddenInLauncher) "Unhide App in Launcher" else "Hide App from Home Grid",
                                    color = palette.inkPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isHiddenInLauncher) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = palette.accent
                                )
                            },
                            onClick = {
                                closeMenu()
                                onToggleHidden()
                            }
                        )
                    }

                    DropdownMenuItem(
                        text = { Text("System App Info", color = palette.inkSecondary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = palette.inkSecondary
                            )
                        },
                        onClick = {
                            closeMenu()
                            try {
                                PermissionHelper.markExternalNavigation()
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", app.packageName, null)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Uninstall App", color = palette.coral) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = palette.coral
                            )
                        },
                        onClick = {
                            closeMenu()
                            try {
                                PermissionHelper.markExternalNavigation()
                                val intent = Intent(Intent.ACTION_DELETE).apply {
                                    data = Uri.fromParts("package", app.packageName, null)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Supernova Multi-Page Floating Dock (Supports up to 2 swipeable pages of 4 favorite apps = 8 dock slots total)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SupernovaMultiPageDock(
    dockApps: List<InstalledAppInfo>,
    prefs: LauncherPreferences,
    isDropTargetHighlighted: Boolean = false,
    onAppClick: (InstalledAppInfo) -> Unit,
    onPositionedInRoot: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cornerShape = RoundedCornerShape(percent = prefs.iconPack.cornerPercent)
    val dockPages = remember(dockApps) {
        val pages = dockApps.take(8).chunked(4)
        if (pages.isEmpty()) listOf(emptyList()) else pages
    }
    val dockPagerState = rememberPagerState(initialPage = 0, pageCount = { dockPages.size })

    val dockScale by animateFloatAsState(
        targetValue = if (isDropTargetHighlighted) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 460f),
        label = "dock_drop_scale"
    )

    // Supernova Clean Frameless Multi-Page Dock Row
    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                onPositionedInRoot?.invoke(coords.boundsInRoot())
            }
            .graphicsLayer {
                scaleX = dockScale
                scaleY = dockScale
            }
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (isDropTargetHighlighted) {
                    palette.accent.copy(alpha = 0.24f)
                } else {
                    palette.surface.copy(alpha = 0.34f)
                }
            )
            .then(
                if (isDropTargetHighlighted) {
                    Modifier.border(1.5.dp, palette.gold, RoundedCornerShape(24.dp))
                } else {
                    Modifier
                }
            )
            .testTag("floating_ios_dock")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalPager(
                state = dockPagerState,
                modifier = Modifier.fillMaxWidth()
            ) { pageIdx ->
                val pageDockApps = dockPages.getOrNull(pageIdx).orEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pageDockApps.forEach { app ->
                        var iconBitmap by remember(app.packageName) {
                            mutableStateOf(AppIconCache.getCached(app.packageName))
                        }
                        LaunchedEffect(app.packageName) {
                            if (iconBitmap == null && !app.isFocusVirtualApp) {
                                iconBitmap = AppIconCache.loadIcon(context, app.packageName)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .shadow(4.dp, cornerShape, ambientColor = Color.Black.copy(alpha = 0.3f))
                                .clip(cornerShape)
                                .iosSpringClick { onAppClick(app) }
                                .testTag("dock_app_${app.packageName}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (app.isFocusVirtualApp) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(palette.accent, palette.accentDeep, palette.coral)
                                            )
                                        )
                                        .border(1.dp, palette.specularBorder, cornerShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Open Focus App",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else if (iconBitmap != null) {
                                Image(
                                    bitmap = iconBitmap!!,
                                    contentDescription = app.label,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(cornerShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(palette.surface.copy(alpha = 0.85f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = app.label,
                                        tint = palette.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (dockPages.size > 1) {
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(dockPages.size) { idx ->
                        val active = dockPagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .height(4.dp)
                                .width(if (active) 14.dp else 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) palette.accent else palette.inkSecondary.copy(alpha = 0.35f)
                                )
                                .clickable {
                                    scope.launch { dockPagerState.animateScrollToPage(idx) }
                                }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vertically Scrollable Focus Mode Sanctuary (Tab 1 inside the Focus App):
 * Preserves all 8 layout, stepper, preset, task selector, statistics, and bottom button fixes,
 * and shows a clean "Launcher" button to return to the Android Home Screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusSanctuaryScreen(
    uiState: FocusUiState,
    tasks: List<StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    onReturnToHomeLauncher: () -> Unit,
    onSetHours: (Int) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onApplyPreset: (Int, Int, Int, Int) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit,
    onSelectTask: (Long?) -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onStartFocus: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    var showCustomTimerControls by remember { mutableStateOf(true) }
    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showMissingPermDialog by remember { mutableStateOf(false) }

    val currentTimeMs = System.currentTimeMillis()
    val endTimeLabel = remember(currentTimeMs, uiState.selectedHours, uiState.selectedMinutes) {
        val endMs = currentTimeMs + uiState.totalSelectedMinutes * 60_000L
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(endMs))
    }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row with Back to Home Launcher Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(palette.accent, palette.accentDeep, palette.coral)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Focus Mode Sanctuary",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Strict Anti-Tamper & Call-Safe Study Lock",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onReturnToHomeLauncher)
                        .testTag("close_focus_sanctuary_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = "Return to Home Launcher",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Launcher",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                    }
                }
            }

            // Main Focus Configuration Card
            GlassObsidianCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Top Duration Summary + Hide/Show Steppers Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SESSION DURATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                letterSpacing = 1.1.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            FlowRow(
                                verticalArrangement = Arrangement.Center,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (fontScale >= 1.35f) 22.sp else 26.sp,
                                    color = palette.inkPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = palette.gold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Ends $endTimeLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCustomTimerControls = !showCustomTimerControls
                                }
                                .testTag("toggle_steppers_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (showCustomTimerControls) palette.accent.copy(alpha = 0.22f) else palette.elevated,
                            border = BorderStroke(
                                1.dp,
                                if (showCustomTimerControls) palette.accent else palette.border
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (showCustomTimerControls) "Hide Steppers" else "Show Steppers",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }

                    // 1. Duration Presets (25m, 50m, 1h 30m, 2h) — Responsive, Zero Horizontal Overflow
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val wrapPresets = maxWidth < 290.dp || fontScale >= 1.3f
                        if (wrapPresets) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                STUDY_PRESETS.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { preset ->
                                            PresetOptionPill(
                                                preset = preset,
                                                selected = uiState.selectedHours == preset.hours &&
                                                    uiState.selectedMinutes == preset.minutes,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onApplyPreset(
                                                        preset.hours,
                                                        preset.minutes,
                                                        preset.workMin,
                                                        preset.breakMin
                                                    )
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                STUDY_PRESETS.forEach { preset ->
                                    PresetOptionPill(
                                        preset = preset,
                                        selected = uiState.selectedHours == preset.hours &&
                                            uiState.selectedMinutes == preset.minutes,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onApplyPreset(
                                                preset.hours,
                                                preset.minutes,
                                                preset.workMin,
                                                preset.breakMin
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // 2. Hours and Minutes Steppers + Pomodoro Interval Toggle
                    AnimatedVisibility(
                        visible = showCustomTimerControls,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val stackVertically = maxWidth < 275.dp || fontScale >= 1.45f
                                if (stackVertically) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        DurationStepperUnit(
                                            value = uiState.selectedHours,
                                            label = "Hours",
                                            onDecrement = { onSetHours(uiState.selectedHours - 1) },
                                            onIncrement = { onSetHours(uiState.selectedHours + 1) },
                                            decrementTag = "hours_minus_button",
                                            incrementTag = "hours_plus_button",
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        DurationStepperUnit(
                                            value = uiState.selectedMinutes,
                                            label = "Minutes",
                                            onDecrement = {
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes - 5
                                                } else {
                                                    uiState.selectedMinutes - 1
                                                }
                                                onSetMinutes(next.coerceAtLeast(0))
                                            },
                                            onIncrement = {
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes + 5
                                                } else {
                                                    uiState.selectedMinutes + 1
                                                }
                                                onSetMinutes(next.coerceAtMost(55))
                                            },
                                            decrementTag = "minutes_minus_button",
                                            incrementTag = "minutes_plus_button",
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        DurationStepperUnit(
                                            value = uiState.selectedHours,
                                            label = "Hours",
                                            onDecrement = { onSetHours(uiState.selectedHours - 1) },
                                            onIncrement = { onSetHours(uiState.selectedHours + 1) },
                                            decrementTag = "hours_minus_button",
                                            incrementTag = "hours_plus_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                        DurationStepperUnit(
                                            value = uiState.selectedMinutes,
                                            label = "Minutes",
                                            onDecrement = {
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes - 5
                                                } else {
                                                    uiState.selectedMinutes - 1
                                                }
                                                onSetMinutes(next.coerceAtLeast(0))
                                            },
                                            onIncrement = {
                                                val next = if (uiState.selectedMinutes % 5 == 0) {
                                                    uiState.selectedMinutes + 5
                                                } else {
                                                    uiState.selectedMinutes + 1
                                                }
                                                onSetMinutes(next.coerceAtMost(55))
                                            },
                                            decrementTag = "minutes_minus_button",
                                            incrementTag = "minutes_plus_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onTogglePomodoro(!uiState.pomodoroEnabled) },
                                shape = RoundedCornerShape(18.dp),
                                color = palette.elevated.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pomodoro Intervals",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = "${uiState.pomodoroWorkMinutes}m focus • ${uiState.pomodoroBreakMinutes}m rest",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = uiState.pomodoroEnabled,
                                        onCheckedChange = onTogglePomodoro,
                                        modifier = Modifier.testTag("pomodoro_toggle"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = palette.accent
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 5. Task Selection Card (Unclipped text, full area clickable, proper alignment)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenTasksTab)
                            .testTag("sanctuary_task_selector"),
                        shape = RoundedCornerShape(18.dp),
                        color = palette.elevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.gold.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTIVE STUDY TASK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    letterSpacing = 0.9.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = selectedTask?.title ?: "Tap to select or add a study task",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selectedTask != null) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selectedTask != null) palette.inkPrimary else palette.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (activeTasks.size > 1) {
                                Surface(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val currIdx = activeTasks.indexOfFirst { it.id == selectedTask?.id }
                                            val nextTask = activeTasks[(currIdx + 1) % activeTasks.size]
                                            onSelectTask(nextTask.id)
                                        },
                                    shape = CircleShape,
                                    color = palette.surface,
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = "Switch task",
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Open tasks",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // 4. Optimized Statistics & App Shield Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenAppsTab)
                            .testTag("sanctuary_stats_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = palette.elevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.emerald.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = palette.emerald,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "APP SHIELD & TODAY'S USAGE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary,
                                            letterSpacing = 0.9.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${todayMinutes}m focused today • $todaySessions sessions",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.accent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "Manage",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.emeraldContainer.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = "${uiState.allowedAppsCount} Allowed",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.emerald,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.coralContainer.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = "${uiState.blockedAppsCount} Blocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.coral,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Bottom Action Button ("Enable Strict Focus Mode") — Always 100% Accessible
                    FocusGradientButton(
                        text = "Enable Strict Focus Mode",
                        onClick = {
                            if (uiState.permissions.allRequiredGranted) {
                                showConfirmStartDialog = true
                            } else {
                                showMissingPermDialog = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_focus_button"),
                        accentGradient = listOf(palette.accent, palette.accentDeep, palette.coral),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    // Strict Session Start Confirmation Dialog
    if (showConfirmStartDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmStartDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Lock In for ${formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes)}?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "• Allowed apps stay accessible in a clean Focus Home Grid; all disallowed apps are strictly blocked and auto-closed.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Incoming & active phone calls and volume controls remain allowed.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Early stop requires ANOTHER live person's face + 6-digit verification code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Lock & Start",
                    onClick = {
                        showConfirmStartDialog = false
                        onStartFocus()
                    },
                    accentGradient = listOf(palette.coral, palette.accent)
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStartDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }

    // Missing Required Permissions Guard Dialog
    if (showMissingPermDialog) {
        AlertDialog(
            onDismissRequest = { showMissingPermDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = palette.coral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Enable Missing Permissions",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "${uiState.permissions.remainingRequiredCount} required permission(s) are currently turned off. Open Settings to re-enable them before starting Strict Focus.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                FocusGradientButton(
                    text = "Open Settings",
                    onClick = {
                        showMissingPermDialog = false
                        onOpenSettingsTab()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showMissingPermDialog = false }) {
                    Text("Not Now", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun PresetOptionPill(
    preset: StudyPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("preset_${preset.hours}_${preset.minutes}"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.accent else palette.elevated,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) Color.White else palette.inkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Supernova Search + Built-In Offline Math Calculator Overlay
 */
@Composable
private fun SupernovaSearchOverlay(
    uiState: FocusUiState,
    prefs: LauncherPreferences,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onAppClick: (InstalledAppInfo) -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }
    val palette = LocalFocusPalette.current
    val context = LocalContext.current

    val recentApps = remember(uiState.homeDrawerApps, prefs.recentPackages, prefs.hiddenPackages) {
        prefs.recentPackages.mapNotNull { pkg ->
            uiState.homeDrawerApps.firstOrNull {
                it.packageName == pkg && (it.isFocusVirtualApp || !prefs.hiddenPackages.contains(it.packageName))
            }
        }.take(4)
    }

    val suggestedApps = remember(uiState.homeDrawerApps, prefs.hiddenPackages) {
        uiState.homeDrawerApps
            .filter { it.isFocusVirtualApp || !prefs.hiddenPackages.contains(it.packageName) }
            .take(8)
    }

    val matchingApps = remember(uiState.homeDrawerApps, uiState.homeDrawerQuery) {
        if (uiState.homeDrawerQuery.isBlank()) {
            emptyList()
        } else {
            uiState.homeDrawerApps.filter {
                it.label.contains(uiState.homeDrawerQuery, ignoreCase = true) ||
                    it.category.contains(uiState.homeDrawerQuery, ignoreCase = true) ||
                    it.packageName.contains(uiState.homeDrawerQuery, ignoreCase = true)
            }
        }
    }

    // Supernova Offline Math Calculator evaluation
    val mathResult = remember(uiState.homeDrawerQuery) {
        evaluateOfflineMathExpression(uiState.homeDrawerQuery)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.canvas.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.homeDrawerQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search Apps, Contacts, or Calculate (e.g. 25*4)...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.accent
                        )
                    },
                    trailingIcon = {
                        if (uiState.homeDrawerQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = palette.inkSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface.copy(alpha = 0.85f),
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("smart_search_input")
                )

                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.accent, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Supernova Instant Math Result Card
                if (mathResult != null) {
                    item(key = "supernova_math_calculator_result") {
                        GlassObsidianCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supernova_math_result_card"),
                            cornerRadius = 22.dp,
                            accentBorderColor = palette.gold.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.gold.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Calculate,
                                            contentDescription = null,
                                            tint = palette.gold,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "SUPERNOVA INSTANT CALCULATOR",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.gold,
                                            letterSpacing = 0.9.sp
                                        )
                                        Text(
                                            text = "${uiState.homeDrawerQuery.trim()} = $mathResult",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }
                                TextButton(onClick = { onQueryChange(mathResult) }) {
                                    Text("Use", color = palette.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (uiState.homeDrawerQuery.isNotBlank()) {
                    item(key = "instant_results_header") {
                        Text(
                            text = "TOP HIT APPLICATIONS (${matchingApps.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            letterSpacing = 1.1.sp
                        )
                    }
                    items(matchingApps, key = { it.packageName }) { app ->
                        SearchAppRowItem(app = app, onClick = { onAppClick(app) })
                    }
                } else {
                    if (recentApps.isNotEmpty()) {
                        item(key = "recent_apps_section") {
                            GlassObsidianCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 22.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "RECENTLY USED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        recentApps.forEach { app ->
                                            LauncherAppIconTile(
                                                app = app,
                                                prefs = prefs,
                                                isEditMode = false,
                                                isSwapSelected = false,
                                                isPinnedInDock = false,
                                                onClick = { onAppClick(app) },
                                                onToggleAllowed = {},
                                                onTogglePinDock = {},
                                                onStartSwap = {},
                                                onMoveStep = {},
                                                onAssignFolder = {},
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat((4 - recentApps.size).coerceAtLeast(0)) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "siri_suggestions_section") {
                        GlassObsidianCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "SUGGESTED APPLICATIONS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    letterSpacing = 1.sp
                                )
                                suggestedApps.chunked(4).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        row.forEach { app ->
                                            LauncherAppIconTile(
                                                app = app,
                                                prefs = prefs,
                                                isEditMode = false,
                                                isSwapSelected = false,
                                                isPinnedInDock = false,
                                                onClick = { onAppClick(app) },
                                                onToggleAllowed = {},
                                                onTogglePinDock = {},
                                                onStartSwap = {},
                                                onMoveStep = {},
                                                onAssignFolder = {},
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat((4 - row.size).coerceAtLeast(0)) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "contacts_lookup_card") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick {
                                try {
                                    PermissionHelper.markExternalNavigation()
                                    val intent = Intent(Intent.ACTION_MAIN).apply {
                                        addCategory(Intent.CATEGORY_APP_CONTACTS)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    PermissionHelper.launchDialer(context)
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Contacts,
                                contentDescription = null,
                                tint = palette.emerald,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.homeDrawerQuery.isBlank()) {
                                        "Search Contacts & Dialer"
                                    } else {
                                        "Search Contacts for \"${uiState.homeDrawerQuery}\""
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.inkPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Opens system Contacts & Phone directory",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchAppRowItem(
    app: InstalledAppInfo,
    onClick: () -> Unit,
    onToggleAllowed: (() -> Unit)? = null
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    var iconBitmap by remember(app.packageName) {
        mutableStateOf(AppIconCache.getCached(app.packageName))
    }
    LaunchedEffect(app.packageName) {
        if (iconBitmap == null && !app.isFocusVirtualApp) {
            iconBitmap = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (app.isFocusVirtualApp) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(listOf(palette.accent, palette.coral))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${app.category} • ${if (app.isAllowed) "Allowed in Focus" else "Shielded in Focus"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (app.isAllowed) palette.emerald else palette.inkSecondary
                )
            }
            if (onToggleAllowed != null && !app.isFocusVirtualApp) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleAllowed),
                    shape = RoundedCornerShape(10.dp),
                    color = if (app.isAllowed) palette.emeraldContainer.copy(alpha = 0.8f) else palette.elevated,
                    border = BorderStroke(1.dp, if (app.isAllowed) palette.emerald else palette.border)
                ) {
                    Text(
                        text = if (app.isAllowed) "Allowed" else "Blocked",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (app.isAllowed) palette.emerald else palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

/**
 * Supernova 3-Mode App Drawer Overlay (`GRID`, `LIST`, `PAGES`) with Right-Edge A–Z Fast Scroller
 * and Hidden Apps Vault toggle.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SupernovaAppDrawerOverlay(
    uiState: FocusUiState,
    prefs: LauncherPreferences,
    dockPackages: List<String>,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onSetDrawerStyle: (SupernovaDrawerStyle) -> Unit,
    onSetDrawerSort: (SupernovaDrawerSort) -> Unit,
    onToggleHiddenApp: (String) -> Unit,
    onSetShowHiddenApps: (Boolean) -> Unit,
    onOpenHiddenAppsChecklist: () -> Unit,
    onRenameApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit,
    onAppClick: (InstalledAppInfo) -> Unit,
    onToggleAllowed: (InstalledAppInfo) -> Unit,
    onTogglePinDock: (String) -> Unit,
    onAssignFolder: (InstalledAppInfo) -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }
    val palette = LocalFocusPalette.current
    val scope = rememberCoroutineScope()

    val filteredApps = remember(
        uiState.homeDrawerApps,
        uiState.homeDrawerQuery,
        uiState.homeSelectedCategory,
        prefs.hiddenPackages,
        prefs.showHiddenAppsInDrawer,
        prefs.drawerSort,
        prefs.drawerStyle,
        prefs.customAppLabels
    ) {
        val list = uiState.homeDrawerApps.filter { app ->
            val isVisible = prefs.showHiddenAppsInDrawer ||
                app.isFocusVirtualApp ||
                !prefs.hiddenPackages.contains(app.packageName)
            val customLabel = prefs.customAppLabels[app.packageName] ?: app.label
            val matchesQuery = uiState.homeDrawerQuery.isBlank() ||
                customLabel.contains(uiState.homeDrawerQuery, ignoreCase = true) ||
                app.label.contains(uiState.homeDrawerQuery, ignoreCase = true)
            val matchesCat = uiState.homeSelectedCategory == "All" || app.category == uiState.homeSelectedCategory
            isVisible && matchesQuery && matchesCat
        }
        when {
            prefs.drawerSort == SupernovaDrawerSort.AZ || prefs.drawerStyle == SupernovaDrawerStyle.LIST -> {
                list.sortedWith(
                    compareByDescending<InstalledAppInfo> { it.isFocusVirtualApp }
                        .thenBy { (prefs.customAppLabels[it.packageName] ?: it.label).lowercase() }
                )
            }
            prefs.drawerSort == SupernovaDrawerSort.ZA -> {
                list.sortedWith(
                    compareByDescending<InstalledAppInfo> { it.isFocusVirtualApp }
                        .thenByDescending { (prefs.customAppLabels[it.packageName] ?: it.label).lowercase() }
                )
            }
            prefs.drawerSort == SupernovaDrawerSort.FOCUS_FIRST -> {
                list.sortedWith(
                    compareByDescending<InstalledAppInfo> { it.isFocusVirtualApp }
                        .thenByDescending { it.isAllowed }
                        .thenBy { (prefs.customAppLabels[it.packageName] ?: it.label).lowercase() }
                )
            }
            else -> list
        }
    }

    val columns = prefs.gridColumns.coerceIn(4, 5)
    val rows = remember(filteredApps, columns) {
        filteredApps.chunked(columns)
    }
    val drawerPages = remember(filteredApps, columns) {
        val chunks = filteredApps.chunked(columns * 5)
        if (chunks.isEmpty()) listOf(emptyList()) else chunks
    }
    val gridListState = rememberLazyListState()
    val azListState = rememberLazyListState()
    val drawerPagerState = rememberPagerState(initialPage = 0, pageCount = { drawerPages.size })

    val azLetters = remember(filteredApps, prefs.customAppLabels) {
        filteredApps
            .mapNotNull { (prefs.customAppLabels[it.packageName] ?: it.label).firstOrNull()?.uppercaseChar() }
            .filter { it in 'A'..'Z' }
            .distinct()
            .sorted()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.canvas.copy(alpha = 0.97f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Supernova Drawer Header + 3-Layout Switcher (Grid | List | Pages)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Supernova Drawer",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${filteredApps.size} apps • ${prefs.drawerStyle.title} • ${prefs.drawerSort.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }

                // 3-Mode Layout Switcher Pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SupernovaDrawerStyle.entries.forEach { style ->
                            val active = prefs.drawerStyle == style
                            val icon = when (style) {
                                SupernovaDrawerStyle.GRID -> Icons.Rounded.GridView
                                SupernovaDrawerStyle.LIST -> Icons.Rounded.ViewList
                                SupernovaDrawerStyle.PAGES -> Icons.Rounded.ViewCarousel
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable { onSetDrawerStyle(style) }
                                    .testTag("drawer_style_${style.name.lowercase()}"),
                                shape = RoundedCornerShape(11.dp),
                                color = if (active) palette.accent else Color.Transparent
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = style.title,
                                    tint = if (active) Color.White else palette.inkSecondary,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Supernova Drawer",
                        tint = palette.inkPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = uiState.homeDrawerQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search Supernova App Drawer...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = palette.inkSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.homeDrawerQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear query",
                                tint = palette.inkSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface.copy(alpha = 0.8f),
                    focusedTextColor = palette.inkPrimary,
                    unfocusedTextColor = palette.inkPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category Tabs + Sort Cycle Chip + Hidden Apps Checklist Chip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HOME_APP_CATEGORIES) { cat ->
                    val selected = uiState.homeSelectedCategory == cat
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onCategoryChange(cat) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) palette.accent else palette.surface,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                        )
                    }
                }

                item(key = "drawer_sort_cycle_chip") {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val allSorts = SupernovaDrawerSort.entries
                                val nextIdx = (allSorts.indexOf(prefs.drawerSort) + 1) % allSorts.size
                                onSetDrawerSort(allSorts[nextIdx])
                            }
                            .testTag("drawer_sort_chip"),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "Sort: ${prefs.drawerSort.title}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                item(key = "hidden_apps_checklist_chip") {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenHiddenAppsChecklist() }
                            .testTag("open_hidden_apps_checklist_chip"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (prefs.hiddenPackages.isNotEmpty()) palette.gold.copy(alpha = 0.18f) else palette.surface,
                        border = BorderStroke(
                            1.dp,
                            if (prefs.hiddenPackages.isNotEmpty()) palette.gold else palette.border
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = if (prefs.hiddenPackages.isNotEmpty()) palette.gold else palette.inkSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Hide Apps (${prefs.hiddenPackages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (prefs.hiddenPackages.isNotEmpty()) palette.gold else palette.inkSecondary
                            )
                        }
                    }
                }

                if (prefs.hiddenPackages.isNotEmpty() || prefs.showHiddenAppsInDrawer) {
                    item(key = "hidden_apps_vault_chip") {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSetShowHiddenApps(!prefs.showHiddenAppsInDrawer) }
                                .testTag("toggle_hidden_apps_chip"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (prefs.showHiddenAppsInDrawer) palette.gold.copy(alpha = 0.22f) else palette.surface,
                            border = BorderStroke(
                                1.dp,
                                if (prefs.showHiddenAppsInDrawer) palette.gold else palette.border
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (prefs.showHiddenAppsInDrawer) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = if (prefs.showHiddenAppsInDrawer) palette.gold else palette.inkSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (prefs.showHiddenAppsInDrawer) {
                                        "Vault: Shown"
                                    } else {
                                        "Vault: Hidden"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (prefs.showHiddenAppsInDrawer) palette.gold else palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main Drawer Body + Right-Edge A–Z Fast Scroller
            Box(modifier = Modifier.fillMaxSize()) {
                when (prefs.drawerStyle) {
                    SupernovaDrawerStyle.GRID -> {
                        LazyColumn(
                            state = gridListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = if (azLetters.size > 3) 22.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(
                                items = rows,
                                key = { row -> row.joinToString("|") { it.packageName } },
                                contentType = { "app_library_row" }
                            ) { rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowApps.forEach { app ->
                                        LauncherAppIconTile(
                                            app = app,
                                            prefs = prefs,
                                            isEditMode = false,
                                            isSwapSelected = false,
                                            isPinnedInDock = dockPackages.contains(app.packageName),
                                            onClick = { onAppClick(app) },
                                            onToggleAllowed = { onToggleAllowed(app) },
                                            onTogglePinDock = { onTogglePinDock(app.packageName) },
                                            onStartSwap = {},
                                            onMoveStep = {},
                                            onAssignFolder = { onAssignFolder(app) },
                                            onRenameApp = { onRenameApp(app) },
                                            isHiddenInLauncher = prefs.hiddenPackages.contains(app.packageName),
                                            onToggleHidden = { onToggleHiddenApp(app.packageName) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat((columns - rowApps.size).coerceAtLeast(0)) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    SupernovaDrawerStyle.LIST -> {
                        LazyColumn(
                            state = azListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = if (azLetters.size > 3) 24.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = filteredApps,
                                key = { it.packageName },
                                contentType = { "supernova_list_row" }
                            ) { app ->
                                SearchAppRowItem(
                                    app = app,
                                    onClick = { onAppClick(app) },
                                    onToggleAllowed = { onToggleAllowed(app) }
                                )
                            }
                        }
                    }

                    SupernovaDrawerStyle.PAGES -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = drawerPagerState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) { pageIdx ->
                                val pageApps = drawerPages.getOrNull(pageIdx).orEmpty()
                                val pageRows = remember(pageApps, columns) { pageApps.chunked(columns) }
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pageRows.forEach { rowApps ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowApps.forEach { app ->
                                                LauncherAppIconTile(
                                                    app = app,
                                                    prefs = prefs,
                                                    isEditMode = false,
                                                    isSwapSelected = false,
                                                    isPinnedInDock = dockPackages.contains(app.packageName),
                                                    onClick = { onAppClick(app) },
                                                    onToggleAllowed = { onToggleAllowed(app) },
                                                    onTogglePinDock = { onTogglePinDock(app.packageName) },
                                                    onStartSwap = {},
                                                    onMoveStep = {},
                                                    onAssignFolder = { onAssignFolder(app) },
                                                    onRenameApp = { onRenameApp(app) },
                                                    isHiddenInLauncher = prefs.hiddenPackages.contains(app.packageName),
                                                    onToggleHidden = { onToggleHiddenApp(app.packageName) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat((columns - rowApps.size).coerceAtLeast(0)) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }

                            if (drawerPages.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(drawerPages.size) { idx ->
                                        val active = drawerPagerState.currentPage == idx
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 3.dp)
                                                .height(6.dp)
                                                .width(if (active) 20.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (active) palette.accent else palette.inkSecondary.copy(alpha = 0.35f)
                                                )
                                                .clickable {
                                                    scope.launch { drawerPagerState.animateScrollToPage(idx) }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Right-Edge Supernova A–Z Fast Scroller Index Bar
                if (prefs.drawerStyle != SupernovaDrawerStyle.PAGES && azLetters.size > 3) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface.copy(alpha = 0.78f))
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        azLetters.forEach { letter ->
                            Text(
                                text = letter.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        val targetAppIndex = filteredApps.indexOfFirst {
                                            it.label.firstOrNull()?.uppercaseChar() == letter
                                        }
                                        if (targetAppIndex >= 0) {
                                            scope.launch {
                                                if (prefs.drawerStyle == SupernovaDrawerStyle.LIST) {
                                                    azListState.animateScrollToItem(targetAppIndex)
                                                } else {
                                                    gridListState.animateScrollToItem(targetAppIndex / columns)
                                                }
                                            }
                                        }
                                    }
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 100% Offline Recursive-Descent Math Expression Evaluator for Supernova Search
 * Supports +, -, *, /, %, parentheses, and decimals (e.g. "25 * 4", "(120 + 60) / 3", "15% * 200").
 */
private fun evaluateOfflineMathExpression(rawQuery: String): String? {
    val cleaned = rawQuery.trim()
        .replace("×", "*")
        .replace("÷", "/")
    if (cleaned.length < 3) return null
    val hasOperator = cleaned.any { it == '+' || it == '-' || it == '*' || it == '/' || it == '%' }
    val hasDigit = cleaned.any { it.isDigit() }
    if (!hasOperator || !hasDigit) return null
    if (!cleaned.all { it.isDigit() || it.isWhitespace() || it in "+-*/%.()" }) return null

    return try {
        val parser = object {
            var pos = -1
            var ch = 0

            fun nextChar() {
                pos++
                ch = if (pos < cleaned.length) cleaned[pos].code else -1
            }

            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }

            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < cleaned.length) throw IllegalArgumentException()
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    when {
                        eat('+'.code) -> x += parseTerm()
                        eat('-'.code) -> x -= parseTerm()
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    when {
                        eat('*'.code) -> x *= parseFactor()
                        eat('/'.code) -> {
                            val divisor = parseFactor()
                            if (divisor == 0.0) throw ArithmeticException()
                            x /= divisor
                        }
                        else -> return x
                    }
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                var x: Double
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    if (!eat(')'.code)) throw IllegalArgumentException()
                } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                    while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                    x = cleaned.substring(startPos, pos).toDouble()
                } else {
                    throw IllegalArgumentException()
                }
                if (eat('%'.code)) {
                    x /= 100.0
                }
                return x
            }
        }
        val value = parser.parse()
        if (value.isNaN() || value.isInfinite()) return null
        val asLong = value.toLong()
        if (abs(value - asLong.toDouble()) < 1e-9) {
            asLong.toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    } catch (_: Exception) {
        null
    }
}

private fun buildLauncherFolders(
    allApps: List<InstalledAppInfo>,
    customFolders: List<String>,
    assignments: Map<String, String>
): List<LauncherFolderGroup> {
    if (allApps.isEmpty()) return emptyList()
    val result = ArrayList<LauncherFolderGroup>()
    val defaultCategories = listOf("Study", "Social", "Video", "Games", "Browser", "Apps")

    // 1. Custom user-created folders first
    for (customName in customFolders) {
        val matching = allApps.filter { app ->
            assignments[app.packageName]?.equals(customName, ignoreCase = true) == true
        }
        result.add(
            LauncherFolderGroup(
                name = customName,
                apps = matching,
                isCustom = true
            )
        )
    }

    // 2. Smart categorized folders (populated from both explicit user folder assignments and app categories)
    for (cat in defaultCategories) {
        if (result.any { it.name.equals(cat, ignoreCase = true) }) continue
        val matching = allApps.filter { app ->
            val explicit = assignments[app.packageName]
            if (explicit != null) {
                explicit.equals(cat, ignoreCase = true)
            } else {
                app.category.equals(cat, ignoreCase = true)
            }
        }
        if (matching.isNotEmpty()) {
            result.add(
                LauncherFolderGroup(
                    name = cat,
                    apps = matching,
                    isCustom = false
                )
            )
        }
    }

    return result
}

private fun wallpaperBrush(style: LauncherWallpaperStyle, isLight: Boolean): Brush {
    if (isLight || style == LauncherWallpaperStyle.FROSTED_PEARL) {
        return Brush.verticalGradient(
            listOf(
                Color(0xFFE6EEFF),
                Color(0xFFF3F6FC),
                Color(0xFFE8ECF7)
            )
        )
    }
    return when (style) {
        LauncherWallpaperStyle.IOS_CUPERTINO -> Brush.verticalGradient(
            listOf(
                Color(0xFF0E1029),
                Color(0xFF080818),
                Color(0xFF141132)
            )
        )
        LauncherWallpaperStyle.REALME_UI_6 -> Brush.verticalGradient(
            listOf(
                Color(0xFF051829),
                Color(0xFF060E1A),
                Color(0xFF0A2239)
            )
        )
        LauncherWallpaperStyle.AURORA_MESH -> Brush.verticalGradient(
            listOf(
                Color(0xFF1D0D26),
                Color(0xFF0F0718),
                Color(0xFF28102D)
            )
        )
        LauncherWallpaperStyle.EMERALD_SILK -> Brush.verticalGradient(
            listOf(
                Color(0xFF061E19),
                Color(0xFF04100D),
                Color(0xFF0B2922)
            )
        )
        LauncherWallpaperStyle.FROSTED_PEARL -> Brush.verticalGradient(
            listOf(
                Color(0xFFE6EEFF),
                Color(0xFFF3F6FC),
                Color(0xFFE8ECF7)
            )
        )
    }
}

private fun formatHoursMinutes(hours: Int, minutes: Int): String {
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}
