package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FocusLockStore
import com.example.system.FocusOverlayController
import com.example.system.PermissionHelper
import com.example.system.StudyBrowserFilter
import com.example.system.StudyUrlVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Focus", appName)
    }

    @Test
    fun `focus lock store starts and clears session and blocks external browsers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FocusLockStore(context)
        store.stopFocusSession()
        assertFalse(store.isSessionActive())

        store.setAllowedPackages(
            setOf(
                "com.example.calculator",
                "com.android.chrome",
                "org.mozilla.firefox",
                "com.sec.android.app.sbrowser"
            )
        )
        val started = store.startFocusSession(
            durationMs = 25 * 60 * 1000L,
            taskId = 1L,
            taskTitle = "Deep Work",
            pomodoroEnabled = true,
            pomodoroWorkMinutes = 25,
            pomodoroBreakMinutes = 5
        )
        assertTrue(started.isActive)
        assertTrue(store.isSessionActive())

        val snapshot = store.getActiveSessionSnapshot()
        assertTrue(snapshot.isActive)
        assertEquals("Deep Work", snapshot.activeTaskTitle)
        assertTrue(snapshot.remainingMs in 1L..(25 * 60 * 1000L))
        assertTrue(store.shouldBlockPackage("com.example.distraction", context.packageName))
        assertFalse(store.shouldBlockPackage("com.example.calculator", context.packageName))

        // External browser packages must always be blocked even if passed to setAllowedPackages
        assertTrue(store.shouldBlockPackage("com.android.chrome", context.packageName))
        assertTrue(store.shouldBlockPackage("org.mozilla.firefox", context.packageName))
        assertTrue(store.shouldBlockPackage("com.sec.android.app.sbrowser", context.packageName))

        // Truecaller login SDK and system/OEM camera packages must always be allowed during Focus
        assertFalse(store.shouldBlockPackage("com.truecaller", context.packageName))
        assertFalse(store.shouldBlockPackage("com.android.camera", context.packageName))
        assertFalse(store.shouldBlockPackage("com.google.android.GoogleCamera", context.packageName))
        assertFalse(store.shouldBlockPackage("com.sec.android.app.camera", context.packageName))

        // Allowed packages must persist across fresh FocusLockStore instances (simulating reboot)
        val freshStoreAfterReboot = FocusLockStore(context)
        assertTrue(freshStoreAfterReboot.getAllowedPackages().contains("com.example.calculator"))
        assertFalse(freshStoreAfterReboot.getAllowedPackages().contains("com.android.chrome"))

        store.stopFocusSession()
        assertFalse(store.isSessionActive())
        assertFalse(store.getActiveSessionSnapshot().isActive)
    }

    @Test
    fun `study browser filter uses google search and blocks adult gaming and social sites`() {
        // Search queries route to Google Search with SafeSearch enforced
        val searchVerdict = StudyBrowserFilter.evaluateInputOrUrl("quantum mechanics lecture notes")
        assertTrue(searchVerdict is StudyUrlVerdict.Allowed)
        val searchAllowed = searchVerdict as StudyUrlVerdict.Allowed
        assertEquals("www.google.com", searchAllowed.host)
        assertTrue(searchAllowed.normalizedUrl.startsWith("https://www.google.com/search?q="))
        assertTrue(searchAllowed.normalizedUrl.contains("safe=active"))

        // Adult & Porn sites and queries must be strictly blocked
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.pornhub.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://xvideos.com/video") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://onlyfans.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("free porn videos") is StudyUrlVerdict.Blocked)

        // Gaming sites, web game portals, .io games, and unblocked game mirrors must be strictly blocked
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.roblox.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://poki.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.crazygames.com/game/ragdoll-archers") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.coolmathgames.com/0-run-3") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.y8.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.friv.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://krunker.io") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://shellshock.io") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://smashkarts.io") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://1v1.lol") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://3kh0.github.io/projects/retro-bowl") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://sites.google.com/view/unblocked-games-76/home") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.google.com/search?q=snake&fbx=snake_arcade") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://store.steampowered.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://twitch.tv") is StudyUrlVerdict.Blocked)

        // Social media & streaming sites must be strictly blocked
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.youtube.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.tiktok.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.instagram.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.netflix.com") is StudyUrlVerdict.Blocked)

        // Google redirect URLs pointing to blocked sites must be caught and blocked
        assertTrue(
            StudyBrowserFilter.evaluateNavigationUrl(
                "https://www.google.com/url?q=https://www.youtube.com/watch?v=123"
            ) is StudyUrlVerdict.Blocked
        )

        // Study & academic sites must be allowed
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://en.wikipedia.org/wiki/Calculus") is StudyUrlVerdict.Allowed)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.khanacademy.org/math") is StudyUrlVerdict.Allowed)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://scholar.google.com/scholar?q=quantum+mechanics") is StudyUrlVerdict.Allowed)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://ocw.mit.edu") is StudyUrlVerdict.Allowed)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://arxiv.org/abs/2301.00001") is StudyUrlVerdict.Allowed)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://developer.mozilla.org/en-US/docs/Web") is StudyUrlVerdict.Allowed)

        // Non-Google search engines must be blocked (only Google Search is allowed)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://www.bing.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://duckduckgo.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://search.yahoo.com") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://search.brave.com") is StudyUrlVerdict.Blocked)

        // Cleartext http:// navigation URLs must automatically upgrade to https://
        val upgradedVerdict = StudyBrowserFilter.evaluateNavigationUrl("http://en.wikipedia.org/wiki/Physics")
        assertTrue(upgradedVerdict is StudyUrlVerdict.Allowed)
        assertEquals(
            "https://en.wikipedia.org/wiki/Physics",
            (upgradedVerdict as StudyUrlVerdict.Allowed).normalizedUrl
        )

        // DNS-level filter must block raw IP literals, nested subdomains, web proxies, ad networks, and game engine loaders
        assertTrue(StudyBrowserFilter.evaluateInputOrUrl("https://1.1.1.1") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateNavigationUrl("https://93.184.216.34/study") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateNavigationUrl("https://m.youtube.com/watch?v=abc") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateNavigationUrl("https://play.poki.com/en/game") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateNavigationUrl("https://example-com.translate.goog") is StudyUrlVerdict.Blocked)
        assertTrue(StudyBrowserFilter.evaluateNavigationUrl("https://croxyproxy.com") is StudyUrlVerdict.Blocked)
        assertFalse(StudyBrowserFilter.shouldAllowSubresourceRequest("https://doubleclick.net/ad.js"))
        assertFalse(StudyBrowserFilter.shouldAllowSubresourceRequest("https://i.ytimg.com/vi/test/hqdefault.jpg"))
        assertFalse(StudyBrowserFilter.shouldAllowSubresourceRequest("https://html5.gamedistribution.com/rvvASMiM/game.js"))
        assertFalse(StudyBrowserFilter.shouldAllowSubresourceRequest("https://cdn.example.org/build/unityloader.js"))
        assertTrue(StudyBrowserFilter.shouldAllowSubresourceRequest("https://en.wikipedia.org/static/images/project-logos/enwiki.png"))
    }

    @Test
    fun `overlay controller restores resumed state and intercepts floating window apps over resumed focus`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FocusLockStore(context)
        store.startFocusSession(
            durationMs = 15 * 60 * 1000L,
            taskId = 1L,
            taskTitle = "Focus Test",
            pomodoroEnabled = false,
            pomodoroWorkMinutes = 25,
            pomodoroBreakMinutes = 5
        )

        FocusOverlayController.isMainActivityResumed = false
        FocusOverlayController.onMainActivityWindowFocusChanged(context, hasFocus = true)
        assertTrue(FocusOverlayController.isMainActivityResumed)

        // Even while MainActivity is resumed and focused underneath, an explicit disallowed package opening
        // in a floating window must be intercepted rather than skipped
        val intercepted = FocusOverlayController.interceptDisallowedApp(
            context = context,
            blockedPackage = "com.zhiliaoapp.musically"
        )
        assertTrue(intercepted)

        store.stopFocusSession()
    }

    @Test
    fun `permission helper toggles focus home launcher alias cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PermissionHelper.setFocusHomeLauncherEnabled(context, enabled = true)
        PermissionHelper.setFocusHomeLauncherEnabled(context, enabled = false)
        assertFalse(PermissionHelper.isDefaultHomeLauncher(context))
    }

    @Test
    fun `safe download filter and direct study browser launch during active focus session`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val store = FocusLockStore(app)
        store.stopFocusSession()

        // Safe download check allows academic/study files and blocks social/gaming/adult files
        assertTrue(StudyBrowserFilter.isSafeDownloadUrl("https://arxiv.org/pdf/2301.00001.pdf"))
        assertTrue(StudyBrowserFilter.isSafeDownloadUrl("https://ocw.mit.edu/courses/lecture1.pdf"))
        assertFalse(StudyBrowserFilter.isSafeDownloadUrl("https://www.youtube.com/watch?v=123"))
        assertFalse(StudyBrowserFilter.isSafeDownloadUrl("https://unblockedgames66ez.com/game.swf"))
        assertFalse(StudyBrowserFilter.isSafeDownloadUrl("https://discord.com/api/download"))
        assertFalse(StudyBrowserFilter.isSafeDownloadUrl("https://hotstar.com/movies"))

        val vm = com.example.viewmodel.FocusViewModel(app)
        store.startFocusSession(
            durationMs = 20 * 60 * 1000L,
            taskId = 2L,
            taskTitle = "Research Session",
            pomodoroEnabled = false,
            pomodoroWorkMinutes = 25,
            pomodoroBreakMinutes = 5
        )

        // Opening Study Browser while Focus session is active immediately opens browser overlay
        vm.openStudyBrowser("https://en.wikipedia.org")
        assertTrue(vm.uiState.value.isActiveFocusBrowserOpen)
        assertEquals("https://en.wikipedia.org", vm.uiState.value.studyBrowserInitialUrl)

        // Intercepting an external browser (e.g. Chrome) sets pendingOpenStudyBrowserRequest so MainActivity opens Study Browser immediately
        FocusOverlayController.consumePendingOpenStudyBrowserRequest()
        val chromeIntercepted = FocusOverlayController.interceptDisallowedApp(
            context = app,
            blockedPackage = "com.android.chrome"
        )
        assertTrue(chromeIntercepted)
        assertTrue(FocusOverlayController.consumePendingOpenStudyBrowserRequest())
        assertFalse(FocusOverlayController.consumePendingOpenStudyBrowserRequest())

        // Google Play App Signing certificate verification returns a valid non-blank SHA-256 fingerprint
        val certInfo = PermissionHelper.getAppSigningCertificateInfo(app)
        assertTrue(certInfo.isVerified)
        assertTrue(certInfo.sha256Fingerprint.isNotBlank())

        store.stopFocusSession()
        PermissionHelper.setFocusHomeLauncherEnabled(app, enabled = false)
    }
}

