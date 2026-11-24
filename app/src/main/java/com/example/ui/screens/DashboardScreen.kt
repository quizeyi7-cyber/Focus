package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.components.LauncherWidgetBentoGrid
import com.example.ui.components.allocateLauncherAppWidgetId
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.FocusAppTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import com.example.viewmodel.FocusUiState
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

/**
 * Premium Apple iOS 18 + Realme UI 6.0 Inspired Home Screen Launcher:
 * - Multi-page HorizontalPager Home Screen with Page 0 (Clock + Weather + Bento Widgets + DockApps)
 *   and App Grid pages (4 or 5 columns, custom icon packs, icon sizes, label toggle, drag/swap & long-press menu)
 * - Tapping the built-in "Focus" app icon on the Home Screen or Dock opens the dedicated Focus Mode Hub page
 * - Floating Frosted Glass Pill Dock with 4 customizable favorite apps
 * - Swipe Down -> Smart Search (Recent apps, Suggested apps, Instant app filter, Contacts lookup action)
 * - Swipe Up -> Categorized App Library Drawer
 * - Long-Press Empty Area -> Launcher Edit & Customization Studio (Wallpapers, Icon Packs, Grid, Widgets, Labels)
 */
@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class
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
    onRecordAppLaunched: (String) -> Unit,
    onSetWallpaperStyle: (LauncherWallpaperStyle) -> Unit,
    onSetIconPack: (LauncherIconPack) -> Unit,
    onSetIconSize: (LauncherIconSize) -> Unit,
    onSetGridColumns: (Int) -> Unit,
    onSetShowAppLabels: (Boolean) -> Unit,
    onSetWidgetSize: (LauncherWidgetSize) -> Unit,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onSelectTheme: (FocusAppTheme) -> Unit,
    onSetActiveAppWidgetId: (Int) -> Unit
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val prefs = uiState.launcherPrefs

    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showMissingPermDialog by remember { mutableStateOf(false) }
    var showCustomizationSheet by remember { mutableStateOf(false) }
    var swapCandidatePackage by remember { mutableStateOf<String?>(null) }

    // Native AppWidget picker launcher
    val widgetPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (result.resultCode == Activity.RESULT_OK && widgetId > 0) {
            onSetActiveAppWidgetId(widgetId)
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

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    val columns = prefs.gridColumns.coerceIn(4, 5)
    val appsPerPage = columns * 4
    val firstPageApps = remember(uiState.homeDrawerApps, columns) {
        uiState.homeDrawerApps.take(columns * 2) // 2 quick rows on Home Page 1 below widgets
    }
    val remainingAppPages = remember(uiState.homeDrawerApps, columns, appsPerPage) {
        val rest = uiState.homeDrawerApps.drop(columns * 2)
        if (rest.isEmpty()) emptyList() else rest.chunked(appsPerPage)
    }
    val totalPages = 1 + remainingAppPages.size
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPages })

    fun handleAppClick(app: InstalledAppInfo) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (swapCandidatePackage != null) {
            val fromPkg = swapCandidatePackage!!
            swapCandidatePackage = null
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(wallpaperBrush(prefs.wallpaperStyle, palette.isLight))
            .combinedClickable(
                onClick = {
                    if (swapCandidatePackage != null) swapCandidatePackage = null
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSetLauncherEditMode(!uiState.isLauncherEditMode)
                }
            )
            .pointerInput(Unit) {
                var accumulatedDy = 0f
                detectVerticalDragGestures(
                    onDragStart = { accumulatedDy = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        accumulatedDy += dragAmount
                    },
                    onDragEnd = {
                        if (accumulatedDy > 110f && !uiState.isSmartSearchOpen) {
                            onSetSmartSearchOpen(true)
                        } else if (accumulatedDy < -110f && !uiState.isAppLibraryOpen) {
                            onSetAppLibraryOpen(true)
                        }
                    }
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Status Bar Pills (Smart Search, Customize, Protection Status)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .iosSpringClick { onSetSmartSearchOpen(true) }
                        .testTag("home_spotlight_trigger"),
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surface.copy(alpha = if (palette.isLight) 0.85f else 0.68f),
                    border = BorderStroke(1.dp, palette.specularBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.isLauncherEditMode) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .iosSpringClick { showCustomizationSheet = true }
                                .testTag("home_style_sheet_pill"),
                            shape = RoundedCornerShape(18.dp),
                            color = palette.surface.copy(alpha = if (palette.isLight) 0.90f else 0.78f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "Style & Widgets",
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Style & Widgets",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .iosSpringClick {
                                if (uiState.isLauncherEditMode) {
                                    swapCandidatePackage = null
                                    onSetLauncherEditMode(false)
                                } else {
                                    onSetLauncherEditMode(true)
                                }
                            }
                            .testTag("home_edit_mode_pill"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (uiState.isLauncherEditMode) {
                            palette.accent
                        } else {
                            palette.surface.copy(alpha = if (palette.isLight) 0.85f else 0.68f)
                        },
                        border = BorderStroke(1.dp, palette.specularBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (uiState.isLauncherEditMode) Icons.Rounded.CheckCircle else Icons.Rounded.Edit,
                                contentDescription = "Customize Home",
                                tint = if (uiState.isLauncherEditMode) Color.White else palette.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (uiState.isLauncherEditMode) "Done" else "Edit",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isLauncherEditMode) Color.White else palette.inkPrimary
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
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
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
                                    "Guard Ready"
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

            if (uiState.isLauncherEditMode && swapCandidatePackage == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface.copy(alpha = if (palette.isLight) 0.88f else 0.76f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Edit Mode • Long-press any icon to rearrange or pin to Dock",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Customize",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clickable { showCustomizationSheet = true }
                        )
                    }
                }
            }

            if (swapCandidatePackage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.accent.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, palette.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tap any app icon to swap positions",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.coral,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { swapCandidatePackage = null }
                        )
                    }
                }
            }

            // Multi-Page Horizontal Pager (Page 0 = Hero Clock + Weather + Widgets + Quick Apps; Page 1..N = App Grid Pages)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                if (pageIndex == 0) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 14.dp)
                    ) {
                        // 1. Spacious Top Section: Large Time, Date & Compact Weather Widget
                        item(key = "top_hero_clock_weather") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = clockLabel,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (fontScale >= 1.35f) 48.sp else 62.sp,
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
                                Spacer(modifier = Modifier.height(10.dp))
                                CompactTopWeatherPill(
                                    currentTimeMs = currentTimeMs,
                                    onClick = { onSetFocusHubOpen(true) }
                                )
                            }
                        }

                        // Completion Celebration Banner if a session just finished
                        if (uiState.showCompletionBanner) {
                            item(key = "completion_banner") {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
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
                                            modifier = Modifier.size(26.dp)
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
                        }

                        // 2. First Page Favorite Apps Grid (Includes the "Focus" app icon right at the top!)
                        item(key = "first_page_apps_grid") {
                            val rows = remember(firstPageApps, columns) { firstPageApps.chunked(columns) }
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                rows.forEach { rowApps ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowApps.forEach { app ->
                                            LauncherAppIconTile(
                                                app = app,
                                                prefs = prefs,
                                                isEditMode = uiState.isLauncherEditMode,
                                                isSwapSelected = swapCandidatePackage == app.packageName,
                                                isPinnedInDock = dockPackages.contains(app.packageName),
                                                onClick = { handleAppClick(app) },
                                                onToggleAllowed = { onToggleAppAllowed(app) },
                                                onTogglePinDock = { onTogglePinToDock(app.packageName) },
                                                onStartSwap = { swapCandidatePackage = app.packageName },
                                                onMoveStep = { delta -> onMoveHomeAppStep(app.packageName, delta) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(columns - rowApps.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Customizable iOS Bento Widgets (Clock, Weather, Calendar, Battery, Screen-Time, Music, Native Host)
                        item(key = "bento_widgets_section") {
                            LauncherWidgetBentoGrid(
                                currentTimeMs = currentTimeMs,
                                enabledWidgets = prefs.enabledWidgets,
                                widgetSize = prefs.widgetSize,
                                todayFocusMinutes = todayMinutes,
                                todaySessions = todaySessions,
                                allowedAppsCount = uiState.allowedAppsCount,
                                blockedAppsCount = uiState.blockedAppsCount,
                                nextTask = selectedTask,
                                activeAppWidgetId = prefs.activeAppWidgetId,
                                onOpenFocusHub = { onSetFocusHubOpen(true) },
                                onOpenTasks = onOpenTasksTab,
                                onBindSystemWidgetClick = {
                                    val newId = allocateLauncherAppWidgetId(context)
                                    if (newId > 0) {
                                        try {
                                            PermissionHelper.markExternalNavigation()
                                            val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
                                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newId)
                                            }
                                            widgetPickerLauncher.launch(pickIntent)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            )
                        }
                    }
                } else {
                    val pageApps = remainingAppPages.getOrNull(pageIndex - 1).orEmpty()
                    val pageRows = remember(pageApps, columns) { pageApps.chunked(columns) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 14.dp)
                    ) {
                        items(
                            items = pageRows,
                            key = { row -> row.joinToString("|") { it.packageName } }
                        ) { rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowApps.forEach { app ->
                                    LauncherAppIconTile(
                                        app = app,
                                        prefs = prefs,
                                        isEditMode = uiState.isLauncherEditMode,
                                        isSwapSelected = swapCandidatePackage == app.packageName,
                                        isPinnedInDock = dockPackages.contains(app.packageName),
                                        onClick = { handleAppClick(app) },
                                        onToggleAllowed = { onToggleAppAllowed(app) },
                                        onTogglePinDock = { onTogglePinToDock(app.packageName) },
                                        onStartSwap = { swapCandidatePackage = app.packageName },
                                        onMoveStep = { delta -> onMoveHomeAppStep(app.packageName, delta) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowApps.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Minimal iOS Page Indicator Dots + Swipe Up App Library Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalPages) { index ->
                    val isCurrent = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 18.dp else 7.dp,
                        label = "page_dot_w"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(7.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isCurrent) palette.accent else palette.inkSecondary.copy(alpha = 0.38f)
                            )
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .iosSpringClick { onSetAppLibraryOpen(true) }
                        .testTag("open_app_library_pill"),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Open App Library",
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "App Library",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkPrimary
                        )
                    }
                }
            }

            // 5. Premium Floating Translucent Pill Dock (4 customizable favorite apps)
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

    // --- Focus Mode Control Hub Page (Opens when clicking "Focus" app icon on Home Screen or Dock) ---
    if (uiState.isFocusHubOpen) {
        FocusControlHubModal(
            uiState = uiState,
            tasks = tasks,
            todayMinutes = todayMinutes,
            todaySessions = todaySessions,
            currentTimeMs = currentTimeMs,
            onDismiss = { onSetFocusHubOpen(false) },
            onSetHours = onSetHours,
            onSetMinutes = onSetMinutes,
            onApplyPreset = onApplyPreset,
            onTogglePomodoro = onTogglePomodoro,
            onSelectTask = onSelectTask,
            onOpenTasksTab = {
                onSetFocusHubOpen(false)
                onOpenTasksTab()
            },
            onOpenAppsTab = {
                onSetFocusHubOpen(false)
                onOpenAppsTab()
            },
            onRequestStartFocus = {
                if (uiState.permissions.allRequiredGranted) {
                    showConfirmStartDialog = true
                } else {
                    showMissingPermDialog = true
                }
            }
        )
    }

    // --- Smart Search Full-Screen Overlay (Swipe Down or Search button) ---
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

    // --- App Library Full-Screen Drawer (Swipe Up or App Library pill) ---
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
            onTogglePinDock = onTogglePinToDock
        )
    }

    // --- Launcher Edit & Customization Bottom Sheet (Opened via "Style & Widgets" / "Customize" in Edit Mode) ---
    if (showCustomizationSheet) {
        LauncherCustomizationSheet(
            uiState = uiState,
            onDismiss = { showCustomizationSheet = false },
            onSetWallpaperStyle = onSetWallpaperStyle,
            onSetIconPack = onSetIconPack,
            onSetIconSize = onSetIconSize,
            onSetGridColumns = onSetGridColumns,
            onSetShowAppLabels = onSetShowAppLabels,
            onSetWidgetSize = onSetWidgetSize,
            onToggleBuiltInWidget = onToggleBuiltInWidget,
            onSelectTheme = onSelectTheme
        )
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
                        text = "• Disallowed apps are strictly blocked & auto-closed on launch.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Incoming & active phone calls remain allowed.",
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
                        onSetFocusHubOpen(false)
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

/**
 * Rounded-Square Application Icon Tile with:
 * - Custom Icon Packs (iOS Squircle, Realme Aquamorphic, Frosted Glass, Minimal Mono)
 * - Adjustable Icon Sizes (52dp, 58dp, 64dp)
 * - Show/Hide App Labels toggle
 * - Subtle Edit-mode jiggle & Long-press management popup (Open, Pin/Unpin Dock, Allow in Focus, Swap Position, Move Left/Right, App Info)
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
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showContextMenu by remember { mutableStateOf(false) }

    val iconBitmap: ImageBitmap? by produceState(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null && !app.isFocusVirtualApp) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    val jiggleRotation = if (isEditMode) {
        val infinite = rememberInfiniteTransition(label = "icon_jiggle")
        val angle by infinite.animateFloat(
            initialValue = -1.8f,
            targetValue = 1.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 150),
                repeatMode = RepeatMode.Reverse
            ),
            label = "jiggle_deg"
        )
        angle
    } else 0f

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
                .graphicsLayer { rotationZ = jiggleRotation }
                .clip(RoundedCornerShape(18.dp))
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
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(
                            elevation = 6.dp,
                            shape = cornerShape,
                            ambientColor = Color.Black.copy(alpha = 0.25f)
                        ),
                    shape = cornerShape,
                    color = when {
                        app.isFocusVirtualApp -> Color.Transparent
                        prefs.iconPack == LauncherIconPack.FROSTED_GLASS ->
                            palette.surface.copy(alpha = 0.82f)
                        else -> palette.elevated.copy(alpha = 0.90f)
                    },
                    border = BorderStroke(
                        width = if (isSwapSelected) 2.dp else 1.dp,
                        color = when {
                            isSwapSelected -> palette.gold
                            app.isFocusVirtualApp -> palette.specularBorder
                            app.isAllowed -> palette.emerald.copy(alpha = 0.55f)
                            else -> palette.specularBorder
                        }
                    )
                ) {
                    if (app.isFocusVirtualApp) {
                        // Built-in Premium Focus App Icon Tile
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
                                contentDescription = "Open Focus Mode Hub",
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

                // Emerald indicator dot for apps allowed during Strict Focus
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

        // Long-Press App Management Context Menu
        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            modifier = Modifier.background(palette.surface)
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (app.isFocusVirtualApp) "Open Focus Mode Hub" else "Open ${app.label}",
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
                text = { Text("Swap Icon Position", color = palette.inkPrimary) },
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
                text = { Text("Move Earlier in Grid", color = palette.inkPrimary) },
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
                text = { Text("Move Later in Grid", color = palette.inkPrimary) },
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
                elevation = 16.dp,
                shape = RoundedCornerShape(32.dp),
                ambientColor = Color.Black.copy(alpha = 0.35f)
            )
            .testTag("floating_ios_dock"),
        shape = RoundedCornerShape(32.dp),
        color = palette.dockSurface,
        border = BorderStroke(1.dp, palette.specularBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            dockApps.take(4).forEach { app ->
                val iconBitmap: ImageBitmap? by produceState(
                    initialValue = AppIconCache.getCached(app.packageName),
                    key1 = app.packageName
                ) {
                    if (value == null && !app.isFocusVirtualApp) {
                        value = AppIconCache.loadIcon(context, app.packageName)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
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
                                    contentDescription = "Open Focus Mode",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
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
                                    modifier = Modifier.size(24.dp)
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
 * Dedicated Focus Mode Control Hub Page:
 * Opens when clicking the "Focus" app icon on the Home Launcher or tapping the Screen-Time widget.
 * Allows configuring hours/minutes, presets, Pomodoro intervals, study tasks, and starting Strict Focus.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FocusControlHubModal(
    uiState: FocusUiState,
    tasks: List<StudyTask>,
    todayMinutes: Int,
    todaySessions: Int,
    currentTimeMs: Long,
    onDismiss: () -> Unit,
    onSetHours: (Int) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onApplyPreset: (Int, Int, Int, Int) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit,
    onSelectTask: (Long?) -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onRequestStartFocus: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val haptics = LocalHapticFeedback.current
    var showCustomTimerControls by remember { mutableStateOf(true) }

    val endTimeLabel = remember(currentTimeMs, uiState.selectedHours, uiState.selectedMinutes) {
        val endMs = currentTimeMs + uiState.totalSelectedMinutes * 60_000L
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(endMs))
    }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val selectedTask = remember(activeTasks, uiState.selectedTaskId) {
        activeTasks.firstOrNull { it.id == uiState.selectedTaskId } ?: activeTasks.firstOrNull()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
        contentColor = palette.inkPrimary,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Column {
                        Text(
                            text = "Focus Mode Sanctuary",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Strict Anti-Tamper & Call-Safe Study Lock",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Focus Hub",
                        tint = palette.inkSecondary
                    )
                }
            }

            GlassObsidianCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column {
                            Text(
                                text = "SESSION DURATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                letterSpacing = 1.2.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatHoursMinutes(uiState.selectedHours, uiState.selectedMinutes),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    color = palette.inkPrimary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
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

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick { showCustomTimerControls = !showCustomTimerControls },
                            shape = RoundedCornerShape(14.dp),
                            color = if (showCustomTimerControls) palette.accent.copy(alpha = 0.22f) else palette.elevated,
                            border = BorderStroke(1.dp, if (showCustomTimerControls) palette.accent else palette.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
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
                                    text = if (showCustomTimerControls) "Hide Steppers" else "Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }

                    // Presets
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(STUDY_PRESETS) { preset ->
                            val selected = uiState.selectedHours == preset.hours &&
                                uiState.selectedMinutes == preset.minutes
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .iosSpringClick {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onApplyPreset(preset.hours, preset.minutes, preset.workMin, preset.breakMin)
                                    }
                                    .testTag("preset_${preset.hours}_${preset.minutes}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) palette.accent else palette.elevated,
                                border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else palette.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showCustomTimerControls,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                        val next = if (uiState.selectedMinutes % 5 == 0) uiState.selectedMinutes - 5 else uiState.selectedMinutes - 1
                                        onSetMinutes(next.coerceAtLeast(0))
                                    },
                                    onIncrement = {
                                        val next = if (uiState.selectedMinutes % 5 == 0) uiState.selectedMinutes + 5 else uiState.selectedMinutes + 1
                                        onSetMinutes(next.coerceAtMost(55))
                                    },
                                    decrementTag = "minutes_minus_button",
                                    incrementTag = "minutes_plus_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.elevated.copy(alpha = 0.75f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pomodoro Intervals",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "${uiState.pomodoroWorkMinutes}m focus • ${uiState.pomodoroBreakMinutes}m rest",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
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

                    // Active Task Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(palette.elevated.copy(alpha = 0.72f))
                            .clickable(onClick = onOpenTasksTab)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FactCheck,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = selectedTask?.title ?: "Tap to select or add a study task",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedTask != null) palette.inkPrimary else palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (activeTasks.size > 1) {
                            IconButton(
                                onClick = {
                                    val currIdx = activeTasks.indexOfFirst { it.id == selectedTask?.id }
                                    val nextTask = activeTasks[(currIdx + 1) % activeTasks.size]
                                    onSelectTask(nextTask.id)
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Switch task",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Allowed Apps Quick Summary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(palette.elevated.copy(alpha = 0.72f))
                            .clickable(onClick = onOpenAppsTab)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = palette.emerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${uiState.allowedAppsCount} Allowed • ${uiState.blockedAppsCount} Blocked (${todayMinutes}m today)",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkPrimary
                            )
                        }
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                    }

                    // Start Strict Focus Primary CTA
                    FocusGradientButton(
                        text = "Enable Strict Focus Mode",
                        onClick = onRequestStartFocus,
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
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * iOS-Inspired Smart Search Overlay (Swipe Down or Search button):
 * - Instant search across all installed apps
 * - Recently used applications
 * - Suggested applications
 * - 1-tap Contacts search delegation via system Contacts intent (zero sensitive permission required)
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

                // Contacts Quick Lookup Action (Zero sensitive READ_CONTACTS permission required)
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
    val iconBitmap: ImageBitmap? by produceState(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null && !app.isFocusVirtualApp) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .iosSpringClick(onClick = onClick),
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
 * Categorized iOS App Library Drawer (Swipe Up from Home Screen)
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
    onTogglePinDock: (String) -> Unit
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
                        text = "${filteredApps.size} installed apps • Long-press any icon for options",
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
                            .iosSpringClick { onCategoryChange(cat) },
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
                    key = { row -> row.joinToString("|") { it.packageName } }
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

/**
 * Full Launcher Customization Bottom Sheet (Wallpapers, Icon Packs, Icon Sizes, Grid Columns,
 * App Labels Toggle, Widget Sizes, Active Widgets, and Light/Dark Theme Switcher).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LauncherCustomizationSheet(
    uiState: FocusUiState,
    onDismiss: () -> Unit,
    onSetWallpaperStyle: (LauncherWallpaperStyle) -> Unit,
    onSetIconPack: (LauncherIconPack) -> Unit,
    onSetIconSize: (LauncherIconSize) -> Unit,
    onSetGridColumns: (Int) -> Unit,
    onSetShowAppLabels: (Boolean) -> Unit,
    onSetWidgetSize: (LauncherWidgetSize) -> Unit,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onSelectTheme: (FocusAppTheme) -> Unit
) {
    val palette = LocalFocusPalette.current
    val prefs = uiState.launcherPrefs

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
        contentColor = palette.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Customize Home Screen",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "iOS 18 & Realme UI 6.0 Personalization",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", color = palette.accent, fontWeight = FontWeight.Bold)
                }
            }

            // 1. Wallpaper Gradients
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Wallpaper, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Wallpapers", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LauncherWallpaperStyle.entries) { wp ->
                        val selected = prefs.wallpaperStyle == wp
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick { onSetWallpaperStyle(wp) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) palette.accent else palette.elevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                        ) {
                            Text(
                                text = wp.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else palette.inkPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // 2. Custom Icon Packs
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Icon Packs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LauncherIconPack.entries) { pack ->
                        val selected = prefs.iconPack == pack
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .iosSpringClick { onSetIconPack(pack) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) palette.accent else palette.elevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                        ) {
                            Text(
                                text = pack.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else palette.inkPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // 3. Grid Columns & Icon Sizes & Labels
            GlassObsidianCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Grid Columns", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 5).forEach { cols ->
                                val selected = prefs.gridColumns == cols
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSetGridColumns(cols) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.accent else palette.elevated
                                ) {
                                    Text(
                                        text = "$cols Columns",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else palette.inkSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Icon Size", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LauncherIconSize.entries.forEach { size ->
                                val selected = prefs.iconSize == size
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSetIconSize(size) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.accent else palette.elevated
                                ) {
                                    Text(
                                        text = size.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White else palette.inkSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Application Labels", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = prefs.showAppLabels,
                            onCheckedChange = onSetShowAppLabels,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.accent
                            )
                        )
                    }
                }
            }

            // 4. Widgets Toggle & Size
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Widgets, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Home Screen Widgets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LauncherWidgetSize.entries.forEach { wSize ->
                            val selected = prefs.widgetSize == wSize
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetWidgetSize(wSize) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) palette.accent else palette.elevated
                            ) {
                                Text(
                                    text = wSize.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else palette.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BuiltInWidgetType.entries.forEach { widget ->
                        val enabled = prefs.enabledWidgets.contains(widget.id)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .iosSpringClick { onToggleBuiltInWidget(widget) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (enabled) palette.emeraldContainer else palette.elevated,
                            border = BorderStroke(1.dp, if (enabled) palette.emerald else palette.border)
                        ) {
                            Text(
                                text = widget.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (enabled) palette.emerald else palette.inkSecondary,
                                fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 5. Quick Light / Dark Theme Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Light Mode (Arctic Frost)", style = MaterialTheme.typography.titleSmall)
                Switch(
                    checked = uiState.selectedTheme == FocusAppTheme.ARCTIC_FROST,
                    onCheckedChange = { isLight ->
                        onSelectTheme(
                            if (isLight) FocusAppTheme.ARCTIC_FROST else FocusAppTheme.GLASS_OBSIDIAN
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.accent
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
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
