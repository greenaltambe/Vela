package com.greenaltambe.vela.auth

import com.greenaltambe.vela.core.Sha256
import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.data.LOCAL_ACCOUNT
import com.greenaltambe.vela.data.SqlDelightSettingsStore
import com.greenaltambe.vela.data.db.VelaDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Clock
import kotlin.time.Instant

enum class AccountKind { LOCAL, GOOGLE }

/** [OK] works; [NEEDS_RELOGIN] the cookies were rejected (or deleted); [ERROR] something else is wrong with the account's calls. */
enum class AuthState { OK, NEEDS_RELOGIN, ERROR }

data class Account(
    val id: String,
    val displayName: String,
    val kind: AccountKind,
    val email: String?,
    val avatarUrl: String?,
    val channelId: String?,
    val authState: AuthState,
    val createdAt: Instant,
) {
    /** What may appear in a log or in Diagnostics: the kind and the first characters of the id, never name or e-mail. */
    val label: String get() = if (kind == AccountKind.LOCAL) "local" else "google:${id.takeLast(6)}"
    val maskedEmail: String? get() = Redaction.maskEmail(email)
    val isSignedIn: Boolean get() = kind == AccountKind.GOOGLE && authState == AuthState.OK
}

/** Who a Google sign-in turned out to be, as the account endpoint reported it. */
data class GoogleIdentity(val displayName: String, val email: String?, val avatarUrl: String?, val channelId: String?)

/**
 * The accounts on this device and which one is active. A LOCAL account always exists. Switching changes [active]; the
 * data of every account (subscriptions, history, playlists, search history, feed cache) stays in its own rows, keyed by
 * the account id, and the UI re-reads everything under the new id. Credentials are in the [CredentialStore], never here.
 */
