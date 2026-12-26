package com.greenaltambe.vela

import com.greenaltambe.vela.auth.AccountLogin
import com.greenaltambe.vela.auth.AccountManager
import com.greenaltambe.vela.auth.DbAuditLog
import com.greenaltambe.vela.auth.DbBreakerStore
import com.greenaltambe.vela.auth.GovernorRegistry
import com.greenaltambe.vela.auth.governorLimits
import com.greenaltambe.vela.auth.CredentialStore
import com.greenaltambe.vela.auth.InMemorySecretStore
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.FeedRepository
import com.greenaltambe.vela.data.HistoryLibrary
import com.greenaltambe.vela.data.PlaylistRepository
import com.greenaltambe.vela.data.SearchHistoryRepository
import com.greenaltambe.vela.data.SubscriptionRepository
import com.greenaltambe.vela.data.db.VelaDatabase
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.chain.DiagnosticsLog
import com.greenaltambe.vela.feed.FeedService
import com.greenaltambe.vela.downloads.Downloads
import com.greenaltambe.vela.modules.Modules
import com.greenaltambe.vela.player.PlayerHost
import com.greenaltambe.vela.privacy.IncognitoExtractor
import com.greenaltambe.vela.privacy.IncognitoSwitch
import com.greenaltambe.vela.privacy.Privacy
import kotlin.time.Clock

/**
 * Everything the screens need, built once by the platform entry point. Screens take this rather than a long list of
 * parameters, so a new feature adds a field here instead of a parameter to every composable above it.
 */
