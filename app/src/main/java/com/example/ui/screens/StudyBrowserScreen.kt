package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.example.system.StudyBrowserFilter
import com.example.system.StudyUrlVerdict
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.LocalFocusPalette

/**
 * Simple, Fast, Zero-Clutter Focus Study Browser:
 * - Powered exclusively by Google Search with SafeSearch (`safe=active`) enforced.
 * - Available only during active Focus Mode.
 * - Blocks all Adult, Porn, NSFW, Gambling, Gaming, Social Media, Video Streaming, and Shopping sites.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyBrowserScreen(
    initialUrl: String? = null,
    isFullscreenOverlay: Boolean = true,
    onCloseOverlay: (() -> Unit)? = null
) {
    val palette = LocalFocusPalette.current
    val focusManager = LocalFocusManager.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var addressInput by remember { mutableStateOf("") }
    var isEditingAddress by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(100) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var blockedVerdict by remember { mutableStateOf<StudyUrlVerdict.Blocked?>(null) }

    fun loadGoogleHome() {
        focusManager.clearFocus()
        blockedVerdict = null
        addressInput = ""
        webViewRef?.loadUrl(StudyBrowserFilter.DEFAULT_HOME_URL)
    }

    fun navigateToInput(rawInput: String) {
        focusManager.clearFocus()
        when (val verdict = StudyBrowserFilter.evaluateInputOrUrl(rawInput)) {
            is StudyUrlVerdict.Allowed -> {
                blockedVerdict = null
                addressInput = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                webViewRef?.loadUrl(verdict.normalizedUrl)
            }
            is StudyUrlVerdict.Blocked -> {
                blockedVerdict = verdict
                webViewRef?.stopLoading()
            }
        }
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank() && webViewRef != null) {
            navigateToInput(initialUrl)
        }
    }

    BackHandler(enabled = true) {
        when {
            blockedVerdict != null -> {
                blockedVerdict = null
                if (webViewRef?.canGoBack() == true) {
                    webViewRef?.goBack()
                } else {
                    loadGoogleHome()
                }
            }
            webViewRef?.canGoBack() == true -> {
                webViewRef?.goBack()
            }
            onCloseOverlay != null -> {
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
                .widthIn(max = if (isLargeScreen) 920.dp else 720.dp)
        ) {
            // Simple, Responsive Google Study Toolbar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.surface.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Return to Active Focus Timer Button
                        if (onCloseOverlay != null) {
                            Surface(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .iosSpringClick(onClick = onCloseOverlay)
                                    .testTag("close_study_browser_overlay_button"),
                                shape = RoundedCornerShape(13.dp),
                                color = palette.emeraldContainer.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to Focus Timer",
                                        tint = palette.emerald,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Focus",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Google Study Search / URL Bar
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.elevated)
                                .border(
                                    width = 1.dp,
                                    color = if (isEditingAddress) palette.emerald else palette.border.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Google Study Search",
                                    tint = palette.emerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (addressInput.isEmpty()) {
                                        Text(
                                            text = "Search Google for study...",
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
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(palette.emerald),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Text,
                                            imeAction = ImeAction.Search
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onSearch = { navigateToInput(addressInput) },
                                            onGo = { navigateToInput(addressInput) },
                                            onDone = { navigateToInput(addressInput) }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { isEditingAddress = it.isFocused }
                                            .testTag("study_browser_url_input")
                                    )
                                }
                                if (addressInput.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .clickable { addressInput = "" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Search / Go Action Button
                        Surface(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .iosSpringClick {
                                    if (addressInput.isNotBlank()) {
                                        navigateToInput(addressInput)
                                    } else {
                                        loadGoogleHome()
                                    }
                                }
                                .testTag("study_browser_go_refresh_button"),
                            shape = RoundedCornerShape(13.dp),
                            color = palette.accent,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search Google",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Compact Browser Controls Row: Back | Forward | Google Home | Reload | Study Shield Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (blockedVerdict != null) {
                                        blockedVerdict = null
                                    } else if (webViewRef?.canGoBack() == true) {
                                        webViewRef?.goBack()
                                    }
                                },
                                enabled = canGoBack || blockedVerdict != null,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("study_browser_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Page Back",
                                    tint = if (canGoBack || blockedVerdict != null) palette.inkPrimary else palette.inkSubtle.copy(alpha = 0.45f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (webViewRef?.canGoForward() == true) {
                                        blockedVerdict = null
                                        webViewRef?.goForward()
                                    }
                                },
                                enabled = canGoForward,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("study_browser_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Page Forward",
                                    tint = if (canGoForward) palette.inkPrimary else palette.inkSubtle.copy(alpha = 0.45f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = { loadGoogleHome() },
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("study_browser_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = "Google Search Home",
                                    tint = palette.emerald,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    blockedVerdict = null
                                    webViewRef?.reload()
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("study_browser_reload_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reload Page",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Subtle Study Shield Active Indicator
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = palette.emerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Google SafeStudy • Adult & Games Blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Thin Loading Progress Indicator
            AnimatedVisibility(
                visible = blockedVerdict == null && loadProgress in 1..99,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = palette.emerald,
                    trackColor = palette.elevated
                )
            }

            // Main WebView Viewport + Blocked Shield Overlay
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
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

                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, false)

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    // Strictly reject untrusted, expired, or self-signed SSL/TLS certificates
                                    handler?.cancel()
                                    val failedUrl = error?.url ?: ""
                                    blockedVerdict = StudyUrlVerdict.Blocked(
                                        originalInput = failedUrl,
                                        host = failedUrl.ifBlank { "Untrusted Certificate" },
                                        category = "Untrusted SSL Certificate Blocked",
                                        reason = "This site's SSL/TLS security certificate is invalid or untrusted. Connection blocked to protect your security."
                                    )
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = request?.url?.toString() ?: return true
                                    val isMain = request.isForMainFrame
                                    return when (
                                        val verdict = StudyBrowserFilter.evaluateNavigationUrl(
                                            url = targetUrl,
                                            isSubResource = !isMain
                                        )
                                    ) {
                                        is StudyUrlVerdict.Allowed -> {
                                            if (isMain) {
                                                blockedVerdict = null
                                                if (!isEditingAddress) {
                                                    addressInput = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                                                }
                                                if (verdict.normalizedUrl != targetUrl) {
                                                    view?.loadUrl(verdict.normalizedUrl)
                                                    return true
                                                }
                                            }
                                            false
                                        }
                                        is StudyUrlVerdict.Blocked -> {
                                            if (isMain) {
                                                blockedVerdict = verdict
                                            }
                                            true
                                        }
                                    }
                                }

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?
                                ) {
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        when (
                                            val verdict = StudyBrowserFilter.evaluateNavigationUrl(
                                                url = url,
                                                isSubResource = false
                                            )
                                        ) {
                                            is StudyUrlVerdict.Blocked -> {
                                                view?.stopLoading()
                                                blockedVerdict = verdict
                                                return
                                            }
                                            is StudyUrlVerdict.Allowed -> {
                                                if (!isEditingAddress) {
                                                    addressInput = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                                                }
                                            }
                                        }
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

                            // Immediately load Google Search (or validated initial URL) on creation
                            val startTarget = initialUrl?.takeIf { it.isNotBlank() }
                                ?: StudyBrowserFilter.DEFAULT_HOME_URL
                            when (val verdict = StudyBrowserFilter.evaluateInputOrUrl(startTarget)) {
                                is StudyUrlVerdict.Allowed -> {
                                    addressInput = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                                    loadUrl(verdict.normalizedUrl)
                                }
                                is StudyUrlVerdict.Blocked -> {
                                    blockedVerdict = verdict
                                }
                            }
                        }
                    },
                    update = { view ->
                        webViewRef = view
                    }
                )

                // Clean Blocked Shield Screen when Adult, Gaming, Social Media, or Distracting Site is Blocked
                val activeBlocked = blockedVerdict
                if (activeBlocked != null) {
                    StudySiteBlockedOverlay(
                        blocked = activeBlocked,
                        onBackToGoogleSearch = { loadGoogleHome() }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudySiteBlockedOverlay(
    blocked: StudyUrlVerdict.Blocked,
    onBackToGoogleSearch: () -> Unit
) {
    val palette = LocalFocusPalette.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas.copy(alpha = 0.98f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassObsidianCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("study_site_blocked_card"),
            cornerRadius = 26.dp,
            accentBorderColor = palette.coral.copy(alpha = 0.55f)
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
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(palette.coralContainer.copy(alpha = 0.78f))
                        .border(1.dp, palette.coral.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = palette.coral,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = blocked.category,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = blocked.host,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.coral,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = blocked.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                FocusGradientButton(
                    text = "Back to Google Search",
                    onClick = onBackToGoogleSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blocked_site_return_hub_button"),
                    accentGradient = listOf(palette.emerald, palette.accent)
                )
            }
        }
    }
}
