package com.greenaltambe.vela.core.settings

/** The headers of the settings home. */
enum class SettingsGroup(val title: String) {
    MAKE_IT_YOURS("Make it yours"), WATCHING("Watching"), YOUR_FEED("Your feed"), ACCOUNT_AND_SAFETY("Account and safety"), OFFLINE("Offline"), MAINTENANCE("Maintenance"),
}

/** Where a page row goes when it is not a list of settings: another screen of the app. */
enum class SettingsLink { NONE, CUSTOMIZE, ACCOUNTS, DOWNLOAD_RULES, BLOCKLIST, BACKUP, SYNC, HEALTH, WATCH_STATS }

/**
 * One row of the settings home. A page shows the settings it [owns]; a row with a [link] opens another screen instead (and may own
 * settings too, shown on top of the page it leads to). [tile] is the icon tile's colour slot, drawn from the Look's tokens by the UI.
 */
class SettingsPage(
    val id: String, val title: String, val group: SettingsGroup, val tile: Int, val link: SettingsLink = SettingsLink.NONE,
    /** The words of the row that opens [link] on the page; null: "Manage" and the page's title. */
    val linkLabel: String? = null,
    /** Settings that belong to another page and are shown here as well (the same setting, one value): the wellbeing page gathers them. */
    val alsoShows: (Setting<*>) -> Boolean = { false },
    val owns: (Setting<*>) -> Boolean = { false },
)

object SettingsPages {
    private fun keys(vararg k: String): (Setting<*>) -> Boolean = { it.key in k }
    private fun prefix(vararg p: String): (Setting<*>) -> Boolean = { s -> p.any { s.key.startsWith(it) } }

    private val safetyKeys = setOf("playback.accountFallbackMode", "playback.allowAgeRestricted", "playback.allowControversial")
    private val storageKeys = setOf("downloads.folder", "downloads.storageCapGb", "downloads.deleteAfterWatch")

    /** What the wellbeing page shows besides its own switches (W1 in docs/GUIDE.md); each stays on its own page too. */
    private val wellbeingAlso = listOf(
        "playback.autoplayNext", "playback.breakReminder", "feed.shortsMode", "feed.shortsDailyLimit", "look.nav.phoneLayout", "look.nav.desktopLayout", "modules.dearrow.enabled",
    )

