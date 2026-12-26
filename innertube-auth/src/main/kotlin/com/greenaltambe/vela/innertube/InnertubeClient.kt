package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.CallKind
import kotlinx.serialization.json.*

/** The website client identity every account call presents. Bundled in `innertube-web.json`; [override] wins when present. */
data class WebClient(val clientName: String, val clientVersion: String, val hl: String, val gl: String, val userAgent: String, val visitorData: String? = null, /** The viewer's offset from UTC, for pages that sort by day. */ val utcOffsetMinutes: Int? = null) {
    fun context(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", clientName); put("clientVersion", clientVersion); put("hl", hl); put("gl", gl)
            visitorData?.let { put("visitorData", it) }
            utcOffsetMinutes?.let { put("utcOffsetMinutes", it) }
        }
    }

    companion object {
        fun bundled(): WebClient = parse(WebClient::class.java.getResource("/innertube-web.json")!!.readText())
        fun parse(text: String): WebClient {
            val o = lenientJson.parseToJsonElement(text).jsonObject
            return WebClient(o["clientName"].string ?: "WEB", o["clientVersion"].string!!, o["hl"].string ?: "en", o["gl"].string ?: "US", o["userAgent"].string!!, o["visitorData"].string)
        }

        /** The client version the website currently ships, scraped from its `ytcfg` (the refresh path when the bundled one goes stale). */
        fun versionFrom(html: String): String? = Regex("\"INNERTUBE_CLIENT_VERSION\"\\s*:\\s*\"([0-9.]+)\"").find(html)?.groupValues?.get(1)
    }
}

/** The account's subscriptions; [complete] when the list was read to its end. */
class SubscriptionList(val channels: List<SubscribedChannelInfo>, val complete: Boolean)

/**
 * Account data and actions over youtubei, signed by an [AuthSession]. Returns parsed values; the JSON is navigated with
 * lenient path helpers, so a changed field loses that value rather than the call.
 */