class AccountManager(
    private val db: VelaDatabase,
    val credentials: CredentialStore,
    private val clock: Clock = Clock.System,
) {
    private val settings = SqlDelightSettingsStore(db)
    private val q get() = db.accountQueries

    private val _all = MutableStateFlow(emptyList<Account>())
    val all: StateFlow<List<Account>> = _all

    private val _active = MutableStateFlow(load(LOCAL_ACCOUNT))
    val active: StateFlow<Account> = _active

    init {
        ensureLocal()
        reload()
        val remembered = settings.get(ACTIVE_KEY, SettingLayer.Global)
        _active.value = byId(remembered ?: LOCAL_ACCOUNT) ?: byId(LOCAL_ACCOUNT)!!
    }

    private fun ensureLocal() {
        if (q.selectById(LOCAL_ACCOUNT).executeAsOneOrNull() == null) q.upsert(LOCAL_ACCOUNT, "This device", clock.now().toEpochMilliseconds(), AccountKind.LOCAL.name, null, null, null, AuthState.OK.name)
    }

    private fun load(id: String): Account = byId(id) ?: Account(id, "This device", AccountKind.LOCAL, null, null, null, AuthState.OK, clock.now())

    private fun byId(id: String): Account? = q.selectById(id).executeAsOneOrNull()?.toAccount()

    private fun com.greenaltambe.vela.data.db.Account.toAccount() = Account(
        id, displayName, runCatching { AccountKind.valueOf(kind) }.getOrDefault(AccountKind.LOCAL), email, avatarUrl, channelId,
        runCatching { AuthState.valueOf(authState) }.getOrDefault(AuthState.ERROR), Instant.fromEpochMilliseconds(createdAt),
    )

    private fun reload() {
        _all.value = q.selectAll().executeAsList().map { it.toAccount() }
        _active.value.id.let { id -> byId(id)?.let { _active.value = it } }
    }

    fun get(id: String): Account? = byId(id)

    fun switchTo(id: String) {
        val target = byId(id) ?: return
        settings.put(ACTIVE_KEY, SettingLayer.Global, id)
        _active.value = target
    }

    /** The id a Google account gets: stable for the same channel / e-mail, so signing in again finds the same rows. */
    fun idFor(identity: GoogleIdentity): String = "google-" + Sha256.hex(identity.channelId ?: identity.email ?: identity.displayName).take(16)

    /** The account the viewer has just signed in to, until [signInSeen]: the app then offers what goes with it. Not set by a restored or shared sign-in. */
    val signedInNow = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    fun signInSeen() { signedInNow.value = null }

    /**
     * Adds (or re-signs-in) a Google account: stores its credentials, creates the row (or refreshes it, keeping its data
     * and its original creation time) and makes it the active account.
     */
    fun addGoogle(identity: GoogleIdentity, cookies: CookieJar): Account {
        val id = idFor(identity)
        credentials.saveCookies(id, cookies)
        val created = byId(id)?.createdAt ?: clock.now()
        q.upsert(id, identity.displayName, created.toEpochMilliseconds(), AccountKind.GOOGLE.name, identity.email, identity.avatarUrl, identity.channelId, AuthState.OK.name)
        reload()
        switchTo(id)
        return byId(id)!!
    }

    /**
     * Adds a Google account that another of the viewer's devices shared through Sync (same id, so its data lines up), or gives a signed-out one its
     * sign-in back. The first Google account on a device also becomes the active one. Nothing is verified here; a bad session shows up as NEEDS_RELOGIN.
     */
    fun restoreFromSync(id: String, identity: GoogleIdentity, createdAt: Instant, cookies: CookieJar) {
        val first = q.selectAll().executeAsList().none { it.kind == AccountKind.GOOGLE.name }
        credentials.saveCookies(id, cookies)
        q.upsert(id, identity.displayName, (byId(id)?.createdAt ?: createdAt).toEpochMilliseconds(), AccountKind.GOOGLE.name, identity.email, identity.avatarUrl, identity.channelId, AuthState.OK.name)
        reload()
        if (first) switchTo(id)
    }

    fun setAuthState(id: String, state: AuthState) {
        q.setAuthState(state.name, id)
        reload()
    }

    /** Where credentials are kept, for the Accounts screen and Diagnostics. */
    val credentialStoreDescription: String get() = credentials.description

    fun cookies(id: String): CookieJar? = credentials.cookies(id)

    /** Replaces the stored cookies (after a rotation or a Set-Cookie update). */
    fun saveCookies(id: String, jar: CookieJar) = credentials.saveCookies(id, jar)

    /** Signs out: the credentials are deleted and the account needs a new login; its local data stays. */
    fun signOut(id: String) {
        if (byId(id)?.kind != AccountKind.GOOGLE) return
        credentials.delete(id)
        setAuthState(id, AuthState.NEEDS_RELOGIN)
    }

    /** Deletes every credential this app holds, for every account; accounts remain, all needing a new login. Switches to local. */
    fun signOutEverywhere() {
        credentials.deleteAll()
        for (a in q.selectAll().executeAsList()) if (a.kind == AccountKind.GOOGLE.name) q.setAuthState(AuthState.NEEDS_RELOGIN.name, a.id)
        reload()
        switchTo(LOCAL_ACCOUNT)
    }

    /** Removes a Google account and everything it owns here (credentials, subscriptions, history, playlists, search history, feed cache). */
    fun remove(id: String) {
        if (id == LOCAL_ACCOUNT || byId(id)?.kind != AccountKind.GOOGLE) return
        credentials.delete(id)
        db.transaction {
            q.deleteSubscriptions(id); q.deletePlaylistItems(id); q.deletePlaylists(id); db.playlistOpQueries.deleteForAccount(id)
            db.watchHistoryQueries.clearForAccount(id)
            db.searchHistoryQueries.clearForAccount(id)
            db.accountWatchedQueries.clearForAccount(id)
            db.feedItemQueries.clearForAccount(id)
            db.accountAuditQueries.clearForAccount(id)
            db.pendingAccountWriteQueries.clearForAccount(id)
            db.continueDismissedQueries.clearForAccount(id)
            db.apiCacheQueries.deleteEntry(com.greenaltambe.vela.home.SavedHome.key(id))
            q.delete(id)
        }
        settings.remove(AccountHistoryService.clearedKey(id), SettingLayer.Global)
        if (_active.value.id == id) switchTo(LOCAL_ACCOUNT)
        reload()
    }

    private companion object { const val ACTIVE_KEY = "accounts.active" }
}

sealed interface LoginResult {
    class Success(val account: Account) : LoginResult
    /** [message] is safe to show: it never contains cookie values. */
    class Failure(val message: String) : LoginResult
}

/**
 * Turns credentials into an account (validating them against the account endpoint) and checks stored ones later.
 * Implemented in `:innertube-auth`; the UI only sees this.
 */
interface AccountLogin {
    /** Cookies in Netscape format, as exported from a browser. */
    suspend fun importCookies(netscapeText: String): LoginResult

    /** Cookies captured by a web login (a Cookie header-style jar), same validation. */
    suspend fun addFromJar(jar: CookieJar): LoginResult

    /** Asks the account endpoint whether the stored session still works and records NEEDS_RELOGIN / OK. Returns the new state. */
    suspend fun checkSession(accountId: String): AuthState
}

