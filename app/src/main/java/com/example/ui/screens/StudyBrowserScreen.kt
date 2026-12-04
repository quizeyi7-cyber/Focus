package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFocusPalette
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import android.content.Intent
import android.webkit.PermissionRequest
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Language

data class StudyBrowserHistoryEntry(
    val title: String,
    val url: String,
    val timestampMs: Long
)

data class StudyBrowserSiteDataEntry(
    val host: String,
    val title: String,
    val latestUrl: String,
    val cookieCount: Int,
    val cookiePreview: String,
    val visitCount: Int,
    val lastVisitedMs: Long,
    val isActiveTab: Boolean,
    val isGoogleProtected: Boolean
)

private fun isProtectedGoogleHost(rawHost: String): Boolean {
    val h = rawHost.trim().lowercase(Locale.US).removePrefix("www.")
    return h == "google.com" ||
        h.endsWith(".google.com") ||
        h.startsWith("google.") ||
        h.contains(".google.")
}

data class StudyBrowserDownloadEntry(
    val downloadId: Long,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val timestampMs: Long
)

private object StudyBrowserDownloadsStore {
    private const val PREFS_NAME = "focus_study_browser_prefs"
    private const val KEY_DOWNLOADS_JSON = "downloads_entries_v1"
    private const val MAX_ENTRIES = 100

