package com.example.system

import android.net.Uri
import java.net.URLEncoder
import java.util.Locale

sealed class StudyUrlVerdict {
    data class Allowed(val normalizedUrl: String, val host: String) : StudyUrlVerdict()
    data class Blocked(
        val originalInput: String,
        val host: String,
        val category: String,
        val reason: String
    ) : StudyUrlVerdict()
}

/**
 * Fast, zero-lag Study-Only Web Filter powered exclusively by Google Search (with SafeSearch enforced):
 * 1. Default homepage and sole search engine is Google Search (`https://www.google.com/?safe=active`).
 * 2. Strictly blocks all non-Google search engines (Bing, DuckDuckGo, Yahoo, Yandex, Baidu, Brave Search, etc.).
 * 3. Strictly blocks all Adult, Porn, NSFW, Erotic, Cam, Dating, and Gambling websites and search queries.
 * 4. Strictly blocks all Gaming, Online Games, Game Portals, Esports, and Game Store websites and search queries.
 * 5. Strictly blocks all Social Media, Video/Movie/Anime/Music Streaming, Shopping, Memes, Chat, and distracting websites.
 * 6. Allows Google Search (`safe=active`) and legitimate study, academic, educational, coding, science, and reference websites.
 */
object StudyBrowserFilter {

    const val DEFAULT_HOME_URL = "https://www.google.com/?safe=active"

    // Strictly blocked non-Google search engines (only Google Search is allowed)
    private val NON_GOOGLE_SEARCH_ENGINES = setOf(
        "bing.com", "yahoo.com", "search.yahoo.com", "duckduckgo.com", "ddg.gg",
        "yandex.com", "yandex.ru", "baidu.com", "ask.com", "aol.com", "ecosia.org",
        "brave.com", "search.brave.com", "qwant.com", "startpage.com", "searx.space",
        "you.com", "perplexity.ai", "dogpile.com", "swisscows.com", "mojeek.com",
        "kagi.com", "naver.com", "daum.net", "sogou.com", "so.com", "seznam.cz",
        "rambler.ru", "mail.ru", "metacrawler.com", "webcrawler.com", "lycos.com"
    )

    // Strictly blocked Adult, NSFW, Pornography, Gambling & Dating tokens (checked across host, path & query)
    private val ADULT_AND_GAMBLING_KEYWORDS = setOf(
        "porn", "xxx", "sex", "nsfw", "xvideos", "xnxx", "pornhub", "xhamster",
        "redtube", "youporn", "tube8", "spankbang", "eporner", "hqporner", "brazzers",
        "onlyfans", "fansly", "chaturbate", "stripchat", "livejasmin", "cam4", "bongacams",
        "camsoda", "myfreecams", "hentai", "nhentai", "hanime", "rule34", "e621", "gelbooru",
        "danbooru", "fakku", "erome", "motherless", "beeg", "txxx", "tnaflix", "fuq",
        "thumbzilla", "daftsex", "javhd", "nude", "nudes", "naked", "erotic",
        "literotica", "fetish", "bdsm", "escort", "camgirl", "adultfriendfinder", "ashleymadison",
        "tinder", "bumble", "hinge", "badoo", "grindr", "okcupid", "plentyoffish",
        "casino", "bet365", "1xbet", "betway", "draftkings", "fanduel", "pokerstars",
        "slotmachine", "roulette", "blackjack", "gambling", "sportsbook", "stake.com",
        "roobet", "bovada", "betfair", "888casino", "stripclub", "playboy", "penthouse"
    )

    private val ADULT_AND_GAMBLING_TLDS = setOf(
        ".xxx", ".porn", ".sex", ".adult", ".cam", ".casino", ".bet", ".poker", ".dating"
    )