/** What a pull from the account changed. [failure] is set when nothing was changed because the pull failed. */
data class SyncResult(val added: Int, val alreadyHad: Int, val failure: String? = null, val removed: Int = 0, /** Why channels asked to be removed were kept. */ val note: String? = null)

/** Pulls the signed-in account's data into its local rows. Implemented in `:innertube-auth`. */
interface AccountSync {
    /**
     * Subscriptions of the active Google account into its subscription table. Idempotent: running it twice adds nothing
     * the second time. A failed pull leaves the existing rows untouched; a signed-out answer marks the account NEEDS_RELOGIN.
     *
     * Rows are only deleted with [removeMissing], and then only those YouTube no longer lists, after a complete read; never one just subscribed or
     * waiting to be sent, and not at all when that would take away more than half of many (a read that went wrong). [beforeRemoving] runs first
     * when something is about to be removed; if it throws, nothing is removed.
     */
    suspend fun pullSubscriptions(removeMissing: Boolean = false, beforeRemoving: suspend () -> Unit = {}): SyncResult
}

/** The viewer's rating of a video. */
enum class VideoRating { LIKE, DISLIKE, NONE }

/** The outcome of a write to the account. [LocalOnly] means no Google account is signed in, so only the local copy changed. */
sealed interface ActionResult {
    data object Ok : ActionResult
    data object LocalOnly : ActionResult
    data class Failed(val message: String) : ActionResult
    /** The hourly limit of account actions was reached: the local change stays and the write is sent when the limit allows ([message] says when). */
    data class Queued(val message: String) : ActionResult
}

/**
 * Writes to the active Google account, each one a governor-owned call (write budget, spacing, breaker, audit). The UI updates the
 * local copy first and calls these; a [ActionResult.Failed] rolls the local change back and shows the message; a [ActionResult.Queued] keeps it (the write follows later). Implemented in `:innertube-auth`.
 */
interface AccountActions {
    suspend fun subscribe(channelId: String): ActionResult
    suspend fun unsubscribe(channelId: String): ActionResult
    suspend fun rate(videoId: String, rating: VideoRating): ActionResult
    /** [playlistId] "WL" is Watch Later. */
    suspend fun addToPlaylist(playlistId: String, videoId: String): ActionResult
    suspend fun removeFromPlaylist(playlistId: String, videoId: String): ActionResult
    /**
     * Adds several videos in order. The implementation sends them in one request when it can; callers pass at most [ADD_CHUNK] ids. The default adds them one by one.
     * [ActionResult.Queued] here means "the limit or a cool-down refused it, try again later": the caller's outbox keeps the work (nothing is queued in memory).
     */
    suspend fun addManyToPlaylist(playlistId: String, videoIds: List<String>): ActionResult {
        for (id in videoIds) { val r = addToPlaylist(playlistId, id); if (r !is ActionResult.Ok && r !is ActionResult.LocalOnly) return r }
        return ActionResult.Ok
    }
    suspend fun createPlaylist(title: String): Pair<ActionResult, String?>
    suspend fun renamePlaylist(playlistId: String, title: String): ActionResult
    suspend fun deletePlaylist(playlistId: String): ActionResult
    /** Puts somebody else's playlist into the account's YouTube library (YouTube's "Save to library"). [ActionResult.Queued] works as for playlist edits. */
    suspend fun savePlaylist(playlistId: String): ActionResult = ActionResult.Failed("Saving to YouTube is not available here.")
    suspend fun unsavePlaylist(playlistId: String): ActionResult = ActionResult.Failed("Saving to YouTube is not available here.")

    /**
     * Tells the account that [videoId] was watched to the end ([durationMs], 0 when unknown), so it lands in the account's YouTube history, the way a
     * full viewing in YouTube's own player does. Answered now or not at all, never queued.
     */
    suspend fun markWatched(videoId: String, durationMs: Long): ActionResult = ActionResult.Failed("Marking as watched on YouTube is not available here.")

    /**
     * Takes [videoId] out of the account's YouTube history, every watch of it. [token] is what the history page gave for it ([HistoryNote.removeToken]);
     * without one, or when it is no longer taken, the video is looked for in the newest pages. Not finding it there is an Ok: there is nothing to remove.
     */
    suspend fun removeFromHistory(videoId: String, token: String?): ActionResult = ActionResult.Failed("Removing from the YouTube history is not available here.")
    /** The videos still waiting to be removed from the active account's history. */
    fun waitingHistoryRemovals(): Set<String> = emptySet()

