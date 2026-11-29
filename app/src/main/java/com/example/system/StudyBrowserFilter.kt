package com.example.system

import android.net.Uri
import java.net.URLEncoder
import java.util.Locale

data class StudyPortalShortcut(
    val title: String,
    val subtitle: String,
    val url: String,
    val badge: String
)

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
 * High-speed, zero-lag Study-Only Web Filter & Safe Academic Search Engine for the in-built
 * Focus Study Browser:
 * 1. Strictly blocks all Adult / Porn / NSFW / Gambling / Dating sites & keywords.
 * 2. Strictly blocks all Gaming / Streaming / Social Media / Entertainment / Shopping / Time-Wasters.
 * 3. Strictly allows ONLY verified educational, academic, research, encyclopedia, coding documentation,
 *    and SafeSearch academic queries (`safe=active`), blocking any non-study domain or distracting search query.
 */
object StudyBrowserFilter {

    const val DEFAULT_HOME_URL = "https://en.wikipedia.org"

    val CURATED_STUDY_PORTALS: List<StudyPortalShortcut> = listOf(
        StudyPortalShortcut(
            title = "Wikipedia",
            subtitle = "Encyclopedia & References",
            url = "https://en.wikipedia.org",
            badge = "Wiki"
        ),
        StudyPortalShortcut(
            title = "Khan Academy",
            subtitle = "Math, Science & Computing",
            url = "https://www.khanacademy.org",
            badge = "STEM"
        ),
        StudyPortalShortcut(
            title = "Google Scholar",
            subtitle = "Academic Papers & Citations",
            url = "https://scholar.google.com",
            badge = "Papers"
        ),
        StudyPortalShortcut(
            title = "arXiv Research",
            subtitle = "Physics, CS & Math Preprints",
            url = "https://arxiv.org",
            badge = "arXiv"
        ),
        StudyPortalShortcut(
            title = "MIT OpenCourseWare",
            subtitle = "University Lecture Notes",
            url = "https://ocw.mit.edu",
            badge = "MIT"
        ),
        StudyPortalShortcut(
            title = "MDN Web Docs",
            subtitle = "Programming & Web Reference",
            url = "https://developer.mozilla.org",
            badge = "Docs"
        ),
        StudyPortalShortcut(
            title = "WolframAlpha",
            subtitle = "Computational Knowledge",
            url = "https://www.wolframalpha.com",
            badge = "Math"
        ),
        StudyPortalShortcut(
            title = "Project Gutenberg",
            subtitle = "70,000+ Free Study Books",
            url = "https://www.gutenberg.org",
            badge = "Books"
        ),
        StudyPortalShortcut(
            title = "Britannica",
            subtitle = "Verified Academic Articles",
            url = "https://www.britannica.com",
            badge = "Ref"
        ),
        StudyPortalShortcut(
            title = "PubMed NCBI",
            subtitle = "Biomedical & Life Sciences",
            url = "https://pubmed.ncbi.nlm.nih.gov",
            badge = "Med"
        ),
        StudyPortalShortcut(
            title = "Stack Overflow",
            subtitle = "Technical Q&A Reference",
            url = "https://stackoverflow.com",
            badge = "Code"
        ),
        StudyPortalShortcut(
            title = "OpenStax Textbooks",
            subtitle = "Peer-Reviewed College Books",
            url = "https://openstax.org",
            badge = "Text"
        )
    )

    // Strictly blocked Adult, NSFW, Pornography, Gambling & Dating tokens (checked across host, path & query)
    private val ADULT_AND_GAMBLING_KEYWORDS = setOf(
        "porn", "xxx", "sex", "nsfw", "xvideos", "xnxx", "pornhub", "xhamster",
        "redtube", "youporn", "tube8", "spankbang", "eporner", "hqporner", "brazzers",
        "onlyfans", "fansly", "chaturbate", "stripchat", "livejasmin", "cam4", "bongacams",
        "camsoda", "myfreecams", "hentai", "nhentai", "hanime", "rule34", "e621", "gelbooru",
        "danbooru", "fakku", "erome", "motherless", "beeg", "txxx", "tnaflix", "fuq",
        "thumbzilla", "daftsex", "jav", "javhd", "nude", "nudes", "naked", "erotic",
        "literotica", "fetish", "bdsm", "escort", "camgirl", "adultfriendfinder", "ashleymadison",
        "tinder", "bumble", "hinge", "badoo", "grindr", "okcupid", "plentyoffish",
        "casino", "bet365", "betway", "1xbet", "draftkings", "fanduel", "pokerstars",
        "roulette", "slots", "blackjack", "gambling", "sportsbook", "betting", "stake.com"
    )

