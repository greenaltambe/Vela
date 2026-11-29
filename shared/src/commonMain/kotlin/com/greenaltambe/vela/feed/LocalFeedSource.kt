package com.greenaltambe.vela.feed

import com.greenaltambe.vela.data.WatchRecord
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/** A feed's videos, newest first. [failed]: a request to YouTube did not come back, so some may be missing. */
data class LocalFeedResult(val videos: List<VideoSummary>, val failed: Boolean = false)

/**
 * Fills a [LocalFeed]: a search for each of its words, the chosen channels' newest videos, the subscribed channels' uploads and, for a feed about words
 * or channels, what this device's history holds of them. Nothing uses the account, and in incognito nothing is asked or shown.
 */
class LocalFeedSource(
    private val extractor: Extractor,
    /** The subscribed channels' uploads as the app holds them. */
    private val subscribed: suspend () -> List<VideoSummary>,
    private val history: suspend () -> List<WatchRecord>,
    /** What counts as watched, read once per load. */
    private val watched: suspend () -> (VideoSummary) -> Boolean,
    private val clock: Clock = Clock.System,
    private val isPrivate: () -> Boolean = { false },
) {
    suspend fun load(feed: LocalFeed): LocalFeedResult {
        if (isPrivate()) return LocalFeedResult(emptyList())
        var failed = false
        val fetched = coroutineScope {
            val searches = feed.words.take(MAX_WORDS).map { word -> async { search(word) } }
            // Chosen channels and no words: their own pages, so a channel that is not subscribed to (or not read lately) is there too.
            val channels = if (feed.words.isEmpty()) feed.include.take(MAX_CHANNELS).map { id ->
                async {
                    when (val r = extractor.channelVideos(id)) {
                        is ExtractorResult.Success -> r.value.items.map { it.copy(channelId = id) }
                        is ExtractorResult.Failure -> null
                    }
                }
            } else emptyList()
            (channels + searches).awaitAll()
        }
        if (fetched.any { it == null }) failed = true
        return withContext(Dispatchers.Default) {
            val uploads = quietly { subscribed() }.orEmpty().filter { feed.mentions(it) }
            // A feed about words or channels also finds them in the history; one about length or age alone is about what is new.
            val past = if (!feed.hideWatched && (feed.words.isNotEmpty() || feed.include.isNotEmpty())) {
                val names = uploads.associate { it.channelId to it.channelName }
                quietly { history() }.orEmpty().distinctBy { it.videoId }.filter { it.title.isNotBlank() }.map { r ->
                    VideoSummary(r.videoId, r.title, r.channelId, names[r.channelId].orEmpty(), durationSeconds = (r.durationMs / 1000).takeIf { it > 0 })
                }.filter { feed.mentions(it) }
            } else emptyList()
            val seen = quietly { watched() } ?: { _: VideoSummary -> false }
            val now = clock.now()
            // Where a video comes from twice, the first copy is kept: the history knows the least about it, so it comes last.
            val videos = (uploads + fetched.filterNotNull().flatten() + past).distinctBy { it.id }.filter { feed.allows(it, now, seen) }
            LocalFeedResult(videos.sortedBy { ageOf(it, now)?.inWholeSeconds ?: Long.MAX_VALUE }, failed)
        }
    }

    /** Up to [PAGES] pages of one search; null when even the first did not come. */
    private suspend fun search(word: String): List<VideoSummary>? {
        val out = ArrayList<VideoSummary>()
        var next: String? = null
        for (page in 0 until PAGES) {
            val r = extractor.search(word, next) as? ExtractorResult.Success ?: return if (page == 0) null else out
            out += r.value.items
            next = r.value.continuation ?: break
        }
        return out
    }

    private suspend fun <T> quietly(read: suspend () -> T): T? = try { read() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    companion object {
        const val MAX_WORDS = 5
        const val MAX_CHANNELS = 10
        private const val PAGES = 2
    }
}
