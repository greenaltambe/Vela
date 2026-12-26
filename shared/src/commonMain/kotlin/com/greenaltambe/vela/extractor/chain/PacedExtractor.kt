package com.greenaltambe.vela.extractor.chain

import com.greenaltambe.vela.extractor.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.time.Clock

/**
 * Anonymous pacing: at most [maxConcurrent] calls in flight and at least [minSpacingMs] between the starts of two calls,
 * so a feed refresh or a burst of searches from one IP does not look like a scraper. Wraps a tier; the account tier has
 * its own, stricter governor instead. Only the streams of a video being opened go past the queue ([ahead]).
 */
class PacedExtractor(
    private val inner: Extractor,
    maxConcurrent: Int = 4,
    private val minSpacingMs: Long = 120,
    private val clock: Clock = Clock.System,
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
) : Extractor {
    private val slots = Semaphore(maxConcurrent)
    private val gate = Mutex()
    @kotlin.concurrent.Volatile private var lastStart = 0L
    /** The one extra place for the video someone is waiting to see (see [ahead]). */
    private val front = Semaphore(1)

    override val capabilities get() = inner.capabilities

    private suspend fun <T> paced(call: suspend () -> T): T = slots.withPermit {
        gate.withLock {
            val wait = lastStart + minSpacingMs - clock.now().toEpochMilliseconds()
            if (wait > 0) sleeper(wait)
            lastStart = clock.now().toEpochMilliseconds()
        }
        call()
    }

    /**
     * A video's streams: someone is waiting for the picture, so this starts at once instead of queuing behind a feed refresh. One at a time: a second
     * one meanwhile (a Short looked up ahead, a download) takes its turn like any other call.
     */
    private suspend fun <T> ahead(call: suspend () -> T): T {
        if (!front.tryAcquire()) return paced(call)
        try {
            lastStart = maxOf(lastStart, clock.now().toEpochMilliseconds())
            return call()
        } finally { front.release() }
    }

    override suspend fun search(query: String, continuation: String?) = paced { inner.search(query, continuation) }
    override suspend fun videoInfo(videoId: String) = paced { inner.videoInfo(videoId) }
    override suspend fun duration(videoId: String) = paced { inner.duration(videoId) }
    override suspend fun streams(videoId: String) = ahead { inner.streams(videoId) }
    override suspend fun channel(channelId: String) = paced { inner.channel(channelId) }
    override suspend fun channelVideos(channelId: String, continuation: String?) = paced { inner.channelVideos(channelId, continuation) }
    override suspend fun channelVideosSorted(channelId: String, sort: ChannelVideoSort, continuation: String?) = paced { inner.channelVideosSorted(channelId, sort, continuation) }
    override suspend fun comments(videoId: String, sort: CommentSort, continuation: String?) = paced { inner.comments(videoId, sort, continuation) }
    override suspend fun replies(videoId: String, commentId: String, continuation: String?) = paced { inner.replies(videoId, commentId, continuation) }
    override suspend fun trending(continuation: String?) = paced { inner.trending(continuation) }
    override suspend fun kiosk(kioskId: String, continuation: String?) = paced { inner.kiosk(kioskId, continuation) }
    override suspend fun videoChannels(videoId: String) = paced { inner.videoChannels(videoId) }
    override suspend fun related(videoId: String) = paced { inner.related(videoId) }
    override suspend fun channelShorts(channelId: String, continuation: String?) = paced { inner.channelShorts(channelId, continuation) }
    override suspend fun shortsFeed(seed: String?, continuation: String?) = paced { inner.shortsFeed(seed, continuation) }
    override suspend fun searchChannels(query: String, continuation: String?) = paced { inner.searchChannels(query, continuation) }
    override suspend fun searchPlaylists(query: String, continuation: String?) = paced { inner.searchPlaylists(query, continuation) }
    override suspend fun channelLive(channelId: String, continuation: String?) = paced { inner.channelLive(channelId, continuation) }
    override suspend fun channelPlaylists(channelId: String, continuation: String?) = paced { inner.channelPlaylists(channelId, continuation) }
    override suspend fun playlistVideos(playlistId: String, continuation: String?) = paced { inner.playlistVideos(playlistId, continuation) }
    override suspend fun playlistPage(playlistId: String, continuation: String?) = paced { inner.playlistPage(playlistId, continuation) }
    override suspend fun suggestions(query: String) = paced { inner.suggestions(query) }
    override suspend fun streamsPreferringOther(videoId: String) = ahead { inner.streamsPreferringOther(videoId) }
    override suspend fun recentUploads(channelId: String) = paced { inner.recentUploads(channelId) }
    override suspend fun channelLanding(channelId: String) = paced { inner.channelLanding(channelId) }
    override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?) = paced { inner.channelTab(channelId, tab, filterOption, continuation) }
    override suspend fun channelTabByContinuation(token: String) = paced { inner.channelTabByContinuation(token) }
    override suspend fun channelAbout(channelId: String, token: String?) = paced { inner.channelAbout(channelId, token) }
    override suspend fun channelSearch(channelId: String, query: String, continuation: String?) = paced { inner.channelSearch(channelId, query, continuation) }
    override suspend fun postDetail(browseParams: String) = paced { inner.postDetail(browseParams) }
}