class AppServices(
    extractor: Extractor,
    val settings: SettingsResolver,
    val log: DiagnosticsLog,
    database: VelaDatabase,
    /** The platform's player, or null when it has none (the video page then lists what would play). */
    val player: PlayerHost?,
    val clock: Clock = Clock.System,
    /** The viewer's offset from UTC in minutes, for grouping history by local day. */
    val utcOffsetMinutes: () -> Int = { 0 },
    /** SponsorBlock, Return YouTube Dislike and DeArrow. */
    val modules: Modules,
    /** Downloads and the offline library; null where the platform has none yet. */
    val downloads: Downloads? = null,
    /** The accounts and which is active; defaults to a local-only manager whose credentials live in memory. */
    val accounts: AccountManager = AccountManager(database, CredentialStore(InMemorySecretStore())),
    /** Validates and adds Google accounts; null where the platform has no login yet. */
    login: AccountLogin? = null,
    /** Starts a web sign-in on platforms that have one (Android's WebView); null elsewhere. */
    webLogin: (() -> Unit)? = null,
    /** Writes to the signed-in account (subscribe, like, Watch Later, playlists); null where there is no login. */
    actions: com.greenaltambe.vela.auth.AccountActions? = null,
    /** Which channel/profile of the account is used (experimental, off by default); null where there is no login. */
    profiles: com.greenaltambe.vela.auth.AccountProfiles? = null,
    /** Reads from the signed-in account (Recommended Home, playlists); null where there is no login. */
    reads: com.greenaltambe.vela.auth.AccountReads? = null,
    /** Pulls account data (subscriptions) into the local tables; null where there is no login. */
    sync: com.greenaltambe.vela.auth.AccountSync? = null,
    /** Every request that carries account credentials passes through these; the audit log is what Diagnostics shows. */
    /** Canary checks of the anonymous tiers; null where the platform has none. */
    val health: com.greenaltambe.vela.health.ExtractorHealth? = null,
    /** Newer-release watches (NewPipeExtractor, yt-dlp copies); shown on Health. */
    val releases: List<com.greenaltambe.vela.health.ReleaseWatch> = emptyList(),
    /** The app's own yt-dlp copy and its updater (Linux); null elsewhere. */
    val managedYtDlp: com.greenaltambe.vela.health.ManagedUpdater? = null,
    /** Debug-only switch for simulated failures (Diagnostics); null in normal builds. */
    val faults: com.greenaltambe.vela.extractor.chain.FaultInjector? = null,
    /** Writes the redacted log file somewhere the viewer can reach and returns where; null when the platform has no log file. */
    val exportLog: (() -> String)? = null,
    /** Runs the automatic downloads now (the scheduled runs use the same object); null where there are no downloads. */
    val autoDownloader: com.greenaltambe.vela.downloads.AutoDownloader? = null,
    /** Read-only live chat and chat replay (anonymous polling); null where unavailable. */
    val liveChat: com.greenaltambe.vela.extractor.LiveChatSource? = null,
    /** The pending captcha challenge (Android shows a banner and a WebView); null where captchas cannot be solved in the app. */
    val captcha: com.greenaltambe.vela.extractor.CaptchaCoordinator? = null,
    /** Opens the platform's captcha solver for a challenge page. */
    val solveCaptcha: ((String) -> Unit)? = null,
    /** Where backups are saved and read from (a file dialog on Linux, the document picker on Android); null hides the screen's buttons. */
    val backupFiles: com.greenaltambe.vela.backup.BackupFiles? = null,
    /** Empties the caches only (see CacheMaintenance) and returns what was cleared. */
    val rebuildCaches: (() -> String)? = { com.greenaltambe.vela.data.CacheMaintenance.rebuild(database) },
    /** The platform's folder chooser for Sync; null hides Sync's folder step. */
    val syncFolders: com.greenaltambe.vela.sync.SyncFolders? = null,
    /** What this device is called in Sync ("Pixel 8", "Linux desktop"). */
    val deviceName: String = "This device",
    /** Sync over the local network; null where the platform has none. */
    val lanTransport: com.greenaltambe.vela.sync.LanTransport? = null,
    /** Sync through a WebDAV server; null where the platform has none. */
    val webDavFactory: com.greenaltambe.vela.sync.WebDavFactory? = null,
    /** The app's own folder for automatic backups; null where the platform has none (then there are no automatic backups). */
    val backupStorage: com.greenaltambe.vela.backup.BackupStorage? = null,
    /** Picks the optional second folder for automatic backups (one that survives reinstalling the app). */
    val backupFolders: com.greenaltambe.vela.backup.BackupFolders? = null,
    /** The current connection type (Android); null where unknown. Lets Sync skip mobile data when asked and stay quiet while offline. */
    val networkType: (() -> com.greenaltambe.vela.core.network.NetworkType)? = null,
    /** Where Sync's merge runs (tests pass an inline dispatcher). */
    private val syncWork: kotlin.coroutines.CoroutineContext = kotlinx.coroutines.Dispatchers.Default,
    val audit: DbAuditLog = DbAuditLog(database),
    val governors: GovernorRegistry = GovernorRegistry(clock, { governorLimits(settings) }, DbBreakerStore(database), audit),
    /** The app-wide incognito switch; the platform passes the one its player follows. */
    val incognito: IncognitoSwitch = IncognitoSwitch(com.greenaltambe.vela.data.SqlDelightSettingsStore(database)),
    /** Set for a desktop incognito tab ([incognitoTab]): the app's services, whose shared state this view uses. */
    private val origin: AppServices? = null,
    /** Vela's own updates; null where there are none (tests). */
    val updates: com.greenaltambe.vela.update.AppUpdater? = null,
    /** Digital wellbeing's limits; Android passes the one its playback service also ticks, so background listening counts. */
    wellbeingGuard: com.greenaltambe.vela.wellbeing.WellbeingGuard? = null,
    /** Which app this is, so the settings screens leave out what only the other one reads; null (tests) shows every setting. */
    val settingPlatform: com.greenaltambe.vela.core.settings.SettingPlatform? = null,
) {
    /** The settings that do something in this app, for the screens and their search. */
    val shownSettings: List<com.greenaltambe.vela.core.settings.Setting<*>> by lazy { com.greenaltambe.vela.core.settings.Settings.shownOn(settingPlatform) }

    private val privacy = Privacy(incognito, always = origin != null)
    /** Incognito here, now: this is an incognito tab, or the app-wide switch is on. Observable: a screen that reads it follows it. */
    val isPrivate: Boolean get() = privacy.isPrivate

    // Whatever acts as the account is absent while incognito, so every screen behaves as signed out without knowing why.
    private val accountLogin = login
    private val accountWebLogin = webLogin
    private val accountActions = actions
    private val accountProfiles = profiles
    private val accountReads = reads
    private val accountSync = sync
    val login: AccountLogin? get() = accountLogin.takeUnless { isPrivate }
    val webLogin: (() -> Unit)? get() = accountWebLogin.takeUnless { isPrivate }
    val actions: com.greenaltambe.vela.auth.AccountActions? get() = accountActions.takeUnless { isPrivate }
    val profiles: com.greenaltambe.vela.auth.AccountProfiles? get() = accountProfiles.takeUnless { isPrivate }
    val reads: com.greenaltambe.vela.auth.AccountReads? get() = accountReads.takeUnless { isPrivate }
    val sync: com.greenaltambe.vela.auth.AccountSync? get() = accountSync.takeUnless { isPrivate }

    /**
     * The videos to suggest beside [videoId]: the signed-in account's own list when "Personalized related videos" is on (never in incognito, where
     * [reads] is absent), else, or when that read fails or is empty, the anonymous list.
     */
    suspend fun related(videoId: String): com.greenaltambe.vela.extractor.ExtractorResult<List<com.greenaltambe.vela.extractor.VideoSummary>> {
        if (settings.resolve(Settings.accountPersonalizedRelated)) reads?.related(videoId)?.takeIf { it.isNotEmpty() }?.let { return com.greenaltambe.vela.extractor.ExtractorResult.Success(it) }
        return extractor.related(videoId)
    }

    private val source = extractor

    /** Every screen's data source: bounded in time, so no screen can spin forever (a failure shows the message and Retry). */
    val extractor: Extractor = IncognitoExtractor(
        if (extractor is com.greenaltambe.vela.extractor.TimeoutExtractor || extractor is com.greenaltambe.vela.extractor.CaptchaAwareExtractor) extractor else com.greenaltambe.vela.extractor.TimeoutExtractor(extractor),
    ) { isPrivate }
    /** The app database, for screens that need it directly (backup). */
    val database: com.greenaltambe.vela.data.db.VelaDatabase = database
    /** The automatic-download rules (stored as settings JSON). */
    val autoDownloadRules = com.greenaltambe.vela.downloads.AutoDownloadStore(com.greenaltambe.vela.data.SqlDelightSettingsStore(database))
    private val db = database
    private val homeStore = com.greenaltambe.vela.data.SqlDelightSettingsStore(database)
    private val feeds = HashMap<String, FeedService>()

    /** The repositories below follow the active account: each read builds one for the id that is active right now. */
    val activeId: String get() = accounts.active.value.id
    val subscriptions get() = SubscriptionRepository(db, activeId)
    /** Raised whenever a notification row is added, read or removed, so the bell badge and the page re-read. */
    val notificationsRevision: kotlinx.coroutines.flow.MutableStateFlow<Int> = origin?.notificationsRevision ?: kotlinx.coroutines.flow.MutableStateFlow(0)
    val notifications get() = com.greenaltambe.vela.data.NotificationRepository(db, activeId) { notificationsRevision.value++ }
    val history get() = HistoryLibrary(db, activeId)
    val searchHistory get() = SearchHistoryRepository(db, activeId)
    /** The account's own watch history as last read (empty for the local account). */
    val accountWatched get() = com.greenaltambe.vela.data.AccountWatchedRepository(db, activeId)
    /** Reads that history by the `history.accountSync` setting; one per app so its status is shared by the screens. */
    val accountHistory: com.greenaltambe.vela.auth.AccountHistoryService = origin?.accountHistory ?: com.greenaltambe.vela.auth.AccountHistoryService(accountReads, database, accounts, settings, clock, paused = { incognito.on }, actions = accountActions, utcOffsetMinutes = utcOffsetMinutes)
    private val watchedMaps = HashMap<String, com.greenaltambe.vela.data.WatchedMap>()
    /** How far the active account's videos were watched, by both histories: one map per account, shared by every window and tab. */
    val watched: com.greenaltambe.vela.data.WatchedMap
        get() = origin?.watched ?: activeId.let { id -> synchronized(watchedMaps) { watchedMaps.getOrPut(id) { com.greenaltambe.vela.data.WatchedMap(db, id) { accounts.active.value.let { it.id == id && it.isSignedIn } } } } }
    /** What counts as watched right now. Can read the database; call off the main thread. */
    fun watchedLookup(): com.greenaltambe.vela.feed.WatchedLookup = watched.now()
    /** The setting "Counts as watched at", in percent: the one rule for every list. */
    fun watchedThreshold(): Int = settings.resolve(Settings.watchedThresholdPercent).toInt().coerceIn(1, 100)
    /** The rule as it stands. Can read the database; call off the main thread. */
    fun watchedRule(): com.greenaltambe.vela.data.WatchedRule = watchedThreshold().let { com.greenaltambe.vela.data.WatchedRule(watched.now().ids(it), it) }
    val playlists get() = PlaylistRepository(db, activeId)
    /** The one place playlists are changed (add, remove, rename, delete, sync with YouTube, overflow); every screen goes through it. */
    val playlistService: com.greenaltambe.vela.auth.PlaylistService by lazy {
        origin?.playlistService?.incognitoView(this.extractor)
            ?: com.greenaltambe.vela.auth.PlaylistService(database, accounts, accountActions, accountReads, clock, settings, extractor = this.extractor, incognito = { isPrivate })
    }
    /** Lets Home's first request go before the account's background work at start. */
    val homeFirst: com.greenaltambe.vela.home.HomeFirst = origin?.homeFirst ?: com.greenaltambe.vela.home.HomeFirst()
    /** What Home remembers (dismissed videos and channels, last visit) for the active account. */
    val homePrefs get() = com.greenaltambe.vela.home.HomePrefs(homeStore, activeId)
    /** Channels and title words the viewer blocked everywhere (shared by all accounts). */
    val blocklist: com.greenaltambe.vela.feed.Blocklist = origin?.blocklist ?: com.greenaltambe.vela.feed.Blocklist(homeStore)
    /**
     * Reads the account's subscriptions into this device; with "Sync also removes channels", also takes away those no longer followed, after a safety
     * backup. Null where there is no account to read (signed out of the platform, incognito).
     */
    suspend fun syncSubscriptionsFromAccount(): com.greenaltambe.vela.auth.SyncResult? = sync?.pullSubscriptions(
        removeMissing = settings.resolve(com.greenaltambe.vela.core.settings.Settings.accountSyncRemovesChannels),
        beforeRemoving = { if (autoBackups.isAvailable) autoBackups.create(com.greenaltambe.vela.backup.BackupKind.BEFORE_CHANGE) },
    )

    /** Which Shorts on Home are by a channel blocked since the app started. */
    val blockedShorts by lazy { com.greenaltambe.vela.feed.BlockedShorts(blocklist, this.extractor) }
    /** Automatic backups: daily, before the first sync and before a large sync change. */
    val autoBackups: com.greenaltambe.vela.backup.AutoBackups by lazy { origin?.autoBackups ?: com.greenaltambe.vela.backup.AutoBackups(database, homeStore, backupStorage, backupFolders, accounts, clock) }
    /** Keeps this device's local data in step with the viewer's other devices through a shared folder. */
    val syncService: com.greenaltambe.vela.sync.SyncService by lazy { origin?.syncService ?: com.greenaltambe.vela.sync.SyncService(database, homeStore, accounts.credentials, syncFolders, lanTransport, webDavFactory, blocklist, accounts, deviceName, clock, work = syncWork, network = networkType, safetyBackup = { reason -> autoBackups.beforeSync(reason) }, onSettingsChanged = { settings.reload() }) }
    /** Time spent in Shorts today (for the daily limit); shared by all accounts. */
    val shortsUsage = com.greenaltambe.vela.viewing.DailyUsage(homeStore, "viewing.shortsToday", { clock.now().toEpochMilliseconds() }, { utcOffsetMinutes() })
    /** Digital wellbeing's limits and Focus mode, shared by every tab (an incognito tab's time counts too). */
    val wellbeing: com.greenaltambe.vela.wellbeing.WellbeingGuard = origin?.wellbeing ?: wellbeingGuard
        ?: com.greenaltambe.vela.wellbeing.WellbeingGuard(settings, homeStore, { clock.now().toEpochMilliseconds() }, utcOffsetMinutes, shortsUsage)
    /** The active account's subscription groups. */
    val subscriptionGroups get() = com.greenaltambe.vela.feed.SubscriptionGroups(homeStore, activeId)
    /** What the active account has seen of the Subscriptions page. Never written in incognito. */
    val subscriptionVisits get() = com.greenaltambe.vela.feed.SubscriptionVisits(homeStore, activeId)
    /** The feeds the active account made from rules, shown as chips on Home. */
    val localFeeds get() = com.greenaltambe.vela.feed.LocalFeeds(homeStore, activeId)
    /** Fills one of [localFeeds]. */
    val localFeedSource get() = com.greenaltambe.vela.feed.LocalFeedSource(
        this.extractor,
        subscribed = {
            if (subscriptions.all().isNotEmpty()) feed.refreshIfStale()
            feed.entries.value.map { it.video.copy(uploadedAt = it.video.uploadedAt ?: it.publishedAt) }
        },
        history = { history.recent(500) },
        watched = { watchedRule() },
        clock = clock, isPrivate = { isPrivate },
    )
    /**
     * Looks up the title of videos in the history that were saved without one (opened from a link, before this was fixed) and fills them in. Returns how
     * many it healed. A few at a time and best effort: a failed lookup just leaves the row for the next visit.
     */
    suspend fun healHistoryTitles(limit: Int = 8): Int {
        var healed = 0
        if (isPrivate) return healed
        for (r in history.recent(100).filter { it.title.isBlank() }.distinctBy { it.videoId }.take(limit)) {
            val info = (extractor.videoInfo(r.videoId) as? com.greenaltambe.vela.extractor.ExtractorResult.Success)?.value ?: continue
            if (info.title.isBlank()) continue
            history.healMissing(r.videoId, info.title, info.channelId); healed++
        }
        return healed
    }

    /** Set by the platform: shows a system notification for uploads of channels set to All. */
    var onNewUploads: (List<com.greenaltambe.vela.extractor.VideoSummary>) -> Unit = {}
    val homeSources by lazy { com.greenaltambe.vela.home.HomeSources(this) }

    /** One feed service per account, so each keeps its own entries and refresh state. */
    val feed: FeedService
        // One per app, an incognito tab's too: what it fetches are the subscriptions' uploads, whoever is looking.
        get() = origin?.feed ?: activeId.let { id -> feeds.getOrPut(id) { FeedService(this.extractor, SubscriptionRepository(db, id), FeedRepository(db, id), clock, notifications = com.greenaltambe.vela.data.NotificationRepository(db, id) { notificationsRevision.value++ }, onNewUploads = { list -> onNewUploads(list) }, isBlocked = { v -> blocklist.rules().blocks(v) }, personalPicks = { if (activeId == id) reads?.notificationInbox()?.toSet() else null }) } }

    /** These services as a desktop incognito tab sees them: the same data and settings, always incognito, with modules that keep nothing. */
    fun incognitoTab(): AppServices = AppServices(
        source, settings, log, database, player, clock, utcOffsetMinutes, modules.forIncognitoTab(), downloads, accounts, accountLogin, accountWebLogin,
        accountActions, accountProfiles, accountReads, accountSync, health, releases, managedYtDlp, faults, exportLog, autoDownloader, liveChat, captcha, solveCaptcha,
        backupFiles, rebuildCaches, syncFolders, deviceName, lanTransport, webDavFactory, backupStorage, backupFolders, networkType, syncWork, audit, governors,
        incognito, origin = origin ?: this, updates = updates, settingPlatform = settingPlatform,
    )
}
