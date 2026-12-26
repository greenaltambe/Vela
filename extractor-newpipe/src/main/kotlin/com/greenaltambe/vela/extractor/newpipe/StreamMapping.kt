package com.greenaltambe.vela.extractor.newpipe

import com.greenaltambe.vela.extractor.AudioStream
import com.greenaltambe.vela.extractor.Chapter
import com.greenaltambe.vela.extractor.StreamSet
import com.greenaltambe.vela.extractor.VideoInfo
import com.greenaltambe.vela.extractor.VideoStream
import com.greenaltambe.vela.extractor.audioBestFirst
import com.greenaltambe.vela.extractor.videoBestFirst
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.StreamExtractor
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.SubtitlesStream
import kotlin.time.Instant
import org.schabi.newpipe.extractor.stream.AudioStream as NpAudioStream
import org.schabi.newpipe.extractor.stream.VideoStream as NpVideoStream

internal const val CLIENT_LABEL = "newpipe"

/** Headers every stream request needs; individual streams override them (see [streamHeaders]). */
internal val webHeaders = mapOf(
    "User-Agent" to OkHttpDownloader.DEFAULT_USER_AGENT,
    "Origin" to "https://www.youtube.com",
    "Referer" to "https://www.youtube.com/",
)

/**
 * URLs minted for the visionOS InnerTube client are only served to that client's user agent. NewPipeExtractor 0.27 dropped its Android and iOS
 * clients (their poToken can no longer be made), so no URL of theirs reaches here any more.
 */
internal fun streamHeaders(url: String): Map<String, String> = when (queryParam(url, "c")) {
    "VISIONOS" -> mapOf("User-Agent" to YoutubeParsingHelper.getVisionOsUserAgent(null))
    else -> emptyMap()
}

/** Plain-URL streams only: DASH/HLS-manifest variants can't be handed to a player as a single URL. */
private fun Stream.isPlainUrl() = isUrl && deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP

private fun Stream.contentLengthOrNull(declared: Long?): Long? =
    declared?.takeIf { it > 0 } ?: queryParam(content, "clen")?.toLongOrNull()?.takeIf { it > 0 }

internal fun NpVideoStream.toVideoStream() = VideoStream(
    url = content,
    mimeType = format?.mimeType ?: "video/*",
    codec = codec.orEmpty(),
    bitrate = bitrate,
    width = width,
    height = height,
    fps = fps,
    hasAudio = !isVideoOnly,
    itag = itag.takeIf { it >= 0 },
    contentLength = contentLengthOrNull(itagItem?.contentLength),
    isDrc = false,
    headers = streamHeaders(content),
)

internal fun NpAudioStream.toAudioStream() = AudioStream(
    url = content,
    mimeType = format?.mimeType ?: "audio/*",
    codec = codec.orEmpty(),
    bitrate = bitrate.takeIf { it > 0 } ?: averageBitrate,
    languageCode = audioLocale?.language?.takeIf { it.isNotEmpty() },
    itag = itag.takeIf { it >= 0 },
    contentLength = contentLengthOrNull(itagItem?.contentLength),
    isDrc = itagItem?.isDrc() == true,
    isOriginalTrack = audioTrackType == AudioTrackType.ORIGINAL,
    trackName = audioTrackName?.takeIf { it.isNotBlank() },
    headers = streamHeaders(content),
)

internal fun StreamInfo.toStreamSet(): StreamSet = streamSetOf(videoStreams, videoOnlyStreams, audioStreams, hlsUrl, subtitles)

/** The same set from an extractor of which only the `player` answer was fetched (see [AddressesOnly]): everything read here is in that answer. */
internal fun StreamExtractor.toStreamSet(): StreamSet = streamSetOf(videoStreams, videoOnlyStreams, audioStreams, hlsUrl, subtitlesDefault)

