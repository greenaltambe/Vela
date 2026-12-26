package com.greenaltambe.vela.extractor

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** One page of a paged listing. [continuation] is an opaque, tier-specific token for the next page; null when there is none. */
data class Page<T>(val items: List<T>, val continuation: String? = null)

// Immutable by contract: `Instant` is an external type the Compose compiler cannot prove stable, which made every card compare by
// identity and recompose whenever the feed pipeline rebuilt the list. With this, an unchanged video lets its card be skipped.
@androidx.compose.runtime.Immutable
data class VideoSummary(
    val id: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long? = null,
    val viewCount: Long? = null,
    val isShort: Boolean = false,
    /** A live stream (or a premiere that has not ended). */
    val isLive: Boolean = false,
    /** When the video was published, if the source says (the RSS feed does; search results mostly don't). */
    val uploadedAt: Instant? = null,
    /** Set when DeArrow replaced [title] / [thumbnailUrl]: what they were, for "show original". */
    val originalTitle: String? = null,
    val originalThumbnailUrl: String? = null,
    /** The uploader's picture, when the source gives one with the item. */
    val channelAvatarUrl: String? = null,
    /** How long ago it was published, as the source worded it ("3 days ago"), for feeds that give no exact date. */
    val publishedText: String? = null,
    /** How much of the video the signed-in account has watched (0..100), when the feed reports it; null = not reported. */
    val watchedPercent: Int? = null,
    /** Only for the channel's paying members (a "Members only" video); the badge shows it and a setting can hide it. */
    val isMembersOnly: Boolean = false,
    /** For a Short taken from a YouTube listing: the token that asks for the Shorts YouTube would play after it. Null elsewhere. */
    val shortsSequence: String? = null,
    /** On the signed-in Home: what tells YouTube "Not interested" for this suggestion. Belongs to the account; null elsewhere. */
    val notInterestedToken: String? = null,
    /** Every channel the video is by, the uploader first: several for a collaboration. Empty when the source does not say (see [Extractor.videoChannels]). */
    val channels: List<VideoChannel> = emptyList(),
)

/** One of the channels a video is by. [subscribersText] is as YouTube words it ("10.4K subscribers"). */
@androidx.compose.runtime.Immutable
data class VideoChannel(val id: String, val name: String, val avatarUrl: String? = null, val subscribersText: String? = null)

@Serializable
data class Chapter(val title: String, val startSeconds: Long, val thumbnailUrl: String? = null)

/**
 * YouTube's storyboard for one quality level: a few "pages" (sprite sheets, each a [columns] x [rows] grid of small pictures) that together hold one
 * picture of the video every [intervalMs] milliseconds. The seek bar shows the picture for the position under the finger.
 */
data class Storyboard(
    val pageUrls: List<String>,
    val frameWidth: Int,
    val frameHeight: Int,
    val totalFrames: Int,
    val intervalMs: Int,
    val columns: Int,
    val rows: Int,
) {
    /** Which page and which cell hold the picture for [positionMs]; null when the numbers do not describe a usable storyboard. */
    fun frameAt(positionMs: Long): StoryboardFrame? {
        if (totalFrames <= 0 || intervalMs <= 0 || columns <= 0 || rows <= 0 || frameWidth <= 0 || frameHeight <= 0 || pageUrls.isEmpty()) return null
        val index = (positionMs.coerceAtLeast(0) / intervalMs).toInt().coerceAtMost(totalFrames - 1)
        val perPage = columns * rows
        val page = index / perPage
        val url = pageUrls.getOrNull(page) ?: pageUrls.last()
        val inPage = if (page < pageUrls.size) index % perPage else perPage - 1
        return StoryboardFrame(url, column = inPage % columns, row = inPage / columns)
    }
}

/** One picture of a [Storyboard]: the sheet to load and the cell in it. */
data class StoryboardFrame(val url: String, val column: Int, val row: Int)

