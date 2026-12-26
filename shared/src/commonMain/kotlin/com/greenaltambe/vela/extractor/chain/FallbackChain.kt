package com.greenaltambe.vela.extractor.chain

import com.greenaltambe.vela.core.settings.AccountFallbackMode
import com.greenaltambe.vela.privacy.isPrivateRequest
import com.greenaltambe.vela.auth.Redaction
import com.greenaltambe.vela.extractor.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What a call is for, so the account can be kept to the operations the user allowed. Search, comments, trending, related and feeds are never account operations. */
enum class AccountOp { PLAYBACK, DETAILS, CHANNELS, FEED, NEVER }

/**
 * Tries [tiers] in order and returns the first success. Tiers that recently failed for a tier-health reason
 * are skipped while a remembered route to a working tier is live. Every attempt lands in [log].
 */
class FallbackChain(
    private val tiers: List<ExtractorTier>,
    private val accountMode: () -> AccountFallbackMode,
    private val log: DiagnosticsLog,
    private val clock: Clock = Clock.System,
    memoryTtl: Duration = 15.minutes,
    /**
     * The active account as the chain may name it (a label such as `google:ab12cd`, never a name or e-mail), or null when
     * nobody is signed in. Left at its default (null provider) the chain is not account-aware and tries every tier.
     * When it is set, a change of label clears the tier memory (what worked for one account says nothing about another).
     */
    private val signedInAccount: (() -> String?)? = null,
    /**
     * The order tiers are tried in, as data (see [TierOrder]). Null keeps the order of [tiers] as given. Whatever the list says,
     * the account tier is never moved before an anonymous tier unless the mode is ALWAYS.
     */
    private val tierOrder: (() -> List<TierId>)? = null,
    /** Why the active account must not be used right now ("account cooling down until 14:05 UTC"), or null. */
    private val accountPaused: () -> String? = { null },
    /** Which operations the account may serve (policy settings). Default: all, so a chain built without policy keeps its old behaviour. */
    private val accountMayServe: (AccountOp) -> Boolean = { true },
    /** Environment facts worth showing when a tier failed or is missing ("yt-dlp 2026.08.19 is too old", "no JavaScript runtime"). */
    private val tierHint: (TierId) -> String? = { null },
    /** The "allow age-restricted videos" setting. When off, the first tier that reports an age restriction ends the request: the account and yt-dlp are never asked. */
    private val allowAgeRestricted: () -> Boolean = { true },
    /** The app-wide incognito switch, for requests that do not say they are incognito themselves (background jobs): the account is not asked. */
    private val incognitoNow: () -> Boolean = { false },
    /** How long an anonymous source may keep someone waiting before the next one is asked as well (see [Waiting]). */
    private val slowAfter: Duration = 5.seconds,
) : Extractor {
    private val memory = TierMemory(clock, memoryTtl)
    /** Anonymous tiers that answered SIGN_IN_REQUIRED recently: when one does so again the chain goes straight to the account. */
    private val signInFailures = HashMap<TierId, kotlin.time.Instant>()
    private val ttl = memoryTtl
    private var memoryOwner: String? = signedInAccount?.invoke()

    /** True when a tier that serves comments honours the sort (only the NewPipe tier serves comments at all; yt-dlp answers "not supported" and the chain moves on). */
    override val capabilities: ExtractorCapabilities
        get() = ExtractorCapabilities(
            supportsCommentSort = tiers.any { it.capabilities.supportsCommentSort },
            channelTabs = tiers.any { it.capabilities.channelTabs },
            channelTabFilters = tiers.any { it.capabilities.channelTabFilters },
            shortsFeed = tiers.any { it.capabilities.shortsFeed },
            playlistDetails = tiers.any { it.capabilities.playlistDetails },
        )

    override suspend fun search(query: String, continuation: String?) =
        run("search($query${page(continuation)})", AccountOp.NEVER, watched = continuation == null) { it.search(query, continuation) }
    override suspend fun searchChannels(query: String, continuation: String?) =
        run("searchChannels($query${page(continuation)})", AccountOp.NEVER, watched = continuation == null) { it.searchChannels(query, continuation) }
    override suspend fun searchPlaylists(query: String, continuation: String?) =
        run("searchPlaylists($query${page(continuation)})", AccountOp.NEVER, watched = continuation == null) { it.searchPlaylists(query, continuation) }
    override suspend fun videoInfo(videoId: String) = run("videoInfo($videoId)", AccountOp.DETAILS, watched = true) { it.videoInfo(videoId) }
    override suspend fun duration(videoId: String) = run("duration($videoId)", AccountOp.DETAILS) { it.duration(videoId) }
    override suspend fun streams(videoId: String) = run("streams($videoId)", AccountOp.PLAYBACK, watched = true) { it.streams(videoId) }
    override suspend fun channel(channelId: String) = run("channel($channelId)", AccountOp.CHANNELS, watched = true) { it.channel(channelId) }
    override suspend fun channelVideos(channelId: String, continuation: String?) =
        run("channelVideos($channelId${page(continuation)})", AccountOp.CHANNELS, watched = continuation == null) { it.channelVideos(channelId, continuation) }
    override suspend fun comments(videoId: String, sort: CommentSort, continuation: String?) =
        run("comments($videoId${page(continuation)})", AccountOp.NEVER, watched = continuation == null) { it.comments(videoId, sort, continuation) }
    override suspend fun replies(videoId: String, commentId: String, continuation: String?) =
        run("replies($videoId/$commentId${page(continuation)})", AccountOp.NEVER) { it.replies(videoId, commentId, continuation) }

    override suspend fun suggestions(query: String) = run("suggestions", AccountOp.NEVER) { it.suggestions(query) }
    override suspend fun trending(continuation: String?) = run("trending(${page(continuation)})", AccountOp.FEED) { it.trending(continuation) }
    override suspend fun kiosk(kioskId: String, continuation: String?) = run("kiosk($kioskId${page(continuation)})", AccountOp.NEVER, watched = continuation == null) { it.kiosk(kioskId, continuation) }
    override suspend fun videoChannels(videoId: String) = run("videoChannels($videoId)", AccountOp.NEVER) { it.videoChannels(videoId) }
    override suspend fun related(videoId: String) = run("related($videoId)", AccountOp.NEVER, watched = true) { it.related(videoId) }
    override suspend fun channelVideosSorted(channelId: String, sort: ChannelVideoSort, continuation: String?) =
        run("channelVideosSorted($channelId, $sort${page(continuation)})", AccountOp.CHANNELS) { it.channelVideosSorted(channelId, sort, continuation) }
    override suspend fun channelShorts(channelId: String, continuation: String?) =
        run("channelShorts($channelId${page(continuation)})", AccountOp.CHANNELS, watched = continuation == null) { it.channelShorts(channelId, continuation) }
    override suspend fun shortsFeed(seed: String?, continuation: String?) =
        run("shortsFeed(${if (seed != null) "seeded" else "new"}${page(continuation)})", AccountOp.NEVER, watched = continuation == null) { it.shortsFeed(seed, continuation) }
    override suspend fun channelLive(channelId: String, continuation: String?) =
        run("channelLive($channelId${page(continuation)})", AccountOp.CHANNELS, watched = continuation == null) { it.channelLive(channelId, continuation) }
    override suspend fun channelPlaylists(channelId: String, continuation: String?) =
        run("channelPlaylists($channelId${page(continuation)})", AccountOp.CHANNELS, watched = continuation == null) { it.channelPlaylists(channelId, continuation) }
    override suspend fun playlistVideos(playlistId: String, continuation: String?) =
        run("playlistVideos($playlistId${page(continuation)})", AccountOp.NEVER) { it.playlistVideos(playlistId, continuation) }
    /**
     * The source that reads the whole page is asked first, whatever the tier order; a later page goes back to the source that issued its token.
     * A page one source cannot read says nothing about that source's health for playing videos, so nothing is remembered from it.
     */
    override suspend fun playlistPage(playlistId: String, continuation: String?): ExtractorResult<PlaylistContents> {
        val native = continuation == null || ContinuationToken.unwrap(ContinuationToken.NATIVE_PLAYLIST, continuation) != null
        var absent: ExtractorError? = null
        val result = run("playlistPage($playlistId${page(continuation)})", AccountOp.NEVER, first = if (native) ({ it.playlistDetails }) else null, remember = false) { source ->
            source.playlistPage(playlistId, continuation).also { r ->
                val error = (r as? ExtractorResult.Failure)?.error
                if (source.capabilities.playlistDetails && error is ExtractorError.Unplayable && error.message != NOT_SUPPORTED) absent = error
            }
        }
        // "The playlist does not exist" is the full reader's to say: another source may only report that it could not make sense of the answer.
        val failure = (result as? ExtractorResult.Failure)?.error
        val said = absent
        return if (said != null && (failure?.reason == FailureReason.PARSE_FAILURE || failure?.reason == FailureReason.UNPLAYABLE)) ExtractorResult.Failure(said) else result
    }
    override suspend fun recentUploads(channelId: String) = run("recentUploads($channelId)", AccountOp.NEVER) { it.recentUploads(channelId) }
    override suspend fun channelLanding(channelId: String) =
        run("channelLanding($channelId)", AccountOp.CHANNELS, watched = true) { it.channelLanding(channelId) }
    override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?) =
        run(
            "channelTab($channelId, ${tab.kind}${page(continuation)})", AccountOp.CHANNELS,
            // The full reader is asked first, but a token that is not its own goes straight to the simpler sources that issued it.
            first = if (continuation != null && !continuation.startsWith("n1:")) ({ !it.channelTabFilters }) else null,
        ) { it.channelTab(channelId, tab, filterOption, continuation) }
    override suspend fun channelTabByContinuation(token: String) =
        run("channelTabByContinuation(more)", AccountOp.CHANNELS) { it.channelTabByContinuation(token) }
    override suspend fun channelAbout(channelId: String, token: String?) =
        run("channelAbout($channelId)", AccountOp.CHANNELS, watched = true) { it.channelAbout(channelId, token) }
    override suspend fun channelSearch(channelId: String, query: String, continuation: String?) =
        run("channelSearch($channelId, $query${page(continuation)})", AccountOp.CHANNELS) { it.channelSearch(channelId, query, continuation) }
    override suspend fun postDetail(browseParams: String) =
        run("postDetail", AccountOp.CHANNELS) { it.postDetail(browseParams) }

    private fun page(continuation: String?) = if (continuation == null) "" else ", more"

    @Volatile private var lastStreamsTier: TierId? = null

    /** Tries the tiers other than the one that served streams last first; if they all fail, that one is tried too. */
    override suspend fun streamsPreferringOther(videoId: String): ExtractorResult<StreamSet> {
        val last = lastStreamsTier ?: return streams(videoId)
        log.record(TierAttempt(if (isPrivateRequest()) hidden("streams()") else "streams($videoId)", last, AttemptOutcome.NOTE, null, "stream kept buffering; preferring another source", Duration.ZERO, clock.now()))
        return run("streams($videoId)", AccountOp.PLAYBACK, avoid = setOf(last)) { it.streams(videoId) }
    }

    private suspend fun <T> run(
        asked: String,
        op: AccountOp,
        avoid: Set<TierId> = emptySet(),
        /** Tiers with this capability are tried before the others. */
        first: ((ExtractorCapabilities) -> Boolean)? = null,
        /** Whether success and failure here say anything about the tier for later requests. */
        remember: Boolean = true,
        /** Someone is looking at an empty place until this answers, and any source may answer it: a slow source does not hold up the next one. */
        watched: Boolean = false,
        call: suspend (Extractor) -> ExtractorResult<T>,
    ): ExtractorResult<T> {
        // An incognito request: the account is never asked, and the log gets neither what was asked for nor the error text (it names the video).
        val incognito = isPrivateRequest()
        val subject = if (incognito) hidden(asked) else asked
        val account = signedInAccount?.invoke()
        if (signedInAccount != null && account != memoryOwner) { memory.clear(); memoryOwner = account }
        val skips = HashMap<TierId, String>()
        val ordered = candidateTiers(subject, account, op, skips, incognito)
        val all = if (first == null) ordered else ordered.sortedByDescending { first(it.extractor.capabilities) }
        // Preferred order for a retry: the others first, the avoided tier last (never dropped).
        val candidates = if (avoid.isEmpty()) all else all.filter { it.id !in avoid } + all.filter { it.id in avoid }
        var signInSeen = false
        if (candidates.isEmpty()) {
            return ExtractorResult.Failure(ExtractorError.Unplayable("No extractor tier available"))
        }
        val available = candidates.mapTo(HashSet()) { it.id }
        val routes = candidates.associate { it.id to memory.routeAround(it.id, available) }
        val routed = candidates.filter { routes.getValue(it.id) == null }
        // If memory would hide everything, ignore it rather than fail without trying.
        val toTry = routed.ifEmpty { candidates }
        for (tier in candidates - toTry.toSet()) {
            val route = routes.getValue(tier.id)!!
            record(subject, tier.id, AttemptOutcome.SKIPPED, route.reason, "Remembered ${route.workedTier} worked after ${route.reason}", Duration.ZERO)
        }

        val failures = mutableListOf<Pair<TierId, ExtractorError>>()
        // Details are for the account only when the setting says so, or when the anonymous tiers were told to sign in (their IP is bot-checked): then nothing else can answer.
        val detailsNeedSignIn = op == AccountOp.DETAILS && !accountMayServe(op)
        /** Takes note of [tier]'s answer; what it returns is the answer to the whole request, null means the next source is asked. */
        fun settle(tier: ExtractorTier, result: ExtractorResult<T>, took: Duration): ExtractorResult<T>? {
            when (result) {
                is ExtractorResult.Success -> {
                    signInFailures.remove(tier.id)
                    if (subject.startsWith("streams(")) lastStreamsTier = tier.id
                    record(subject, tier.id, AttemptOutcome.SUCCESS, null, servedDetail(tier, account, result.value), took)
                    if (op != AccountOp.CHANNELS && remember) {
                        failures.filter { (_, e) -> e.reason.isTierHealthIssue && !VideoVerdict.matches(e.message) }
                            .forEach { (failed, e) -> memory.remember(failed, e.reason, tier.id) }
                    }
                    return result
                }
                is ExtractorResult.Failure -> {
                    record(subject, tier.id, AttemptOutcome.FAILED, result.error.reason, if (incognito) null else account?.takeIf { tier.id == TierId.AUTHENTICATED }?.let { "account $it: " }.orEmpty() + result.error.message, took)
                    // "Not supported" says nothing about how the tier is doing.
                    if (remember && result.error.reason != FailureReason.TOKEN_NOT_MINE && result.error.reason != FailureReason.TOKEN_EXPIRED && result.error.message != NOT_SUPPORTED) {
                        memory.forgetWorked(tier.id)
                    }
                    if (result.error is ExtractorError.TokenNotMine) {
                        // A token for another tier must never be forwarded to subsequent tiers
                        return result
                    }
                    if (result.error.reason == FailureReason.SIGN_IN_REQUIRED && tier.id != TierId.AUTHENTICATED) { signInSeen = true; signInFailures[tier.id] = clock.now() }
                    failures += tier.id to result.error
                    if (AgeText.matches(result.error.message) && !allowAgeRestricted()) {
                        record(subject, tier.id, AttemptOutcome.NOTE, null, "age-restricted and disabled in settings; no other source tried", Duration.ZERO)
                        return ExtractorResult.Failure(ExtractorError.AgeRestrictedDisabled())
                    }
                    return null
                }
            }
        }

        val queue = toTry.toMutableList()
        val waiting = Waiting(call, slowAfter)
        try {
            while (queue.isNotEmpty() || waiting.any) {
                // The account is a last resort: it is not asked while an anonymous source may still answer.
                if (queue.isEmpty() || (waiting.any && queue.first().id == TierId.AUTHENTICATED)) {
                    val late = waiting.next()
                    settle(late.tier, late.result, late.took)?.let { return it }
                    continue
                }
                // Age-restricted: YouTube wants a sign-in for it, so the other anonymous sources only add their waiting time. They are still there if the account fails.
                if (!(detailsNeedSignIn && !signInSeen) && failures.any { (id, e) -> id != TierId.AUTHENTICATED && AgeText.matches(e.message) }) {
                    queue.indexOfFirst { it.id == TierId.AUTHENTICATED }.takeIf { it > 0 }?.let { queue.add(0, queue.removeAt(it)); continue }
                }
                val tier = queue.removeAt(0)
                if (tier.id == TierId.AUTHENTICATED && detailsNeedSignIn && !signInSeen) {
                    record(subject, tier.id, AttemptOutcome.SKIPPED, null, "The account is not used for this unless the other tiers ask for a sign-in", Duration.ZERO)
                    continue
                }
                if (signInSeen && tier.id != TierId.AUTHENTICATED && queue.any { it.id == TierId.AUTHENTICATED } &&
                    signInFailures[tier.id]?.let { clock.now() - it < ttl } == true
                ) {
                    record(subject, tier.id, AttemptOutcome.SKIPPED, FailureReason.SIGN_IN_REQUIRED, "Failed the same way recently; going to the account", Duration.ZERO)
                    continue
                }
                if (watched && tier.id != TierId.AUTHENTICATED) {
                    val answer = waiting.ask(tier, mayMoveOn = queue.isNotEmpty())
                    if (answer == null) record(subject, tier.id, AttemptOutcome.NOTE, null, "no answer after $slowAfter; asking the next source as well", Duration.ZERO)
                    else settle(answer.tier, answer.result, answer.took)?.let { return it }
                } else {
                    val start = clock.now()
                    val result = attempt(tier, call)
                    settle(tier, result, clock.now() - start)?.let { return it }
                }
            }
        } finally { waiting.stop() }
        return ExtractorResult.Failure(composeFailure(failures, skips[TierId.AUTHENTICATED]))
    }

    private suspend fun <T> attempt(tier: ExtractorTier, call: suspend (Extractor) -> ExtractorResult<T>): ExtractorResult<T> = try {
        call(tier.extractor)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ExtractorResult.Failure(ExtractorError.ParseFailure(e.message ?: "Unexpected error", e))
    }

    private class Answer<T>(val tier: ExtractorTier, val result: ExtractorResult<T>, val took: Duration)

    /**
     * The sources asked for one request that have not answered yet. A source that hangs would hold the request for up to a minute (its own time limit), so
     * after [patience] the next one is asked too, and whichever answers first is used. They run outside the caller's job, because a blocking read cannot be
     * cancelled at once and must not hold up the answer that is there; [stop] ends them.
     */
    private inner class Waiting<T>(private val call: suspend (Extractor) -> ExtractorResult<T>, private val patience: Duration) {
        private val asked = mutableListOf<Deferred<Answer<T>>>()
        val any get() = asked.isNotEmpty()

        /** Asks [tier]. The first answer of any source asked so far, or null when none came in time and there is another to ask ([mayMoveOn]). */
        suspend fun ask(tier: ExtractorTier, mayMoveOn: Boolean): Answer<T>? {
            // The caller's context without its job: the incognito mark and the dispatcher come along.
            val scope = CoroutineScope(currentCoroutineContext() + SupervisorJob())
            asked += scope.async(start = CoroutineStart.UNDISPATCHED) { val start = clock.now(); val result = attempt(tier, call); Answer(tier, result, clock.now() - start) }
            return first(if (mayMoveOn) patience else null)
        }

        suspend fun next(): Answer<T> = first(null)!!

        @OptIn(ExperimentalCoroutinesApi::class)
        private suspend fun first(limit: Duration?): Answer<T>? {
            val done = select<Deferred<Answer<T>>?> {
                asked.forEach { one -> one.onJoin { one } }
                if (limit != null) onTimeout(limit) { null }
            } ?: return null
            asked -= done
            return done.await()
        }

        fun stop() = asked.forEach { it.cancel() }
    }

    /**
     * Keeps the last tier's own error unless a tier said sign-in or age: then the answer names each tier's reason, what the
     * account did, and the environment hints, because "UNPLAYABLE: ERROR: [youtube]..." tells the viewer nothing.
     */
    private fun composeFailure(inOrder: List<Pair<TierId, ExtractorError>>, accountSkip: String?): ExtractorError {
        val failures = inOrder.sortedBy { it.first == TierId.AUTHENTICATED } // the account may have been asked before the others
        val age = failures.any { (_, e) -> AgeText.matches(e.message) }
        // The last tier that could actually try: "not supported" from a later one would hide why the request failed.
        if (!age && failures.none { (_, e) -> e.reason == FailureReason.SIGN_IN_REQUIRED }) return (failures.lastOrNull { (_, e) -> e.message != NOT_SUPPORTED } ?: failures.last()).second
        val ids = tiers.mapTo(HashSet()) { it.id }
        val anonymous = failures.filter { it.first != TierId.AUTHENTICATED }
        val tried = failures.firstOrNull { it.first == TierId.AUTHENTICATED }
        val status = when {
            tried != null -> AccountStatus.TRIED
            TierId.AUTHENTICATED !in ids -> AccountStatus.NO_ACCOUNT_TIER
            accountSkip == null -> AccountStatus.TRIED
            accountSkip == INCOGNITO_SKIP -> AccountStatus.DISABLED
            accountSkip.startsWith("No signed-in") -> AccountStatus.SIGNED_OUT
            accountSkip.startsWith("Account fallback") || accountSkip.startsWith("The account is not used") -> AccountStatus.DISABLED
            else -> AccountStatus.PAUSED
        }
        val hints = TierId.entries.mapNotNull(tierHint).toMutableList()
        if (age && TierId.YT_DLP !in ids && hints.none { it.contains("yt-dlp") }) hints += "No tier on this device can play age-restricted videos without an account yet"
        val named = anonymous.joinToString(", ") { (id, e) -> "${tierName(id)} (${shortReason(e)})" }
        val accountSentence = when (status) {
            AccountStatus.PAUSED -> "The account is paused: ${accountSkip!!.replaceFirstChar { it.lowercase() }}."
            AccountStatus.SIGNED_OUT -> "No account is signed in."
            AccountStatus.DISABLED -> if (accountSkip == INCOGNITO_SKIP) "Incognito does not use your account." else "Playing through the account is turned off."
            AccountStatus.NO_ACCOUNT_TIER -> "Playing through an account is not available on this device yet."
            AccountStatus.TRIED -> "The account also failed (${tried?.second?.let(::shortReason) ?: "no answer"})."
        }
        val message = (if (age) "Age-restricted" else "Sign-in required") + ": " +
            (if (named.isEmpty()) "no anonymous tier answered" else "anonymous tiers failed — $named") + ". $accountSentence" +
            hints.joinToString("") { " $it." }
        return TiersFailed(
            message = Redaction.redact(message),
            tiers = failures.map { (id, e) -> TierFailure(tierName(id), e.reason, shortReason(e)) },
            account = status, accountDetail = accountSkip, ageRestricted = age, hints = hints,
        )
    }

    private fun tierName(id: TierId) = when (id) {
        TierId.ANONYMOUS -> "NewPipe"; TierId.AUTHENTICATED -> "account"; TierId.ALT_CLIENT -> "alt client"; TierId.YT_DLP -> "yt-dlp"
    }

    private fun shortReason(e: ExtractorError): String = when {
        AgeText.matches(e.message) -> "age-restricted"
        e.reason == FailureReason.SIGN_IN_REQUIRED -> "sign-in required"
        e.reason == FailureReason.RATE_LIMITED -> "rate limited"
        e.reason == FailureReason.BLOCKED -> "blocked"
        e.reason == FailureReason.CAPTCHA -> "captcha required"
        e.reason == FailureReason.NETWORK -> "network error"
        e.reason == FailureReason.TIER_UNAVAILABLE -> "unavailable: " + brief(e.message)
        "Requested format is not available" in e.message -> "no playable format"
        else -> brief(e.message)
    }

    /** A source's own message for a one-line mention: without yt-dlp's "ERROR: [youtube] id:" lead, cut between words and marked when cut. */
    private fun brief(message: String, limit: Int = 80): String {
        val text = message.replace(ERROR_LEAD, "")
        if (text.length <= limit) return text
        val cut = text.take(limit)
        return cut.substringBeforeLast(' ', cut).trimEnd(' ', ',', '.', ';', ':') + "…"
    }

    /** What served a request: the account (if it did), the exact client/profile when the result names one, and the code version behind the tier. */
    private fun servedDetail(tier: ExtractorTier, account: String?, value: Any?): String? =
        listOfNotNull(
            account?.takeIf { tier.id == TierId.AUTHENTICATED }?.let { "account $it" },
            (value as? StreamSet)?.client?.let { "client $it" },
            tier.version,
        ).joinToString("; ").ifEmpty { null }

    /** Applies the account fallback setting: drops or promotes the authenticated tier. */
    /** "streams(abc123)" as the log may show it for an incognito request: "streams(incognito)". */
    private fun hidden(subject: String) = if ('(' in subject) subject.substringBefore('(') + "(incognito)" else subject

    private fun candidateTiers(subject: String, account: String?, op: AccountOp, skips: MutableMap<TierId, String>, incognito: Boolean): List<ExtractorTier> {
        val mode = accountMode()
        var usable = tiers.filter { tier ->
            val why = if (tier.id != TierId.AUTHENTICATED) null else when {
                incognito || incognitoNow() -> INCOGNITO_SKIP
                op == AccountOp.NEVER || (!accountMayServe(op) && op != AccountOp.DETAILS) -> "The account is not used for this"
                signedInAccount != null && account == null -> "No signed-in account"
                mode == AccountFallbackMode.NEVER -> "Account fallback is set to never"
                else -> accountPaused()
            }
            (why == null).also { keep -> if (!keep) { skips[tier.id] = why!!; record(subject, tier.id, AttemptOutcome.SKIPPED, null, why, Duration.ZERO) } }
        }
        tierOrder?.let { order ->
            val rank = TierOrder.sanitize(order(), mode)
            usable = usable.sortedBy { rank.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        }
        if (op == AccountOp.CHANNELS && usable.any { it.capabilities.channelTabFilters }) {
            usable = usable.sortedByDescending { if (it.capabilities.channelTabFilters) 1 else 0 }
        }
        return if (mode == AccountFallbackMode.ALWAYS) usable.sortedBy { if (it.id == TierId.AUTHENTICATED) 0 else 1 } else usable
    }

    private fun record(
        subject: String,
        tier: TierId,
        outcome: AttemptOutcome,
        reason: FailureReason?,
        detail: String?,
        duration: Duration,
    ) = log.record(TierAttempt(subject, tier, outcome, reason, detail?.let(Redaction::redact), duration, clock.now()))

    private companion object {
        const val INCOGNITO_SKIP = "Incognito: the account is not used"
        val ERROR_LEAD = Regex("""^ERROR: \[[^\]]+] [^ :]+: """)
    }
}

/** Tier messages that mean "age gate" (NewPipe, yt-dlp and the player API each word it differently). */
internal object AgeText {
    private val needles = listOf("age-restricted", "age restricted", "confirm your age", "inappropriate for some users")
    fun matches(message: String) = needles.any { message.contains(it, ignoreCase = true) }
}

/**
 * Messages that are about the video asked for (age-restricted, private, for members, not in this country, gone), whatever [FailureReason] they came with:
 * the player API answers "sign in" both for these and when it takes the viewer for a bot. They say nothing about how the source would do with the next
 * video, so [FallbackChain] does not remember them; it did, and one age-restricted video sent every other one past NewPipe for a quarter of an hour.
 */
internal object VideoVerdict {
    private val needles = listOf(
        "video is private", "private video", "members-only", "members only", "join this channel", "in your country", "video unavailable",
        "video is unavailable", "video is not available", "has been removed", "no longer available",
    )
    fun matches(message: String) = AgeText.matches(message) || needles.any { message.contains(it, ignoreCase = true) }
}