    fun loadDownloads(context: Context): List<StudyBrowserDownloadEntry> {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_DOWNLOADS_JSON, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val list = ArrayList<StudyBrowserDownloadEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val fileName = obj.optString("fileName")
                if (fileName.isNotBlank()) {
                    list.add(
                        StudyBrowserDownloadEntry(
                            downloadId = obj.optLong("downloadId", -1L),
                            fileName = fileName,
                            url = obj.optString("url"),
                            mimeType = obj.optString("mimeType", "*/*"),
                            timestampMs = obj.optLong("ts", System.currentTimeMillis())
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordDownload(
        context: Context,
        currentList: MutableList<StudyBrowserDownloadEntry>,
        downloadId: Long,
        fileName: String,
        url: String,
        mimeType: String?
    ) {
        val cleanName = fileName.trim().ifBlank { "study_file_${System.currentTimeMillis()}" }
        currentList.removeAll { it.downloadId == downloadId && downloadId > 0L }
        currentList.add(
            0,
            StudyBrowserDownloadEntry(
                downloadId = downloadId,
                fileName = cleanName,
                url = url.trim(),
                mimeType = mimeType?.takeIf { it.isNotBlank() } ?: "*/*",
                timestampMs = System.currentTimeMillis()
            )
        )
        while (currentList.size > MAX_ENTRIES) {
            currentList.removeAt(currentList.lastIndex)
        }
        saveDownloads(context, currentList)
    }

    fun clearDownloads(context: Context, currentList: MutableList<StudyBrowserDownloadEntry>) {
        currentList.clear()
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_DOWNLOADS_JSON)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun saveDownloads(context: Context, list: List<StudyBrowserDownloadEntry>) {
        try {
            val arr = JSONArray()
            for (entry in list) {
                val obj = JSONObject()
                obj.put("downloadId", entry.downloadId)
                obj.put("fileName", entry.fileName)
                obj.put("url", entry.url)
                obj.put("mimeType", entry.mimeType)
                obj.put("ts", entry.timestampMs)
                arr.put(obj)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DOWNLOADS_JSON, arr.toString())
                .apply()
        } catch (_: Exception) {
        }
    }
}

private class StudyBrowserTab(
    val id: Int,
    initialUrl: String = StudyBrowserFilter.DEFAULT_HOME_URL
) {
    var title by mutableStateOf("Google Study")
    var currentUrl by mutableStateOf(initialUrl)
    var displayAddress by mutableStateOf(StudyBrowserFilter.formatCleanDisplayAddress(initialUrl))
    var loadProgress by mutableIntStateOf(100)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var textZoomPercent by mutableIntStateOf(100)
    var blockedVerdict by mutableStateOf<StudyUrlVerdict.Blocked?>(null)
    var webView: WebView? = null
}

private object StudyBrowserHistoryStore {
    private const val PREFS_NAME = "focus_study_browser_prefs"
    private const val KEY_HISTORY_JSON = "history_entries_v1"
    private const val MAX_ENTRIES = 80

    fun loadHistory(context: Context): List<StudyBrowserHistoryEntry> {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val list = ArrayList<StudyBrowserHistoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url")
                if (url.isNotBlank()) {
                    list.add(
                        StudyBrowserHistoryEntry(
                            title = obj.optString("title").ifBlank { url },
                            url = url,
                            timestampMs = obj.optLong("ts", System.currentTimeMillis())
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordVisit(
        context: Context,
        currentList: MutableList<StudyBrowserHistoryEntry>,
        title: String,
        url: String
    ) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty() || cleanUrl == "about:blank") return
        val cleanTitle = title.trim().ifBlank {
            StudyBrowserFilter.formatCleanDisplayAddress(cleanUrl).ifBlank { "Google Study" }
        }
        // Avoid duplicate consecutive entries
        if (currentList.firstOrNull()?.url == cleanUrl) {
            if (currentList.first().title != cleanTitle) {
                currentList[0] = currentList[0].copy(title = cleanTitle)
                saveHistory(context, currentList)
            }
            return
        }
        currentList.removeAll { it.url == cleanUrl }
        currentList.add(
            0,
            StudyBrowserHistoryEntry(
                title = cleanTitle,
                url = cleanUrl,
                timestampMs = System.currentTimeMillis()
            )
        )
        while (currentList.size > MAX_ENTRIES) {
            currentList.removeAt(currentList.lastIndex)
        }
        saveHistory(context, currentList)
    }

    fun clearHistory(context: Context, currentList: MutableList<StudyBrowserHistoryEntry>) {
        currentList.clear()
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_HISTORY_JSON)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun removeHostHistory(
        context: Context,
        currentList: MutableList<StudyBrowserHistoryEntry>,
        targetHost: String
    ) {
        val normalizedTarget = targetHost.lowercase(Locale.US).removePrefix("www.")
        val removed = currentList.removeAll { entry ->
            val entryHost = try {
                Uri.parse(entry.url).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
            } catch (_: Exception) {
                ""
            }
            entryHost == normalizedTarget || entryHost.endsWith(".$normalizedTarget")
        }
        if (removed) {
            saveHistory(context, currentList)
        }
    }

    private fun saveHistory(context: Context, list: List<StudyBrowserHistoryEntry>) {
        try {
            val arr = JSONArray()
            for (entry in list) {
                val obj = JSONObject()
                obj.put("title", entry.title)
                obj.put("url", entry.url)
                obj.put("ts", entry.timestampMs)
                arr.put(obj)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_HISTORY_JSON, arr.toString())
                .apply()
        } catch (_: Exception) {
        }
    }
}

/**
 * Clean, Minimal, Chrome-Style Focus Study Browser:
 * - Single-row Chrome Omnibox toolbar: Close (`X`), Back, Pill Omnibox (`Search Google or type URL`),
 *   Chrome Tab Counter Badge (`[1]`), and 3-Dot Chrome Menu (`⋮`).
 * - Multi-Tab Engine: Instant tab switching, `+ New Tab`, close tabs, and automatic `window.open` / `target="_blank"` handling.
 * - Browsing History: Automatic history tracking of allowed study pages with 1-tap revisit & Clear History.
 * - Zooming: Full pinch-to-zoom + Chrome `⋮` menu Zoom bar (`-` | `100%` | `+`).
 * - Print / Save as PDF: Native Android `PrintManager` integration to save any study webpage or research article as a PDF.
 * - Safe Study Downloader: Downloads any allowed study file (PDF, slides, docs, datasets, images, archives) via Android `DownloadManager` while blocking downloads from any distracting/blocked domain.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyBrowserScreen(
    initialUrl: String? = null,
    isFullscreenOverlay: Boolean = true,
    onCloseOverlay: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = LocalFocusPalette.current
    val focusManager = LocalFocusManager.current

    val startTargetUrl = remember(initialUrl) {
        initialUrl?.takeIf { it.isNotBlank() } ?: StudyBrowserFilter.DEFAULT_HOME_URL
    }

    var nextTabId by remember { mutableIntStateOf(2) }
    val tabs = remember {
        mutableStateListOf(StudyBrowserTab(id = 1, initialUrl = startTargetUrl))
    }
    var activeTabId by remember { mutableIntStateOf(1) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    var addressInput by remember(activeTab.id) { mutableStateOf(activeTab.displayAddress) }
    var isEditingAddress by remember { mutableStateOf(false) }

    var isOverflowMenuOpen by remember { mutableStateOf(false) }
    var isTabSwitcherOpen by remember { mutableStateOf(false) }
    var isHistorySheetOpen by remember { mutableStateOf(false) }
    var isDownloadsSheetOpen by remember { mutableStateOf(false) }
    var isClearDataSheetOpen by remember { mutableStateOf(false) }
    var isReaderFullscreen by remember { mutableStateOf(false) }
    var html5FullscreenView by remember { mutableStateOf<View?>(null) }
    var html5FullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var pendingFileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var cookieRefreshVersion by remember { mutableIntStateOf(0) }
    var statusBannerMessage by remember { mutableStateOf<String?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { selectedUri: Uri? ->
        val callback = pendingFileChooserCallback
        pendingFileChooserCallback = null
        if (callback != null) {
            if (selectedUri != null) {
                callback.onReceiveValue(arrayOf(selectedUri))
            } else {
                callback.onReceiveValue(null)
            }
        }
    }

    val historyEntries = remember {
        mutableStateListOf<StudyBrowserHistoryEntry>().apply {
            addAll(StudyBrowserHistoryStore.loadHistory(context))
        }
    }

    val downloadEntries = remember {
        mutableStateListOf<StudyBrowserDownloadEntry>().apply {
            addAll(StudyBrowserDownloadsStore.loadDownloads(context))
        }
    }

    // Keep omnibox text synchronized with the active tab when the user is not typing
    LaunchedEffect(activeTab.id, activeTab.displayAddress, isEditingAddress) {
        if (!isEditingAddress) {
            addressInput = activeTab.displayAddress
        }
    }

    // Auto-hide non-blocking status banner after 2.8 seconds
    LaunchedEffect(statusBannerMessage) {
        if (statusBannerMessage != null) {
            delay(2_800L)
            statusBannerMessage = null
        }
    }

    fun showStatusMessage(msg: String) {
        statusBannerMessage = msg
    }

    /**
     * Handles Truecaller 1-Tap Login SDK intents (`truecaller://`, `intent://...package=com.truecaller...`)
     * and Google Lens visual search links (`google.lens://`, `googleapp://lens`, `intent://lens.google.com...`)
     * so neither is blocked during Focus Mode.
     */
    fun handleSpecialExternalOrAuthUrl(
        targetUrl: String,
        tab: StudyBrowserTab,
        webView: WebView?
    ): Boolean {
        val trimmed = targetUrl.trim()
        if (trimmed.isEmpty()) return false

        // 1. Truecaller SDK 1-Tap Login support
        if (StudyBrowserFilter.isTruecallerIntentOrUrl(trimmed) &&
            !trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            try {
                val parsedIntent = if (trimmed.startsWith("intent://", ignoreCase = true)) {
                    Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME)
                } else {
                    Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
                }
                parsedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val targetPkg = parsedIntent.`package`?.takeIf { it.isNotBlank() } ?: "com.truecaller"
                com.example.system.PermissionHelper.setCurrentlyAllowedForegroundPackage(targetPkg)
                com.example.system.PermissionHelper.markAllowedAppLaunched(targetPkg)
                com.example.system.PermissionHelper.markExternalNavigation()
                context.startActivity(parsedIntent)
                return true
            } catch (_: Exception) {
                val fallbackHttps = StudyBrowserFilter.extractHttpsUrlFromSpecialScheme(trimmed)
                if (!fallbackHttps.isNullOrBlank()) {
                    tab.blockedVerdict = null
                    tab.currentUrl = fallbackHttps
                    tab.displayAddress = StudyBrowserFilter.formatCleanDisplayAddress(fallbackHttps)
                    webView?.loadUrl(fallbackHttps)
                } else {
                    showStatusMessage("Truecaller app not installed — use OTP or Google login")
                }
                return true
            }
        }

        // 2. Google Lens visual search intent support
        if (StudyBrowserFilter.isGoogleLensIntentOrUrl(trimmed) &&
            !trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            val webLensUrl = StudyBrowserFilter.extractHttpsUrlFromSpecialScheme(trimmed)
                ?: StudyBrowserFilter.GOOGLE_LENS_HOME_URL
            val wantsNativeLensApp = trimmed.startsWith("google.lens://", ignoreCase = true) ||
                trimmed.lowercase(Locale.US).contains("package=com.google.ar.lens")
            if (wantsNativeLensApp) {
                try {
                    val lensIntent = if (trimmed.startsWith("intent://", ignoreCase = true)) {
                        Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME)
                    } else {
                        Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
                    }
                    lensIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (lensIntent.resolveActivity(context.packageManager) != null) {
                        val pkg = lensIntent.`package`?.takeIf { it.isNotBlank() } ?: "com.google.ar.lens"
                        com.example.system.PermissionHelper.setCurrentlyAllowedForegroundPackage(pkg)
                        com.example.system.PermissionHelper.markAllowedAppLaunched(pkg)
                        com.example.system.PermissionHelper.markExternalNavigation()
                        context.startActivity(lensIntent)
                        return true
                    }
                } catch (_: Exception) {
                }
            }
            tab.blockedVerdict = null
            tab.currentUrl = webLensUrl
            tab.displayAddress = StudyBrowserFilter.formatCleanDisplayAddress(webLensUrl)
            webView?.loadUrl(webLensUrl)
            return true
        }

        return false
    }

    fun enqueueSafeDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ) {
        if (!StudyBrowserFilter.isSafeDownloadUrl(url)) {
            showStatusMessage("Download blocked by Focus DNS Shield")
            return
        }
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            showStatusMessage("Use Print / Save PDF in menu to save this page")
            return
        }
        try {
            val fileName = URLUtil.guessFileName(trimmed, contentDisposition, mimeType)
                .ifBlank { "study_file_${System.currentTimeMillis()}" }
            val request = DownloadManager.Request(Uri.parse(trimmed)).apply {
                setTitle(fileName)
                setDescription("Focus Study Browser download")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                if (!mimeType.isNullOrBlank()) {
                    setMimeType(mimeType)
                }
                if (!userAgent.isNullOrBlank()) {
                    addRequestHeader("User-Agent", userAgent)
                }
                val cookie = try {
                    CookieManager.getInstance().getCookie(trimmed)
                } catch (_: Exception) {
                    null
                }
                if (!cookie.isNullOrBlank()) {
                    addRequestHeader("Cookie", cookie)
                }
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            if (dm != null) {
                val downloadId = dm.enqueue(request)
                StudyBrowserDownloadsStore.recordDownload(
                    context = context,
                    currentList = downloadEntries,
                    downloadId = downloadId,
                    fileName = fileName,
                    url = trimmed,
                    mimeType = mimeType
                )
                showStatusMessage("Downloading $fileName... (See Downloads in menu)")
            } else {
                showStatusMessage("Download Manager unavailable on this device")
            }
        } catch (_: Exception) {
            showStatusMessage("Could not start download for this link")
        }
    }

    fun printOrSaveCurrentPageAsPdf(tab: StudyBrowserTab) {
        val webView = tab.webView
        if (webView == null) {
            showStatusMessage("Page is not ready to print yet")
            return
        }
        try {
            // Authorize Android's system Print Spooler & DocumentsUI so Focus never intercepts the PDF dialog
            com.example.system.PermissionHelper.markAllowedAppLaunched("com.android.printspooler")
            com.example.system.PermissionHelper.markExternalNavigation()

            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager != null) {
                val cleanTitle = tab.title
                    .replace(Regex("[^a-zA-Z0-9._\\- ]"), "")
                    .trim()
                    .ifBlank { "Focus_Study_Notes" }
                val jobName = "Focus_${cleanTitle.take(40)}"
                val printAdapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(
                    jobName,
                    printAdapter,
                    PrintAttributes.Builder().build()
                )
            } else {
                showStatusMessage("Print / Save PDF service unavailable")
            }
        } catch (_: Exception) {
            showStatusMessage("Unable to open Print / PDF dialog")
        }
    }

    fun updateTabZoom(tab: StudyBrowserTab, newZoom: Int) {
        val clamped = newZoom.coerceIn(50, 200)
        tab.textZoomPercent = clamped
        tab.webView?.settings?.textZoom = clamped
    }

    fun exitHtml5Fullscreen() {
        try {
            html5FullscreenCallback?.onCustomViewHidden()
        } catch (_: Exception) {
        }
        (html5FullscreenView?.parent as? ViewGroup)?.removeView(html5FullscreenView)
        html5FullscreenView = null
        html5FullscreenCallback = null
    }

    fun clearSiteCookiesAndHistory(host: String) {
        val cleanHost = host.trim().lowercase(Locale.US).removePrefix("www.")
        if (cleanHost.isBlank()) return
        if (isProtectedGoogleHost(cleanHost)) {
            showStatusMessage("Google Account cookies are protected to keep Google working")
            return
        }
        try {
            val cm = CookieManager.getInstance()
            val candidateUrls = listOf(
                "https://$cleanHost",
                "https://www.$cleanHost",
                "http://$cleanHost",
                "http://www.$cleanHost"
            )
            for (u in candidateUrls) {
                val rawCookie = cm.getCookie(u) ?: continue
                val pairs = rawCookie.split(";")
                for (pair in pairs) {
                    val name = pair.substringBefore("=").trim()
                    if (name.isNotEmpty()) {
                        cm.setCookie(u, "$name=; Max-Age=0; Path=/")
                        cm.setCookie(u, "$name=; Max-Age=0; Domain=$cleanHost; Path=/")
                        cm.setCookie(u, "$name=; Max-Age=0; Domain=.$cleanHost; Path=/")
                    }
                }
            }
            cm.flush()
            tabs.forEach { tab ->
                val tabHost = try {
                    Uri.parse(tab.currentUrl).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
                } catch (_: Exception) {
                    ""
                }
                if (tabHost == cleanHost || tabHost.endsWith(".$cleanHost")) {
                    tab.webView?.evaluateJavascript(
                        "(function(){try{localStorage.clear();sessionStorage.clear();}catch(e){}})();",
                        null
                    )
                }
            }
            StudyBrowserHistoryStore.removeHostHistory(context, historyEntries, cleanHost)
            cookieRefreshVersion++
            showStatusMessage("Cleared cookies & data for $cleanHost")
        } catch (_: Exception) {
            showStatusMessage("Cleared site data for $cleanHost")
        }
    }

    fun buildSiteDataEntries(): List<StudyBrowserSiteDataEntry> {
        val cm = try {
            CookieManager.getInstance()
        } catch (_: Exception) {
            null
        }
        data class MutableSiteAccumulator(
            val host: String,
            var title: String,
            var latestUrl: String,
            var visitCount: Int,
            var lastVisitedMs: Long,
            var isActiveTab: Boolean
        )
        val map = LinkedHashMap<String, MutableSiteAccumulator>()

        // 1. Include currently open tabs first
        for (tab in tabs) {
            val url = tab.currentUrl.trim()
            val rawHost = try {
                Uri.parse(url).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
            } catch (_: Exception) {
                ""
            }
            if (rawHost.isNotBlank()) {
                val existing = map[rawHost]
                if (existing == null) {
                    map[rawHost] = MutableSiteAccumulator(
                        host = rawHost,
                        title = tab.title.ifBlank { rawHost },
                        latestUrl = url,
                        visitCount = 1,
                        lastVisitedMs = System.currentTimeMillis(),
                        isActiveTab = (tab.id == activeTab.id)
                    )
                } else {
                    if (tab.id == activeTab.id) existing.isActiveTab = true
                }
            }
        }

        // 2. Include visited history entries
        for (entry in historyEntries) {
            val rawHost = try {
                Uri.parse(entry.url).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
            } catch (_: Exception) {
                ""
            }
            if (rawHost.isBlank()) continue
            val existing = map[rawHost]
            if (existing == null) {
                map[rawHost] = MutableSiteAccumulator(
                    host = rawHost,
                    title = entry.title.ifBlank { rawHost },
                    latestUrl = entry.url,
                    visitCount = 1,
                    lastVisitedMs = entry.timestampMs,
                    isActiveTab = false
                )
            } else {
                existing.visitCount += 1
                if (entry.timestampMs > existing.lastVisitedMs) {
                    existing.lastVisitedMs = entry.timestampMs
                    existing.latestUrl = entry.url
                    if (entry.title.isNotBlank()) {
                        existing.title = entry.title
                    }
                }
            }
        }

        // 3. Also check common study hosts in case cookies are stored even after history was cleared
        val commonStudyHosts = listOf(
            "google.com",
            "scholar.google.com",
            "wikipedia.org",
            "khanacademy.org",
            "arxiv.org",
            "github.com",
            "stackoverflow.com"
        )
        for (studyHost in commonStudyHosts) {
            if (!map.containsKey(studyHost)) {
                val cookieRaw = try {
                    cm?.getCookie("https://$studyHost").orEmpty()
                } catch (_: Exception) {
                    ""
                }
                if (cookieRaw.isNotBlank()) {
                    map[studyHost] = MutableSiteAccumulator(
                        host = studyHost,
                        title = studyHost,
                        latestUrl = "https://$studyHost",
                        visitCount = 0,
                        lastVisitedMs = 0L,
                        isActiveTab = false
                    )
                }
            }
        }

        val results = ArrayList<StudyBrowserSiteDataEntry>(map.size)
        for ((host, acc) in map) {
            val cookieStrings = LinkedHashSet<String>()
            val probeUrls = listOf("https://$host", "https://www.$host", acc.latestUrl)
            for (probe in probeUrls) {
                if (probe.isBlank()) continue
                val raw = try {
                    cm?.getCookie(probe).orEmpty()
                } catch (_: Exception) {
                    ""
                }
                if (raw.isNotBlank()) {
                    raw.split(";").forEach { part ->
                        val trimmed = part.trim()
                        if (trimmed.isNotEmpty()) {
                            cookieStrings.add(trimmed.substringBefore("=").trim())
                        }
                    }
                }
            }
            val googleProtected = isProtectedGoogleHost(host)
            val cookieCount = cookieStrings.size
            val cookieLabel = when {
                cookieCount == 0 -> "No cookies"
                cookieCount == 1 -> "1 cookie stored"
                else -> "$cookieCount cookies stored"
            }
            val statusSuffix = when {
                googleProtected -> "Google Account protected"
                acc.isActiveTab -> "Active tab"
                acc.visitCount > 1 -> "${acc.visitCount} visits"
                acc.visitCount == 1 -> "Visited"
                else -> "Saved"
            }
            val cookiePreview = "$cookieLabel • $statusSuffix"
            results.add(
                StudyBrowserSiteDataEntry(
                    host = host,
                    title = acc.title,
                    latestUrl = acc.latestUrl,
                    cookieCount = cookieCount,
                    cookiePreview = cookiePreview,
                    visitCount = acc.visitCount,
                    lastVisitedMs = acc.lastVisitedMs,
                    isActiveTab = acc.isActiveTab,
                    isGoogleProtected = googleProtected
                )
            )
        }

        return results.sortedWith(
            compareByDescending<StudyBrowserSiteDataEntry> { it.isActiveTab }
                .thenByDescending { it.cookieCount > 0 }
                .thenByDescending { it.cookieCount }
                .thenByDescending { it.lastVisitedMs }
        )
    }

    fun clearCookiesAndBrowsingData(
        clearCookiesAndSiteData: Boolean,
        clearCachedFiles: Boolean,
        clearHistoryData: Boolean,
        clearDownloadsList: Boolean
    ) {
        try {
            if (clearCookiesAndSiteData) {
                val cm = CookieManager.getInstance()
                // 1. Snapshot all Google Account / Google Study cookies so Google login always stays intact
                val googleCookieOrigins = LinkedHashSet<String>().apply {
                    add("https://google.com")
                    add("https://www.google.com")
                    add("https://accounts.google.com")
                    add("https://myaccount.google.com")
                    add("https://scholar.google.com")
                    add("https://docs.google.com")
                    add("https://drive.google.com")
                    tabs.forEach { t ->
                        val h = try { Uri.parse(t.currentUrl).host.orEmpty() } catch (_: Exception) { "" }
                        if (isProtectedGoogleHost(h)) add("https://$h")
                    }
                    historyEntries.forEach { e ->
                        val h = try { Uri.parse(e.url).host.orEmpty() } catch (_: Exception) { "" }
                        if (isProtectedGoogleHost(h)) add("https://$h")
                    }
                }
                val savedGoogleCookies = LinkedHashMap<String, List<String>>()
                for (origin in googleCookieOrigins) {
                    val raw = try { cm.getCookie(origin) } catch (_: Exception) { null }
                    if (!raw.isNullOrBlank()) {
                        val pairs = raw.split(";").map { it.trim() }.filter { it.isNotEmpty() }
                        if (pairs.isNotEmpty()) {
                            savedGoogleCookies[origin] = pairs
                        }
                    }
                }

                // 2. Expire cookies on all non-Google sites
                val nonGoogleHosts = LinkedHashSet<String>()
                tabs.forEach { t ->
                    val h = try { Uri.parse(t.currentUrl).host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty() } catch (_: Exception) { "" }
                    if (h.isNotBlank() && !isProtectedGoogleHost(h)) nonGoogleHosts.add(h)
                }
                historyEntries.forEach { e ->
                    val h = try { Uri.parse(e.url).host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty() } catch (_: Exception) { "" }
                    if (h.isNotBlank() && !isProtectedGoogleHost(h)) nonGoogleHosts.add(h)
                }
                listOf("wikipedia.org", "khanacademy.org", "arxiv.org", "github.com", "stackoverflow.com").forEach {
                    nonGoogleHosts.add(it)
                }
                for (host in nonGoogleHosts) {
                    for (u in listOf("https://$host", "https://www.$host", "http://$host", "http://www.$host")) {
                        val raw = try { cm.getCookie(u) } catch (_: Exception) { null } ?: continue
                        raw.split(";").forEach { pair ->
                            val name = pair.substringBefore("=").trim()
                            if (name.isNotEmpty()) {
                                cm.setCookie(u, "$name=; Max-Age=0; Path=/")
                                cm.setCookie(u, "$name=; Max-Age=0; Domain=$host; Path=/")
                                cm.setCookie(u, "$name=; Max-Age=0; Domain=.$host; Path=/")
                            }
                        }
                    }
                }

                // 3. Re-ensure Google cookies remain intact and flush
                for ((origin, pairs) in savedGoogleCookies) {
                    for (pair in pairs) {
                        cm.setCookie(origin, "$pair; Path=/; Secure")
                    }
                }
                cm.flush()

                // 4. Clear HTML5 localStorage/sessionStorage only on non-Google tabs
                tabs.forEach { tab ->
                    val tabHost = try {
                        Uri.parse(tab.currentUrl).host.orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    if (!isProtectedGoogleHost(tabHost)) {
                        tab.webView?.evaluateJavascript(
                            "(function(){try{localStorage.clear();sessionStorage.clear();}catch(e){}})();",
                            null
                        )
                    }
                }
            }
            if (clearCachedFiles) {
                tabs.forEach { tab ->
                    tab.webView?.clearCache(true)
                    tab.webView?.clearSslPreferences()
                }
            }
            if (clearHistoryData) {
                StudyBrowserHistoryStore.clearHistory(context, historyEntries)
                tabs.forEach { tab ->
                    tab.webView?.clearHistory()
                    tab.webView?.clearFormData()
                    tab.canGoBack = false
                    tab.canGoForward = false
                }
            }
            if (clearDownloadsList) {
                StudyBrowserDownloadsStore.clearDownloads(context, downloadEntries)
            }
            if (clearCookiesAndSiteData) {
                val activeHost = try { Uri.parse(activeTab.currentUrl).host.orEmpty() } catch (_: Exception) { "" }
                if (!isProtectedGoogleHost(activeHost)) {
                    activeTab.webView?.reload()
                }
            }
            cookieRefreshVersion++
        } catch (_: Exception) {
        }

        val clearedParts = ArrayList<String>(4)
        if (clearCookiesAndSiteData) clearedParts.add("site cookies (Google kept)")
        if (clearCachedFiles) clearedParts.add("cache")
        if (clearHistoryData) clearedParts.add("history")
        if (clearDownloadsList) clearedParts.add("downloads")

        val summary = if (clearedParts.isEmpty()) {
            "No browsing data selected"
        } else {
            "Cleared " + clearedParts.joinToString(", ")
        }
        showStatusMessage(summary)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateTabWebView(tab: StudyBrowserTab): WebView {
        tab.webView?.let { return it }

        return WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true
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
                textZoom = tab.textZoomPercent
                useWideViewPort = true
                loadWithOverviewMode = true
                mediaPlaybackRequiresUserGesture = false
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = false
                allowFileAccess = false
                allowContentAccess = true
                cacheMode = WebSettings.LOAD_DEFAULT
            }

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, false)

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                if (!url.isNullOrBlank()) {
                    enqueueSafeDownload(url, userAgent, contentDisposition, mimetype)
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    tab.loadProgress = newProgress
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank() && title != "about:blank") {
                        tab.title = title
                        val current = view?.url ?: tab.currentUrl
                        if (current.startsWith("https://", ignoreCase = true)) {
                            StudyBrowserHistoryStore.recordVisit(
                                context = context,
                                currentList = historyEntries,
                                title = title,
                                url = current
                            )
                        }
                    }
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) return
                    if (html5FullscreenView != null) {
                        try {
                            callback?.onCustomViewHidden()
                        } catch (_: Exception) {
                        }
                        return
                    }
                    html5FullscreenView = view
                    html5FullscreenCallback = callback
                }