data class VideoInfo(
    val id: String,
    val title: String,
    val description: String,
    val channelId: String,
    val channelName: String,
    val durationSeconds: Long,
    val viewCount: Long? = null,
    val likeCount: Long? = null,
    val thumbnailUrl: String? = null,
    val chapters: List<Chapter> = emptyList(),
    val isLive: Boolean = false,
    /** An ended live stream (a recording of one): its chat may be available as a replay. */
    val wasLive: Boolean = false,
    val uploadDate: Instant? = null,
    val isShort: Boolean = false,
    val ageRestricted: Boolean = false,
    val channelAvatarUrl: String? = null,
    /** The uploader's keywords for the video (shown as chips in the description sheet). */
    val tags: List<String> = emptyList(),
    /** The uploader's subscriber count when the tier reports it. */
    val subscriberCount: Long? = null,
    /** Pictures along the seek bar, when the tier has them (NewPipe does). */
    val storyboard: Storyboard? = null,
)

data class VideoStream(
    val url: String,
    val mimeType: String,
    val codec: String,
    val bitrate: Int,
    val width: Int,
    val height: Int,
    val fps: Int,
    /** True for muxed streams that already carry audio. */
    val hasAudio: Boolean = false,
    val itag: Int? = null,
    /** Size in bytes if the source reports it; needed for download progress and range requests. */
    val contentLength: Long? = null,
    /** Dynamic range compression ("stable volume") variant of the track. */
    val isDrc: Boolean = false,
    /** Extra headers for this stream only; merged over [StreamSet.headers]. */
    val headers: Map<String, String> = emptyMap(),
)

data class AudioStream(
    val url: String,
    val mimeType: String,
    val codec: String,
    val bitrate: Int,
    val languageCode: String? = null,
    val itag: Int? = null,
    val contentLength: Long? = null,
    val isDrc: Boolean = false,
    /** The video's original / default-language track (as opposed to a dub); false for everything on single-language videos. */
    val isOriginalTrack: Boolean = false,
    /** The track's name as the source words it ("English (original)", "Deutsch"), when it gives one. */
    val trackName: String? = null,
    val headers: Map<String, String> = emptyMap(),
)

/** Highest resolution first, then highest bitrate. The order every tier must hand [StreamSet.videoStreams] in. */
fun List<VideoStream>.videoBestFirst(): List<VideoStream> =
    sortedWith(compareByDescending<VideoStream> { it.height }.thenByDescending { it.bitrate })

/** Original / default track first, then highest bitrate. The order every tier must hand [StreamSet.audioStreams] in. */
fun List<AudioStream>.audioBestFirst(): List<AudioStream> =
    sortedWith(compareByDescending<AudioStream> { it.isOriginalTrack }.thenByDescending { it.bitrate })

/**
 * Every tier must build this with both stream lists already in best-first order ([videoBestFirst] / [audioBestFirst]); consumers may rely
 * on `videoStreams.first()` / `audioStreams.first()` being the best choice absent any preference.
 */
/** A subtitle track a video offers: a WebVTT file for one language ([autoGenerated]: YouTube's own speech recognition). */
data class CaptionTrack(val languageCode: String, val label: String, val url: String, val autoGenerated: Boolean = false)

data class StreamSet(
    /** Muxed and video-only streams together, best first: height descending, then bitrate descending. */
    val videoStreams: List<VideoStream>,
    /** Best first: the original / default-language track(s), then bitrate descending. */
    val audioStreams: List<AudioStream>,
    val hlsUrl: String? = null,
    /** When the stream URLs stop working; null if unknown. */
    val expiresAt: Instant? = null,
    /**
     * Not before this instant do the URLs work: some clients' URLs (yt-dlp's TV client) answer 403 for the first few
     * seconds after they were issued. Null when there is no such delay. Callers wait for it before the first request.
     */
    val availableAt: Instant? = null,
    /** Request headers (User-Agent, Cookie, Referer...) the player and downloader must send with every stream request. */
    val headers: Map<String, String> = emptyMap(),
    /** Which client type produced this set (e.g. "web", "android", "tv", "yt-dlp"); null if not applicable. */
    val client: String? = null,
    /** Subtitle tracks (WebVTT) the source offers, if any. */
    val captions: List<CaptionTrack> = emptyList(),
)

data class ChannelPage(
    val id: String,
    val name: String,
    val description: String = "",
    val avatarUrl: String? = null,
    val subscriberCount: Long? = null,
    val videos: List<VideoSummary> = emptyList(),
    val continuation: String? = null,
    /** The wide banner image behind the channel header, when the channel has one. */
    val bannerUrl: String? = null,
    /** The channel's @handle, when the source says it (the native tier does; the fallback tiers do not). */
    val handle: String? = null,
    /** How many videos the channel has, when the source says it. */
    val videoCount: Long? = null,
)

