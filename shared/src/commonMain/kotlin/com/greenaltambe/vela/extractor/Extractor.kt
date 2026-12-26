package com.greenaltambe.vela.extractor

/**
 * All YouTube access goes through this interface so breakage is fixed in one layer.
 *
 * Continuation tokens are opaque and only valid with the tier that issued them; a tier handed a token from another
 * tier fails with [ExtractorError.Unplayable] ([ContinuationToken.FOREIGN_MESSAGE]) rather than guessing.
 */
/** The orders YouTube offers for a channel's videos. */
enum class ChannelVideoSort { LATEST, POPULAR, OLDEST }

interface Extractor {
    val capabilities: ExtractorCapabilities get() = ExtractorCapabilities()

    suspend fun search(query: String, continuation: String? = null): ExtractorResult<Page<VideoSummary>>
    suspend fun videoInfo(videoId: String): ExtractorResult<VideoInfo>
    suspend fun streams(videoId: String): ExtractorResult<StreamSet>

    /** Only how long the video is, in seconds (0 when it has no length, such as a live stream), for lists whose source leaves it out. Tiers that can ask for less than the whole page do. */
    suspend fun duration(videoId: String): ExtractorResult<Long> = videoInfo(videoId).map { it.durationSeconds }

    /** Like [streams], but asks for a different source than the one that served this video last (a stream that keeps buffering). Single-source extractors just resolve again. */
    suspend fun streamsPreferringOther(videoId: String): ExtractorResult<StreamSet> = streams(videoId)

    /** The channel header plus its first page of videos; use [channelVideos] for the following pages. */
    suspend fun channel(channelId: String): ExtractorResult<ChannelPage>
    suspend fun channelVideos(channelId: String, continuation: String? = null): ExtractorResult<Page<VideoSummary>>

    /**
     * The channel's Videos tab in [sort] order across ALL its videos (YouTube sorts them, as on the site), not just the ones loaded so far.
     * Tiers that cannot do it answer not-supported; the page then sorts what it has. Tokens are only valid with the same [sort].
     */
    suspend fun channelVideosSorted(channelId: String, sort: ChannelVideoSort, continuation: String? = null): ExtractorResult<Page<VideoSummary>> =
        if (sort == ChannelVideoSort.LATEST) channelVideos(channelId, continuation) else notSupported()

    suspend fun comments(
        videoId: String,
        sort: CommentSort = CommentSort.TOP,
        continuation: String? = null,
    ): ExtractorResult<CommentsPage>

    /** Replies to [commentId]. Without a [continuation] (see [Comment.repliesContinuation]) the tier has to find the comment first. */
    suspend fun replies(videoId: String, commentId: String, continuation: String? = null): ExtractorResult<CommentsPage>

    // The four below are optional per tier: a tier that cannot do one answers Unplayable("not supported"), which the
    // chain treats as a failure and moves on from.

    /** What YouTube currently trends, for Home. */
    /**
     * The source's default kiosk. NOTE: YouTube removed its Trending page, and NewPipe's default kiosk is now "live", so this lists live streams
     * (measured 2026-11-24); use [kiosk] with an explicit id for anything else.
     */
    suspend fun trending(continuation: String? = null): ExtractorResult<Page<VideoSummary>> = notSupported()

    /**
     * One of the source's named lists. Ids that worked when measured: "live" (live streams, paged), "trending_gaming" (about 50, one page),
     * "trending_podcasts_episodes" (about 100, one page). "trending_music" and "trending_movies_and_shows" answered HTTP 403.
     */
    suspend fun kiosk(kioskId: String, continuation: String? = null): ExtractorResult<Page<VideoSummary>> = notSupported()

    /** Videos YouTube suggests next to [videoId]. */
    suspend fun related(videoId: String): ExtractorResult<List<VideoSummary>> = notSupported()

    /** Every channel [videoId] is by, the uploader first: several for a collaboration, for the sources that list videos without saying. */
    suspend fun videoChannels(videoId: String): ExtractorResult<List<VideoChannel>> = notSupported()

    /** The channel's Shorts tab. */
    suspend fun channelShorts(channelId: String, continuation: String? = null): ExtractorResult<Page<VideoSummary>> = notSupported()

    /**
     * YouTube's own feed of Shorts, as it serves a visitor who is not signed in (the account's comes from AccountReads.shorts). With neither argument a
     * new sequence begins: one Short, and the token for what follows. [seed] goes on from a Short of a listing ([VideoSummary.shortsSequence]);
     * [continuation] is the previous page's. The videos carry an id and a picture only.
     */
    suspend fun shortsFeed(seed: String? = null, continuation: String? = null): ExtractorResult<Page<VideoSummary>> = notSupported()

    /** The channel's Live tab (current and past streams). */
    suspend fun channelLive(channelId: String, continuation: String? = null): ExtractorResult<Page<VideoSummary>> = notSupported()

    /** Search restricted to channels / playlists; tiers that cannot do it answer not-supported and the chain moves on. */
    suspend fun searchChannels(query: String, continuation: String? = null): ExtractorResult<Page<ChannelRef>> = notSupported()
    suspend fun searchPlaylists(query: String, continuation: String? = null): ExtractorResult<Page<PlaylistRef>> = notSupported()

    /** The channel's Playlists tab. */
    suspend fun channelPlaylists(channelId: String, continuation: String? = null): ExtractorResult<Page<PlaylistRef>> = notSupported()

    /** The videos of a YouTube playlist (not one of the app's own). */
    suspend fun playlistVideos(playlistId: String, continuation: String? = null): ExtractorResult<Page<VideoSummary>> = notSupported()

    /** A playlist's own page, read without an account: its details and first videos, then further pages by [continuation] (the previous page's). */
    suspend fun playlistPage(playlistId: String, continuation: String? = null): ExtractorResult<PlaylistContents> = notSupported()

    /**
     * The channel's newest uploads (about the last 15), newest first, for the subscription feed. Each item carries
     * [VideoSummary.uploadedAt] when the source knows it. Durations are often unknown here (see [VideoSummary.durationSeconds]).
     */
    /** Search-as-you-type completions for [query]; tiers that cannot do it answer not-supported and the chain moves on. */
    suspend fun suggestions(query: String): ExtractorResult<List<String>> = notSupported()

    suspend fun recentUploads(channelId: String): ExtractorResult<List<VideoSummary>> = notSupported()

    /** Native channel landing page: header, available tabs in the channel's order, and initial tab content if loaded. */
    suspend fun channelLanding(channelId: String): ExtractorResult<ChannelLanding> = notSupported()

    /** Content of one channel tab, with its filters/sorts and items/shelves. */
    suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption? = null, continuation: String? = null): ExtractorResult<ChannelTabPage> = notSupported()

    /** Next page or sort continuation for a channel tab. */
    suspend fun channelTabByContinuation(token: String): ExtractorResult<ChannelTabPage> = notSupported()

    /** Full about panel for the channel (using continuation token from landing header if available). */
    suspend fun channelAbout(channelId: String, token: String? = null): ExtractorResult<ChannelAbout> = notSupported()

    /** In-channel search. */
    suspend fun channelSearch(channelId: String, query: String, continuation: String? = null): ExtractorResult<ChannelTabPage> = notSupported()

    /** Comments and details for a community post. */
    suspend fun postDetail(browseParams: String): ExtractorResult<Pair<ChannelPost, List<Comment>>> = notSupported()
}

const val NOT_SUPPORTED = "not supported"

fun <T> notSupported(): ExtractorResult<T> = ExtractorResult.Failure(ExtractorError.Unplayable(NOT_SUPPORTED))