    /** Tells YouTube "Not interested" about a suggestion; [token] is its [com.greenaltambe.vela.extractor.VideoSummary.notInterestedToken]. */
    suspend fun notInterested(videoId: String, token: String): ActionResult = ActionResult.Failed("Telling YouTube is not available here.")

    /**
     * Asks YouTube to make a custom feed from [description]; with an Ok comes the name YouTube gave it. Custom feed changes are answered now or not at
     * all, never queued.
     */
    suspend fun createCustomFeed(description: String): Pair<ActionResult, String?> = ActionResult.Failed(NO_CUSTOM_FEEDS) to null
    /** [feed] is the feed's Home chip as it was shown. */
    suspend fun renameCustomFeed(feed: HomeChip, name: String): ActionResult = ActionResult.Failed(NO_CUSTOM_FEEDS)
    suspend fun deleteCustomFeed(feed: HomeChip): ActionResult = ActionResult.Failed(NO_CUSTOM_FEEDS)
    /** The description YouTube makes [feed] from; with an Ok, empty when it holds none. */
    suspend fun customFeedDescription(feed: HomeChip): Pair<ActionResult, String?> = ActionResult.Failed(NO_CUSTOM_FEEDS) to null
    /** Replaces that description, and with it what the feed shows. With an Ok comes the feed's name afterwards: YouTube may change it. */
    suspend fun changeCustomFeed(feed: HomeChip, description: String): Pair<ActionResult, String?> = ActionResult.Failed(NO_CUSTOM_FEEDS) to null

    /** Sets a subscribed channel's bell on the account (YouTube's All / Personalized / None). [ActionResult.LocalOnly] when nobody is signed in. */
    suspend fun setNotifyLevel(channelId: String, level: com.greenaltambe.vela.data.NotifyLevel): ActionResult = ActionResult.LocalOnly

    /** What to tell the viewer about a waiting change that was given up on; null when there is nothing. */
    val problems: StateFlow<String?> get() = NoProblems
    fun problemShown() {}
}

private const val NO_CUSTOM_FEEDS = "Custom feeds are not available here."
private val NoProblems = MutableStateFlow<String?>(null)

/** Videos per write when many are added at once. */
const val ADD_CHUNK = 50

/** An account playlist as the library lists it. [id] "WL" is Watch Later, "LL" Liked videos. */
data class AccountPlaylist(val id: String, val title: String, val videoCount: Int?)

/** What a Home chip is: the unfiltered feed, one of YouTube's topic/filter chips, a custom feed the user made, or the "create a custom feed" entry. */
enum class HomeChipKind { ALL, TOPIC, CUSTOM_FEED, CREATE_CUSTOM_FEED }

/**
 * One chip of the signed-in Home. [token] is the chip's continuation (null for the selected "All" chip, which is the feed itself). The label can reflect
 * the watch history, so it is personal data: it never goes into logs, reports or fixtures.
 */
data class HomeChip(val label: String, val token: String?, val selected: Boolean, val kind: HomeChipKind, /** What can be done to a custom feed of the account; null for every other chip. */ val feed: CustomFeedHandle? = null)

/** What YouTube hands out with a custom feed's chip for renaming and deleting it. The values belong to the response they came in. */
data class CustomFeedHandle(val uniqueId: String, val renameParams: String?, val renameFormId: String?, val deleteToken: String?, val maxNameLength: Int = 20)

/**
 * YouTube's "describe what you want to see" form: where a description is sent. On a feed's own page it holds that feed's [description] and names the feed
 * in [target]; the one that makes a new feed holds none.
 */
data class CustomFeedForm(val token: String, val stepIds: List<String>, val description: String? = null, val target: String? = null)

/**
 * One page of the signed-in Home. [continuation] loads the next page of the same feed (null at its end). [chips] is filled only on the first page of the
 * unfiltered feed ("All"); a chip's own pages and later pages carry none, so the caller keeps the chips it got first.
 */
data class HomePage(
    val videos: List<com.greenaltambe.vela.extractor.VideoSummary>, val continuation: String?, val chips: List<HomeChip> = emptyList(),
    /** The rows YouTube set among this page's videos; their videos are not in [videos]. */
    val groups: List<FeedGroup> = emptyList(),
)

/** What a group on YouTube's Home is: a row made only of Shorts (the Shorts setting decides about it), or any other row YouTube suggests. */
enum class FeedGroupKind { SHORTS, SUGGESTED }

/**
 * A titled row YouTube sets into the Home feed. [afterVideoId] is the feed video of the same page it follows; null means it comes before the page's
 * first video (so, on a later page, right after the previous page's last one). Its videos are not part of the feed.
 */