    // Strictly blocked Gaming, Game Portals, Cloud Gaming & Esports tokens/domains
    private val GAMING_KEYWORDS = setOf(
        "roblox", "poki", "crazygames", "coolmathgames", "miniclip", "y8.com", "friv",
        "kongregate", "armorgames", "newgrounds", "addictinggames", "agame", "kizi",
        "lagged.com", "gamedistribution", "itch.io", "steampowered", "steamcommunity",
        "epicgames", "battle.net", "blizzard.com", "riotgames", "leagueoflegends",
        "valorant", "fortnite", "minecraft.net", "ea.com", "ubisoft", "playstation.com",
        "xbox.com", "nintendo.com", "genshin", "hoyoverse", "pubg", "freefire", "bgmi",
        "callofduty", "apexlegends", "dota2", "counter-strike", "csgo", "overwatch",
        "clashofclans", "clashroyale", "brawlstars", "supercell", "zynga", "king.com",
        "candycru", "agar.io", "slither.io", "krunker.io", "shellshock.io", "diep.io",
        "paper-io", "1v1.lol", "now.gg", "geforcenow", "xboxcloud", "boosteroid",
        "ign.com", "gamespot", "kotaku", "polygon.com", "pcgamer", "eurogamer",
        "rockpapershotgun", "destructoid", "gamefaqs", "nexusmods", "curseforge",
        "aternos", "speedrun.com", "hltv.org", "liquipedia", "op.gg", "u.gg",
        "futbin", "chess.com", "lichess.org", "unblockedgames", "tyronegames"
    )

    // Strictly blocked Social Media, Streaming, Entertainment, Chat, Memes, Sports & Shopping domains
    private val SOCIAL_AND_ENTERTAINMENT_DOMAINS = setOf(
        "youtube.com", "youtu.be", "youtube-nocookie.com", "tiktok.com", "instagram.com",
        "facebook.com", "fb.com", "messenger.com", "twitter.com", "x.com", "threads.net",
        "snapchat.com", "pinterest.com", "reddit.com", "old.reddit.com", "tumblr.com",
        "discord.com", "discord.gg", "discordapp.com", "twitch.tv", "kick.com",
        "netflix.com", "primevideo.com", "disneyplus.com", "hulu.com", "hbomax.com",
        "max.com", "peacocktv.com", "paramountplus.com", "apple.com/tv", "tv.apple.com",
        "crunchyroll.com", "funimation.com", "9anime.to", "hianime.to", "aniwave.to",
        "zoro.to", "gogoanime", "kissasian", "dramacool", "fmovies", "123movies",
        "soap2day", "putlocker", "hurawatch", "sflix", "myflixer", "lookmovie",
        "yts.mx", "thepiratebay", "1337x.to", "rarbg", "nyaa.si",
        "mangadex.org", "mangakakalot", "manganato", "webtoons.com", "tapas.io",
        "vimeo.com", "dailymotion.com", "bilibili.com", "rumble.com", "odysee.com",
        "spotify.com", "open.spotify.com", "soundcloud.com", "pandora.com", "deezer.com",
        "music.apple.com", "music.youtube.com", "tidal.com", "gaana.com", "jiosaavn.com",
        "wynk.in", "hungama.com", "last.fm", "genius.com",
        "9gag.com", "imgur.com", "giphy.com", "tenor.com", "knowyourmeme.com",
        "buzzfeed.com", "boredpanda.com", "theonion.com", "tmz.com", "perezhilton.com",
        "eonline.com", "people.com", "usmagazine.com", "cosmopolitan.com", "gq.com",
        "vogue.com", "vanityfair.com", "rollingstone.com", "pitchfork.com",
        "imdb.com", "rottentomatoes.com", "metacritic.com", "letterboxd.com", "boxofficemojo.com",
        "espn.com", "espncricinfo.com", "cricbuzz.com", "bleacherreport.com", "goal.com",
        "skysports.com", "cbssports.com", "nbcsports.com", "nba.com", "nfl.com",
        "mlb.com", "fifa.com", "uefa.com", "iplt20.com", "flashscore.com", "sofascore.com",
        "amazon.com", "amazon.in", "amazon.co.uk", "ebay.com", "aliexpress.com",
        "temu.com", "shein.com", "flipkart.com", "myntra.com", "ajio.com", "meesho.com",
        "walmart.com", "target.com", "bestbuy.com", "etsy.com", "wish.com", "lazada.com",
        "shopee.com", "mercadolibre.com", "craigslist.org",
        "whatsapp.com", "web.whatsapp.com", "telegram.org", "web.telegram.org",
        "signal.org", "wechat.com", "line.me", "viber.com", "kik.com", "omegle.com",
        "monkey.app", "chatroulette.com", "emeraldchat.com", "mastodon.social", "bsky.app",
        "vk.com", "ok.ru", "weibo.com", "douyin.com", "xiaohongshu.com"
    )