private fun streamSetOf(
    muxed: List<NpVideoStream>?, videoOnly: List<NpVideoStream>?, audioOnly: List<NpAudioStream>?, hls: String?, subtitles: List<SubtitlesStream>?,
): StreamSet {
    val video = muxed.orEmpty().filter { it.isPlainUrl() }.map { it.toVideoStream() } +
        videoOnly.orEmpty().filter { it.isPlainUrl() }.map { it.toVideoStream() }
    val sortedVideo = video.videoBestFirst()
    val audio = audioOnly.orEmpty().filter { it.isPlainUrl() }.map { it.toAudioStream() }.audioBestFirst()
    return StreamSet(
        videoStreams = sortedVideo,
        audioStreams = audio,
        hlsUrl = hls?.takeIf { it.isNotEmpty() },
        // The soonest-expiring URL decides when the whole set needs re-resolving.
        expiresAt = (video.map { it.url } + audio.map { it.url }).mapNotNull(::expiryOf).minOrNull(),
        headers = webHeaders,
        client = CLIENT_LABEL,
        // NewPipe lists YouTube's captions as TTML; the same address with `fmt=vtt` serves WebVTT, which both players sideload. One track per language,
        // the uploader's own captions before the automatic ones.
        captions = subtitles.orEmpty().filter { !it.content.isNullOrBlank() }
            .map { com.greenaltambe.vela.extractor.CaptionTrack(it.languageTag.orEmpty(), (it.displayLanguageName ?: it.languageTag).orEmpty() + if (it.isAutoGenerated) " (auto-generated)" else "", it.content.asWebVtt(), it.isAutoGenerated) }
            .distinctBy { it.languageCode to it.autoGenerated }.sortedWith(compareBy({ it.autoGenerated }, { it.label })),
    )
}

/**
 * The storyboard level the seek bar uses: the smallest one at least [wantWidth] pixels wide (sharp enough for the preview card on a phone, small to
 * download), else the largest there is. Levels without pictures or with nonsense numbers are skipped.
 */
internal fun List<org.schabi.newpipe.extractor.stream.Frameset>?.bestStoryboard(wantWidth: Int = 160): com.greenaltambe.vela.extractor.Storyboard? {
    val usable = orEmpty().filter { it.urls.isNotEmpty() && it.frameWidth > 0 && it.frameHeight > 0 && it.totalCount > 0 && it.durationPerFrame > 0 && it.framesPerPageX > 0 && it.framesPerPageY > 0 }
    val pick = usable.filter { it.frameWidth >= wantWidth }.minByOrNull { it.frameWidth } ?: usable.maxByOrNull { it.frameWidth } ?: return null
    return com.greenaltambe.vela.extractor.Storyboard(
        pageUrls = pick.urls, frameWidth = pick.frameWidth, frameHeight = pick.frameHeight, totalFrames = pick.totalCount,
        intervalMs = pick.durationPerFrame, columns = pick.framesPerPageX, rows = pick.framesPerPageY,
    )
}

internal fun StreamInfo.toVideoInfo() = VideoInfo(
    id = id,
    title = name,
    // As YouTube sends it (HTML): a named link ("Twitter: someone") keeps its address only there. Whoever wants text calls plainDescription.
    description = description?.content.orEmpty(),
    channelId = channelIdFromUrl(uploaderUrl).orEmpty(),
    channelName = uploaderName.orEmpty(),
    durationSeconds = duration.coerceAtLeast(0),
    viewCount = viewCount.takeIf { it >= 0 },
    likeCount = likeCount.takeIf { it >= 0 },
    thumbnailUrl = thumbnails.bestUrl(),
    chapters = streamSegments.orEmpty().map { Chapter(it.title.orEmpty(), it.startTimeSeconds.toLong(), it.previewUrl?.takeIf { u -> u.isNotBlank() }) },
    isLive = streamType == StreamType.LIVE_STREAM || streamType == StreamType.AUDIO_LIVE_STREAM,
    wasLive = streamType == StreamType.POST_LIVE_STREAM || streamType == StreamType.POST_LIVE_AUDIO_STREAM,
    uploadDate = uploadDate?.instant?.let { Instant.fromEpochMilliseconds(it.toEpochMilli()) },
    isShort = isShortFormContent,
    ageRestricted = ageLimit != StreamExtractor.NO_AGE_LIMIT,
    channelAvatarUrl = uploaderAvatars.bestUrl(),
    tags = tags.orEmpty().filter { it.isNotBlank() }.distinct(),
    storyboard = previewFrames.bestStoryboard(),
    subscriberCount = uploaderSubscriberCount.takeIf { it >= 0 },
)

/** The largest image; images with unknown size lose to ones with a known size. */
internal fun List<Image>?.bestUrl(): String? = this?.maxByOrNull { it.height }?.url

/** The same caption address asking for WebVTT instead of whatever format it names. */
internal fun String.asWebVtt(): String = if ("fmt=" in this) replace(Regex("""fmt=[A-Za-z0-9]+"""), "fmt=vtt") else this + (if ('?' in this) "&" else "?") + "fmt=vtt"
