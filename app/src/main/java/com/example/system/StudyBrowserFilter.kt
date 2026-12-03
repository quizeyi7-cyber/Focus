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
 * Hardware-optimized, O(1) DNS-Level Study Web Filter powered exclusively by Google Search (`safe=active`):
 *
 * 1. Hierarchical DNS Suffix & Subdomain Engine:
 *    Walks every domain label from root TLD to deepest subdomain in O(1) HashSet time, blocking
 *    all root domains, wildcard subdomains (`*.youtube.com`, `*.poki.com`, `*.pornhub.com`), and CDN hosts.
 * 2. Anti-Bypass DNS Guard:
 *    Blocks raw IPv4/IPv6 address literals, web proxies (`translate.goog`, `croxyproxy.com`, `proxysite.com`),
 *    cached snapshots (`webcache.googleusercontent.com`, `archive.ph`), and URL shorteners (`bit.ly`, `tinyurl.com`).
 * 3. Only Google Search Allowed:
 *    Blocks all non-Google search engines (`bing.com`, `duckduckgo.com`, `yahoo.com`, `yandex.com`, `baidu.com`, `brave.com`, etc.).
 * 4. Comprehensive Category Blocking:
 *    Blocks all Adult/NSFW/Gambling/Dating, Gaming/Esports, Social Media/Chat, Video/Music/Anime Streaming,
 *    Shopping, Sports/Entertainment, and Distracting Ad/Pop-up networks at both the DNS host and query levels.
 */
object StudyBrowserFilter {

    const val DEFAULT_HOME_URL = "https://www.google.com/?safe=active"

    // 1. DNS Zone: Non-Google Search Engines (Only Google Search is allowed)
    private val DNS_NON_GOOGLE_SEARCH_ENGINES = setOf(
        "bing.com", "yahoo.com", "search.yahoo.com", "duckduckgo.com", "ddg.gg",
        "yandex.com", "yandex.ru", "ya.ru", "baidu.com", "ask.com", "aol.com",
        "ecosia.org", "brave.com", "search.brave.com", "qwant.com", "startpage.com",
        "searx.space", "searxng.org", "you.com", "perplexity.ai", "dogpile.com",
        "swisscows.com", "mojeek.com", "kagi.com", "naver.com", "daum.net",
        "sogou.com", "so.com", "seznam.cz", "rambler.ru", "mail.ru",
        "metacrawler.com", "webcrawler.com", "lycos.com", "excite.com", "yep.com"
    )

    // 2. DNS Zone: Web Proxies, Translators, Archive Caches & URL Shorteners (Anti-DNS-Bypass)
    private val DNS_PROXY_AND_BYPASS_DOMAINS = setOf(
        "translate.goog", "translate.googleusercontent.com", "webcache.googleusercontent.com",
        "croxyproxy.com", "croxyproxy.rocks", "croxy.network", "proxysite.com",
        "hide.me", "hidemyass.com", "kproxy.com", "blockaway.net", "plainproxies.com",
        "4everproxy.com", "vpnbook.com", "filterbypass.me", "proxium.com",
        "whoer.net", "hidester.com", "megaproxy.com", "zend2.com", "rammerhead.org",
        "holyubofficial.net", "ultraviolet.network", "nebula.services", "interstellar.network",
        "shuttleproxy.com", "dogeub.com", " Kazwire.com", "kazwire.com", "metallic.eu.org",
        "12ft.io", "archive.ph", "archive.is", "archive.today", "archive.md", "archive.vn",
        "bit.ly", "tinyurl.com", "t.co", "cutt.ly", "rb.gy", "shorturl.at",
        "is.gd", "v.gd", "ow.ly", "tiny.cc", "buff.ly", "rebrand.ly", "bl.ink", "lnkd.in"
    )

    // 3. DNS Zone: Adult, Pornography, NSFW, Cam, Dating & Gambling Domains + TLDs
    private val ADULT_AND_GAMBLING_TLDS = setOf(
        ".xxx", ".porn", ".sex", ".adult", ".cam", ".casino", ".bet", ".poker", ".dating", ".tube", ".webcam"
    )