    // Strictly blocked Gaming & Game Store domains/keywords
    private val GAMING_KEYWORDS = setOf(
        "roblox", "minecraft", "fortnite", "epicgames", "steampowered", "steamcommunity",
        "twitch.tv", "kick.com", "ign.com", "gamespot", "kotaku", "polygon.com",
        "poki.com", "crazygames", "y8.com", "kongregate", "miniclip", "addictinggames",
        "coolmathgames", "armorGames", "armorgames", "newgrounds", "itch.io", "gog.com",
        "ea.com", "ubisoft", "blizzard", "battle.net", "riotgames", "leagueoflegends",
        "valorant", "genshin", "hoyoverse", "pubg", "freefire", "garena", "supercell",
        "clashofclans", "clashroyale", "brawlstars", "candycrush", "king.com", "zynga",
        "chess.com", "lichess", "wordle", "Agar.io", "agar.io", "slither.io", "krunker.io",
        "shellshock.io", "1v1.lol", "now.gg", "geforcenow", "xbox.com", "playstation.com",
        "nintendo.com", "gamefaqs", "nexusmods", "curseforge", "speedrun.com", "unblockedgames",
        "unblocked-games", "onlinegames", "playgames", "browsergames"
    )

    // Strictly blocked Social Media, Video Streaming, Memes, Entertainment, Shopping & Time-Waster domains
    private val SOCIAL_AND_ENTERTAINMENT_DOMAINS = setOf(
        "youtube.com", "youtu.be", "m.youtube.com", "music.youtube.com",
        "tiktok.com", "instagram.com", "facebook.com", "fb.com", "messenger.com",
        "twitter.com", "x.com", "threads.net", "reddit.com", "old.reddit.com",
        "snapchat.com", "pinterest.com", "tumblr.com", "discord.com", "discord.gg",
        "whatsapp.com", "web.whatsapp.com", "telegram.org", "web.telegram.org",
        "wechat.com", "line.me", "viber.com", "signal.org", "mastodon.social", "bsky.app",
        "9gag.com", "imgur.com", "giphy.com", "tenor.com", "knowyourmeme.com", "buzzfeed.com",
        "boredpanda.com", "cheezburger.com", "ifunny.co", "4chan.org", "4channel.org", "8kun.top",
        "netflix.com", "hulu.com", "disneyplus.com", "primevideo.com", "hbomax.com", "max.com",
        "peacocktv.com", "paramountplus.com", "appletv.apple.com", "crunchyroll.com",
        "funimation.com", "9anime", "aniwave", "hianime", "zoro.to", "gogoanime", "kissasian",
        "fmovies", "123movies", "putlocker", "soap2day", "hurawatch", "flixhq", "lookmovie",
        "vimeo.com", "dailymotion.com", "bilibili.com", "nicovideo.jp", "rumble.com",
        "spotify.com", "open.spotify.com", "soundcloud.com", "pandora.com", "deezer.com",
        "tidal.com", "music.apple.com", "last.fm", "bandcamp.com",
        "imdb.com", "rottentomatoes.com", "letterboxd.com", "tmz.com", "people.com",
        "eonline.com", "HollywoodReporter.com", "variety.com", "rollingstone.com",
        "pitchfork.com", "billboard.com", "genius.com",
        "espn.com", "bleacherreport.com", "cbssports.com", "nbcsports.com", "goal.com",
        "nba.com", "nfl.com", "fifa.com", "uefa.com", "mlb.com", "nhl.com", "cricbuzz.com",
        "espncricinfo.com", "livescore.com", "flashscore.com",
        "amazon.com", "amazon.in", "amazon.co.uk", "ebay.com", "aliexpress.com", "temu.com",
        "shein.com", "walmart.com", "target.com", "bestbuy.com", "flipkart.com", "myntra.com",
        "etsy.com", "shopify.com", "wish.com", "craigslist.org", "mercari.com", "poshmark.com"
    )

