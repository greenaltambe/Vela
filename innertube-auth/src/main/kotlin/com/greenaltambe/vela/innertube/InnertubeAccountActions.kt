package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/** [AccountActions] over youtubei for the active account. Every call is a `CallKind.WRITE` through that account's governor. */
class InnertubeAccountActions(
    private val accounts: AccountManager,
    private val governors: GovernorRegistry,
    private val transport: AuthTransport = OkHttpAuthTransport(),
    private val web: WebClient = WebClient.bundled(),
    private val clock: Clock = Clock.System,
    private val base: String = "https://www.youtube.com/youtubei/v1",
    /** The chosen profile per account (null = never a non-default one). */
    private val profiles: com.greenaltambe.vela.auth.ProfileStore? = null,
    /** Where changes held back by the hourly limit wait; the apps keep them in the database. */
    private val pending: PendingWrites = MemoryPendingWrites(),
    /** True while nothing waiting may be sent (incognito: no request uses the account). */
    private val paused: () -> Boolean = { false },
) : AccountActions {

    private sealed interface Attempt<out T> {
        /** [transient]: the failure says nothing about the change itself (no connection, YouTube asking to wait), so it can be sent again. */
        class Done<T>(val result: ActionResult, val value: T?, val transient: Boolean = false) : Attempt<T>
        class Denied(val denial: GovernorDenied) : Attempt<Nothing>
    }

    private suspend fun <T> attempt(accountId: String = accounts.active.value.id, block: InnertubeClient.() -> T): Attempt<T> {
        val account = accounts.active.value.takeIf { it.id == accountId } ?: accounts.all.value.firstOrNull { it.id == accountId }
        if (account == null || !account.isSignedIn) return Attempt.Done(ActionResult.LocalOnly, null)
        if (profiles?.blocksWrites(account.id) == true) return Attempt.Done(ActionResult.Failed("The chosen profile is not verified; nothing is written to it."), null)
        val jar = accounts.cookies(account.id) ?: return Attempt.Done(ActionResult.Failed("Credentials are missing; sign in again."), null)
        return try {
            val session = AuthSession(jar, governors.forAccount(account.id), transport, clock, onCookiesChanged = { accounts.saveCookies(account.id, it) }, pageId = { profiles?.pageId(account.id) })
            Attempt.Done(ActionResult.Ok, withContext(Dispatchers.IO) { InnertubeClient(session, web, base).block() })
        } catch (e: AuthFailure.LoggedOut) {
            accounts.setAuthState(account.id, AuthState.NEEDS_RELOGIN); Attempt.Done(ActionResult.Failed("Signed out; sign in again."), null)
        } catch (e: GovernorDenied) {
            Attempt.Denied(e)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e
        } catch (e: Exception) {
            Attempt.Done(ActionResult.Failed(Redaction.redact(e.message ?: e.javaClass.simpleName)), null, transient = e is java.io.IOException || e is AuthFailure.RateLimited || e is AuthFailure.Blocked)
        }
    }

    private suspend fun <T> run(block: InnertubeClient.() -> T): Pair<ActionResult, T?> = when (val a = attempt(block = block)) {
        is Attempt.Done -> a.result to a.value
        is Attempt.Denied -> ActionResult.Failed(friendly(a.denial)) to null
    }

    /** What the viewer reads when the governor refuses: plain words and the viewer's own clock, not "write budget used up until 05:07 UTC". */
    internal fun friendly(d: GovernorDenied): String {
        val at = d.until?.let { localTime(it) }
        return when (d.reason) {
            DenyReason.BUDGET -> "Hourly account-action limit reached." + (at?.let { " Try again after $it." } ?: "")
            DenyReason.COOLING_DOWN -> "YouTube asked Vela to slow down; the account is resting" + (at?.let { " until $it." } ?: ".")
            DenyReason.KILL_SWITCH -> "Account traffic is switched off in Settings."
        }
    }

    private fun localTime(t: kotlin.time.Instant): String =
        java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.getDefault()).withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(t.toEpochMilliseconds()))

    // ---- the queue: a write the hourly limit refused is kept (the UI keeps its local change) and sent when the limit frees a slot ----

    private val lock = Any()
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private var drain: kotlinx.coroutines.Job? = null
    @Volatile private var nextTry: kotlin.time.Instant = kotlin.time.Instant.DISTANT_PAST
    private val problem = MutableStateFlow<String?>(null)
    override val problems: StateFlow<String?> get() = problem
    override fun problemShown() { problem.value = null }

    /** Writes waiting for the limit (shown in tests and diagnostics). */
    val queuedCount: Int get() = pending.all().size

    // What an earlier run of the app left waiting goes out too.
    init { if (pending.all().isNotEmpty()) startDrain() }

    private fun InnertubeClient.send(key: String, value: String) {
        if (key.startsWith(PendingWrite.SUBSCRIPTION)) {
            val channelId = key.removePrefix(PendingWrite.SUBSCRIPTION)
            if (value == PendingWrite.SUBSCRIBED) subscribe(channelId) else unsubscribe(channelId)
        } else if (key.startsWith(PendingWrite.BELL)) {
            setBell(key.removePrefix(PendingWrite.BELL), com.greenaltambe.vela.data.NotifyLevel.valueOf(value))
        } else if (key.startsWith(PendingWrite.HISTORY)) {
            removeFromHistory(key.removePrefix(PendingWrite.HISTORY), value.ifEmpty { null })
        } else if (key.startsWith(PendingWrite.NOT_INTERESTED)) {
            check(InnertubeParsers.feedbackProcessed(feedback(value))) { "YouTube did not take it." }
        } else {
            rate(key.removePrefix(PendingWrite.RATING), VideoRating.valueOf(value))
        }
    }

    /**
     * Runs a write. When only the hourly limit stands in the way, the write is queued under [key] (a later write on the same thing replaces an
     * earlier one: like then un-like sends only the last) and the result is [ActionResult.Queued].
     */
    private suspend fun queueable(key: String, value: String): ActionResult {
        val account = accounts.active.value.id
        // This write supersedes a waiting one, which comes back if this one is refused (the caller then returns to the state that one stands for).
        val older = pending.get(account, key)
        pending.remove(account, key)
        if (paused()) { // incognito: it waits like one the limit refused
            pending.put(PendingWrite(account, key, value, clock.now().toEpochMilliseconds())); startDrain()
            return ActionResult.Queued("Saved here. It will reach your account after incognito.")
        }
        return when (val a = attempt(account) { send(key, value) }) {
            is Attempt.Done -> { if (a.result is ActionResult.Failed) older?.let(pending::put); a.result }
            is Attempt.Denied -> {
                val until = a.denial.until
                if (a.denial.reason != DenyReason.BUDGET || until == null) { older?.let(pending::put); ActionResult.Failed(friendly(a.denial)) }
                else {
                    pending.put(PendingWrite(account, key, value, clock.now().toEpochMilliseconds()))
                    nextTry = until
                    startDrain()
                    ActionResult.Queued("Saved here. It will reach your account after ${localTime(until)} (hourly account-action limit).")
                }
            }
        }
    }

    private fun startDrain() {
        synchronized(lock) {
            if (drain?.isActive == true) return
            drain = scope.launch {
                while (true) {
                    val wait = (nextTry - clock.now()).inWholeMilliseconds.coerceAtLeast(1_000) + 500
                    kotlinx.coroutines.delay(wait)
                    sendDue()
                    // Decided under the lock, so a write queued just now either is seen here or starts a new loop.
                    synchronized(lock) { if (pending.all().isEmpty()) { drain = null; return@launch } }
                }
            }
        }
    }

    /** One pass over what is waiting, oldest first; sets [nextTry] for what has to stay. */
    internal suspend fun sendDue() {
        nextTry = clock.now() + RETRY_AFTER
        if (paused()) return
        for (write in pending.all()) {
            val known = accounts.all.value.firstOrNull { it.id == write.accountId }
            if (known == null) { pending.remove(write.accountId, write.key); continue }
            if (!known.isSignedIn) continue // kept until the account is signed in again
            when (val a = attempt(write.accountId) { send(write.key, write.value) }) {
                is Attempt.Denied -> { a.denial.until?.let { nextTry = it }; return }
                is Attempt.Done -> {
                    if (pending.get(write.accountId, write.key) != write) continue // replaced while this one was on its way
                    val result = a.result
                    if (result == ActionResult.Ok) pending.remove(write.accountId, write.key)
                    else if (result is ActionResult.Failed) {
                        if (a.transient) return
                        if (write.attempts + 1 < MAX_ATTEMPTS) pending.put(write.copy(attempts = write.attempts + 1))
                        else { pending.remove(write.accountId, write.key); problem.value = gaveUp(write, result.message) }
                    }
                }
            }
        }
    }

    private fun gaveUp(write: PendingWrite, why: String): String {
        val what = when {
            write.key.startsWith(PendingWrite.HISTORY) -> "remove a video from the history of"
            write.key.startsWith(PendingWrite.NOT_INTERESTED) -> "send \"Not interested\" to"
            !write.key.startsWith(PendingWrite.SUBSCRIPTION) -> "send a rating to"
            write.value == PendingWrite.SUBSCRIBED -> "subscribe on"
            else -> "unsubscribe on"
        }
        return "Could not $what your YouTube account: $why"
    }

    /**
     * A playlist write. Nothing is queued here: the playlist outbox (in the database) is the queue, so when the hourly limit or a cool-down refuses the
     * call the answer is [ActionResult.Queued] and the caller keeps the work.
     */
    private suspend fun deferrable(block: InnertubeClient.() -> Unit): ActionResult = when (val a = attempt(block = block)) {
        is Attempt.Done -> a.result
        is Attempt.Denied -> if (a.denial.reason == DenyReason.BUDGET || a.denial.reason == DenyReason.COOLING_DOWN) ActionResult.Queued(friendly(a.denial)) else ActionResult.Failed(friendly(a.denial))
    }

    override suspend fun subscribe(channelId: String) = queueable(PendingWrite.SUBSCRIPTION + channelId, PendingWrite.SUBSCRIBED)
    override suspend fun unsubscribe(channelId: String) = queueable(PendingWrite.SUBSCRIPTION + channelId, PendingWrite.UNSUBSCRIBED)
    override suspend fun rate(videoId: String, rating: VideoRating) = queueable(PendingWrite.RATING + videoId, rating.name)
    override suspend fun setNotifyLevel(channelId: String, level: com.greenaltambe.vela.data.NotifyLevel) = queueable(PendingWrite.BELL + channelId, level.name)
    override suspend fun addToPlaylist(playlistId: String, videoId: String) = deferrable { addToPlaylist(playlistId, videoId) }
    override suspend fun removeFromPlaylist(playlistId: String, videoId: String) = deferrable { removeFromPlaylist(playlistId, videoId) }
    override suspend fun addManyToPlaylist(playlistId: String, videoIds: List<String>) = deferrable { addManyToPlaylist(playlistId, videoIds) }
    override suspend fun createPlaylist(title: String): Pair<ActionResult, String?> = run { createPlaylist(title) }
    override suspend fun renamePlaylist(playlistId: String, title: String) = deferrable { renamePlaylist(playlistId, title) }
    override suspend fun deletePlaylist(playlistId: String) = deferrable { deletePlaylist(playlistId) }
    override suspend fun savePlaylist(playlistId: String) = deferrable { savePlaylist(playlistId) }

    /**
     * The pings YouTube's own player sends for one viewing watched to the end: the playback address, then one watch-time report covering the whole video
     * with `final=1`, the same requests [InnertubeAccountActivity] sends while a video plays. The length comes from the player answer when [durationMs] is 0.
     */
    override suspend fun markWatched(videoId: String, durationMs: Long): ActionResult = when (val a = attempt {
        val response = playerForReporting(videoId, clock.now())
        val tracking = InnertubeAccountActivity.parseTracking(response) ?: error("YouTube returned no tracking address for this video.")
        val watchtime = tracking.watchtimeUrl ?: error("YouTube returned no watch-time address for this video.")
        markWatchedPings(tracking.playbackUrl, watchtime, durationMs.takeIf { it > 0 } ?: response.at("videoDetails", "lengthSeconds").string?.toLongOrNull()?.times(1000) ?: 0L)
            .forEach { ping(it) }
    }) {
        is Attempt.Done -> a.result
        is Attempt.Denied -> ActionResult.Failed(friendly(a.denial))
    }
    override suspend fun removeFromHistory(videoId: String, token: String?) = queueable(PendingWrite.HISTORY + videoId, token.orEmpty())
    override fun waitingHistoryRemovals(): Set<String> = accounts.active.value.id.let { id ->
        pending.all().filter { it.accountId == id && it.key.startsWith(PendingWrite.HISTORY) }.mapTo(HashSet()) { it.key.removePrefix(PendingWrite.HISTORY) }
    }
    override suspend fun notInterested(videoId: String, token: String) = queueable(PendingWrite.NOT_INTERESTED + videoId, token)

    /** With [token] when YouTube still takes it, else with the one the history page has now. */
    private fun InnertubeClient.removeFromHistory(videoId: String, token: String?) {
        if (token != null && InnertubeParsers.feedbackProcessed(feedback(token))) return
        var page = browse("FEhistory", INTERACTIVE)
        if (InnertubeParsers.isSignedOutPage(page)) throw AuthFailure.LoggedOut("history is the signed-out page")
        repeat(LOOKUP_PAGES) { i ->
            val found = HistoryPageParser.entries(page, java.time.LocalDate.now()).firstOrNull { it.video.id == videoId }
            if (found != null) {
                val fresh = found.note.removeToken ?: error("YouTube does not offer removing this video.")
                check(InnertubeParsers.feedbackProcessed(feedback(fresh))) { "YouTube did not remove the video." }
                return
            }
            val next = InnertubeParsers.continuationToken(page)
            if (next == null || i == LOOKUP_PAGES - 1) return
            page = continuation(next, INTERACTIVE)
        }
    }
    override suspend fun unsavePlaylist(playlistId: String) = deferrable { unsavePlaylist(playlistId) }

    // ---- YouTube's custom feeds: someone is waiting, and the tokens belong to the Home they came in, so nothing is queued and Home is read first ----

    override suspend fun createCustomFeed(description: String): Pair<ActionResult, String?> = run {
        val chips = InnertubeParsers.homeChips(browse("FEwhat_to_watch", INTERACTIVE))
        val token = chips.firstOrNull { it.kind == HomeChipKind.CREATE_CUSTOM_FEED }?.token ?: error("YouTube offers no custom feed for this account.")
        val form = InnertubeParsers.customFeedForm(continuation(token, INTERACTIVE)) ?: error("YouTube's custom feed form could not be read.")
        InnertubeParsers.createdFeedName(createCustomFeed(form, description))
            ?: error("YouTube did not make the feed. The account may have as many as YouTube allows, or the description was not accepted.")
    }

    override suspend fun renameCustomFeed(feed: HomeChip, name: String): ActionResult = run {
        val handle = current(feed)
        val params = handle.renameParams
        val form = handle.renameFormId
        if (params == null || form == null) error("YouTube does not offer renaming this feed.")
        check(InnertubeParsers.customFeedRenamed(renameCustomFeed(params, form, name))) { "YouTube did not rename the feed." }
    }.first

    override suspend fun deleteCustomFeed(feed: HomeChip): ActionResult = run {
        val token = current(feed).deleteToken ?: error("YouTube does not offer deleting this feed.")
        check(InnertubeParsers.feedbackProcessed(deleteCustomFeed(token))) { "YouTube did not delete the feed." }
    }.first

    override suspend fun customFeedDescription(feed: HomeChip): Pair<ActionResult, String?> = run { formOf(feed).description.orEmpty() }

    override suspend fun changeCustomFeed(feed: HomeChip, description: String): Pair<ActionResult, String?> = run {
        val form = formOf(feed)
        val answer = createCustomFeed(form, description)
        // The answer renames the chip, or at least shows the form again with the new description.
        InnertubeParsers.updatedFeedName(answer, feed.feed?.uniqueId.orEmpty())
            ?: feed.label.takeIf { InnertubeParsers.customFeedForm(answer)?.description == description }
            ?: error("YouTube did not change the feed. It may not have accepted the description.")
    }

    /** The feed's chip as YouTube gives it now. Both its id and its name must still be the ones shown, so no other feed is ever changed. */
    private fun InnertubeClient.currentChip(feed: HomeChip): HomeChip = InnertubeParsers.homeChips(browse("FEwhat_to_watch", INTERACTIVE))
        .firstOrNull { it.label == feed.label && it.feed != null && it.feed?.uniqueId == feed.feed?.uniqueId }
        ?: error("That feed has changed on YouTube. Refresh Home and try again.")

    private fun InnertubeClient.current(feed: HomeChip): CustomFeedHandle = currentChip(feed).feed!!

    /** The form on the feed's own page. It must name that feed: sent to any other form, a description would change another feed or make a new one. */
    private fun InnertubeClient.formOf(feed: HomeChip): CustomFeedForm {
        val chip = currentChip(feed)
        val page = continuation(chip.token ?: error("YouTube does not offer changing this feed."), INTERACTIVE)
        return InnertubeParsers.customFeedForm(page)?.takeIf { it.target == "fmf_form_target_id_" + chip.feed?.uniqueId }
            ?: error("YouTube does not offer changing this feed.")
    }

    private companion object {
        val RETRY_AFTER = 60.seconds
        val INTERACTIVE = 20.seconds
        const val MAX_ATTEMPTS = 5
        /** History pages searched for a video whose token is not known; a page holds some 200 entries. */
        const val LOOKUP_PAGES = 2
    }
}

/**
 * The two addresses "Mark as watched" requests, in order: the playback ping, then the final watch-time ping that says all of [lengthMs] was played
 * (`st=0`, `et` and `cmt` at the end). One fresh [cpn] ties them into one viewing, as the web player does.
 */
internal fun markWatchedPings(playbackUrl: String, watchtimeUrl: String, lengthMs: Long, cpn: String = InnertubeAccountActivity.newCpn()): List<String> {
    val len = InnertubeAccountActivity.seconds(lengthMs)
    return listOf(
        InnertubeAccountActivity.withQuery(playbackUrl, mapOf("ver" to "2", "cpn" to cpn, "cmt" to "0", "el" to "detailpage", "len" to len)),
        InnertubeAccountActivity.withQuery(watchtimeUrl, linkedMapOf(
            "ver" to "2", "cpn" to cpn, "cmt" to len, "el" to "detailpage", "st" to "0.000", "et" to len,
            "state" to "paused", "rt" to len, "len" to len, "final" to "1",
        )),
    )
}