@Serializable
data class Comment(
    val id: String,
    val author: String,
    val text: String,
    val likeCount: Long = 0,
    val publishedText: String = "",
    val replyCount: Int = 0,
    val isPinned: Boolean = false,
    /** Pass to [Extractor.replies] to load this comment's replies; null when it has none (or the tier can't list them). */
    val repliesContinuation: String? = null,
    /** The commenter's profile picture. */
    val authorAvatarUrl: String? = null,
    /** True when the commenter is the uploader of the video (shown as a "Creator" pill). */
    val isByCreator: Boolean = false,
    /** The creator gave the comment a heart. */
    val isHearted: Boolean = false,
    val isVerified: Boolean = false,
    val isEdited: Boolean = false,
)

/** A channel as a search lists it. */
data class ChannelRef(val id: String, val name: String, val avatarUrl: String?, val subscriberCount: Long?, val description: String = "")

/** A playlist as a channel page lists it. */
data class PlaylistRef(
    val id: String,
    val title: String,
    val thumbnailUrl: String?,
    val videoCount: Long?,
    val channelName: String = "",
    val isCourse: Boolean = false,
    val lessonCountText: String? = null,
)

/** What a YouTube playlist's own page says about it. All but the id and title may be missing, depending on which source answered. */
data class PlaylistDetails(
    val id: String,
    val title: String,
    val ownerName: String? = null,
    val ownerChannelId: String? = null,
    val ownerAvatarUrl: String? = null,
    val coverUrl: String? = null,
    val videoCount: Long? = null,
    val viewCount: Long? = null,
    val description: String? = null,
    /** True: the page offers "save to library" (someone else's playlist). False: it does not (the account's own). Null: this source cannot tell. */
    val canBeSaved: Boolean? = null,
    /** Whether the signed-in account has it in its library; null when nobody is signed in or it cannot be saved. */
    val savedOnAccount: Boolean? = null,
)

/** One page of a YouTube playlist. [details] comes with the first page only; [unreadCount] counts this page's entries that could not be read. */
data class PlaylistContents(val details: PlaylistDetails?, val videos: List<VideoSummary>, val continuation: String? = null, val unreadCount: Int = 0)

/** [totalCount] is the video's whole comment count when the tier knows it (first page only), else null. */
data class CommentsPage(
    val comments: List<Comment>,
    val continuation: String? = null,
    val totalCount: Long? = null,
    /** The order the comments really come in (a tier may fall back to [CommentSort.TOP] when the asked order is not available); null: as asked. */
    val appliedSort: CommentSort? = null,
)

/**
 * Order of a comments listing. [NEWEST] is currently ignored by the NewPipe tier (NewPipeExtractor v0.26.5 has no
 * sort option for YouTube comments), which always returns "top". Check [ExtractorCapabilities.supportsCommentSort]
 * before offering the choice.
 */
enum class CommentSort { TOP, NEWEST }

/** What an extractor can actually do, so the UI can hide controls that would silently do nothing. */
data class ExtractorCapabilities(
    /** True only if [CommentSort.NEWEST] is honoured rather than ignored. */
    val supportsCommentSort: Boolean = false,
    /** True if the tier provides native channel tabs discovered from the response. */
    val channelTabs: Boolean = false,
    /** True if server-side sorts and filter chips are supported for channel tabs. */
    val channelTabFilters: Boolean = false,
    /** True if the tier serves YouTube's own feed of Shorts ([Extractor.shortsFeed]). */
    val shortsFeed: Boolean = false,
    /** True if the tier reads a playlist page in full ([Extractor.playlistPage]: views, whether it can be saved): it is asked first. */
    val playlistDetails: Boolean = false,
)

object ChannelTabParams {
    const val VIDEOS = "EgZ2aWRlb3PyBgQKAjoA"
    const val SHORTS = "EgZzaG9ydHPyBgUKA5oBAA=="
    const val STREAMS = "EgdzdHJlYW1z8gYECgJ6AA=="
    const val PLAYLISTS = "EglwbGF5bGlzdHPyBgoKCEIGCgIQaCIA"
    const val COURSES = "Egdjb3Vyc2Vz8gYFCgPCAQA="
    const val POSTS = "EgVwb3N0c_IGBAoCSgA="
    const val SEARCH = "EgZzZWFyY2jyBgQKAloA"
}