    // Strictly Allowed Academic, Educational, Research, Encyclopedia & Programming Reference Domains
    private val ALLOWED_STUDY_DOMAINS = setOf(
        // Encyclopedias & Dictionaries
        "wikipedia.org", "wikimedia.org", "wiktionary.org", "wikibooks.org", "wikiversity.org",
        "wikisource.org", "wikidata.org", "mediawiki.org", "britannica.com", "oxfordlearnersdictionaries.com",
        "merriam-webster.com", "cambridge.org", "dictionary.com", "thesaurus.com", "etymonline.com",
        "stanford.edu", "plato.stanford.edu",

        // STEM, Courses & Open Education Platforms
        "khanacademy.org", "kasandbox.org", "ka-perseus-images.s3.amazonaws.com",
        "ocw.mit.edu", "mit.edu", "harvard.edu", "berkeley.edu", "Yale.edu", "yale.edu",
        "princeton.edu", "ox.ac.uk", "cam.ac.uk", "caltech.edu", "cmu.edu", "cornell.edu",
        "columbia.edu", "uchicago.edu", "upenn.edu", "umich.edu", "utexas.edu", "ucla.edu",
        "coursera.org", "edx.org", "openstax.org", "cnx.org", "ck12.org", "brilliant.org",
        "FutureLearn.com", "futurelearn.com", "udacity.com", "udemy.com", "alison.com",
        "saylor.org", "open.edu", "openlearn.open.edu", "TED.com", "ed.ted.com",
        "pbslearningmedia.org", "nationalgeographic.org", "nasa.gov", "esa.int", "noaa.gov",
        "nih.gov", "cdc.gov", "who.int", "loc.gov", "smithsonianmag.com", "si.edu",

        // Academic Research, Journals & Digital Libraries
        "scholar.google.com", "arxiv.org", "biorxiv.org", "medrxiv.org", "ssrn.com",
        "researchgate.net", "academia.edu", "semanticscholar.org", "pubmed.ncbi.nlm.nih.gov",
        "ncbi.nlm.nih.gov", "sciencedirect.com", "springer.com", "link.springer.com",
        "nature.com", "science.org", "cell.com", "thelancet.com", "nejm.org", "bmj.com",
        "jamanetwork.com", "ieee.org", "ieeexplore.ieee.org", "acm.org", "dl.acm.org",
        "jstor.org", "wiley.com", "onlinelibrary.wiley.com", "tandfonline.com",
        "sagepub.com", "frontiersin.org", "mdpi.com", "plos.org", "journals.plos.org",
        "oup.com", "academic.oup.com", "iop.org", "aps.org", "ACS.org", "pubs.acs.org",
        "rsc.org", "royalsocietypublishing.org", "pnas.org", "doaj.org", "core.ac.uk",
        "eric.ed.gov", "philpapers.org", "mathworld.wolfram.com", "wolframalpha.com",
        "wolfram.com", "desmos.com", "geogebra.org", "symbolab.com", "mathway.com",
        "paulsonlinemathnotes.lamar.edu", "tutorial.math.lamar.edu",
        "gutenberg.org", "archive.org", "openlibrary.org", "hathitrust.org", "worldcat.org",
        "Perseus.tufts.edu", "perseus.tufts.edu",

        // Computer Science, Coding & Technical Documentation
        "developer.mozilla.org", "developer.android.com", "kotlinlang.org", "docs.oracle.com",
        "python.org", "docs.python.org", "rust-lang.org", "doc.rust-lang.org", "go.dev",
        "cppreference.com", "en.cppreference.com", "cplusplus.com", "learn.microsoft.com",
        "swift.org", "dart.dev", "flutter.dev", "reactjs.org", "react.dev", "vuejs.org",
        "angular.io", "angular.dev", "nodejs.org", "typescriptlang.org", "w3.org",
        "w3schools.com", "geeksforgeeks.org", "freecodecamp.org", "theodinproject.com",
        "cs50.harvard.edu", "leetcode.com", "hackerrank.com", "codeforces.com", "atcoder.jp",
        "kaggle.com", "huggingface.co", "pytorch.org", "tensorflow.org", "scikit-learn.org",
        "numpy.org", "pandas.pydata.org", "matplotlib.org", "scipy.org", "jupyter.org",
        "stackoverflow.com", "stackexchange.com", "mathoverflow.net", "superuser.com",
        "askubuntu.com", "serverfault.com", "tex.stackexchange.com", "github.com",
        "gitlab.com", "bitbucket.org", "readthedocs.io", "readthedocs.org",
        "tutorialspoint.com", "javatpoint.com", "programiz.com", "baeldung.com",
        "realpython.com", "css-tricks.com", "web.dev", "devdocs.io",

        // Flashcards, Study Notes, Language Learning & Exam Prep
        "quizlet.com", "ankiweb.net", "ankisrs.net", "remnote.com", "notion.so",
        "obsidian.md", "evernote.com", "onenote.com", "duolingo.com", "memrise.com",
        "clozemaster.com", "wanikani.com", "jisho.org", "pleco.com", "spanishdict.com",
        "wordreference.com", "deepl.com", "translate.google.com", "collegeboard.org",
        "ets.org", "act.org", "lsac.org", "aamc.org", "mba.com", "sparknotes.com",
        "cliffsnotes.com", "litcharts.com", "shmoop.com", "bioninja.com.au",
        "chemguide.co.uk", "hyperphysics.phy-astr.gsu.edu", "physicsclassroom.com",
        "antoine.frostburg.edu", "ptable.com",

        // Safe Academic Search & Essential Font/Static CDNs
        "duckduckgo.com", "safe.duckduckgo.com", "google.com", "www.google.com"
    )