    private val DNS_ADULT_AND_GAMBLING_DOMAINS = setOf(
        "pornhub.com", "phncdn.com", "xvideos.com", "xnxx.com", "xhamster.com", "xhcdn.com",
        "redtube.com", "youporn.com", "tube8.com", "spankbang.com", "eporner.com", "hqporner.com",
        "brazzers.com", "realitykings.com", "naughtyamerica.com", "bangbros.com", "vixen.com",
        "tushy.com", "blacked.com", "deeper.com", "teamSkeet.com", "teamskeet.com",
        "onlyfans.com", "fansly.com", "manyvids.com", "loyalfans.com", "patreon.com/adult",
        "chaturbate.com", "stripchat.com", "livejasmin.com", "cam4.com", "bongacams.com",
        "camsoda.com", "myfreecams.com", "flirt4free.com", "imlive.com", "jerkmate.com",
        "hentaihaven.xxx", "nhentai.net", "hanime.tv", "rule34.xxx", "rule34.paheal.net",
        "e621.net", "gelbooru.com", "danbooru.donmai.us", "fakku.net", "hitomi.la",
        "tsumino.com", "pururin.to", "hentai2read.com", "simply-hentai.com",
        "erome.com", "motherless.com", "beeg.com", "txxx.com", "tnaflix.com", "fuq.com",
        "thumbzilla.com", "daftsex.com", "javhd.com", "javmost.com", "javguru.com",
        "missav.com", "supjav.com", "literotica.com", "asstr.org", "sexstories.com",
        "fetlife.com", "adultfriendfinder.com", "ashleymadison.com", "seeking.com",
        "tinder.com", "gotinder.com", "bumble.com", "hinge.co", "badoo.com", "grindr.com",
        "okcupid.com", "pof.com", "plentyoffish.com", "match.com", "eharmony.com", "zoosk.com",
        "bet365.com", "1xbet.com", "betway.com", "draftkings.com", "fanduel.com",
        "pokerstars.com", "stake.com", "roobet.com", "bovada.lv", "betfair.com",
        "888casino.com", "williamhill.com", "ladbrokes.com", "bwin.com", "unibet.com",
        "betmgm.com", "caesars.com", "wynnbet.com", "pointsbet.com", "betrivers.com",
        "polybet.com", "polymarket.com", "kalshi.com", "playboy.com", "penthouse.com",
        "dream11.com", "mpl.live", "my11circle.com", "winzo.games", "rummycircle.com",
        "jungleerummy.com", "adda52.com", "parimatch.com", "melbet.com", "22bet.com",
        "mostbet.com", "4rabet.com", "dafabet.com", "betano.com", "sportybet.com"
    )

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
        "roobet", "bovada", "betfair", "888casino", "stripclub", "playboy", "penthouse",
        "dream11", "rummycircle", "parimatch", "dafabet"
    )

    // 4. DNS Zone: Gaming, Game Portals, Cloud Gaming, Unblocked Games & Esports Domains + Keywords
    private val DNS_GAMING_DOMAINS = setOf(
        "roblox.com", "rbxcdn.com", "poki.com", "poki-gdn.com", "crazygames.com",
        "coolmathgames.com", "miniclip.com", "y8.com", "friv.com", "kongregate.com",
        "armorgames.com", "newgrounds.com", "addictinggames.com", "agame.com", "kizi.com",
        "lagged.com", "gamedistribution.com", "gamepix.com", "silvergames.com", "kbhgames.com",
        "twoplayergames.org", "playhop.com", "itch.io", "gamejolt.com", "gameflare.com",
        "iogames.space", "unblockedgames66ez.com", "unblockedgames76.com", "unblockedgameswtf.com",
        "classroom6x.gitlab.io", "tyronesunblockedgames.com", "hoodamath.com", "abcya.com",
        "funbrain.com", "pbskids.org/games", "arkadium.com", "msn.com/en-us/play",
        "steampowered.com", "steamcommunity.com", "steamstatic.com", "steamdb.info",
        "epicgames.com", "unrealengine.com", "gog.com", "humblebundle.com", "greenmangaming.com",
        "battle.net", "blizzard.com", "riotgames.com", "leagueoflegends.com", "valorant.com",
        "fortnite.com", "minecraft.net", "mojang.com", "curseforge.com", "modrinth.com",
        "aternos.org", "aternos.me", "minehut.com", "hypixel.net", "planetminecraft.com",
        "ea.com", "origin.com", "ubisoft.com", "rockstargames.com", "bethesda.net",
        "playstation.com", "xbox.com", "nintendo.com", "hoyoverse.com", "genshinimpact.com",
        "mihoyo.com", "pubg.com", "krafton.com", "garena.com", "callofduty.com",
        "activision.com", "dota2.com", "counter-strike.net", "supercell.com", "zynga.com",
        "king.com", "agar.io", "slither.io", "krunker.io", "shellshock.io", "diep.io",
        "paper-io.com", "1v1.lol", "ev.io", "voxiom.io", "territorial.io", "zombsroyale.io",
        "moomoo.io", "surviv.io", "deeeep.io", "mope.io", "wings.io", "hole-io.com",
        "skribbl.io", "garticphone.com", "gartic.io", "wordle.at", "neal.fun",
        "now.gg", "geforcenow.com", "boosteroid.com", "shadow.tech",
        "ign.com", "gamespot.com", "kotaku.com", "polygon.com", "pcgamer.com",
        "eurogamer.net", "rockpapershotgun.com", "destructoid.com", "gamefaqs.gamespot.com",
        "GamesRadar.com", "gamesradar.com", "dexerto.com", "thegamer.com", "gamerant.com",
        "nexusmods.com", "speedrun.com", "hltv.org", "liquipedia.net", "op.gg", "u.gg",
        "mobalytics.gg", "tracker.gg", "dotabuff.com", "futbin.com", "chess.com", "lichess.org"
    )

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

    // 5. DNS Zone: Social Media, Video/Music/Anime Streaming, Chat, Memes, Sports, Shopping & Ad Networks
    private val DNS_SOCIAL_AND_ENTERTAINMENT_DOMAINS = setOf(
        // Video & Short-Video Platforms + CDNs
        "youtube.com", "youtu.be", "youtube-nocookie.com", "ytimg.com", "googlevideo.com",
        "tiktok.com", "tiktokv.com", "tiktokcdn.com", "musical.ly", "byteoversea.com",
        "instagram.com", "cdninstagram.com", "ig.me",
        "facebook.com", "fb.com", "fb.watch", "fbcdn.net", "messenger.com", "fbsbx.com",
        "twitter.com", "x.com", "twimg.com", "threads.net",
        "snapchat.com", "sc-cdn.net", "pinterest.com", "pinimg.com", "pin.it",
        "reddit.com", "old.reddit.com", "redd.it", "redditmedia.com", "redditstatic.com",
        "tumblr.com", "quora.com", "4chan.org", "4channel.org", "8kun.top", "kiwiFarms.net", "kiwifarms.net",
        "discord.com", "discord.gg", "discordapp.com", "discordapp.net", "discord.media",
        "twitch.tv", "ttvnw.net", "jtvnw.net", "kick.com", "trovo.live", "dlive.tv",
        "linkedin.com", "licdn.com", "bereal.com", "lemon8-app.com", "likee.video",
        "mojapp.in", "sharechat.com", "joshapp.in", "chingari.io", "triller.co",
        // Movies, TV & Anime Streaming + Torrents
        "netflix.com", "nflxvideo.net", "nflxext.com", "primevideo.com", "disneyplus.com",
        "hotstar.com", "jiocinema.com", "sonyliv.com", "zee5.com", "voot.com", "mxplayer.in",
        "hulu.com", "hbomax.com", "max.com", "peacocktv.com", "paramountplus.com",
        "tv.apple.com", "crunchyroll.com", "funimation.com", "hidive.com",
        "plex.tv", "pluto.tv", "tubitv.com", "roku.com", "crackle.com",
        "9anime.to", "hianime.to", "aniwave.to", "zoro.to", "gogoanime.hu", "gogoanime3.co",
        "animepahe.ru", "nyaa.si", "kissasian.lu", "dramacool.pa", "anix.to", "aniwatch.to",
        "fmovies.to", "123movies.com", "soap2day.to", "putlocker.pe", "hurawatch.cc",
        "sflix.to", "myflixer.to", "lookmovie2.to", "yts.mx", "thepiratebay.org",
        "1337x.to", "rarbg.to", "torrentgalaxy.to", "vegamovies.to", "bolly4u.org",
        "mangadex.org", "mangakakalot.com", "manganato.com", "webtoons.com", "tapas.io",
        "asuratoon.com", "flamescans.org", "reaperscans.com", "myanimelist.net", "anilist.co",
        "vimeo.com", "dailymotion.com", "bilibili.com", "bilibili.tv", "rumble.com", "odysee.com",
        "bitchute.com", "metacafe.com", "veoh.com", "nicovideo.jp",
        // Music & Audio Streaming
        "spotify.com", "open.spotify.com", "scdn.co", "soundcloud.com", "sndcdn.com",
        "pandora.com", "deezer.com", "music.apple.com", "music.youtube.com", "tidal.com",
        "gaana.com", "jiosaavn.com", "wynk.in", "hungama.com", "last.fm", "genius.com",
        "audiomack.com", "bandcamp.com", "iheart.com", "tunein.com", "shazam.com",
        // Memes, Gossip & Pop Culture
        "9gag.com", "imgur.com", "giphy.com", "tenor.com", "knowyourmeme.com",
        "ifunny.co", "memedroid.com", "cheezburger.com", "thechive.com",
        "buzzfeed.com", "boredpanda.com", "theonion.com", "tmz.com", "perezhilton.com",
        "eonline.com", "people.com", "usmagazine.com", "cosmopolitan.com", "gq.com",
        "vogue.com", "vanityfair.com", "rollingstone.com", "pitchfork.com", "billboard.com",
        "variety.com", "hollywoodreporter.com", "deadline.com", "screenrant.com", "cbr.com",
        "collider.com", "mashable.com", "upworthy.com", "ladbible.com", "unilad.com",
        "pinkvilla.com", "bollywoodhungama.com", "filmfare.com", "justjared.com",
        "imdb.com", "rottentomatoes.com", "metacritic.com", "letterboxd.com", "boxofficemojo.com",
        "fandom.com", "tvtropes.org", "wattpad.com", "archiveofourown.org", "fanfiction.net",
        // Sports & Live Scores
        "espn.com", "espncricinfo.com", "cricbuzz.com", "bleacherreport.com", "goal.com",
        "skysports.com", "cbssports.com", "nbcsports.com", "nba.com", "nfl.com",
        "mlb.com", "nhl.com", "fifa.com", "uefa.com", "iplt20.com", "flashscore.com",
        "sofascore.com", "livescore.com", "onefootball.com", "transfermarkt.com",
        "sportskeeda.com", "theathletic.com", "motorsport.com", "formula1.com", "ufc.com",
        "wwe.com", "tennis.com", "pgatour.com",
        // E-Commerce & Shopping
        "amazon.com", "amazon.in", "amazon.co.uk", "amazon.de", "amazon.ca", "amzn.to",
        "ebay.com", "aliexpress.com", "alibaba.com", "temu.com", "shein.com",
        "flipkart.com", "myntra.com", "ajio.com", "meesho.com", "nykaa.com",
        "snapdeal.com", "tatacliq.com", "jiomart.com", "bigbasket.com", "blinkit.com",
        "zepto.com", "swiggy.com", "zomato.com", "ubereats.com", "doordash.com",
        "walmart.com", "target.com", "bestbuy.com", "etsy.com", "wish.com",
        "lazada.com", "shopee.com", "mercadolibre.com", "craigslist.org", "ikea.com",
        "wayfair.com", "newegg.com", "stockx.com", "goat.com", "depop.com", "poshmark.com",
        // Instant Messaging & Social Chat
        "whatsapp.com", "web.whatsapp.com", "telegram.org", "web.telegram.org", "t.me",
        "signal.org", "wechat.com", "line.me", "viber.com", "kik.com", "omegle.com",
        "monkey.app", "chatroulette.com", "emeraldchat.com", "mastodon.social", "bsky.app",
        "vk.com", "ok.ru", "weibo.com", "douyin.com", "xiaohongshu.com", "kakaocorp.com",
        "zalo.me", " guilded.gg", "guilded.gg", "groupme.com", "clubhouse.com",
        // Distracting Ad / Pop-up DNS Networks
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adnxs.com", "taboola.com", "outbrain.com", "popads.net", "popcash.net",
        "propellerads.com", "exoclick.com", "juicyads.com", "trafficjunky.com"
    )

    // Blocked search phrases in Google Search queries & omnibox inputs
    private val DISTRACTING_SEARCH_KEYWORDS = setOf(
        "tiktok", "instagram", "facebook", "snapchat", "pinterest", "reddit",
        "discord", "twitch", "twitter", "threads.net", "whatsapp web", "telegram web",
        "netflix", "primevideo", "disneyplus", "hotstar", "jiocinema", "crunchyroll",
        "watch movies", "free movies", "full movie", "movie download", "anime stream",
        "watch anime", "read manga", "webtoons", "wattpad", "fanfiction",
        "unblocked games", "free online games", "play games", "io games",
        "roblox", "fortnite", "valorant", "minecraft download", "poki games",
        "spotify web", "soundcloud", "9gag", "buzzfeed", "tmz", "celebrity gossip",
        "live cricket score", "cricbuzz", "ipl live", "football live stream",
        "amazon shopping", "flipkart", "myntra", "temu", "shein",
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
     * Evaluates a user-entered URL or search query in the Chrome-style omnibox.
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
                host = extractHostFast(trimmed).ifBlank { "DNS Filter" },
                category = "Adult Content Blocked",
                reason = "DNS Filter blocked adult, NSFW, dating, or gambling content ($matchedAdult)."
            )
        }

        // 2. Immediate check for Gaming keywords in any input or query
        val matchedGaming = findMatchingKeyword(lowerInput, GAMING_KEYWORDS)
        if (matchedGaming != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = extractHostFast(trimmed).ifBlank { "DNS Filter" },
                category = "Gaming Blocked",
                reason = "DNS Filter blocked gaming sites and game searches ($matchedGaming) during Focus Mode."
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
     * Evaluates a target URL at the DNS hostname & HTTP request layer (`shouldInterceptRequest`,
     * `shouldOverrideUrlLoading`, and `onPageStarted`).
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

        val fullHost = uri.host?.lowercase(Locale.US)?.trimEnd('.') ?: ""
        val rawHost = fullHost.removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
        if (rawHost.isBlank()) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = "Unknown Host",
                category = "Invalid Website",
                reason = "Unable to verify website DNS hostname."
            )
        }

        // DNS Rule 0: Block raw IPv4 and IPv6 literal addresses so DNS domain filtering cannot be bypassed
        if (isIpAddressLiteral(rawHost)) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Direct IP Address Blocked",
                reason = "DNS Filter blocks direct IP connections ($rawHost) to prevent domain filter bypass."
            )
        }

        // DNS Rule 1: Fast hierarchical DNS suffix check across all blocked DNS zones
        val dnsVerdict = evaluateDnsHostname(rawHost, trimmed)
        if (dnsVerdict != null) {
            return dnsVerdict
        }

        // For sub-resources (CSS, JS, images, fonts, XHR, iframes), also check keyword matches on the host
        if (isSubResource) {
            if (findMatchingKeyword(rawHost, ADULT_AND_GAMBLING_KEYWORDS) != null ||
                findMatchingKeyword(rawHost, GAMING_KEYWORDS) != null
            ) {
                return StudyUrlVerdict.Blocked(
                    originalInput = trimmed,
                    host = rawHost,
                    category = "DNS Blocked Resource",
                    reason = "DNS Filter blocked distracting or restricted embedded resource ($rawHost)."
                )
            }
            return StudyUrlVerdict.Allowed(trimmed, rawHost)
        }

        // 2. Handle Google Search & Google redirect links (e.g. https://www.google.com/url?q=...)
        if (isGoogleHost(rawHost)) {
            val path = uri.path?.lowercase(Locale.US) ?: ""

            // Block Google cache / translate proxy paths
            if (path.startsWith("/translate") || path.contains("webcache")) {
                val targetParam = uri.getQueryParameter("u") ?: uri.getQueryParameter("q")
                if (!targetParam.isNullOrBlank()) {
                    return evaluateNavigationUrl(targetParam, isSubResource = false)
                }
            }

            // Unwrap Google redirect URLs (/url?q=..., /url?url=..., /imgres?imgurl=...) so we inspect the true destination DNS host!
            if (path == "/url" || path.startsWith("/url/") || path.startsWith("/imgres") || path.startsWith("/aclk")) {
                val targetParam = uri.getQueryParameter("q")
                    ?: uri.getQueryParameter("url")
                    ?: uri.getQueryParameter("adurl")
                    ?: uri.getQueryParameter("imgrefurl")
                    ?: uri.getQueryParameter("imgurl")
                    ?: uri.getQueryParameter("dest")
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

        // 3. Block Adult / NSFW / Gambling keywords in host or path
        val adultMatch = findMatchingKeyword(hostAndPathLower, ADULT_AND_GAMBLING_KEYWORDS)
        if (adultMatch != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Adult Site Blocked (DNS Shield)",
                reason = "DNS Filter blocked adult, NSFW, dating, or gambling content ($rawHost)."
            )
        }

        // 4. Block Gaming keywords in host or path
        val gamingMatch = findMatchingKeyword(hostAndPathLower, GAMING_KEYWORDS)
        if (gamingMatch != null) {
            return StudyUrlVerdict.Blocked(
                originalInput = trimmed,
                host = rawHost,
                category = "Gaming Site Blocked (DNS Shield)",
                reason = "DNS Filter blocked gaming website or online game ($rawHost) during Focus Mode."
            )
        }

        // 5. Passed all DNS & content filters -> Allowed HTTPS study page
        return StudyUrlVerdict.Allowed(httpsUrl, rawHost)
    }

    /**
     * Hierarchical O(1) DNS hostname evaluator:
     * Walks every domain suffix of [rawHost] (e.g., `a.b.youtube.com` -> `a.b.youtube.com`, `b.youtube.com`, `youtube.com`)
     * against our pre-indexed DNS block sets.
     */
    private fun evaluateDnsHostname(rawHost: String, originalUrl: String): StudyUrlVerdict.Blocked? {
        if (ADULT_AND_GAMBLING_TLDS.any { rawHost.endsWith(it) }) {
            return StudyUrlVerdict.Blocked(
                originalInput = originalUrl,
                host = rawHost,
                category = "Adult Domain Blocked (DNS Shield)",
                reason = "DNS Filter blocked restricted top-level domain ($rawHost)."
            )
        }

        var cursor = rawHost
        while (cursor.isNotEmpty()) {
            if (DNS_ADULT_AND_GAMBLING_DOMAINS.contains(cursor)) {
                return StudyUrlVerdict.Blocked(
                    originalInput = originalUrl,
                    host = rawHost,
                    category = "Adult Site Blocked (DNS Shield)",
                    reason = "DNS Filter blocked adult, dating, or gambling domain ($rawHost)."
                )
            }
            if (DNS_GAMING_DOMAINS.contains(cursor)) {
                return StudyUrlVerdict.Blocked(
                    originalInput = originalUrl,
                    host = rawHost,
                    category = "Gaming Site Blocked (DNS Shield)",
                    reason = "DNS Filter blocked gaming domain ($rawHost) during Focus Mode."
                )
            }
            if (DNS_SOCIAL_AND_ENTERTAINMENT_DOMAINS.contains(cursor)) {
                return StudyUrlVerdict.Blocked(
                    originalInput = originalUrl,
                    host = rawHost,
                    category = "Distracting Site Blocked (DNS Shield)",
                    reason = "DNS Filter blocked social media, streaming, or shopping domain ($rawHost)."
                )
            }
            if (DNS_NON_GOOGLE_SEARCH_ENGINES.contains(cursor)) {
                return StudyUrlVerdict.Blocked(
                    originalInput = originalUrl,
                    host = rawHost,
                    category = "Only Google Search Allowed",
                    reason = "DNS Filter blocked $rawHost. Only Google SafeSearch is enabled in Focus Mode."
                )
            }
            if (DNS_PROXY_AND_BYPASS_DOMAINS.contains(cursor)) {
                return StudyUrlVerdict.Blocked(
                    originalInput = originalUrl,
                    host = rawHost,
                    category = "Proxy & Bypass Blocked (DNS Shield)",
                    reason = "DNS Filter blocked web proxy, cache, or shortener ($rawHost)."
                )
            }

            val dotIndex = cursor.indexOf('.')
            if (dotIndex < 0) break
            cursor = cursor.substring(dotIndex + 1)
        }
        return null
    }

    private fun isIpAddressLiteral(host: String): Boolean {
        if (host.startsWith("[") || host.contains(":")) return true
        // Fast IPv4 check: all characters are digits or dots and ends with a digit
        var hasDigit = false
        var dotCount = 0
        for (ch in host) {
            when {
                ch in '0'..'9' -> hasDigit = true
                ch == '.' -> dotCount++
                else -> return false
            }
        }
        return hasDigit && dotCount == 3
    }

    /**
     * Fast DNS-level check for WebView subresource requests (iframes, scripts, XHR, media).
     * Returns true ONLY if the URL's DNS hostname and path pass the study filter.
     */
    fun shouldAllowSubresourceRequest(url: String): Boolean {
        return evaluateNavigationUrl(url) is StudyUrlVerdict.Allowed
    }

    /**
     * Validates whether a file download URL is permitted under the Focus DNS & Content Shield.
     * Allows downloading any study resource (PDFs, lecture slides, documents, datasets, images, archives)
     * from non-blocked domains while blocking downloads from adult, gaming, social, or proxy sites.
     */
    fun isSafeDownloadUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("blob:", ignoreCase = true) || trimmed.startsWith("data:", ignoreCase = true)) {
            return true
        }
        return evaluateNavigationUrl(trimmed, isSubResource = true) is StudyUrlVerdict.Allowed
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
            if (host == "docs.google.com" && (uri.path?.startsWith("/gview") == true)) {
                val embeddedTarget = uri.getQueryParameter("url")
                if (!embeddedTarget.isNullOrBlank()) {
                    return embeddedTarget
                }
            }
            if (isGoogleHost(host)) {
                val q = uri.getQueryParameter("q")
                if (!q.isNullOrBlank()) {
                    q
                } else if (host == "google.com" || host.startsWith("google.co.") || host.startsWith("google.com.")) {
                    val path = uri.path ?: ""
                    if (path.isEmpty() || path == "/" || path == "/webhp") "" else trimmed
                } else {
                    trimmed
                }
            } else {
                trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    private fun isGoogleHost(rawHost: String): Boolean {
        if (rawHost == "translate.goog" || rawHost.endsWith(".translate.goog") ||
            rawHost == "translate.googleusercontent.com" ||
            rawHost == "webcache.googleusercontent.com"
        ) {
            return false
        }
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