    val all: List<SettingsPage> = listOf(
        SettingsPage("customize", "Customize Vela", SettingsGroup.MAKE_IT_YOURS, 0, SettingsLink.CUSTOMIZE) { LookKeys.isLookKey(it.key) || it.key == "device.miniPlayerStyle" },
        SettingsPage("playback", "Playback & quality", SettingsGroup.WATCHING, 1) { it.key.startsWith("playback.") && it.key !in safetyKeys },
        SettingsPage("extras", "SponsorBlock & extras", SettingsGroup.WATCHING, 2, owns = prefix("sponsorblock.", "ryd.", "dearrow.", "modules.")),
        SettingsPage("wellbeing", "Digital wellbeing", SettingsGroup.WATCHING, 19, SettingsLink.WATCH_STATS, owns = prefix("wellbeing."), alsoShows = keys(*wellbeingAlso.toTypedArray()), linkLabel = "Watch statistics"),
        SettingsPage("home", "Home", SettingsGroup.YOUR_FEED, 3, owns = keys("home.youtubeChips", "home.youtubeGroups", "content.region")),
        SettingsPage("feed", "Subscriptions & feed filters", SettingsGroup.YOUR_FEED, 4, owns = prefix("feed.hide", "feed.watched", "feed.min", "feed.block", "feed.allow", "feed.keywords")),
        SettingsPage("playlists", "Playlists & YouTube", SettingsGroup.YOUR_FEED, 18, owns = prefix("library.")),
        SettingsPage("blocklist", "Blocked channels & words", SettingsGroup.YOUR_FEED, 16, SettingsLink.BLOCKLIST),
        SettingsPage("notifications", "Notifications", SettingsGroup.YOUR_FEED, 15, owns = prefix("notify.")),
        SettingsPage("shorts", "Shorts", SettingsGroup.YOUR_FEED, 5, owns = keys("feed.shortsMode", "feed.shortsDailyLimit")),
        SettingsPage("accounts", "Accounts", SettingsGroup.ACCOUNT_AND_SAFETY, 6, SettingsLink.ACCOUNTS),
        SettingsPage("safety", "Account safety", SettingsGroup.ACCOUNT_AND_SAFETY, 7) { (it.key.startsWith("account.") && it.key != "account.reportActivity") || it.key in safetyKeys },
        SettingsPage("privacy", "Privacy", SettingsGroup.ACCOUNT_AND_SAFETY, 8, owns = keys("account.reportActivity", "history.accountSync")),
        SettingsPage("downloads", "Downloads", SettingsGroup.OFFLINE, 9) { it.key.startsWith("downloads.") && it.key !in storageKeys && !it.key.startsWith("downloads.auto.") },
        SettingsPage("auto", "Automatic downloads", SettingsGroup.OFFLINE, 10, SettingsLink.DOWNLOAD_RULES, owns = prefix("downloads.auto.")),
        SettingsPage("storage", "Storage", SettingsGroup.OFFLINE, 11, owns = { it.key in storageKeys }),
        SettingsPage("sync", "Sync between devices", SettingsGroup.MAINTENANCE, 17, SettingsLink.SYNC),
        SettingsPage("backup", "Backup & restore", SettingsGroup.MAINTENANCE, 12, SettingsLink.BACKUP),
        SettingsPage("updates", "Updates", SettingsGroup.MAINTENANCE, 13, owns = prefix("updates.", "ytdlp.", "remoteConfig.")),
        SettingsPage("health", "Health & diagnostics", SettingsGroup.MAINTENANCE, 14, SettingsLink.HEALTH, owns = prefix("debug.")),
    )

    fun byId(id: String): SettingsPage? = all.firstOrNull { it.id == id }

    /** The settings a page owns, in registry order. Each setting belongs to the FIRST page that owns it. */
    fun settingsOf(page: SettingsPage, registry: List<Setting<*>> = Settings.all): List<Setting<*>> =
        registry.filter { s -> all.firstOrNull { it.owns(s) } === page }

    /** What a page shows: what it owns and what it also shows from other pages, in registry order. */
    fun shownOn(page: SettingsPage, registry: List<Setting<*>> = Settings.all): List<Setting<*>> =
        registry.filter { s -> all.firstOrNull { it.owns(s) } === page || page.alsoShows(s) }

    /** One titled block of a page: related settings together, so a long page reads as a few small cards instead of one list. */
    class Section(val title: String, val settings: List<Setting<*>>)

    /** The title of the block [s] sits in on [page]; blank for a page that is one block. */
    fun sectionOf(page: SettingsPage, s: Setting<*>): String = when (page.id) {
        "extras" -> when {
            s.key.startsWith("sponsorblock.") -> "SponsorBlock"
            s.key.startsWith("ryd.") -> "Return YouTube Dislike"
            s.key.startsWith("dearrow.") -> "DeArrow"
            else -> "Modules"
        }
        "playback" -> when (s.key) {
            "playback.speed", "playback.autoplayNext", "playback.seekSeconds", "playback.holdSpeed", "playback.swipeBrightness", "playback.swipeVolume" -> "Playing"
            "playback.maxQualityWifi", "playback.maxQualityCellular", "playback.preferredCodec", "playback.audioOnly" -> "Quality and data"
            else -> "Reliability"
        }
        "downloads" -> when (s.key) {
            "downloads.defaultQuality", "downloads.audioOnlyDefault", "downloads.preferAvc", "downloads.keepOriginalAudio" -> "What to download"
            "downloads.wifiOnly", "downloads.concurrent" -> "Network and queue"
            else -> "Saved with a download"
        }
        "safety" -> when {
            s.key.startsWith("account.budget.") -> "Request limits"
            s.key.startsWith("playback.allow") -> "Content"
            else -> "When the account is used"
        }
        "feed" -> if (s.key.startsWith("feed.hide") || s.key.startsWith("feed.watched") || s.key.startsWith("feed.min")) "Hide videos" else "Keyword rules"
        "updates" -> if (s.key.startsWith("updates.")) "Vela" else if (s.key.startsWith("ytdlp.")) "yt-dlp" else "Remote settings"
        "wellbeing" -> when {
            s.key in setOf("wellbeing.hideRelated", "wellbeing.hideComments", "wellbeing.calmHome", "modules.dearrow.enabled") -> "Less pull"
            s.key in setOf("wellbeing.stopAfter", "playback.autoplayNext", "playback.breakReminder", "wellbeing.breakStrictness") -> "Stopping points"
            s.key.startsWith("wellbeing.focus") -> "Focus mode"
            s.key.startsWith("wellbeing.bedtime") -> "Bedtime"
            s.key in setOf("feed.shortsMode", "feed.shortsDailyLimit", "wellbeing.shortsStrictness") -> "Shorts"
            else -> "Feeds"
        }
        else -> ""
    }