    // Safe static asset CDNs required by study sites (MathJax, KaTeX, Wikipedia media, CloudFlare libs)
    private val ALLOWED_STATIC_ASSET_CDNS = setOf(
        "upload.wikimedia.org", "meta.wikimedia.org", "commons.wikimedia.org",
        "cdnjs.cloudflare.com", "cdn.jsdelivr.net", "unpkg.com",
        "fonts.googleapis.com", "fonts.gstatic.com", "gstatic.com",
        "ajax.googleapis.com", "mathjax.org", "cdn.mathjax.org", "katex.org",
        "s3.amazonaws.com", "cloudfront.net", "fastly.net", "akamaized.net",
        "github.githubassets.com", "avatars.githubusercontent.com", "raw.githubusercontent.com",
        "sstatic.net", "cdn.sstatic.net"
    )

    // Known external browser packages that MUST be blocked so users cannot bypass the Study Browser
    private val EXTERNAL_BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.focus",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.gx",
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
     * - If the user entered a search query (not a URL), checks that the query does not contain
     *   Adult, Gambling, Gaming, or Social/Entertainment keywords, and formats a strict SafeSearch
     *   Google Scholar / Safe DuckDuckGo / Wikipedia academic search URL.
     * - If the user entered a URL, verifies the domain and path against the strict Study-Only policy.
     */
    fun evaluateInputOrUrl(rawInput: String): StudyUrlVerdict {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return StudyUrlVerdict.Allowed(DEFAULT_HOME_URL, "en.wikipedia.org")
        }

        val lowerInput = trimmed.lowercase(Locale.US)