                override fun onHideCustomView() {
                    exitHtml5Fullscreen()
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val requested = request.resources ?: emptyArray()
                    val grantedList = ArrayList<String>()
                    for (res in requested) {
                        when (res) {
                            PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                                if (com.example.system.PermissionHelper.hasCameraPermission(context)) {
                                    grantedList.add(res)
                                }
                            }
                            PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> {
                                grantedList.add(res)
                            }
                        }
                    }
                    if (grantedList.isNotEmpty()) {
                        request.grant(grantedList.toTypedArray())
                    } else {
                        request.deny()
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: android.os.Message?
                ): Boolean {
                    if (!isUserGesture) return false
                    val hitTargetUrl = view?.hitTestResult?.extra
                    if (!hitTargetUrl.isNullOrBlank()) {
                        when (val verdict = StudyBrowserFilter.evaluateNavigationUrl(hitTargetUrl, isSubResource = false)) {
                            is StudyUrlVerdict.Allowed -> {
                                val newId = nextTabId++
                                val newTab = StudyBrowserTab(id = newId, initialUrl = verdict.normalizedUrl)
                                tabs.add(newTab)
                                activeTabId = newId
                            }
                            is StudyUrlVerdict.Blocked -> {
                                tab.blockedVerdict = verdict
                            }
                        }
                        return false
                    }
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val tempWebView = WebView(context)
                    tempWebView.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            tempView: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val targetUrl = request?.url?.toString()
                            if (!targetUrl.isNullOrBlank()) {
                                when (val verdict = StudyBrowserFilter.evaluateNavigationUrl(targetUrl, isSubResource = false)) {
                                    is StudyUrlVerdict.Allowed -> {
                                        val newId = nextTabId++
                                        val newTab = StudyBrowserTab(id = newId, initialUrl = verdict.normalizedUrl)
                                        tabs.add(newTab)
                                        activeTabId = newId
                                    }
                                    is StudyUrlVerdict.Blocked -> {
                                        tab.blockedVerdict = verdict
                                    }
                                }
                            }
                            try {
                                tempView?.destroy()
                            } catch (_: Exception) {
                            }
                            return true
                        }
                    }
                    transport.webView = tempWebView
                    resultMsg.sendToTarget()
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?
                ) {
                    handler?.cancel()
                    val failedUrl = error?.url ?: ""
                    tab.blockedVerdict = StudyUrlVerdict.Blocked(
                        originalInput = failedUrl,
                        host = failedUrl.ifBlank { "Untrusted Certificate" },
                        category = "Untrusted SSL Certificate",
                        reason = "This site's security certificate is not trusted."
                    )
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
                        if (isMain) {
                            view?.post {
                                view.stopLoading()
                                view.loadUrl("about:blank")
                                tab.blockedVerdict = verdict
                            }
                        }
                        return WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            403,
                            "Blocked by Focus DNS Shield",
                            mapOf("Cache-Control" to "no-store"),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return null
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
                                tab.blockedVerdict = null
                                tab.currentUrl = verdict.normalizedUrl
                                tab.displayAddress = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                                if (verdict.normalizedUrl != targetUrl) {
                                    view?.loadUrl(verdict.normalizedUrl)
                                    return true
                                }
                            }
                            false
                        }
                        is StudyUrlVerdict.Blocked -> {
                            if (isMain) {
                                tab.blockedVerdict = verdict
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
                                view?.loadUrl("about:blank")
                                tab.blockedVerdict = verdict
                                return
                            }
                            is StudyUrlVerdict.Allowed -> {
                                tab.currentUrl = verdict.normalizedUrl
                                tab.displayAddress = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                            }
                        }
                    }
                    tab.canGoBack = view?.canGoBack() == true
                    tab.canGoForward = view?.canGoForward() == true
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    tab.canGoBack = view?.canGoBack() == true
                    tab.canGoForward = view?.canGoForward() == true
                    val pageTitle = view?.title?.takeIf { it.isNotBlank() && it != "about:blank" }
                    if (pageTitle != null) {
                        tab.title = pageTitle
                    }
                    if (!url.isNullOrBlank() && url.startsWith("https://", ignoreCase = true)) {
                        StudyBrowserHistoryStore.recordVisit(
                            context = context,
                            currentList = historyEntries,
                            title = tab.title,
                            url = url
                        )
                    }
                    view?.evaluateJavascript(
                        "(function(){try{var a=document.querySelectorAll('a[target=\"_blank\"]');for(var i=0;i<a.length;i++){a[i].removeAttribute('target');}window.open=function(u){if(u){window.location.href=u;}return null;};}catch(e){}})();",
                        null
                    )
                }
            }

            tab.webView = this

            when (val verdict = StudyBrowserFilter.evaluateInputOrUrl(tab.currentUrl)) {
                is StudyUrlVerdict.Allowed -> {
                    tab.currentUrl = verdict.normalizedUrl
                    tab.displayAddress = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                    loadUrl(verdict.normalizedUrl)
                }
                is StudyUrlVerdict.Blocked -> {
                    tab.blockedVerdict = verdict
                }
            }
        }
    }

    fun loadGoogleHome(tab: StudyBrowserTab = activeTab) {
        focusManager.clearFocus()
        tab.blockedVerdict = null
        tab.currentUrl = StudyBrowserFilter.DEFAULT_HOME_URL
        tab.displayAddress = ""
        addressInput = ""
        getOrCreateTabWebView(tab).loadUrl(StudyBrowserFilter.DEFAULT_HOME_URL)
    }

    fun navigateToInput(rawInput: String, tab: StudyBrowserTab = activeTab) {
        focusManager.clearFocus()
        when (val verdict = StudyBrowserFilter.evaluateInputOrUrl(rawInput)) {
            is StudyUrlVerdict.Allowed -> {
                tab.blockedVerdict = null
                tab.currentUrl = verdict.normalizedUrl
                tab.displayAddress = StudyBrowserFilter.formatCleanDisplayAddress(verdict.normalizedUrl)
                addressInput = tab.displayAddress
                getOrCreateTabWebView(tab).loadUrl(verdict.normalizedUrl)
            }
            is StudyUrlVerdict.Blocked -> {
                tab.blockedVerdict = verdict
                tab.webView?.stopLoading()
            }
        }
    }

    fun selectBrowserTab(target: StudyBrowserTab) {
        focusManager.clearFocus()
        isEditingAddress = false
        activeTabId = target.id
        target.canGoBack = target.webView?.canGoBack() == true
        target.canGoForward = target.webView?.canGoForward() == true
        addressInput = target.displayAddress
        isTabSwitcherOpen = false
        isHistorySheetOpen = false
        isDownloadsSheetOpen = false
        isClearDataSheetOpen = false
        isOverflowMenuOpen = false
    }

    fun openNewTab(targetUrl: String = StudyBrowserFilter.DEFAULT_HOME_URL) {
        focusManager.clearFocus()
        isEditingAddress = false
        val newId = nextTabId++
        val newTab = StudyBrowserTab(id = newId, initialUrl = targetUrl)
        tabs.add(newTab)
        activeTabId = newId
        addressInput = newTab.displayAddress
        isTabSwitcherOpen = false
        isHistorySheetOpen = false
        isDownloadsSheetOpen = false
        isClearDataSheetOpen = false
        isOverflowMenuOpen = false
    }

    fun closeAllTabsAndReset() {
        focusManager.clearFocus()
        isEditingAddress = false
        tabs.forEach { t ->
            try {
                t.webView?.stopLoading()
                (t.webView?.parent as? ViewGroup)?.removeView(t.webView)
                t.webView?.destroy()
            } catch (_: Exception) {
            }
            t.webView = null
        }
        tabs.clear()
        val freshId = nextTabId++
        val freshTab = StudyBrowserTab(id = freshId, initialUrl = StudyBrowserFilter.DEFAULT_HOME_URL)
        tabs.add(freshTab)
        activeTabId = freshId
        addressInput = freshTab.displayAddress
        isTabSwitcherOpen = false
    }

    fun closeTab(tab: StudyBrowserTab) {
        try {
            tab.webView?.stopLoading()
            (tab.webView?.parent as? ViewGroup)?.removeView(tab.webView)
            tab.webView?.destroy()
        } catch (_: Exception) {
        }
        tab.webView = null
        if (tabs.size <= 1) {
            val freshId = nextTabId++
            val freshTab = StudyBrowserTab(id = freshId, initialUrl = StudyBrowserFilter.DEFAULT_HOME_URL)
            tabs.clear()
            tabs.add(freshTab)
            activeTabId = freshId
            addressInput = freshTab.displayAddress
            isTabSwitcherOpen = false
        } else {
            val idx = tabs.indexOfFirst { it.id == tab.id }
            tabs.remove(tab)
            if (activeTabId == tab.id) {
                val nextIdx = idx.coerceAtMost(tabs.lastIndex).coerceAtLeast(0)
                val nextTab = tabs[nextIdx]
                activeTabId = nextTab.id
                addressInput = nextTab.displayAddress
                nextTab.canGoBack = nextTab.webView?.canGoBack() == true
                nextTab.canGoForward = nextTab.webView?.canGoForward() == true
            }
        }
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank() && activeTab.webView != null && initialUrl != activeTab.currentUrl) {
            navigateToInput(initialUrl, activeTab)
        }
    }

    BackHandler(enabled = true) {
        when {
            html5FullscreenView != null -> exitHtml5Fullscreen()
            isReaderFullscreen -> isReaderFullscreen = false
            isClearDataSheetOpen -> isClearDataSheetOpen = false
            isDownloadsSheetOpen -> isDownloadsSheetOpen = false
            isHistorySheetOpen -> isHistorySheetOpen = false
            isTabSwitcherOpen -> isTabSwitcherOpen = false
            isOverflowMenuOpen -> isOverflowMenuOpen = false
            activeTab.blockedVerdict != null -> {
                activeTab.blockedVerdict = null
                if (activeTab.webView?.canGoBack() == true) {
                    activeTab.webView?.goBack()
                } else {
                    loadGoogleHome(activeTab)
                }
            }
            activeTab.webView?.canGoBack() == true -> {
                activeTab.webView?.goBack()
            }
            onCloseOverlay != null -> {
                onCloseOverlay()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitHtml5Fullscreen()
            tabs.forEach { tab ->
                try {
                    tab.webView?.stopLoading()
                    (tab.webView?.parent as? ViewGroup)?.removeView(tab.webView)
                    tab.webView?.destroy()
                } catch (_: Exception) {
                }
                tab.webView = null
            }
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
        val isCompactScreen = maxWidth < 360.dp
        val isLargeScreen = maxWidth >= 600.dp
        val toolbarBtnSize = if (isCompactScreen) 36.dp else 40.dp
        val density = LocalDensity.current

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLargeScreen) 960.dp else 720.dp)
        ) {
            // Single-Row Minimal Chrome Top Toolbar (Hidden during HTML5 video fullscreen or Reader Fullscreen)
            if (!isReaderFullscreen && html5FullscreenView == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.surface.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .padding(horizontal = if (isCompactScreen) 4.dp else 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactScreen) 2.dp else 4.dp)
                ) {
                    // Close Browser -> Return to Focus Timer
                    if (onCloseOverlay != null) {
                        Box(
                            modifier = Modifier
                                .size(toolbarBtnSize)
                                .clip(CircleShape)
                                .iosSpringClick(onClick = onCloseOverlay)
                                .testTag("close_study_browser_overlay_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Back to Focus Timer",
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Page Back
                    val canNavigateBack = activeTab.canGoBack || activeTab.blockedVerdict != null
                    Box(
                        modifier = Modifier
                            .size(toolbarBtnSize)
                            .clip(CircleShape)
                            .iosSpringClick(enabled = canNavigateBack) {
                                if (activeTab.blockedVerdict != null) {
                                    activeTab.blockedVerdict = null
                                } else if (activeTab.webView?.canGoBack() == true) {
                                    activeTab.webView?.goBack()
                                }
                            }
                            .testTag("study_browser_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = if (canNavigateBack) {
                                palette.inkPrimary
                            } else {
                                palette.inkSubtle.copy(alpha = 0.38f)
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Chrome-Style Pill Omnibox (Search Google or type URL)
                    val isShowingUrl = addressInput.startsWith("https://", ignoreCase = true)
                    val omniboxFontSize = with(density) {
                        if (fontScale > 1.15f) 13.dp.toSp() else 13.5.sp
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.elevated)
                            .border(
                                width = 1.dp,
                                color = if (isEditingAddress) palette.accent else palette.border.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(999.dp)
                            )
                            .padding(start = 11.dp, end = 5.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isShowingUrl && !isEditingAddress) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.Search
                                },
                                contentDescription = null,
                                tint = if (isShowingUrl && !isEditingAddress) palette.emerald else palette.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (addressInput.isEmpty()) {
                                    Text(
                                        text = "Search Google",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontSize = omniboxFontSize,
                                        color = palette.inkSubtle,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = addressInput,
                                    onValueChange = { addressInput = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = palette.inkPrimary,
                                        fontSize = omniboxFontSize,
                                        fontWeight = FontWeight.Normal
                                    ),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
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

                            if (isEditingAddress && addressInput.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { addressInput = "" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear input",
                                        tint = palette.inkSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            // Google Lens Visual Search icon inside Omnibox (when not editing text)
                            if (!isEditingAddress) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            focusManager.clearFocus()
                                            val lensPkg = "com.google.ar.lens"
                                            val launchIntent = context.packageManager.getLaunchIntentForPackage(lensPkg)
                                            if (launchIntent != null) {
                                                try {
                                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    com.example.system.PermissionHelper.setCurrentlyAllowedForegroundPackage(lensPkg)
                                                    com.example.system.PermissionHelper.markAllowedAppLaunched(lensPkg)
                                                    com.example.system.PermissionHelper.markExternalNavigation()
                                                    context.startActivity(launchIntent)
                                                } catch (_: Exception) {
                                                    navigateToInput(StudyBrowserFilter.GOOGLE_LENS_HOME_URL, activeTab)
                                                }
                                            } else {
                                                navigateToInput(StudyBrowserFilter.GOOGLE_LENS_HOME_URL, activeTab)
                                            }
                                        }
                                        .testTag("study_browser_google_lens_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Google Lens Visual Search",
                                        tint = palette.emerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            // Go / Reload icon inside Omnibox
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (isEditingAddress && addressInput.isNotBlank()) {
                                            navigateToInput(addressInput)
                                        } else if (!isEditingAddress && activeTab.currentUrl.isNotBlank()) {
                                            activeTab.blockedVerdict = null
                                            activeTab.webView?.reload()
                                        } else {
                                            loadGoogleHome()
                                        }
                                    }
                                    .testTag("study_browser_go_refresh_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isEditingAddress) Icons.Rounded.Search else Icons.Rounded.Refresh,
                                    contentDescription = if (isEditingAddress) "Search Google" else "Reload page",
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Quick + New Tab Button
                    Box(
                        modifier = Modifier
                            .size(toolbarBtnSize)
                            .clip(CircleShape)
                            .iosSpringClick {
                                openNewTab(StudyBrowserFilter.DEFAULT_HOME_URL)
                            }
                            .testTag("study_browser_quick_new_tab_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Study Tab",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Chrome-Style Tab Counter Badge [N] — Density-locked so it renders crisply on ALL screen sizes & font scales
                    val tabCountDisplay = if (tabs.size > 99) "99+" else tabs.size.toString()
                    val tabBadgeFontSize = with(density) {
                        when {
                            tabCountDisplay.length >= 3 -> 8.5.dp.toSp()
                            tabCountDisplay.length == 2 -> 9.5.dp.toSp()
                            else -> 11.dp.toSp()
                        }
                    }
                    val tabBadgeLineHeight = with(density) { 11.dp.toSp() }
                    Box(
                        modifier = Modifier
                            .size(toolbarBtnSize)
                            .clip(CircleShape)
                            .iosSpringClick {
                                focusManager.clearFocus()
                                isTabSwitcherOpen = !isTabSwitcherOpen
                                isHistorySheetOpen = false
                                isDownloadsSheetOpen = false
                                isClearDataSheetOpen = false
                                isOverflowMenuOpen = false
                            }
                            .testTag("study_browser_tabs_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        val badgeShape = RoundedCornerShape(6.dp)
                        val badgeTint = if (isTabSwitcherOpen) palette.accent else palette.inkPrimary
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                                .clip(badgeShape)
                                .background(
                                    if (isTabSwitcherOpen) palette.accent.copy(alpha = 0.16f)
                                    else palette.elevated.copy(alpha = 0.55f)
                                )
                                .border(1.75.dp, badgeTint, badgeShape)
                                .padding(horizontal = 3.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabCountDisplay,
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = tabBadgeFontSize,
                                    lineHeight = tabBadgeLineHeight,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = badgeTint,
                                    textAlign = TextAlign.Center,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Chrome 3-Dot Overflow Menu (⋮)
                    Box {
                        Box(
                            modifier = Modifier
                                .size(toolbarBtnSize)
                                .clip(CircleShape)
                                .iosSpringClick {
                                    focusManager.clearFocus()
                                    isOverflowMenuOpen = true
                                }
                                .testTag("study_browser_menu_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Browser Menu",
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = isOverflowMenuOpen,
                            onDismissRequest = { isOverflowMenuOpen = false },
                            modifier = Modifier
                                .width(256.dp)
                                .background(palette.elevated)
                        ) {
                            // Top Chrome Quick Action Strip: Forward, Reload, Home, Download
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        isOverflowMenuOpen = false
                                        if (activeTab.webView?.canGoForward() == true) {
                                            activeTab.blockedVerdict = null
                                            activeTab.webView?.goForward()
                                        }
                                    },
                                    enabled = activeTab.canGoForward,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("study_browser_forward_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Forward",
                                        tint = if (activeTab.canGoForward) palette.inkPrimary else palette.inkSubtle.copy(alpha = 0.4f)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        isOverflowMenuOpen = false
                                        activeTab.blockedVerdict = null
                                        activeTab.webView?.reload()
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("study_browser_reload_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reload",
                                        tint = palette.inkPrimary
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        isOverflowMenuOpen = false
                                        loadGoogleHome(activeTab)
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("study_browser_home_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = "Google Home",
                                        tint = palette.inkPrimary
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        isOverflowMenuOpen = false
                                        val targetUrl = activeTab.webView?.url ?: activeTab.currentUrl
                                        enqueueSafeDownload(
                                            url = targetUrl,
                                            userAgent = activeTab.webView?.settings?.userAgentString,
                                            contentDisposition = null,
                                            mimeType = null
                                        )
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("study_browser_download_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Download Page or File",
                                        tint = palette.emerald
                                    )
                                }
                            }

                            HorizontalDivider(color = palette.border.copy(alpha = 0.45f))

                            // New Tab
                            ChromeMenuRow(
                                icon = Icons.Rounded.Add,
                                label = "New tab",
                                testTag = "study_browser_new_tab_menu_item",
                                onClick = {
                                    isOverflowMenuOpen = false
                                    openNewTab(StudyBrowserFilter.DEFAULT_HOME_URL)
                                }
                            )

                            // History
                            ChromeMenuRow(
                                icon = Icons.Rounded.History,
                                label = "History",
                                badgeText = historyEntries.size.takeIf { it > 0 }?.toString(),
                                testTag = "study_browser_history_menu_item",
                                onClick = {
                                    isOverflowMenuOpen = false
                                    isHistorySheetOpen = true
                                    isDownloadsSheetOpen = false
                                    isClearDataSheetOpen = false
                                    isTabSwitcherOpen = false
                                }
                            )

                            // Downloads (See all downloads like Chrome)
                            ChromeMenuRow(
                                icon = Icons.Rounded.Download,
                                label = "Downloads",
                                badgeText = downloadEntries.size.takeIf { it > 0 }?.toString(),
                                testTag = "study_browser_downloads_menu_item",
                                onClick = {
                                    isOverflowMenuOpen = false
                                    isDownloadsSheetOpen = true
                                    isHistorySheetOpen = false
                                    isClearDataSheetOpen = false
                                    isTabSwitcherOpen = false
                                }
                            )

                            // Clear Cookies & Browsing Data (Chrome-style)
                            ChromeMenuRow(
                                icon = Icons.Rounded.Cookie,
                                label = "Clear cookies & site data",
                                testTag = "study_browser_clear_cookies_menu_item",
                                onClick = {
                                    isOverflowMenuOpen = false
                                    isClearDataSheetOpen = true
                                    isHistorySheetOpen = false
                                    isDownloadsSheetOpen = false
                                    isTabSwitcherOpen = false
                                }
                            )

                            // Print / Save as PDF
                            ChromeMenuRow(
                                icon = Icons.Rounded.Print,
                                label = "Print / Save as PDF",
                                testTag = "study_browser_print_pdf_button",
                                onClick = {
                                    isOverflowMenuOpen = false
                                    printOrSaveCurrentPageAsPdf(activeTab)
                                }
                            )

                            // Fullscreen Study Reader Mode
                            ChromeMenuRow(
                                icon = if (isReaderFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                label = if (isReaderFullscreen) "Exit fullscreen" else "Fullscreen view",
                                testTag = "study_browser_fullscreen_menu_item",
                                onClick = {
                                    isOverflowMenuOpen = false
                                    isReaderFullscreen = !isReaderFullscreen
                                }
                            )

                            HorizontalDivider(color = palette.border.copy(alpha = 0.45f))

                            // Inline Chrome Zoom Row (- | 100% | +)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomIn,
                                        contentDescription = null,
                                        tint = palette.inkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Zoom",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.inkPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.surface)
                                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                                            .clickable { updateTabZoom(activeTab, activeTab.textZoomPercent - 15) }
                                            .testTag("study_browser_zoom_out_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Remove,
                                            contentDescription = "Zoom Out",
                                            tint = palette.inkPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Text(
                                        text = "${activeTab.textZoomPercent}%",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { updateTabZoom(activeTab, 100) }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("study_browser_zoom_reset_button")
                                    )

                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.surface)
                                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                                            .clickable { updateTabZoom(activeTab, activeTab.textZoomPercent + 15) }
                                            .testTag("study_browser_zoom_in_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Zoom In",
                                            tint = palette.inkPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            // Thin Chrome Progress Bar
            AnimatedVisibility(
                visible = activeTab.blockedVerdict == null && activeTab.loadProgress in 1..99,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    progress = { (activeTab.loadProgress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = palette.accent,
                    trackColor = palette.elevated
                )
            }

            // Main WebView Viewport + Overlays (Blocked Site, Tab Switcher, History, Downloads, Clear Data, Status Banner)
            val isAnyOverlayActive = activeTab.blockedVerdict != null ||
                isTabSwitcherOpen ||
                isHistorySheetOpen ||
                isDownloadsSheetOpen ||
                isClearDataSheetOpen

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
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        // Hide and pause WebView touch dispatch whenever an overlay sheet is open
                        // so taps inside Downloads / History / Tabs never pass through to the web page!
                        val desiredVisibility = if (isAnyOverlayActive) View.INVISIBLE else View.VISIBLE
                        if (container.visibility != desiredVisibility) {
                            container.visibility = desiredVisibility
                        }
                        val targetWebView = getOrCreateTabWebView(activeTab)
                        if (targetWebView.visibility != desiredVisibility) {
                            targetWebView.visibility = desiredVisibility
                        }
                        if (container.childCount != 1 || container.getChildAt(0) !== targetWebView) {
                            val previousWebView = (container.getChildAt(0) as? WebView)
                            previousWebView?.onPause()
                            container.removeAllViews()
                            (targetWebView.parent as? ViewGroup)?.removeView(targetWebView)
                            container.addView(
                                targetWebView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                            targetWebView.onResume()
                            activeTab.canGoBack = targetWebView.canGoBack()
                            activeTab.canGoForward = targetWebView.canGoForward()
                        }
                    }
                )

                // 1. Blocked Site Shield Overlay
                val activeBlocked = activeTab.blockedVerdict
                if (activeBlocked != null) {
                    StudySiteBlockedOverlay(
                        blocked = activeBlocked,
                        onBackToGoogleSearch = { loadGoogleHome(activeTab) }
                    )
                }

                // 2. Chrome-Style Multi-Tab Switcher Overlay
                if (isTabSwitcherOpen) {
                    StudyBrowserTabSwitcherOverlay(
                        tabs = tabs,
                        activeTabId = activeTab.id,
                        onSelectTab = { selected -> selectBrowserTab(selected) },
                        onCloseTab = { target -> closeTab(target) },
                        onCloseAllTabs = { closeAllTabsAndReset() },
                        onNewTab = { openNewTab(StudyBrowserFilter.DEFAULT_HOME_URL) },
                        onDismiss = { isTabSwitcherOpen = false }
                    )
                }

                // 3. Chrome-Style History Overlay
                if (isHistorySheetOpen) {
                    StudyBrowserHistoryOverlay(
                        historyEntries = historyEntries,
                        onSelectEntry = { entry ->
                            isHistorySheetOpen = false
                            navigateToInput(entry.url, activeTab)
                        },
                        onClearHistory = {
                            StudyBrowserHistoryStore.clearHistory(context, historyEntries)
                            showStatusMessage("Browsing history cleared")
                        },
                        onOpenClearBrowsingData = {
                            isHistorySheetOpen = false
                            isClearDataSheetOpen = true
                        },
                        onDismiss = { isHistorySheetOpen = false }
                    )
                }

                // 3B. Chrome-Style Clear Cookies & Browsing Data Overlay (Stored Sites & Visited Sites on top)
                if (isClearDataSheetOpen) {
                    val siteDataEntries = remember(
                        tabs.size,
                        activeTab.currentUrl,
                        historyEntries.size,
                        cookieRefreshVersion
                    ) {
                        buildSiteDataEntries()
                    }
                    StudyBrowserClearBrowsingDataOverlay(
                        siteDataEntries = siteDataEntries,
                        historyCount = historyEntries.size,
                        downloadsCount = downloadEntries.size,
                        onVisitSite = { entry ->
                            isClearDataSheetOpen = false
                            navigateToInput(entry.latestUrl, activeTab)
                        },
                        onClearSingleSite = { host ->
                            clearSiteCookiesAndHistory(host)
                        },
                        onClearCookiesOnly = {
                            clearCookiesAndBrowsingData(
                                clearCookiesAndSiteData = true,
                                clearCachedFiles = false,
                                clearHistoryData = false,
                                clearDownloadsList = false
                            )
                        },
                        onClearSelectedData = { cookies, cache, history, downloads ->
                            isClearDataSheetOpen = false
                            clearCookiesAndBrowsingData(
                                clearCookiesAndSiteData = cookies,
                                clearCachedFiles = cache,
                                clearHistoryData = history,
                                clearDownloadsList = downloads
                            )
                        },
                        onDismiss = { isClearDataSheetOpen = false }
                    )
                }

                // HTML5 Video / Presentation Fullscreen Container (WebChromeClient.onShowCustomView)
                val activeCustomFullscreenView = html5FullscreenView
                if (activeCustomFullscreenView != null) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .testTag("study_browser_html5_fullscreen_container"),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(android.graphics.Color.BLACK)
                            }
                        },
                        update = { container ->
                            if (container.childCount != 1 || container.getChildAt(0) !== activeCustomFullscreenView) {
                                container.removeAllViews()
                                (activeCustomFullscreenView.parent as? ViewGroup)?.removeView(activeCustomFullscreenView)
                                container.addView(
                                    activeCustomFullscreenView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        }
                    )
                }

                // Floating Exit Fullscreen Pill when in Reader Fullscreen or HTML5 Video Fullscreen
                if ((isReaderFullscreen || html5FullscreenView != null) && !isAnyOverlayActive) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.surface.copy(alpha = 0.90f))
                            .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .iosSpringClick {
                                if (html5FullscreenView != null) {
                                    exitHtml5Fullscreen()
                                } else {
                                    isReaderFullscreen = false
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("study_browser_exit_fullscreen_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = "Exit Fullscreen",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Exit Fullscreen",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                    }
                }

                // 4. Chrome-Style Downloads Manager Overlay (See All Downloads)
                if (isDownloadsSheetOpen) {
                    StudyBrowserDownloadsOverlay(
                        downloadEntries = downloadEntries,
                        onOpenDownload = { entry ->
                            isDownloadsSheetOpen = false
                            val targetUrl = entry.url.trim()
                            val isHttpUrl = targetUrl.startsWith("https://", ignoreCase = true) ||
                                targetUrl.startsWith("http://", ignoreCase = true)

                            if (isHttpUrl) {
                                // Open directly inside the Study Browser page (never blocked by Focus Shield)
                                val lowerFile = entry.fileName.lowercase(Locale.US)
                                val lowerUrl = targetUrl.lowercase(Locale.US)
                                val lowerMime = entry.mimeType.lowercase(Locale.US)
                                val isPdfOrDoc = lowerFile.endsWith(".pdf") ||
                                    lowerFile.endsWith(".doc") ||
                                    lowerFile.endsWith(".docx") ||
                                    lowerFile.endsWith(".ppt") ||
                                    lowerFile.endsWith(".pptx") ||
                                    lowerUrl.endsWith(".pdf") ||
                                    lowerMime.contains("pdf") ||
                                    lowerMime.contains("msword") ||
                                    lowerMime.contains("officedocument")
                                val viewerUrl = if (isPdfOrDoc && !targetUrl.contains("docs.google.com/gview")) {
                                    "https://docs.google.com/gview?embedded=true&url=" +
                                        java.net.URLEncoder.encode(targetUrl, "UTF-8")
                                } else {
                                    targetUrl
                                }
                                navigateToInput(viewerUrl, activeTab)
                                showStatusMessage("Opened ${entry.fileName} in Study Browser")
                            } else {
                                var openedInSystemViewer = false
                                try {
                                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                                    val fileUri = if (entry.downloadId > 0L && dm != null) {
                                        dm.getUriForDownloadedFile(entry.downloadId)
                                    } else {
                                        null
                                    }
                                    if (fileUri != null) {
                                        val resolvedMime = dm?.getMimeTypeForDownloadedFile(entry.downloadId)
                                            ?.takeIf { it.isNotBlank() }
                                            ?: entry.mimeType.takeIf { it.isNotBlank() }
                                            ?: "*/*"
                                        val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(fileUri, resolvedMime)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        val resolvedActivity = openIntent.resolveActivity(context.packageManager)
                                        if (resolvedActivity != null) {
                                            com.example.system.PermissionHelper.markAllowedAppLaunched(resolvedActivity.packageName)
                                            com.example.system.PermissionHelper.markExternalNavigation()
                                            context.startActivity(openIntent)
                                            openedInSystemViewer = true
                                        }
                                    }
                                } catch (_: Exception) {
                                }

                                if (!openedInSystemViewer) {
                                    showStatusMessage("Saved in Downloads: ${entry.fileName}")
                                }
                            }
                        },
                        onOpenSystemDownloadsFolder = {
                            try {
                                val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                com.example.system.PermissionHelper.markAllowedAppLaunched("com.android.documentsui")
                                com.example.system.PermissionHelper.markAllowedAppLaunched("com.google.android.documentsui")
                                com.example.system.PermissionHelper.markExternalNavigation()
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                showStatusMessage("Files are saved in your device's Downloads folder")
                            }
                        },
                        onClearDownloads = {
                            StudyBrowserDownloadsStore.clearDownloads(context, downloadEntries)
                            showStatusMessage("Downloads list cleared")
                        },
                        onDismiss = { isDownloadsSheetOpen = false }
                    )
                }

                // 5. Compact Non-Blocking Bottom Status / Download Pill
                val bannerMsg = statusBannerMessage
                if (bannerMsg != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.elevated.copy(alpha = 0.96f))
                            .border(1.dp, palette.emerald.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .clickable {
                                if (bannerMsg.contains("Download", ignoreCase = true)) {
                                    statusBannerMessage = null
                                    isDownloadsSheetOpen = true
                                    isHistorySheetOpen = false
                                    isTabSwitcherOpen = false
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = bannerMsg,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyBrowserDownloadsOverlay(
    downloadEntries: List<StudyBrowserDownloadEntry>,
    onOpenDownload: (StudyBrowserDownloadEntry) -> Unit,
    onOpenSystemDownloadsFolder: () -> Unit,
    onClearDownloads: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val timeFormatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas.copy(alpha = 0.98f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(16.dp)
            .testTag("study_browser_downloads_sheet"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Downloads (${downloadEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .iosSpringClick(onClick = onOpenSystemDownloadsFolder)
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("study_browser_open_downloads_folder_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Open Downloads Folder",
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Folder",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                    }

                    if (downloadEntries.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.coralContainer.copy(alpha = 0.65f))
                                .border(1.dp, palette.coral.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .iosSpringClick(onClick = onClearDownloads)
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("study_browser_clear_downloads_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear Downloads",
                                tint = palette.coral,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.coral
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Downloads",
                            tint = palette.inkSecondary
                        )
                    }
                }
            }

            if (downloadEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = palette.inkSubtle,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No downloaded study files yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = "Tap the download icon in the browser menu or any PDF/study file link to save files.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSubtle,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(downloadEntries, key = { "${it.downloadId}_${it.timestampMs}" }) { entry ->
                        GlassObsidianCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosSpringClick { onOpenDownload(entry) },
                            cornerRadius = 16.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.emeraldContainer.copy(alpha = 0.72f))
                                        .border(1.dp, palette.emerald.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = palette.emerald,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = entry.fileName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        Text(
                                            text = timeFormatter.format(Date(entry.timestampMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSubtle,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                    Text(
                                        text = entry.url.ifBlank { "Saved to Downloads" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.inkSecondary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkPrimary,
                fontWeight = FontWeight.Medium
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Text(
                text = badgeText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = palette.accent
            )
        }
    }
}

@Composable
private fun StudyBrowserTabSwitcherOverlay(
    tabs: List<StudyBrowserTab>,
    activeTabId: Int,
    onSelectTab: (StudyBrowserTab) -> Unit,
    onCloseTab: (StudyBrowserTab) -> Unit,
    onCloseAllTabs: () -> Unit,
    onNewTab: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas.copy(alpha = 0.98f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("study_browser_tab_switcher"),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactScreen = maxWidth < 360.dp
        val outerPadding = if (isCompactScreen) 12.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .padding(outerPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Study Tabs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val badgeFontSize = with(density) { 11.dp.toSp() }
                        Text(
                            text = tabs.size.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = badgeFontSize,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (tabs.size > 1) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.coralContainer.copy(alpha = 0.65f))
                                .border(1.dp, palette.coral.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .iosSpringClick(onClick = onCloseAllTabs)
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("study_browser_close_all_tabs_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Reset All Tabs",
                                tint = palette.coral,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isCompactScreen) "Reset" else "Close All",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.coral,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .iosSpringClick(onClick = onNewTab)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("study_browser_new_tab_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Tab",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "New Tab",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Tab Switcher",
                            tint = palette.inkSecondary
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tabs.size, key = { index -> tabs[index].id }) { index ->
                    val tab = tabs[index]
                    val isSelected = tab.id == activeTabId
                    GlassObsidianCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .iosSpringClick { onSelectTab(tab) }
                            .testTag("study_browser_tab_card_${tab.id}"),
                        cornerRadius = 18.dp,
                        accentBorderColor = if (isSelected) palette.accent else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) {
                                                palette.accent.copy(alpha = 0.22f)
                                            } else {
                                                palette.elevated.copy(alpha = 0.85f)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) palette.accent.copy(alpha = 0.7f) else palette.border.copy(alpha = 0.6f),
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val indexFontSize = with(density) { 11.dp.toSp() }
                                    Text(
                                        text = "#${index + 1}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = indexFontSize,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) palette.accent else palette.inkSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = tab.title.ifBlank { "Google Study" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) palette.accent else palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(palette.emeraldContainer.copy(alpha = 0.75f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "ACTIVE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = palette.emerald,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = tab.displayAddress.ifBlank { "google.com (SafeSearch)" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.elevated.copy(alpha = 0.85f))
                                    .border(1.dp, palette.border.copy(alpha = 0.55f), CircleShape)
                                    .iosSpringClick { onCloseTab(tab) }
                                    .testTag("study_browser_close_tab_${tab.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close tab",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom quick action bar for effortless one-handed tab creation on tall screens
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.accent.copy(alpha = 0.16f))
                    .border(1.dp, palette.accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .iosSpringClick(onClick = onNewTab)
                    .padding(vertical = 12.dp, horizontal = 16.dp)
                    .testTag("study_browser_bottom_new_tab_button"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Open New Study Tab",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
            }
        }
    }
}

@Composable
private fun StudyBrowserHistoryOverlay(
    historyEntries: List<StudyBrowserHistoryEntry>,
    onSelectEntry: (StudyBrowserHistoryEntry) -> Unit,
    onClearHistory: () -> Unit,
    onOpenClearBrowsingData: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val timeFormatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas.copy(alpha = 0.98f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(16.dp)
            .testTag("study_browser_history_sheet"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Study History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .iosSpringClick(onClick = onOpenClearBrowsingData)
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("study_browser_history_clear_cookies_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cookie,
                            contentDescription = "Clear Cookies & Data",
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Cookies & Data",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                    }

                    if (historyEntries.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.coralContainer.copy(alpha = 0.65f))
                                .border(1.dp, palette.coral.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .iosSpringClick(onClick = onClearHistory)
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("study_browser_clear_history_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear History",
                                tint = palette.coral,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.coral
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close History",
                            tint = palette.inkSecondary
                        )
                    }
                }
            }

            if (historyEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No study pages visited yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(historyEntries, key = { it.url + it.timestampMs }) { entry ->
                        GlassObsidianCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosSpringClick { onSelectEntry(entry) },
                            cornerRadius = 16.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    )
                                    Text(
                                        text = timeFormatter.format(Date(entry.timestampMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSubtle,
                                        fontSize = 10.5.sp
                                    )
                                }
                                Text(
                                    text = entry.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                .widthIn(max = 420.dp)
                .testTag("study_site_blocked_card"),
            cornerRadius = 24.dp,
            accentBorderColor = palette.coral.copy(alpha = 0.50f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(palette.coralContainer.copy(alpha = 0.78f))
                        .border(1.dp, palette.coral.copy(alpha = 0.50f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = palette.coral,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Text(
                    text = blocked.category,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = blocked.host,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.coral,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = blocked.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                FocusGradientButton(
                    text = "Back to Google",
                    onClick = onBackToGoogleSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blocked_site_return_hub_button"),
                    accentGradient = listOf(palette.accent, palette.emerald)
                )
            }
        }
    }
}

@Composable
private fun StudyBrowserClearBrowsingDataOverlay(
    siteDataEntries: List<StudyBrowserSiteDataEntry>,
    historyCount: Int,
    downloadsCount: Int,
    onVisitSite: (StudyBrowserSiteDataEntry) -> Unit,
    onClearSingleSite: (String) -> Unit,
    onClearCookiesOnly: () -> Unit,
    onClearSelectedData: (
        clearCookies: Boolean,
        clearCache: Boolean,
        clearHistory: Boolean,
        clearDownloads: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalFocusPalette.current
    var clearCookies by remember { mutableStateOf(true) }
    var clearCache by remember { mutableStateOf(true) }
    var clearHistory by remember { mutableStateOf(true) }
    var clearDownloads by remember { mutableStateOf(false) }

    val nonGoogleCookieSitesCount = remember(siteDataEntries) {
        siteDataEntries.count { !it.isGoogleProtected && it.cookieCount > 0 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas.copy(alpha = 0.98f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("study_browser_clear_data_sheet"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Non-Truncated Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cookie,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cookies & Sites",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Google Account protected • ${siteDataEntries.size} site(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Cookies & Sites",
                        tint = palette.inkSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // TOP SECTION: Stored Cookie Sites & Visited Study Sites (Clean single-line header, no stretched side button)
                item {
                    Text(
                        text = "VISITED SITES & COOKIES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.accent,
                        letterSpacing = 0.7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 2.dp)
                    )
                }

                if (siteDataEntries.isEmpty()) {
                    item {
                        GlassObsidianCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cookie,
                                    contentDescription = null,
                                    tint = palette.inkSubtle,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "No cookies or visited sites stored yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(siteDataEntries, key = { it.host }) { site ->
                        GlassObsidianCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosSpringClick { onVisitSite(site) }
                                .testTag("stored_cookie_site_card_${site.host}"),
                            cornerRadius = 15.dp,
                            accentBorderColor = if (site.isGoogleProtected) {
                                palette.emerald.copy(alpha = 0.45f)
                            } else if (site.cookieCount > 0) {
                                palette.accent.copy(alpha = 0.40f)
                            } else {
                                null
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (site.isGoogleProtected) {
                                                palette.emeraldContainer.copy(alpha = 0.75f)
                                            } else if (site.cookieCount > 0) {
                                                palette.accent.copy(alpha = 0.16f)
                                            } else {
                                                palette.elevated.copy(alpha = 0.85f)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (site.isGoogleProtected) {
                                                palette.emerald.copy(alpha = 0.45f)
                                            } else if (site.cookieCount > 0) {
                                                palette.accent.copy(alpha = 0.45f)
                                            } else {
                                                palette.border.copy(alpha = 0.55f)
                                            },
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            site.isGoogleProtected -> Icons.Rounded.Lock
                                            site.cookieCount > 0 -> Icons.Rounded.Cookie
                                            else -> Icons.Rounded.Language
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            site.isGoogleProtected -> palette.emerald
                                            site.cookieCount > 0 -> palette.accent
                                            else -> palette.inkSecondary
                                        },
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                // Full-width domain & human-friendly cookie summary (no competing inline badges)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = site.host,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = site.cookiePreview,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (site.isGoogleProtected) palette.emerald else palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Right Action: Google sites are Protected (cannot delete Google Account cookies); other sites have 1-Tap Clear
                                if (site.isGoogleProtected) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(palette.emeraldContainer.copy(alpha = 0.72f))
                                            .border(1.dp, palette.emerald.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                            .testTag("protected_google_cookie_badge_${site.host}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Google cookies protected",
                                            tint = palette.emerald,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Kept",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.emerald,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(palette.coralContainer.copy(alpha = 0.68f))
                                            .border(1.dp, palette.coral.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                                            .iosSpringClick { onClearSingleSite(site.host) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("clear_site_cookie_button_${site.host}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = "Clear ${site.host} cookies",
                                            tint = palette.coral,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Clear",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.coral,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // COMPACT CLEAR OPTIONS
                item {
                    Text(
                        text = "CLEAR OPTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.inkSecondary,
                        letterSpacing = 0.7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }

                item {
                    ClearDataOptionCard(
                        title = "Site cookies & storage",
                        subtitle = if (nonGoogleCookieSitesCount > 0) {
                            "Clears $nonGoogleCookieSitesCount non-Google site(s) • Keeps Google login"
                        } else {
                            "Clears non-Google cookies • Keeps Google login"
                        },
                        checked = clearCookies,
                        onToggle = { clearCookies = !clearCookies },
                        testTag = "clear_data_cookies_toggle"
                    )
                }
                item {
                    ClearDataOptionCard(
                        title = "Cached images & files",
                        subtitle = "Frees up browser cache across all tabs",
                        checked = clearCache,
                        onToggle = { clearCache = !clearCache },
                        testTag = "clear_data_cache_toggle"
                    )
                }
                item {
                    ClearDataOptionCard(
                        title = "Browsing history",
                        subtitle = "Clears $historyCount visited study page(s)",
                        checked = clearHistory,
                        onToggle = { clearHistory = !clearHistory },
                        testTag = "clear_data_history_toggle"
                    )
                }
                if (downloadsCount > 0) {
                    item {
                        ClearDataOptionCard(
                            title = "Downloads list",
                            subtitle = "Clears $downloadsCount item(s) from list (keeps files)",
                            checked = clearDownloads,
                            onToggle = { clearDownloads = !clearDownloads },
                            testTag = "clear_data_downloads_toggle"
                        )
                    }
                }
            }

            val anySelected = clearCookies || clearCache || clearHistory || clearDownloads
            FocusGradientButton(
                text = "Clear Selected Data",
                onClick = {
                    if (anySelected) {
                        onClearSelectedData(clearCookies, clearCache, clearHistory, clearDownloads)
                    }
                },
                enabled = anySelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_clear_browsing_data_button"),
                accentGradient = listOf(palette.coral, palette.accent)
            )
        }
    }
}

@Composable
private fun ClearDataOptionCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    val palette = LocalFocusPalette.current
    GlassObsidianCard(
        modifier = Modifier
            .fillMaxWidth()
            .iosSpringClick(onClick = onToggle)
            .testTag(testTag),
        cornerRadius = 16.dp,
        accentBorderColor = if (checked) palette.accent.copy(alpha = 0.6f) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (checked) palette.accent else palette.inkSubtle,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
            }
        }
    }
}

