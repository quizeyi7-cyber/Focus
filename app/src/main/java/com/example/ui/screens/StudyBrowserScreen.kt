package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.system.PermissionHelper
import com.example.system.StudyBrowserFilter
import com.example.system.StudyPortalShortcut
import com.example.system.StudyUrlVerdict
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.LocalFocusPalette
import java.io.ByteArrayInputStream

/**
 * In-Built Focus Study Browser:
 * - Blocks all Adult, Porn, NSFW, Gambling, Gaming, Social Media, Video Streaming, and distracting sites.
 * - Allows ONLY verified academic, research, encyclopedia, coding documentation, and SafeSearch study portals.
 * - Can be used both as a main tab and as an inline overlay during active Strict Focus Mode.
 */
@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyBrowserScreen(
    initialUrl: String? = null,
    isFullscreenOverlay: Boolean = false,
    onCloseOverlay: (() -> Unit)? = null
) {
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember {
        mutableStateOf(initialUrl?.takeIf { it.isNotBlank() } ?: StudyBrowserFilter.DEFAULT_HOME_URL)
    }
    var addressInput by remember { mutableStateOf(currentUrl) }
    var pageTitle by remember { mutableStateOf("Focus Study Browser") }
    var loadProgress by remember { mutableIntStateOf(100) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showStudyHubHome by remember { mutableStateOf(initialUrl.isNullOrBlank()) }
    var blockedVerdict by remember { mutableStateOf<StudyUrlVerdict.Blocked?>(null) }
    var blockedCountInSession by remember { mutableIntStateOf(0) }
    var isDefaultBrowser by remember {
        mutableStateOf(PermissionHelper.isDefaultBrowserApp(context))
    }

    val browserRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultBrowser = PermissionHelper.isDefaultBrowserApp(context)
    }

    fun navigateToInput(rawInput: String) {
        focusManager.clearFocus()
        when (val verdict = StudyBrowserFilter.evaluateInputOrUrl(rawInput)) {
            is StudyUrlVerdict.Allowed -> {
                blockedVerdict = null
                showStudyHubHome = false
                currentUrl = verdict.normalizedUrl
                addressInput = verdict.normalizedUrl
                webViewRef?.loadUrl(verdict.normalizedUrl)
            }
            is StudyUrlVerdict.Blocked -> {
                blockedCountInSession++
                blockedVerdict = verdict
                showStudyHubHome = false
                webViewRef?.stopLoading()
            }
        }
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            navigateToInput(initialUrl)
        }
    }

    BackHandler(enabled = canGoBack || !showStudyHubHome || blockedVerdict != null || isFullscreenOverlay) {
        when {
            blockedVerdict != null -> {
                blockedVerdict = null
                if (webViewRef?.canGoBack() == true) {
                    webViewRef?.goBack()
                } else {
                    showStudyHubHome = true
                }
            }
            !showStudyHubHome && webViewRef?.canGoBack() == true -> {
                webViewRef?.goBack()
            }
            !showStudyHubHome -> {
                showStudyHubHome = true
                addressInput = ""
            }
            isFullscreenOverlay && onCloseOverlay != null -> {
                onCloseOverlay()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            } catch (_: Exception) {
            }
            webViewRef = null
        }
    }

    val rootModifier = if (isFullscreenOverlay) {
        Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    } else {
        Modifier.fillMaxSize()
    }

    BoxWithConstraints(
        modifier = rootModifier,
        contentAlignment = Alignment.TopCenter
    ) {
        val isLargeScreen = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLargeScreen) 900.dp else 720.dp)
        ) {
            // 1. Top Study Browser Shield Omnibox & Navigation Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header Status Strip: Study Shield Active + Close/Default Browser Action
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
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(palette.emerald.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = palette.emerald,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Focus Study Browser",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Adult, Gaming & Social Sites Blocked • Study Only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.emerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!isDefaultBrowser && !isFullscreenOverlay) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .iosSpringClick {
                                            PermissionHelper.markExternalNavigation()
                                            try {
                                                browserRoleLauncher.launch(
                                                    PermissionHelper.requestDefaultBrowserIntent(context)
                                                )
                                            } catch (_: Exception) {
                                                PermissionHelper.launchSafe(
                                                    context,
                                                    PermissionHelper.defaultAppsSettingsIntent()
                                                )
                                            }
                                        }
                                        .testTag("set_default_study_browser_chip"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "Set Default",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            if (isFullscreenOverlay && onCloseOverlay != null) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .iosSpringClick(onClick = onCloseOverlay)
                                        .testTag("close_study_browser_overlay_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.elevated,
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Return to Focus Timer",
                                            tint = palette.inkPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Timer",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Omnibox URL / Academic Search Row + Nav Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                blockedVerdict = null
                                showStudyHubHome = true
                                addressInput = ""
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("study_browser_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Study Portals Home",
                                tint = if (showStudyHubHome) palette.emerald else palette.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (blockedVerdict != null) {
                                    blockedVerdict = null
                                } else if (webViewRef?.canGoBack() == true) {
                                    webViewRef?.goBack()
                                } else {
                                    showStudyHubHome = true
                                }
                            },
                            enabled = canGoBack || !showStudyHubHome || blockedVerdict != null,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = if (canGoBack || !showStudyHubHome) palette.inkPrimary else palette.inkSubtle,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Address & Safe Study Search Box
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.elevated)
                                .border(1.dp, palette.emerald.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Safe Study Filter Active",
                                    tint = palette.emerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (addressInput.isEmpty()) {
                                        Text(
                                            text = "Search Wikipedia or enter study URL...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSubtle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = addressInput,
                                        onValueChange = { addressInput = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = palette.inkPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(palette.emerald),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Uri,
                                            imeAction = ImeAction.Go
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onGo = { navigateToInput(addressInput) },
                                            onSearch = { navigateToInput(addressInput) },
                                            onDone = { navigateToInput(addressInput) }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("study_browser_url_input")
                                    )
                                }
                                if (addressInput.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear URL",
                                        tint = palette.inkSecondary,
                                        modifier = Modifier
                                            .size(17.dp)
                                            .clickable { addressInput = "" }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (showStudyHubHome && addressInput.isNotBlank()) {
                                    navigateToInput(addressInput)
                                } else {
                                    blockedVerdict = null
                                    webViewRef?.reload()
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("study_browser_go_refresh_button")
                        ) {
                            Icon(
                                imageVector = if (showStudyHubHome) Icons.Rounded.Search else Icons.Rounded.Refresh,
                                contentDescription = "Go or Reload",
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Quick Curated Study Portals Strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(StudyBrowserFilter.CURATED_STUDY_PORTALS, key = { it.url }) { portal ->
                            val isCurrentHost = !showStudyHubHome &&
                                currentUrl.contains(
                                    portal.url.removePrefix("https://").removePrefix("www."),
                                    ignoreCase = true
                                )
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { navigateToInput(portal.url) }
                                    .testTag("study_portal_chip_${portal.badge.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrentHost) {
                                    palette.emeraldContainer
                                } else {
                                    palette.elevated.copy(alpha = 0.85f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isCurrentHost) palette.emerald else palette.border.copy(alpha = 0.6f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = if (isCurrentHost) palette.emerald else palette.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = portal.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isCurrentHost) FontWeight.Bold else FontWeight.Medium,
                                        color = palette.inkPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Loading progress indicator
            AnimatedVisibility(
                visible = !showStudyHubHome && blockedVerdict == null && loadProgress in 1..99,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = palette.emerald,
                    trackColor = palette.elevated
                )
            }

            // 2. Main Browser Viewport: Blocked Shield Card OR Study Hub Portal Grid OR Filtered WebView
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Underlying Hardware-Accelerated Study WebView (kept alive across home/portal toggles for instant navigation)
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("study_browser_webview"),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                loadsImagesAutomatically = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                safeBrowsingEnabled = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                mediaPlaybackRequiresUserGesture = true
                                setSupportMultipleWindows(false)
                                javaScriptCanOpenWindowsAutomatically = false
                                allowFileAccess = false
                                allowContentAccess = false
                                cacheMode = WebSettings.LOAD_DEFAULT
                            }

                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        pageTitle = title
                                    }
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = request?.url?.toString() ?: return true
                                    return when (
                                        val verdict = StudyBrowserFilter.evaluateNavigationUrl(
                                            url = targetUrl,
                                            isSubResource = !request.isForMainFrame
                                        )
                                    ) {
                                        is StudyUrlVerdict.Allowed -> {
                                            if (request.isForMainFrame) {
                                                blockedVerdict = null
                                                currentUrl = verdict.normalizedUrl
                                                addressInput = verdict.normalizedUrl
                                            }
                                            false
                                        }
                                        is StudyUrlVerdict.Blocked -> {
                                            if (request.isForMainFrame) {
                                                blockedCountInSession++
                                                blockedVerdict = verdict
                                            }
                                            true
                                        }
                                    }
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val reqUrl = request?.url?.toString() ?: return null
                                    val isMain = request.isForMainFrame
                                    val verdict = StudyBrowserFilter.evaluateNavigationUrl(
                                        url = reqUrl,
                                        isSubResource = !isMain
                                    )
                                    if (verdict is StudyUrlVerdict.Blocked) {
                                        return WebResourceResponse(
                                            "text/plain",
                                            "UTF-8",
                                            403,
                                            "Blocked by Focus Study Shield",
                                            emptyMap(),
                                            ByteArrayInputStream(ByteArray(0))
                                        )
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?
                                ) {
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        val verdict = StudyBrowserFilter.evaluateNavigationUrl(
                                            url = url,
                                            isSubResource = false
                                        )
                                        if (verdict is StudyUrlVerdict.Blocked) {
                                            view?.stopLoading()
                                            blockedCountInSession++
                                            blockedVerdict = verdict
                                            return
                                        }
                                        currentUrl = url
                                        addressInput = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }
                            }

                            webViewRef = this
                        }
                    },
                    update = { view ->
                        webViewRef = view
                    }
                )

                // Overlay 1: Study Hub Home Portal (Curated Study Sites + Filter Protection Summary)
                if (showStudyHubHome && blockedVerdict == null) {
                    StudyBrowserHomePortal(
                        blockedCountInSession = blockedCountInSession,
                        onOpenPortal = { portal -> navigateToInput(portal.url) },
                        onSearchQuery = { query -> navigateToInput(query) }
                    )
                }

                // Overlay 2: Strict Site Blocked Shield Screen
                val activeBlocked = blockedVerdict
                if (activeBlocked != null) {
                    StudySiteBlockedOverlay(
                        blocked = activeBlocked,
                        onReturnToStudyHub = {
                            blockedVerdict = null
                            showStudyHubHome = true
                            addressInput = ""
                        },
                        onOpenPortal = { portal -> navigateToInput(portal.url) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyBrowserHomePortal(
    blockedCountInSession: Int,
    onOpenPortal: (StudyPortalShortcut) -> Unit,
    onSearchQuery: (String) -> Unit
) {
    val palette = LocalFocusPalette.current
    var quickQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Study Shield Card
        GlassObsidianCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            accentBorderColor = palette.emerald.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = palette.emerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "STRICT STUDY-ONLY ENGINE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.emerald,
                            letterSpacing = 0.9.sp
                        )
                    }

                    if (blockedCountInSession > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.coralContainer.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "$blockedCountInSession Blocked",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.coral,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Distraction-Free Academic Research",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Text(
                    text = "External browsers (Chrome, Firefox, Opera, Samsung Internet, Brave) and all Adult, Gaming, Social Media, and Video Streaming sites are blocked. Only verified educational, research, and documentation sites are allowed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )

                // Quick Academic Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.elevated)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (quickQuery.isEmpty()) {
                            Text(
                                text = "Search Wikipedia academic topics...",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSubtle
                            )
                        }
                        BasicTextField(
                            value = quickQuery,
                            onValueChange = { quickQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = palette.inkPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(palette.emerald),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (quickQuery.isNotBlank()) onSearchQuery(quickQuery)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (quickQuery.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSearchQuery(quickQuery) },
                            shape = RoundedCornerShape(10.dp),
                            color = palette.emerald
                        ) {
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Active Content Shield Pills
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Adult & NSFW Blocked",
                "Gaming Sites Blocked",
                "Social Media Blocked",
                "Other Browsers Blocked"
            ).forEach { ruleLabel ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = palette.coral,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = ruleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                    }
                }
            }
        }

        // Verified Study Portals Grid
        Text(
            text = "VERIFIED STUDY & RESEARCH PORTALS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = palette.inkSecondary,
            letterSpacing = 1.0.sp
        )

        val rows = remember { StudyBrowserFilter.CURATED_STUDY_PORTALS.chunked(2) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { portal ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .iosSpringClick { onOpenPortal(portal) }
                                .testTag("portal_card_${portal.badge.lowercase()}"),
                            shape = RoundedCornerShape(18.dp),
                            color = palette.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.emeraldContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = palette.emerald,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = palette.accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = portal.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accent,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = portal.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = portal.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun StudySiteBlockedOverlay(
    blocked: StudyUrlVerdict.Blocked,
    onReturnToStudyHub: () -> Unit,
    onOpenPortal: (StudyPortalShortcut) -> Unit
) {
    val palette = LocalFocusPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .testTag("study_site_blocked_overlay"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlassObsidianCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            accentBorderColor = palette.coral.copy(alpha = 0.65f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(palette.coralContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = palette.coral,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.coralContainer.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = blocked.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.coral,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = "Site Blocked by Study Shield",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = blocked.host,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.coral,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = blocked.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                FocusGradientButton(
                    text = "Return to Verified Study Portals",
                    onClick = onReturnToStudyHub,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blocked_return_to_study_hub_button"),
                    accentGradient = listOf(palette.emerald, palette.accent)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudyBrowserFilter.CURATED_STUDY_PORTALS.take(3).forEach { portal ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenPortal(portal) },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.elevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.emerald,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = portal.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