/** The kinds of tabs YouTube channels can have, identified by the last segment of the tab's endpoint URL. */
enum class ChannelTabKind {
    FEATURED, VIDEOS, SHORTS, STREAMS, SHOWS, PODCASTS, COURSES, PLAYLISTS, POSTS, RELEASES, STORE, SEARCH, ABOUT, UNKNOWN;

    companion object {
        fun fromUrlSegment(segment: String): ChannelTabKind = when (segment.trim().lowercase()) {
            "featured" -> FEATURED
            "videos" -> VIDEOS
            "shorts" -> SHORTS
            "streams", "live" -> STREAMS
            "shows" -> SHOWS
            "podcasts" -> PODCASTS
            "courses" -> COURSES
            "playlists" -> PLAYLISTS
            "community", "posts" -> POSTS
            "releases" -> RELEASES
            "store" -> STORE
            "search" -> SEARCH
            "about" -> ABOUT
            else -> UNKNOWN
        }
    }
}

/** One tab offered by a channel's landing response. */
data class ChannelTab(
    val kind: ChannelTabKind,
    val title: String,
    val params: String? = null,
    val selected: Boolean = false,
    val endpointUrl: String? = null,
)

/** One sort or filter option (a chip or a dropdown row) for a channel tab. */
data class ChannelFilterOption(
    val label: String,
    val selected: Boolean = false,
    /** Continuation token for chip continuation / sort reloads. */
    val token: String? = null,
    /** Browse params for fresh browse requests (e.g. Playlists sort options). */
    val params: String? = null,
)

/** A group of filters on a tab (either a dropdown menu such as "Sort by" or a chip bar). */
data class ChannelFilterGroup(
    val isDropdown: Boolean = false,
    val title: String? = null,
    val options: List<ChannelFilterOption> = emptyList(),
)

/** Attachments on a community post. */
sealed interface PostAttachment {
    data class Image(val url: String, val aspectRatio: Float? = null) : PostAttachment
    data class MultiImage(val images: List<Image>) : PostAttachment
    data class Poll(val choices: List<PollChoice>, val totalVotesText: String? = null) : PostAttachment
    data class Video(val video: VideoSummary) : PostAttachment
    data class Playlist(val playlist: PlaylistRef) : PostAttachment
}

data class PollChoice(
    val text: String,
    val voteRatio: Double? = null,
    val votePercentage: String? = null,
)

/** A community post on a channel's Posts tab. */
data class ChannelPost(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String? = null,
    val text: String,
    val publishedText: String? = null,
    val voteCountText: String? = null,
    val likeCount: Long? = null,
    val detailBrowseParams: String? = null,
    val attachment: PostAttachment? = null,
)

/** Content items on a channel tab. */
sealed interface ChannelItem {
    data class Video(val summary: VideoSummary) : ChannelItem
    data class Playlist(val playlist: PlaylistRef) : ChannelItem
    data class Post(val post: ChannelPost) : ChannelItem
}

/** A shelf of items on a tab (e.g. Featured shelves on Home). */
data class ChannelShelf(
    val title: String,
    val items: List<ChannelItem> = emptyList(),
)

/** A link listed on a channel's About panel. */
data class ChannelAboutLink(
    val title: String,
    val url: String,
    val displayUrl: String,
    val faviconUrl: String? = null,
)

/** The full About information for a channel. */
data class ChannelAbout(
    val description: String = "",
    val country: String? = null,
    val joinedDateText: String? = null,
    val viewCountText: String? = null,
    val subscriberCountText: String? = null,
    val videoCountText: String? = null,
    val customUrl: String? = null,
    val links: List<ChannelAboutLink> = emptyList(),
    val isPartial: Boolean = false,
)

/** A page of items/shelves for one channel tab. */
data class ChannelTabPage(
    val items: List<ChannelItem> = emptyList(),
    val shelves: List<ChannelShelf> = emptyList(),
    val filters: List<ChannelFilterGroup> = emptyList(),
    val nextToken: String? = null,
)

/** The landing response for a channel: header, discovered tabs in order, and initial tab content if loaded. */
data class ChannelLanding(
    val header: ChannelPage,
    val tabs: List<ChannelTab> = emptyList(),
    val initialPage: ChannelTabPage? = null,
    val aboutToken: String? = null,
)