    /** [shownOn] split into the page's blocks, in the order of [sectionOrder] (else as they first appear). */
    fun sectionsOf(page: SettingsPage, registry: List<Setting<*>> = Settings.all): List<Section> =
        shownOn(page, registry).groupBy { sectionOf(page, it) }
            .map { (t, list) -> Section(t, settingOrder[page.id]?.let { o -> list.sortedBy { s -> o.indexOf(s.key).takeIf { it >= 0 } ?: Int.MAX_VALUE } } ?: list) }
            .sortedBy { sec -> sectionOrder[page.id]?.indexOf(sec.title)?.takeIf { it >= 0 } ?: Int.MAX_VALUE }

    /** Pages whose blocks read better in a set order than in the registry's. */
    private val sectionOrder = mapOf("wellbeing" to listOf("Stopping points", "Less pull", "Focus mode", "Bedtime", "Feeds", "Shorts"))

    /** Within a block: each strictness right under the limit it is for. Settings not listed follow, in the registry's order. */
    private val settingOrder = mapOf("wellbeing" to listOf(
        "wellbeing.stopAfter", "playback.autoplayNext", "playback.breakReminder", "wellbeing.breakStrictness",
        "feed.shortsMode", "feed.shortsDailyLimit", "wellbeing.shortsStrictness",
    ))

    /** The page that shows [setting], or null if none does (a test makes sure that never happens). */
    fun pageOf(setting: Setting<*>): SettingsPage? = all.firstOrNull { it.owns(setting) }

    /** Settings the pages do not show, for the "none is orphaned" test. Appearance settings are shown by the Customize pages instead. */
    fun orphans(registry: List<Setting<*>> = Settings.all): List<String> = registry.filter { pageOf(it) == null }.map { it.key }
}

/**
 * The one-line live summary under a page title, generated from the current values (never hand-written strings that go stale):
 * "720p on Wi-Fi · 1.25x", "Floating bar · 4 tabs", "Hide watched · min 5 min".
 */
object SettingsSummaries {
    private fun <T> SettingsResolver.v(s: Setting<T>) = resolve(s)
    private fun SettingsResolver.label(s: Setting<*>): String = rawValue(s).let { raw -> s.choices.firstOrNull { it.raw == raw }?.label ?: raw }
    private fun onOff(b: Boolean) = if (b) "on" else "off"
    private fun num(f: Float) = if (f == f.toLong().toFloat()) f.toLong().toString() else f.toString()