class InnertubeClient(
    private val session: AuthSession,
    private val web: WebClient = WebClient.bundled(),
    private val base: String = "https://www.youtube.com/youtubei/v1",
) {
    /** [fieldMask] asks YouTube for those fields of the answer only. */
    fun call(endpoint: String, body: JsonObject = JsonObject(emptyMap()), kind: CallKind = CallKind.BROWSE, patience: kotlin.time.Duration = kotlin.time.Duration.ZERO, fieldMask: String? = null): JsonElement {
        val payload = buildJsonObject { put("context", web.context()); body.forEach { (k, v) -> put(k, v) } }
        val r = session.send(kind, "POST", "$base/$endpoint?prettyPrint=false", payload.toString(), extra = mapOf("Content-Type" to "application/json", "User-Agent" to web.userAgent) + listOfNotNull(fieldMask?.let { "X-Goog-FieldMask" to it }), patience = patience)
        val json = try { lenientJson.parseToJsonElement(r.body) } catch (e: Exception) { throw AuthFailure.Unparseable("not JSON (${r.body.length} chars)") }
        return json
    }

    /** A GET of one of YouTube's own reporting addresses (`playbackTracking`), signed like every other call. */
    fun ping(url: String) { session.send(CallKind.REPORT, "GET", url, extra = mapOf("User-Agent" to web.userAgent)) }

    /**
     * The signed-in player answer of a video, for its reporting addresses (`playbackTracking`) and length; its streams are not used.
     * [now] gives the `signatureTimestamp`, the day (counted from 1970) the web player was made. Without one, or with one months old, YouTube answers
     * "The page needs to be reloaded" and no addresses; today's day is accepted (measured 2026-12-23).
     */
    fun playerForReporting(videoId: String, now: kotlin.time.Instant): JsonElement = call("player", buildJsonObject {
        put("videoId", videoId); put("contentCheckOk", true); put("racyCheckOk", true)
        putJsonObject("playbackContext") { putJsonObject("contentPlaybackContext") { put("signatureTimestamp", now.epochSeconds / 86_400) } }
    }, kind = CallKind.REPORT)

    /** [patience]: how long a listing may wait for the governor's browse window to reopen (see [com.greenaltambe.vela.auth.AccountGovernor.call]). */
    fun browse(browseId: String, patience: kotlin.time.Duration = kotlin.time.Duration.ZERO): JsonElement = call("browse", buildJsonObject { put("browseId", browseId) }, patience = patience)
    fun continuation(token: String, patience: kotlin.time.Duration = kotlin.time.Duration.ZERO): JsonElement = call("browse", buildJsonObject { put("continuation", token) }, patience = patience)

    /** Who the cookies belong to. Throws [AuthFailure.LoggedOut] when the response is the signed-out menu. */
    fun accountInfo(): AccountInfo = InnertubeParsers.accountInfo(call("account/account_menu", kind = CallKind.SESSION_CHECK))
        ?: throw AuthFailure.LoggedOut("account menu has no active account")

    /**
     * Every channel the account really subscribes to, from the "All subscriptions" page (`FEchannels`), following continuations until
     * pages stop adding channels. NOT `FEsubscriptions`: for an account with no subscriptions that page shows ~120 SUGGESTED channels
     * (measured 2026-10-28), which would have been imported as if they were subscriptions.
     */
    fun subscriptions(maxPages: Int = 40): List<SubscribedChannelInfo> = subscriptionList(maxPages).channels

    /** [subscriptions], with whether the list was read to its end: only then may a channel that is missing be taken as unfollowed. */
    fun subscriptionList(maxPages: Int = 40): SubscriptionList {
        val out = LinkedHashMap<String, SubscribedChannelInfo>()
        fun list(complete: Boolean) = SubscriptionList(out.values.toList(), complete)
        var page = browse("FEchannels", LISTING_PATIENCE)
        var stale = 0
        repeat(maxPages) {
            val before = out.size
            val found = InnertubeParsers.channels(page)
            found.forEach { out.putIfAbsent(it.channelId, it) }
            // An account with no subscriptions still gets a continuation token here, and following it answers HTTP 500 (measured).
            if (out.isEmpty()) return list(true)
            // The page keeps offering a continuation after the real list has ended (it repeated the same channel 12 times): stop after two pages with nothing new.
            stale = if (out.size == before) stale + 1 else 0
            // A page with no channels at all may be one in a shape that is not understood, so it does not prove the end.
            if (stale >= 2) return list(found.isNotEmpty())
            val token = InnertubeParsers.continuationToken(page) ?: return list(found.isNotEmpty())
            // A server error on a later page keeps what was read: enough for adding, and marked as not the whole list.
            page = try { continuation(token, LISTING_PATIENCE) } catch (e: AuthFailure.Http) { if (e.code >= 500) return list(false) else throw e }
        }
        return list(false)
    }

    // ---- writes (always CallKind.WRITE: the governor's write budget, spacing, breaker and audit apply) ----

    private fun write(endpoint: String, body: JsonObject): JsonElement {
        val json = call(endpoint, body, CallKind.WRITE)
        InnertubeParsers.apiError(json)?.let { throw AuthFailure.Unparseable("the service refused: $it") }
        return json
    }

    // The three below are what youtube.com sends for its custom feeds (read from its script, tried on the test account 2026-11-29).

    /**
     * Sends [description] through one of YouTube's custom feed forms: the one behind "Add a custom feed" makes a feed, the one on a feed's own page
     * changes that feed. YouTube answers when it is done, which can take some seconds.
     */
    fun createCustomFeed(form: com.greenaltambe.vela.auth.CustomFeedForm, description: String): JsonElement = write("browse", buildJsonObject {
        put("continuation", form.token)
        putJsonObject("formData") {
            putJsonObject("browseTalk2recsFormData") {
                putJsonArray("selectedChipTokens") {}
                putJsonArray("userQueries") { addJsonObject { put("userQuery", description); put("userQueryToken", "") } }
                putJsonArray("submittedStepIds") { form.stepIds.forEach { add(it) } }
            }
        }
    })

    fun renameCustomFeed(params: String, formId: String, name: String): JsonElement = write("submit_form", buildJsonObject {
        putJsonObject("formData") { putJsonObject("customFeedFormData") { put("updatedFeedName", name) } }
        putJsonObject("submitBehavior") { put("submitAction", "SUBMIT_ACTION_SUBMISSION"); put("allFields", true) }
        put("params", params)
        put("submitFormId", formId)
    })

    fun deleteCustomFeed(deleteToken: String): JsonElement = feedback(deleteToken)

    /** Sends one of YouTube's feedback commands ("Not interested", "Remove from watch history"), as its menus do; the answer says whether it was taken. */
    fun feedback(token: String): JsonElement = write("feedback", buildJsonObject {
        putJsonArray("feedbackTokens") { add(token) }
        put("isFeedbackTokenUnencrypted", false); put("shouldMerge", false)
    })

    fun subscribe(channelId: String) { write("subscription/subscribe", buildJsonObject { putJsonArray("channelIds") { add(channelId) }; put("params", "EgIIAhgA") }) }
    /** Sets the bell of a subscribed channel on YouTube (the same call as the bell menu on youtube.com). */
    fun setBell(channelId: String, level: com.greenaltambe.vela.data.NotifyLevel) {
        write("notification/modify_channel_preference", buildJsonObject { put("params", InnertubeParsers.bellParams(channelId, level)) })
    }
    fun unsubscribe(channelId: String) { write("subscription/unsubscribe", buildJsonObject { putJsonArray("channelIds") { add(channelId) }; put("params", "CgIIAhgA") }) }

    /** Like, dislike, or remove the rating. */
    fun rate(videoId: String, rating: Rating) {
        write(when (rating) { Rating.LIKE -> "like/like"; Rating.DISLIKE -> "like/dislike"; Rating.NONE -> "like/removelike" },
            buildJsonObject { putJsonObject("target") { put("videoId", videoId) } })
    }

    /** [playlistId] may be "WL" (Watch Later) or "LL" (Liked videos). */
    fun addToPlaylist(playlistId: String, videoId: String) = editPlaylist(playlistId, buildJsonObject { put("action", "ACTION_ADD_VIDEO"); put("addedVideoId", videoId) })
    /** Several videos in one request (`actions` takes a list). Throws like a single add when YouTube refuses. */
    fun addManyToPlaylist(playlistId: String, videoIds: List<String>) {
        if (videoIds.isEmpty()) return
        val r = write("browse/edit_playlist", buildJsonObject { put("playlistId", playlistId); putJsonArray("actions") { videoIds.forEach { v -> add(buildJsonObject { put("action", "ACTION_ADD_VIDEO"); put("addedVideoId", v) }) } } })
        val status = r["status"].string
        if (status != null && status != "STATUS_SUCCEEDED") throw AuthFailure.Unparseable("playlist edit answered $status")
    }
    fun removeFromPlaylist(playlistId: String, videoId: String) = editPlaylist(playlistId, buildJsonObject { put("action", "ACTION_REMOVE_VIDEO_BY_VIDEO_ID"); put("removedVideoId", videoId) })
    fun renamePlaylist(playlistId: String, title: String) = editPlaylist(playlistId, buildJsonObject { put("action", "ACTION_SET_PLAYLIST_NAME"); put("playlistName", title) })

    private fun editPlaylist(playlistId: String, action: JsonObject) {
        val r = write("browse/edit_playlist", buildJsonObject { put("playlistId", playlistId); putJsonArray("actions") { add(action) } })
        val status = r["status"].string
        if (status != null && status != "STATUS_SUCCEEDED") throw AuthFailure.Unparseable("playlist edit answered $status")
    }

    /** A new private playlist; returns its id. */
    fun createPlaylist(title: String, privacy: String = "PRIVATE"): String {
        val r = write("playlist/create", buildJsonObject { put("title", title); put("privacyStatus", privacy) })
        return r["playlistId"].string ?: throw AuthFailure.Unparseable("create playlist answered no playlist id")
    }

    /** YouTube's "Save to library" on somebody else's playlist, and its removal (measured 2026-11-25: the like endpoints with a playlist as target). */
    fun savePlaylist(playlistId: String) { write("like/like", buildJsonObject { putJsonObject("target") { put("playlistId", playlistId) } }) }
    fun unsavePlaylist(playlistId: String) { write("like/removelike", buildJsonObject { putJsonObject("target") { put("playlistId", playlistId) } }) }

    fun deletePlaylist(playlistId: String) { write("playlist/delete", buildJsonObject { put("playlistId", playlistId) }) }

    // ---- reads ----

    /** The profiles (channels) of the signed-in account; the throwaway account answered one selected profile with a datasyncId and a token. */
    fun profiles(): List<ProfileInfo> = InnertubeParsers.profiles(call("account/accounts_list", patience = LISTING_PATIENCE))

    /** The viewer's rating of a video, from the watch page data (`likeStatus`); null when the response has none. */
    fun rating(videoId: String): Rating? = InnertubeParsers.rating(call("next", buildJsonObject { put("videoId", videoId) }))

    /** Whether the account subscribes to the channel, from the channel page's subscription state entity; null when the page has none. The subscriptions feed itself is not stable enough to answer this. */
    /** The account's notification inbox (youtube.com's bell), newest first: one call, about 20 kB (measured). */
    fun notificationInbox(): List<InboxItem> =
        InnertubeParsers.notificationInbox(call("notification/get_notification_menu", buildJsonObject { put("notificationsMenuRequestType", "NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX") }))

    fun isSubscribed(channelId: String): Boolean? = InnertubeParsers.subscribed(browse(channelId))

    /** The account's playlists (the library's "playlists" shelf), including Watch Later and Liked when the page lists them. */
    fun playlists(maxPages: Int = 5): List<AccountPlaylistInfo> {
        val out = LinkedHashMap<String, AccountPlaylistInfo>()
        var page = browse("FEplaylist_aggregation", LISTING_PATIENCE)
        repeat(maxPages) {
            InnertubeParsers.playlists(page).forEach { out.putIfAbsent(it.id, it) }
            val token = InnertubeParsers.continuationToken(page) ?: return out.values.toList()
            page = continuation(token, LISTING_PATIENCE)
        }
        return out.values.toList()
    }

    /** One playlist's videos ("WL", "LL" or a playlist id), following continuations. */
    fun playlistVideos(playlistId: String, maxPages: Int = 10): List<AccountPlaylistVideo> = playlistListing(playlistId, maxPages).first

    /**
     * The videos and whether the list was read whole: false when [maxPages] ran out, a further page did not come, or an entry could not be read.
     * A playlist holds up to 5000 videos, about 50 pages. An answer that shows no videos where there should be some throws: it is a failed read,
     * never an empty playlist.
     */
    fun playlistListing(playlistId: String, maxPages: Int = 60): Pair<List<AccountPlaylistVideo>, Boolean> =
        readPlaylist(playlistId, maxPages).let { it.videos to it.complete }

    /** [playlistListing] with the first page as it came, which says whose the playlist is. */
    fun readPlaylist(playlistId: String, maxPages: Int = 60): PlaylistReading {
        val out = LinkedHashMap<String, AccountPlaylistVideo>()
        val answer = browse("VL$playlistId", LISTING_PATIENCE)
        // A signed-out page would show everybody's playlist as unsaved: it is no answer about the account.
        if (InnertubeParsers.isSignedOutPage(answer)) throw AuthFailure.LoggedOut("the playlist is the signed-out page")
        var page = PlaylistPageParser.first(answer)
        PlaylistPageParser.refusal(page)?.let { throw AuthFailure.Unparseable(it) }
        // It says it is empty: whatever else is on the page is not its videos.
        if (page.entries.isEmpty() && page.statedCount == 0) return PlaylistReading(emptyList(), true, answer)
        var pages = 1
        var unread = 0
        while (true) {
            page.videos.forEach { out.putIfAbsent(it.videoId, it) }
            unread += page.unread
            val token = page.next ?: return PlaylistReading(out.values.toList(), unread == 0, answer)
            if (pages++ >= maxPages) return PlaylistReading(out.values.toList(), false, answer)
            page = PlaylistPageParser.more(continuation(token, LISTING_PATIENCE))
            if (!page.recognised) return PlaylistReading(out.values.toList(), false, answer)
        }
    }
}

/** One playlist read to its end ([complete]), and the first page it came on. */
class PlaylistReading(val videos: List<AccountPlaylistVideo>, val complete: Boolean, val firstPage: JsonElement)

/** A sync/listing may wait this long for the browse budget (6 calls a minute by default) rather than fail halfway. */
private val LISTING_PATIENCE = kotlin.time.Duration.parse("70s")

typealias Rating = com.greenaltambe.vela.auth.VideoRating
