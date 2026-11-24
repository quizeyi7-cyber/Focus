package com.example.ui.screens

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.AppIconCache
import com.example.data.BuiltInWidgetType
import com.example.data.InstalledAppInfo
import com.example.data.LauncherIconPack
import com.example.data.LauncherIconSize
import com.example.data.LauncherPreferences
import com.example.data.LauncherWallpaperStyle
import com.example.data.LauncherWidgetSize
import com.example.data.StudyTask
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

data class LauncherFolderGroup(
    val name: String,
    val apps: List<InstalledAppInfo>,
    val isCustom: Boolean
)

/**
 * Pure 120 FPS iOS / Realme Inspired Home Launcher:
 * - Shows NO bottom tab bar ("Home | Tasks | Shield | Settings" is shown ONLY inside the Focus App).
 * - Zero nested LazyColumn inside HorizontalPager pages so swiping pages is instant and lag-free.
 * - Includes Realme Launcher Edit Mode (move apps across pages, swap positions, create folders,
 *   auto-organize like system launcher, and add real Android System Widgets via AppWidgetHost).
 * - Includes Frosted Glass 2x2 Mini-Icon Smart & Custom Folders.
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
    onResetToSmartLauncherOrder: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val scope = rememberCoroutineScope()
    val prefs = uiState.launcherPrefs

    var selectedEditPackage by remember { mutableStateOf<String?>(null) }
    var activeFolderName by remember { mutableStateOf<String?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderTitle by remember { mutableStateOf("") }
    var assignFolderTargetApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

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

    val widgetBindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (result.resultCode == Activity.RESULT_OK && widgetId != -1) {
            onSetActiveAppWidgetId(widgetId)
        } else if (widgetId != -1) {
            try {
                appWidgetHost.deleteAppWidgetId(widgetId)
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

    // Zero-polling iOS Clock powered by Android's native ACTION_TIME_TICK broadcast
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

    // Build Smart + Custom Folders
    val folderGroups = remember(
        uiState.homeDrawerApps,
        prefs.customFolderNames,
        prefs.appFolderAssignments
    ) {
        buildLauncherFolders(
            allApps = uiState.homeDrawerApps,
            customFolders = prefs.customFolderNames,
            assignments = prefs.appFolderAssignments
        )
    }

    val columns = prefs.gridColumns.coerceIn(4, 5)
    val firstPageRowsCount = if (prefs.showSmartFolders && folderGroups.isNotEmpty()) 2 else 3
    val firstPageCapacity = columns * firstPageRowsCount
    val appsPerPage = columns * 4

    val firstPageApps = remember(uiState.homeDrawerApps, firstPageCapacity) {
        uiState.homeDrawerApps.take(firstPageCapacity)
    }
    val remainingAppPages = remember(uiState.homeDrawerApps, firstPageCapacity, appsPerPage) {
        val rest = uiState.homeDrawerApps.drop(firstPageCapacity)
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(wallpaperBrush(prefs.wallpaperStyle, palette.isLight)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Launcher Bar: Search Pill + Realme Edit Pill + Focus App Pill + Guard Status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick { onSetSmartSearchOpen(true) }
                            .testTag("home_spotlight_trigger"),
                        shape = RoundedCornerShape(18.dp),
                        color = palette.surface.copy(alpha = if (palette.isLight) 0.88f else 0.72f),
                        border = BorderStroke(1.dp, palette.specularBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Smart Search",
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick {
                                val nextEdit = !uiState.isLauncherEditMode
                                onSetLauncherEditMode(nextEdit)
                                if (!nextEdit) selectedEditPackage = null
                            }
                            .testTag("home_realme_edit_button"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (uiState.isLauncherEditMode) {
                            palette.accent
                        } else {
                            palette.surface.copy(alpha = if (palette.isLight) 0.88f else 0.72f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isLauncherEditMode) palette.accent else palette.specularBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (uiState.isLauncherEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                                contentDescription = "Edit Home Screen",
                                tint = if (uiState.isLauncherEditMode) Color.White else palette.inkPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (uiState.isLauncherEditMode) "Done" else "Edit",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.isLauncherEditMode) Color.White else palette.inkPrimary
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick { onSetFocusHubOpen(true) }
                            .testTag("home_focus_hub_pill"),
                        shape = RoundedCornerShape(18.dp),
                        color = palette.accent.copy(alpha = if (palette.isLight) 0.90f else 0.26f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Open Focus App",
                                tint = if (palette.isLight) Color.White else palette.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (palette.isLight) Color.White else palette.inkPrimary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick(onClick = onOpenSettingsTab)
                            .testTag("shield_status_pill"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (uiState.permissions.allRequiredGranted) {
                            palette.emeraldContainer.copy(alpha = if (palette.isLight) 0.9f else 0.72f)
                        } else {
                            palette.coralContainer.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (uiState.permissions.allRequiredGranted) {
                                palette.emerald.copy(alpha = 0.50f)
                            } else {
                                palette.coral.copy(alpha = 0.55f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Protection status",
                                tint = if (uiState.permissions.allRequiredGranted) palette.emerald else palette.coral,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (uiState.permissions.allRequiredGranted) {
                                    "Ready"
                                } else {
                                    "${uiState.permissions.coreGrantedCount}/${uiState.permissions.coreTotalCount}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                        }
                    }
                }
            }

            // Realme Launcher Edit Mode Bar (Move apps across pages, folders, widgets & smart order)
            AnimatedVisibility(
                visible = uiState.isLauncherEditMode || selectedEditApp != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                RealmeLauncherEditToolbar(
                    selectedApp = selectedEditApp,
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

            // Ultra-Smooth 120 FPS HorizontalPager (beyondViewportPageCount = 1 & zero nested LazyColumn on app pages)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                if (pageIndex == 0) {
                    val firstRows = remember(firstPageApps, columns) { firstPageApps.chunked(columns) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 4.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Clean Top Section: Time, Date & Compact Weather Pill
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = clockLabel,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (fontScale >= 1.35f) 44.sp else 56.sp,
                                color = palette.inkPrimary,
                                letterSpacing = (-2).sp,
                                maxLines = 1
                            )
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            CompactTopWeatherPill(
                                currentTimeMs = currentTimeMs,
                                onClick = { onSetFocusHubOpen(true) }
                            )
                        }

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
                        if (uiState.showCompletionBanner) {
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
                                        onClick = { activeFolderName = folder.name },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat((columns - displayedFolders.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        // 3. First Page Applications Grid (Includes built-in "Focus" app icon + daily essentials)
                        firstRows.forEach { rowApps ->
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
                                        isPinnedInDock = dockPackages.contains(app.packageName),
                                        onClick = { handleAppClick(app) },
                                        onToggleAllowed = { onToggleAppAllowed(app) },
                                        onTogglePinDock = { onTogglePinToDock(app.packageName) },
                                        onStartSwap = {
                                            selectedEditPackage = app.packageName
                                            onSetLauncherEditMode(true)
                                        },
                                        onMoveStep = { delta -> onMoveHomeAppStep(app.packageName, delta) },
                                        onAssignFolder = { assignFolderTargetApp = app },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat((columns - rowApps.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    val pageApps = remainingAppPages.getOrNull(pageIndex - 1).orEmpty()
                    val pageRows = remember(pageApps, columns) { pageApps.chunked(columns) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 12.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                        isEditMode = uiState.isLauncherEditMode,
                                        isSwapSelected = selectedEditPackage == app.packageName,
                                        isPinnedInDock = dockPackages.contains(app.packageName),
                                        onClick = { handleAppClick(app) },
                                        onToggleAllowed = { onToggleAppAllowed(app) },
                                        onTogglePinDock = { onTogglePinToDock(app.packageName) },
                                        onStartSwap = {
                                            selectedEditPackage = app.packageName
                                            onSetLauncherEditMode(true)
                                        },
                                        onMoveStep = { delta -> onMoveHomeAppStep(app.packageName, delta) },
                                        onAssignFolder = { assignFolderTargetApp = app },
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
            }

            // Minimal Page Indicator Dots + All Apps Drawer Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalPages) { index ->
                    val isCurrent = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(7.dp)
                            .width(if (isCurrent) 18.dp else 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCurrent) palette.accent else palette.inkSecondary.copy(alpha = 0.38f)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .iosSpringClick { onSetAppLibraryOpen(true) }
                        .testTag("open_app_library_pill"),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surface.copy(alpha = 0.76f),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Open App Library",
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "All Apps",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                    }
                }
            }

            // Floating Translucent Pill Dock (4 customizable favorite apps)
            FloatingIosGlassDock(
                dockApps = dockApps,
                prefs = prefs,
                onAppClick = { handleAppClick(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }
    }

    // --- Open Folder Popup Overlay ---
    val activeFolder = remember(activeFolderName, folderGroups) {
        activeFolderName?.let { name -> folderGroups.firstOrNull { it.name == name } }
    }
    if (activeFolder != null) {
        LauncherFolderPopupOverlay(
            folder = activeFolder,
            prefs = prefs,
            onDismiss = { activeFolderName = null },
            onAppClick = { app ->
                activeFolderName = null
                handleAppClick(app)
            },
            onRemoveFromFolder = { app ->
                onAssignAppToFolder(app.packageName, null)
            },
            onDeleteFolder = if (activeFolder.isCustom) {
                {
                    onDeleteCustomFolder(activeFolder.name)
                    activeFolderName = null
                }
            } else null
        )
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

    // --- Smart Search Full-Screen Overlay ---
    if (uiState.isSmartSearchOpen) {
        SmartSearchOverlay(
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

    // --- App Library Full-Screen Drawer ---
    if (uiState.isAppLibraryOpen) {
        AppLibraryDrawerOverlay(
            uiState = uiState,
            prefs = prefs,
            dockPackages = dockPackages,
            onQueryChange = onHomeDrawerQueryChange,
            onCategoryChange = onHomeCategoryFilterChange,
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
}

/**
 * Realme UI 6.0 Inspired Home Screen Edit Toolbar:
 * Provides instant one-tap app page moving, left/right stepping, folder creation,
 * native Android AppWidget placement, and smart auto-organization.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealmeLauncherEditToolbar(
    selectedApp: InstalledAppInfo?,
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
            .padding(vertical = 4.dp)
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
                        text = "Moving \"${selectedApp.label}\" • Tap another icon to swap",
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
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Realme Home Edit • Tap any app icon to move or swap",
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
    val context = LocalContext.current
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
 * Realme / iOS Frosted Glass 2x2 Mini-Icon Folder Tile
 */