    /** [platform] leaves out what that app does not show; null counts everything. */
    fun of(page: SettingsPage, s: SettingsResolver, platform: SettingPlatform? = null): String = when (page.id) {
        "customize" -> "${s.label(LookSettings.theme)} · ${s.label(LookSettings.iconTheme)} icons · ${s.label(LookSettings.progressStyle)} progress bar"
        "playback" -> "${s.label(Settings.maxQualityUnmetered)} on Wi-Fi · ${num(s.v(Settings.defaultPlaybackSpeed))}x${if (s.v(Settings.audioOnly)) " · audio only" else ""}"
        "extras" -> "SponsorBlock ${onOff(s.v(Settings.sponsorBlockEnabled))} · RYD ${onOff(s.v(Settings.returnYouTubeDislikeEnabled))} · DeArrow ${onOff(s.v(Settings.deArrowEnabled))}"
        "home" -> "YouTube chips ${onOff(s.v(Settings.homeYoutubeChips))} · groups ${onOff(s.v(Settings.homeYoutubeGroups))} · ${s.label(Settings.contentRegion)}"
        "feed" -> buildList {
            add(if (s.v(Settings.hideWatched)) "hide watched" else "show watched")
            if (s.v(Settings.hideMembersOnly)) add("hide members-only")
            s.v(Settings.minLengthSeconds).takeIf { it > 0 }?.let { add("min ${(it / 60).toInt().coerceAtLeast(1)} min") }
            if (s.v(Settings.blockKeywords).isNotBlank() || s.v(Settings.allowKeywords).isNotBlank()) add("keyword rules")
        }.joinToString(" · ")
        "notifications" -> if (platform == SettingPlatform.DESKTOP) "Download results ${onOff(s.v(Settings.notifyDownloads))}" else "Background checks ${onOff(s.v(Settings.notifyBackground))} · system alerts ${onOff(s.v(Settings.notifySystem))}"
        "shorts" -> s.label(Settings.shortsMode)
        "wellbeing" -> buildList {
            s.v(Settings.stopAfter).takeIf { it != StopAfter.OFF }?.let { add("stop ${it.label.lowercase()}") }
            if (s.v(Settings.hideRelated)) add("no related")
            if (s.v(Settings.hideComments)) add("no comments")
            if (s.v(Settings.calmHome)) add("calm Home")
            s.v(Settings.focusMode).takeIf { it != FocusMode.OFF }?.let { add(if (it == FocusMode.ON) "focus on" else "focus ${s.v(Settings.focusFrom).label} to ${s.v(Settings.focusUntil).label}") }
            if (s.v(Settings.bedtime)) add("bedtime ${s.v(Settings.bedtimeFrom).label}")
            s.v(Settings.breakReminder).takeIf { it != BreakReminder.OFF }?.let { add("break every ${it.label}") }
            add("autoplay ${onOff(s.v(Settings.autoplayNext))}")
        }.joinToString(" · ")
        "accounts" -> "Sign in, switch, add"
        "safety" -> "Account ${s.label(Settings.accountFallbackMode).lowercase()} · age-restricted ${onOff(s.v(Settings.allowAgeRestricted))}${if (s.v(Settings.accountKillSwitch)) " · PAUSED" else ""}"
        "privacy" -> (if (s.v(Settings.accountReportActivity)) "Tells YouTube what you watch" else "What you watch stays on this device") + " · account history: ${s.label(Settings.historyAccountSync).lowercase()}"
        "downloads" -> "${s.label(Settings.downloadsDefaultQuality)}${if (platform != SettingPlatform.DESKTOP && s.v(Settings.downloadsWifiOnly)) " · Wi-Fi only" else ""} · ${num(s.v(Settings.downloadsConcurrent))} at once"
        "auto" -> "Rules for new videos"
        "playlists" -> "Sync: ${s.label(Settings.libraryAccountSync).lowercase()}"
        "blocklist" -> "Hide channels and words everywhere"
        "storage" -> "Cap ${num(s.v(Settings.downloadsStorageCapGb))} GB${if (s.v(Settings.downloadsDeleteAfterWatch)) " · delete after watching" else ""}"
        "backup" -> "Save or restore your data"
        "sync" -> "Keep your phone and computer in step"
        "updates" -> "Vela check ${onOff(s.v(Settings.updatesCheck))} · yt-dlp: ${s.label(Settings.ytDlpAutoUpdate).lowercase()}"
        "health" -> "Source checks and the tier log${if (s.resolve(Settings.debugFrameStats)) " · frame times shown" else ""}"
        else -> ""
    }
}