    // Blocked search phrases in Google Search queries
    private val DISTRACTING_SEARCH_KEYWORDS = setOf(
        "tiktok", "instagram", "facebook", "snapchat", "netflix", "crunchyroll",
        "watch movies", "free movies", "full movie", "movie download", "anime stream",
        "watch anime", "read manga", "unblocked games", "free online games", "play games",
        "roblox", "fortnite", "valorant", "minecraft download", "poki games",
        "porn", "xxx", "hentai", "onlyfans", "xvideos", "pornhub", "xnxx", "nude",
        "sex video", "camgirl", "casino", "betting", "gambling"
    )

    // Known external browser packages that must ALWAYS be blocked so users cannot bypass Study Browser
    val EXTERNAL_BROWSER_PACKAGES: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.google.android.apps.chrome",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.focus",
        "org.mozilla.klar",
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.browser.beta",
        "com.opera.mini.native",
        "com.opera.mini.native.beta",
        "com.opera.touch",
        "com.brave.browser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "com.UCMobile.intl",
        "com.uc.browser.en",
        "com.mi.globalbrowser",
        "com.android.browser",
        "com.coloros.browser",
        "com.heytap.browser",
        "com.vivo.browser",
        "com.huawei.browser",
        "com.yandex.browser",
        "org.torproject.torbrowser",
        "com.ecosia.android",
        "mark.via.gp",
        "acr.browser.barebones",
        "com.cloudmosa.puffinFree"
    )

    /**
     * Returns true if [packageName] is an external web browser app (Chrome, Firefox, Samsung Internet,
     * Opera, Brave, Edge, Mi Browser, DuckDuckGo, etc.). External browsers are always blocked so all
     * web study goes through Focus's built-in Study Browser filter.
     */
    fun isExternalBrowserPackage(packageName: String, label: String = ""): Boolean {
        if (packageName.isBlank()) return false
        if (EXTERNAL_BROWSER_PACKAGES.contains(packageName)) return true
        val lowerPkg = packageName.lowercase(Locale.US)
        val lowerLabel = label.lowercase(Locale.US)
        return lowerPkg.contains("browser") ||
            lowerPkg.contains(".chrome") ||
            lowerPkg.contains("firefox") ||
            lowerPkg.contains("sbrowser") ||
            lowerPkg.contains("opera") ||
            lowerPkg.contains("brave") ||
            lowerPkg.contains("vivaldi") ||
            lowerPkg.contains("ucmobile") ||
            lowerPkg.contains("fenix") ||
            lowerLabel.contains("browser") ||
            lowerLabel == "chrome" ||
            lowerLabel == "firefox" ||
            lowerLabel == "opera" ||
            lowerLabel == "brave" ||
            lowerLabel == "edge" ||
            lowerLabel == "samsung internet"
    }

    /**
     * Evaluates a user-entered URL or search query:
     * - If the user entered a search query, verifies it has no Adult, Gambling, Gaming, or
     *   Distracting Entertainment keywords and routes it directly to Google Search with SafeSearch (`safe=active`).
     * - If the user entered a URL, verifies the domain and path against the strict Study-Only filter.
     */
    fun evaluateInputOrUrl(rawInput: String): StudyUrlVerdict {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return StudyUrlVerdict.Allowed(DEFAULT_HOME_URL, "www.google.com")
        }

        val lowerInput = trimmed.lowercase(Locale.US)

        // 1. Immediate check for Adult / Porn / NSFW / Gambling keywords in any input or query
        val matchedAdult = findMatchingKeyword(lowerInput, ADULT_AND_GAMBLING_KEYWORDS)
        if (matchedAdult != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = extractHostFast(trimmed).ifBlank { "Blocked Search" },
                category = "Adult Content Blocked",
                reason = "Adult, NSFW, dating, and gambling content ($matchedAdult) is blocked."
            )
        }

        // 2. Immediate check for Gaming keywords in any input or query
        val matchedGaming = findMatchingKeyword(lowerInput, GAMING_KEYWORDS)
        if (matchedGaming != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = extractHostFast(trimmed).ifBlank { "Gaming Blocked" },
                category = "Gaming Blocked",
                reason = "Gaming sites and game searches ($matchedGaming) are blocked during Focus Mode."
            )
        }

        // 3. Determine if the input is a URL/domain or a Google search query
        val looksLikeUrl = trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true) ||
            (!trimmed.contains(' ') && trimmed.contains('.') && !trimmed.endsWith('.'))

        if (!looksLikeUrl) {
            val matchedDistraction = findMatchingKeyword(lowerInput, DISTRACTING_SEARCH_KEYWORDS)
            if (matchedDistraction != null) {
                return StudyUrlVerdict.Blocked(
                    originalInput = trimmed,
                    host = "Google Search",
                    category = "Distracting Search Blocked",
                    reason = "Non-study entertainment searches ($matchedDistraction) are blocked during Focus Mode."
                )
            }
            val encoded = try {
                URLEncoder.encode(trimmed, "UTF-8")
            } catch (_: Exception) {
                trimmed.replace(' ', '+')
            }
            val googleSearchUrl = "https://www.google.com/search?q=$encoded&safe=active"
            return StudyUrlVerdict.Allowed(googleSearchUrl, "www.google.com")
        }

        val normalizedUrl = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> "https://$trimmed"
        }

        return evaluateNavigationUrl(normalizedUrl, isSubResource = false)
    }

    /**
     * Evaluates a target URL during WebView navigation.
     */
    fun evaluateNavigationUrl(url: String, isSubResource: Boolean = false): StudyUrlVerdict {
        val trimmed = url.trim()
        if (trimmed.isEmpty() ||
            trimmed == "about:blank" ||
            trimmed.startsWith("data:", ignoreCase = true) ||
            trimmed.startsWith("blob:", ignoreCase = true)
        ) {
            return StudyUrlVerdict.Allowed(trimmed.ifEmpty { "about:blank" }, "about:blank")
        }

        val uri = try {
            Uri.parse(trimmed)
        } catch (_: Exception) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = "Invalid URL",
                category = "Blocked URL",
                reason = "Only valid HTTPS web pages are allowed."
            )
        }

        val scheme = uri.scheme?.lowercase(Locale.US) ?: ""
        if (scheme != "https" && scheme != "http") {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = scheme,
                category = "External App Link Blocked",
                reason = "External app links are disabled during Focus Mode."
            )
        }

        // Enforce 100% HTTPS/TLS encrypted connections for all study pages
        val httpsUrl = if (scheme == "http") {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }

        val fullHost = uri.host?.lowercase(Locale.US) ?: ""
        val rawHost = fullHost.removePrefix("www.").removePrefix("m.")
        if (rawHost.isBlank()) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = "Unknown Host",
                category = "Invalid Website",
                reason = "Unable to verify website hostname."
            )
        }

        // For sub-resources (CSS, JS, images, fonts, XHR, iframes), block if the sub-resource host
        // is an adult, gaming, social/streaming, or non-Google search engine domain.
        if (isSubResource) {
            if (ADULT_AND_GAMBLING_TLDS.any { rawHost.endsWith(it) } ||
                matchesDomainSet(rawHost, SOCIAL_AND_ENTERTAINMENT_DOMAINS) ||
                matchesDomainSet(rawHost, NON_GOOGLE_SEARCH_ENGINES) ||
                findMatchingKeyword(rawHost, ADULT_AND_GAMBLING_KEYWORDS) != null ||
                findMatchingKeyword(rawHost, GAMING_KEYWORDS) != null
            ) {
                return StudyUrlVerdict.Blocked(
                    originalInput = trimmed,
                    host = rawHost,
                    category = "Blocked Content",
                    reason = "Distracting or restricted content is blocked."
                )
            }
            return StudyUrlVerdict.Allowed(trimmed, rawHost)
        }

        // 1. Handle Google Search & Google redirect links (e.g. https://www.google.com/url?q=...)
        if (isGoogleHost(rawHost)) {
            val path = uri.path?.lowercase(Locale.US) ?: ""

            // Unwrap Google redirect URLs (/url?q=..., /url?url=..., /imgres?imgurl=...) so we inspect the true destination site!
            if (path == "/url" || path.startsWith("/url/") || path.startsWith("/imgres")) {
                val targetParam = uri.getQueryParameter("q")
                    ?: uri.getQueryParameter("url")
                    ?: uri.getQueryParameter("imgrefurl")
                    ?: uri.getQueryParameter("imgurl")
                if (!targetParam.isNullOrBlank() &&
                    (targetParam.startsWith("http://", ignoreCase = true) ||
                        targetParam.startsWith("https://", ignoreCase = true))
                ) {
                    return evaluateNavigationUrl(targetParam, isSubResource = false)
                }
            }

            // Block Google Video (tbm=vid / udm=7) and Google Shopping (tbm=shop / udm=28) tabs
            val tbm = uri.getQueryParameter("tbm")?.lowercase(Locale.US) ?: ""
            val udm = uri.getQueryParameter("udm")?.lowercase(Locale.US) ?: ""
            if (tbm == "vid" || tbm == "shop" || udm == "7" || udm == "28") {
                return StudyUrlVerdict.Blocked(
                    originalInput = trimmed,
                    host = fullHost,
                    category = "Video & Shopping Blocked",
                    reason = "Google Video and Shopping tabs are disabled during Focus Mode."
                )
            }

            // Inspect the Google Search query parameter `q=` so typing restricted searches inside the Google page is also blocked
            val searchQuery = uri.getQueryParameter("q")?.lowercase(Locale.US) ?: ""
            if (searchQuery.isNotBlank()) {
                val adultInQuery = findMatchingKeyword(searchQuery, ADULT_AND_GAMBLING_KEYWORDS)
                if (adultInQuery != null) {
                    return StudyUrlVerdict.Blocked(
                        originalInput = searchQuery,
                        host = "Google Search",
                        category = "Adult Search Blocked",
                        reason = "Searches for adult, NSFW, or gambling content ($adultInQuery) are blocked."
                    )
                }
                val gamingInQuery = findMatchingKeyword(searchQuery, GAMING_KEYWORDS)
                if (gamingInQuery != null) {
                    return StudyUrlVerdict.Blocked(
                        originalInput = searchQuery,
                        host = "Google Search",
                        category = "Gaming Search Blocked",
                        reason = "Searches for gaming or online games ($gamingInQuery) are blocked during Focus Mode."
                    )
                }
                val distractionInQuery = findMatchingKeyword(searchQuery, DISTRACTING_SEARCH_KEYWORDS)
                if (distractionInQuery != null) {
                    return StudyUrlVerdict.Blocked(
                        originalInput = searchQuery,
                        host = "Google Search",
                        category = "Distracting Search Blocked",
                        reason = "Searches for social media, movies, or entertainment ($distractionInQuery) are blocked."
                    )
                }
            }

            // Enforce SafeSearch (`safe=active`) on Google Search pages
            val safeParam = uri.getQueryParameter("safe")
            val enforcedUrl = if ((path.isEmpty() || path == "/" || path.startsWith("/search")) && safeParam != "active") {
                Uri.parse(httpsUrl).buildUpon().appendQueryParameter("safe", "active").build().toString()
            } else {
                httpsUrl
            }
            return StudyUrlVerdict.Allowed(enforcedUrl, fullHost.ifBlank { "www.google.com" })
        }

        val hostAndPathLower = (rawHost + (uri.path ?: "")).lowercase(Locale.US)

        // 2. Block Adult / NSFW / Gambling TLDs, domains & paths
        if (ADULT_AND_GAMBLING_TLDS.any { rawHost.endsWith(it) }) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Adult Site Blocked",
                reason = "Adult, NSFW, dating, and gambling websites ($rawHost) are blocked."
            )
        }
        val adultMatch = findMatchingKeyword(hostAndPathLower, ADULT_AND_GAMBLING_KEYWORDS)
        if (adultMatch != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Adult Site Blocked",
                reason = "Adult, NSFW, dating, and gambling content ($rawHost) is blocked."
            )
        }

        // 3. Block Gaming domains & keywords
        val gamingMatch = findMatchingKeyword(hostAndPathLower, GAMING_KEYWORDS)
        if (gamingMatch != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Gaming Site Blocked",
                reason = "Gaming websites and online games ($rawHost) are blocked during Focus Mode."
            )
        }

        // 4. Block Social Media, Video/Movie/Music Streaming, Chat, Memes, Sports & Shopping domains
        if (matchesDomainSet(rawHost, SOCIAL_AND_ENTERTAINMENT_DOMAINS)) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Distracting Site Blocked",
                reason = "Social media, video streaming, shopping, and entertainment sites ($rawHost) are blocked."
            )
        }

        // 5. Block other search engines so only Google Search (with enforced SafeSearch) is used
        if (matchesDomainSet(rawHost, NON_GOOGLE_SEARCH_ENGINES)) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Only Google Search Allowed",
                reason = "Only Google Search is enabled in Focus Mode."
            )
        }

        // 6. Passed all Adult, Gaming, Social, Streaming, Shopping & Distraction filters -> Allowed HTTPS study page
        return StudyUrlVerdict.Allowed(httpsUrl, rawHost)
    }

    /**
     * Format a clean Chrome-style display string for the omnibox so Google Search URLs show
     * the search query or clean URL instead of long tracking parameters.
     */
    fun formatCleanDisplayAddress(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed == "about:blank") return ""
        return try {
            val uri = Uri.parse(trimmed)
            val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
            if (isGoogleHost(host)) {
                val q = uri.getQueryParameter("q")
                if (!q.isNullOrBlank()) {
                    q
                } else {
                    ""
                }
            } else {
                trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    private fun isGoogleHost(rawHost: String): Boolean {
        return rawHost == "google.com" ||
            rawHost.endsWith(".google.com") ||
            rawHost.startsWith("google.co.") ||
            rawHost.contains(".google.co.") ||
            rawHost.startsWith("google.com.") ||
            rawHost.contains(".google.com.") ||
            rawHost == "gstatic.com" ||
            rawHost.endsWith(".gstatic.com") ||
            rawHost == "googleapis.com" ||
            rawHost.endsWith(".googleapis.com") ||
            rawHost == "googleusercontent.com" ||
            rawHost.endsWith(".googleusercontent.com")
    }

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.contains(host)) return true
        for (domain in domainSet) {
            val cleanDomain = domain.lowercase(Locale.US)
            if (host == cleanDomain || host.endsWith(".$cleanDomain")) {
                return true
            }
        }
        return false
    }

    private fun findMatchingKeyword(lowerText: String, keywords: Set<String>): String? {
        for (kw in keywords) {
            val cleanKw = kw.lowercase(Locale.US)
            if (cleanKw.length <= 4 && !cleanKw.contains('.')) {
                val regex = Regex("(^|[^a-z0-9])${Regex.escape(cleanKw)}([^a-z0-9]|$)")
                if (regex.containsMatchIn(lowerText)) {
                    return cleanKw
                }
            } else if (lowerText.contains(cleanKw)) {
                return cleanKw
            }
        }
        return null
    }

    private fun extractHostFast(input: String): String {
        return try {
            val withScheme = if (input.contains("://")) input else "https://$input"
            Uri.parse(withScheme).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}