@Composable
private fun LauncherFolderTile(
    folder: LauncherFolderGroup,
    prefs: LauncherPreferences,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val iconBoxDp = prefs.iconSize.sizeDp.dp
    val cornerShape = RoundedCornerShape(percent = prefs.iconPack.cornerPercent)
    val previewApps = remember(folder.apps) { folder.apps.take(4) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("home_folder_${folder.name}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(iconBoxDp),
            shape = cornerShape,
            color = palette.surface.copy(alpha = 0.84f),
            border = BorderStroke(1.dp, palette.specularBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(7.dp),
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
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(palette.elevated.copy(alpha = 0.75f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (miniApp != null) {
                                    MiniFolderAppIcon(app = miniApp, size = 18.dp)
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

/**
 * Lightweight, 120 FPS Rounded-Square Application Icon Tile:
 * Reads synchronously from AppIconCache first to eliminate coroutine overhead during page swiping.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherAppIconTile(
    app: InstalledAppInfo,
    prefs: LauncherPreferences,
    isEditMode: Boolean,
    isSwapSelected: Boolean,
    isPinnedInDock: Boolean,
    onClick: () -> Unit,
    onToggleAllowed: () -> Unit,
    onTogglePinDock: () -> Unit,
    onStartSwap: () -> Unit,
    onMoveStep: (Int) -> Unit,
    onAssignFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showContextMenu by remember { mutableStateOf(false) }

    var iconBitmap by remember(app.packageName) {
        mutableStateOf(AppIconCache.getCached(app.packageName))
    }
    LaunchedEffect(app.packageName) {
        if (iconBitmap == null && !app.isFocusVirtualApp) {
            iconBitmap = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    val iconBoxDp = prefs.iconSize.sizeDp.dp
    val cornerShape = RoundedCornerShape(percent = prefs.iconPack.cornerPercent)
    val monoColorFilter = remember(prefs.iconPack) {
        if (prefs.iconPack == LauncherIconPack.MINIMAL_MONO) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else null
    }

    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showContextMenu = true
                    }
                )
                .padding(vertical = 4.dp, horizontal = 2.dp)
                .testTag("home_app_${app.packageName}"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(iconBoxDp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = cornerShape,
                    color = when {
                        app.isFocusVirtualApp -> Color.Transparent
                        prefs.iconPack == LauncherIconPack.FROSTED_GLASS ->
                            palette.surface.copy(alpha = 0.84f)
                        else -> palette.elevated.copy(alpha = 0.92f)
                    },
                    border = BorderStroke(
                        width = if (isSwapSelected || isEditMode) 2.dp else 1.dp,
                        color = when {
                            isSwapSelected -> palette.gold
                            isEditMode -> palette.accent.copy(alpha = 0.70f)
                            app.isFocusVirtualApp -> palette.specularBorder
                            app.isAllowed -> palette.emerald.copy(alpha = 0.55f)
                            else -> palette.specularBorder
                        }
                    )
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
                                contentDescription = "Open Focus App",
                                tint = Color.White,
                                modifier = Modifier.size(iconBoxDp * 0.48f)
                            )
                        }
                    } else if (iconBitmap != null) {
                        val imgPad = if (prefs.iconPack == LauncherIconPack.FROSTED_GLASS) 7.dp else 0.dp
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

                if (app.isAllowed) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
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
                    text = app.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (app.isFocusVirtualApp) FontWeight.Bold else FontWeight.Medium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            modifier = Modifier.background(palette.surface)
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (app.isFocusVirtualApp) "Open Focus App" else "Open ${app.label}",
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
                    showContextMenu = false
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
                        showContextMenu = false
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
                        showContextMenu = false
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
                    showContextMenu = false
                    onTogglePinDock()
                }
            )

            DropdownMenuItem(
                text = { Text("Move / Swap Icon (Realme Mode)", color = palette.inkPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = palette.gold
                    )
                },
                onClick = {
                    showContextMenu = false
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
                    showContextMenu = false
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
                    showContextMenu = false
                    onMoveStep(1)
                }
            )

            if (!app.isFocusVirtualApp) {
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
                        showContextMenu = false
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
            }
        }
    }
}

/**
 * Premium Floating Pill-Shaped Frosted Glass Dock (4 customizable favorite apps)
 */
@Composable
private fun FloatingIosGlassDock(
    dockApps: List<InstalledAppInfo>,
    prefs: LauncherPreferences,
    onAppClick: (InstalledAppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val cornerShape = RoundedCornerShape(percent = prefs.iconPack.cornerPercent)

    Surface(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = Color.Black.copy(alpha = 0.28f)
            )
            .testTag("floating_ios_dock"),
        shape = RoundedCornerShape(30.dp),
        color = palette.dockSurface,
        border = BorderStroke(1.dp, palette.specularBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            dockApps.take(4).forEach { app ->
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
                        .iosSpringClick { onAppClick(app) }
                        .testTag("dock_app_${app.packageName}"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = cornerShape,
                        color = if (app.isFocusVirtualApp) Color.Transparent else palette.elevated,
                        border = BorderStroke(1.dp, palette.specularBorder)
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
                            Box(contentAlignment = Alignment.Center) {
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
    }
}

/**
 * Vertically Scrollable Focus Mode Sanctuary (Tab 1 inside the Focus App):
 * Preserves all 8 layout, stepper, preset, task selector, statistics, and bottom button fixes,
 * and shows a clean "Home Launcher" button to return to the Android Home Screen.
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
                        text = "• Allowed apps stay accessible in a clean Focus Home Grid; all disallowed apps are strictly blocked.",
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
 * iOS-Inspired Smart Search Overlay
 */
@Composable
private fun SmartSearchOverlay(
    uiState: FocusUiState,
    prefs: LauncherPreferences,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onAppClick: (InstalledAppInfo) -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }
    val palette = LocalFocusPalette.current
    val context = LocalContext.current

    val recentApps = remember(uiState.homeDrawerApps, prefs.recentPackages) {
        prefs.recentPackages.mapNotNull { pkg ->
            uiState.homeDrawerApps.firstOrNull { it.packageName == pkg }
        }.take(4)
    }

    val suggestedApps = remember(uiState.homeDrawerApps) {
        uiState.homeDrawerApps.take(8)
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
                    placeholder = { Text("Search Apps, Focus, Contacts...") },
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
    onClick: () -> Unit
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
        }
    }
}

/**
 * Categorized iOS / Realme App Library Drawer
 */
@Composable
private fun AppLibraryDrawerOverlay(
    uiState: FocusUiState,
    prefs: LauncherPreferences,
    dockPackages: List<String>,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onAppClick: (InstalledAppInfo) -> Unit,
    onToggleAllowed: (InstalledAppInfo) -> Unit,
    onTogglePinDock: (String) -> Unit,
    onAssignFolder: (InstalledAppInfo) -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }
    val palette = LocalFocusPalette.current

    val filteredApps = remember(
        uiState.homeDrawerApps,
        uiState.homeDrawerQuery,
        uiState.homeSelectedCategory
    ) {
        uiState.homeDrawerApps.filter { app ->
            val matchesQuery = uiState.homeDrawerQuery.isBlank() ||
                app.label.contains(uiState.homeDrawerQuery, ignoreCase = true)
            val matchesCat = uiState.homeSelectedCategory == "All" || app.category == uiState.homeSelectedCategory
            matchesQuery && matchesCat
        }
    }

    val rows = remember(filteredApps, prefs.gridColumns) {
        filteredApps.chunked(prefs.gridColumns)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "App Library",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${filteredApps.size} installed apps • Organized by Usage & Category",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close App Library",
                        tint = palette.inkPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = uiState.homeDrawerQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search App Library...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = palette.inkSecondary
                    )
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
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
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
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(prefs.gridColumns - rowApps.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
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