data class FeedGroup(
    val kind: FeedGroupKind,
    val title: String,
    val subtitle: String?,
    val videos: List<com.greenaltambe.vela.extractor.VideoSummary>,
    val afterVideoId: String?,
)

/** Reads from the signed-in account (governor-owned BROWSE calls). Each returns null when nobody is signed in or the call failed, so callers fall back to local data. */
interface AccountReads {
    /** The account's Home feed (FEwhat_to_watch). Empty list is a real answer (a new account has no recommendations). */
    suspend fun recommended(): List<com.greenaltambe.vela.extractor.VideoSummary>?

    /**
     * A page of the account's Home: the unfiltered feed's first page (no arguments), a chip's first page ([chip] = [HomeChip.token]), or the next page of
     * either ([continuation] = [HomePage.continuation]; [chip] is then ignored). Null when nobody is signed in or the call failed.
     * The default has the first page of the unfiltered feed only, which is what [recommended] returns.
     */
    suspend fun home(chip: String? = null, continuation: String? = null): HomePage? =
        if (chip != null || continuation != null) null else recommended()?.let { HomePage(it, null) }

    /**
     * The videos in the account's notification inbox (youtube.com's bell): the uploads YouTube chose to notify about, which for a channel on
     * Personalized is YouTube's own selection. Posts and other entries without a video are left out. Null when nobody is signed in or the call failed.
     */
    suspend fun notificationInbox(): List<String>? = null
    /**
     * A page of the account's own recommended Shorts, with the same arguments as [com.greenaltambe.vela.extractor.Extractor.shortsFeed]. Null when nobody
     * is signed in or the read failed (the caller turns to another source). A token from the other source is refused the same way.
     */
    suspend fun shorts(seed: String? = null, continuation: String? = null): com.greenaltambe.vela.extractor.Page<com.greenaltambe.vela.extractor.VideoSummary>? = null
    suspend fun playlists(): List<AccountPlaylist>?
    suspend fun playlistVideos(playlistId: String): List<com.greenaltambe.vela.extractor.VideoSummary>?
    /**
     * Like [playlistVideos] but says whether the whole list was read. A cut-off list must never be used to decide that a video was removed on YouTube.
     * The default treats the answer as complete.
     */
    suspend fun playlistListing(playlistId: String): PlaylistListing? = playlistVideos(playlistId)?.let { PlaylistListing(it, true) }
    /**
     * One page of a playlist as the account sees it: private lists too, and whether it is saved to the library. Null when nobody is signed in or the
     * read failed (the caller reads it without the account). A token from the other source is refused the same way.
     */
    suspend fun playlistPage(playlistId: String, continuation: String? = null): com.greenaltambe.vela.extractor.PlaylistContents? = null
    /**
     * The videos YouTube suggests beside [videoId] for this account (its watch page's list, personal). Null when nobody is signed in, the read
     * failed or YouTube named no video, so the caller uses the anonymous list.
     */
    suspend fun related(videoId: String): List<com.greenaltambe.vela.extractor.VideoSummary>? = null
    /** The account's watch history (newest first); entries carry no time, only the order YouTube lists them in. */
    suspend fun history(): List<com.greenaltambe.vela.extractor.VideoSummary>? = null

    /**
     * One page of [history]; pass the previous page's [HistoryPage.continuation] for the next one (null = the first). Null when the read failed.
     * The default has one page only, which is what [history] returns.
     */
    suspend fun historyPage(continuation: String? = null): HistoryPage? =
        if (continuation != null) HistoryPage(emptyList(), null) else history()?.let { HistoryPage(it, null) }
}

/**
 * One account playlist as read: [complete] is false when the listing stopped early (page limit). [details] says what its page says about it (whose it is,
 * whether it is saved), when the source reads that.
 */
class PlaylistListing(val videos: List<com.greenaltambe.vela.extractor.VideoSummary>, val complete: Boolean, val details: com.greenaltambe.vela.extractor.PlaylistDetails? = null)

/** A page of the account's watch history, newest first; [continuation] is null at the end. [notes] by video id, where the source gives them. */
class HistoryPage(val videos: List<com.greenaltambe.vela.extractor.VideoSummary>, val continuation: String?, val notes: Map<String, HistoryNote> = emptyMap())

/** What the history page says about an entry besides the video: the day it stands under ([day], days since 1970 where the viewer is) and what removes it. */
class HistoryNote(val day: Long?, val removeToken: String?)