        // 1. Immediate check for Adult / Porn / NSFW / Gambling keywords in any input or query
        val matchedAdult = findMatchingKeyword(lowerInput, ADULT_AND_GAMBLING_KEYWORDS)
        if (matchedAdult != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = extractHostFast(trimmed).ifBlank { "Blocked Query" },
                category = "Adult, Gambling & Restricted Content",
                reason = "Adult sites, NSFW content, dating, and gambling ($matchedAdult) are permanently blocked in Focus Study Browser."
            )
        }

        // 2. Immediate check for Gaming keywords in any input or query
        val matchedGaming = findMatchingKeyword(lowerInput, GAMING_KEYWORDS)
        if (matchedGaming != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = extractHostFast(trimmed).ifBlank { "Gaming Blocked" },
                category = "Gaming & Game Portals",
                reason = "Gaming sites and game portals ($matchedGaming) are blocked during study."
            )
        }

        // 3. Determine if the input is a URL/domain or a study search query
        val looksLikeUrl = trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true) ||
            (!trimmed.contains(' ') && trimmed.contains('.') && !trimmed.endsWith('.'))

        if (!looksLikeUrl) {
            // Check if the search query is trying to search for social media / movies / streaming distractions
            val matchedSocial = findMatchingKeyword(
                lowerInput,
                setOf(
                    "tiktok", "instagram", "netflix", "roblox", "fortnite", "porn", "xxx",
                    "hentai", "onlyfans", "watch movies", "free movies", "anime stream",
                    "unblocked games", "play games", "casino"
                )
            )
            if (matchedSocial != null) {
                return StudyUrlVerdict.Blocked(
                    originalInput = trimmed,
                    host = "Search Filter",
                    category = "Distracting Search Blocked",
                    reason = "Searches for non-study entertainment or restricted topics ($matchedSocial) are blocked."
                )
            }
            val encoded = try {
                URLEncoder.encode(trimmed, "UTF-8")
            } catch (_: Exception) {
                trimmed.replace(' ', '+')
            }
            // Route study queries to Wikipedia Study Search for distraction-free encyclopedic answers
            val wikiSearchUrl = "https://en.wikipedia.org/w/index.php?search=$encoded"
            return StudyUrlVerdict.Allowed(wikiSearchUrl, "en.wikipedia.org")
        }

        val normalizedUrl = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> "https://$trimmed"
        }

        return evaluateNavigationUrl(normalizedUrl, isSubResource = false)
    }

    /**
     * Evaluates a target URL during WebView navigation or sub-resource loading.
     */
    fun evaluateNavigationUrl(url: String, isSubResource: Boolean = false): StudyUrlVerdict {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed == "about:blank") {
            return StudyUrlVerdict.Allowed("about:blank", "about:blank")
        }

        val uri = try {
            Uri.parse(trimmed)
        } catch (_: Exception) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = "Invalid URL",
                category = "Blocked URL",
                reason = "Only secure HTTPS study websites are allowed."
            )
        }

        val scheme = uri.scheme?.lowercase(Locale.US) ?: ""
        if (scheme != "https" && scheme != "http") {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = scheme,
                category = "Unsupported Protocol",
                reason = "External app deep links and non-HTTPS schemes are blocked inside Focus Study Browser."
            )
        }

        val rawHost = uri.host?.lowercase(Locale.US)?.removePrefix("www.")?.removePrefix("m.") ?: ""
        if (rawHost.isBlank()) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = "Unknown Host",
                category = "Unverified Site",
                reason = "Only verified academic, educational, and technical documentation domains are allowed."
            )
        }

        val fullLower = trimmed.lowercase(Locale.US)

        // 1. Block Adult / NSFW / Gambling domains & paths
        val adultMatch = findMatchingKeyword(fullLower, ADULT_AND_GAMBLING_KEYWORDS)
        if (adultMatch != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Adult & Restricted Content Blocked",
                reason = "Adult, NSFW, dating, and gambling websites are strictly blocked."
            )
        }

        // 2. Block Gaming domains & keywords
        val gamingMatch = findMatchingKeyword(fullLower, GAMING_KEYWORDS)
        if (gamingMatch != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Gaming Site Blocked",
                reason = "Gaming websites and online games ($rawHost) are blocked so you can stay focused."
            )
        }

        // 3. Block Social Media, Streaming, Video, Memes, Music & Shopping domains
        if (matchesDomainSet(rawHost, SOCIAL_AND_ENTERTAINMENT_DOMAINS)) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Social Media & Entertainment Blocked",
                reason = "Social media, video streaming, and entertainment sites ($rawHost) are blocked in Study Browser."
            )
        }

        // 4. Allow sub-resource static assets (CSS/JS/Fonts/MathJax/Images) from trusted CDNs
        if (isSubResource && matchesDomainSet(rawHost, ALLOWED_STATIC_ASSET_CDNS)) {
            return StudyUrlVerdict.Allowed(trimmed, rawHost)
        }

        // 5. Allow any official university / academic / government domain (.edu, .ac.uk, .ac.in, .edu.au, .gov, etc.)
        if (isAcademicOrUniversityTld(rawHost)) {
            return StudyUrlVerdict.Allowed(trimmed, rawHost)
        }

        // 6. Google / DuckDuckGo: allow Google Scholar, Google Translate, Google Docs/Drive/Classroom,
        //    or SafeSearch web search queries; block Google Games / YouTube / Shopping / Video tabs.
        if (rawHost == "google.com" || rawHost.endsWith(".google.com")) {
            val fullHost = uri.host?.lowercase(Locale.US) ?: rawHost
            val allowedGoogleSubdomains = setOf(
                "scholar.google.com",
                "translate.google.com",
                "docs.google.com",
                "drive.google.com",
                "classroom.google.com",
                "books.google.com",
                "patents.google.com",
                "colab.research.google.com",
                "developers.google.com",
                "firebase.google.com",
                "cloud.google.com",
                "ai.google.dev"
            )
            if (allowedGoogleSubdomains.contains(fullHost)) {
                return StudyUrlVerdict.Allowed(trimmed, fullHost)
            }
            if (fullHost == "google.com" || fullHost == "www.google.com" || fullHost == "m.google.com") {
                val path = uri.path?.lowercase(Locale.US) ?: ""
                val tbm = uri.getQueryParameter("tbm")?.lowercase(Locale.US) ?: ""
                val udm = uri.getQueryParameter("udm")?.lowercase(Locale.US) ?: ""
                // Block Google Video (tbm=vid / udm=7) and Google Shopping (tbm=shop / udm=28)
                if (tbm == "vid" || tbm == "shop" || udm == "7" || udm == "28") {
                    return StudyUrlVerdict.Blocked(
                        originalInput = trimmed,
                        host = fullHost,
                        category = "Video & Shopping Tab Blocked",
                        reason = "Video and Shopping search tabs are blocked in Focus Study Browser."
                    )
                }
                if (path.isEmpty() || path == "/" || path.startsWith("/search") || path.startsWith("/url")) {
                    // Enforce SafeSearch active on Google search URLs
                    val safeParam = uri.getQueryParameter("safe")
                    val enforcedUrl = if (path.startsWith("/search") && safeParam != "active") {
                        uri.buildUpon().appendQueryParameter("safe", "active").build().toString()
                    } else {
                        trimmed
                    }
                    return StudyUrlVerdict.Allowed(enforcedUrl, fullHost)
                }
            }
            if (isSubResource) {
                return StudyUrlVerdict.Allowed(trimmed, fullHost)
            }
        }

        // 7. Check curated Allowed Study Domains & trusted static CDNs
        if (matchesDomainSet(rawHost, ALLOWED_STUDY_DOMAINS) ||
            matchesDomainSet(rawHost, ALLOWED_STATIC_ASSET_CDNS)
        ) {
            return StudyUrlVerdict.Allowed(trimmed, rawHost)
        }

        // 8. Default strict allow-only policy: block any unverified / distracting website
        return StudyUrlVerdict.Blocked(
            originalInput = trimmed,
            host = rawHost,
            category = "Non-Study Website Blocked",
            reason = "Focus Study Browser operates in strict Study-Only mode. \"$rawHost\" is not on the verified study & academic allowlist."
        )
    }

    private fun isAcademicOrUniversityTld(host: String): Boolean {
        return host.endsWith(".edu") ||
            host.contains(".edu.") ||
            host.endsWith(".ac.uk") ||
            host.endsWith(".ac.in") ||
            host.endsWith(".ac.jp") ||
            host.endsWith(".ac.kr") ||
            host.endsWith(".ac.nz") ||
            host.endsWith(".ac.za") ||
            host.endsWith(".edu.au") ||
            host.endsWith(".edu.sg") ||
            host.endsWith(".edu.cn") ||
            host.endsWith(".edu.hk") ||
            host.endsWith(".edu.tw") ||
            host.endsWith(".edu.my") ||
            host.endsWith(".edu.ph") ||
            host.endsWith(".edu.br") ||
            host.endsWith(".edu.mx") ||
            host.endsWith(".edu.co") ||
            host.endsWith(".edu.ar") ||
            host.endsWith(".edu.tr") ||
            host.endsWith(".edu.pl") ||
            host.endsWith(".edu.eg") ||
            host.endsWith(".gov") ||
            host.endsWith(".gov.uk") ||
            host.endsWith(".gov.in")
    }

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.contains(host)) return true
        for (domain in domainSet) {
            if (host == domain || host.endsWith(".$domain")) {
                return true
            }
        }
        return false
    }

    private fun findMatchingKeyword(lowerText: String, keywords: Set<String>): String? {
        for (kw in keywords) {
            val cleanKw = kw.lowercase(Locale.US)
            if (cleanKw.length <= 3) {
                // Match short tokens like "xxx" or "sex" on word/host boundaries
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
