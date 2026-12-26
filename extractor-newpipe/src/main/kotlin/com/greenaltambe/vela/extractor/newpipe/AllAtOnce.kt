package com.greenaltambe.vela.extractor.newpipe

import com.grack.nanojson.JsonWriter
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.services.youtube.YoutubeStreamHelper
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Reads a video's whole page in the time of its slowest part. NewPipe asks YouTube five things one after the other for it, but only two pairs of them
 * depend on each other: a visitor id and the `player` answer, the same two for the web client's details, and the related videos. Inside [run] the last two
 * parts are sent at the start, on threads of their own, and handed over when NewPipe comes to ask for them. The requests are the same five, made by
 * NewPipe's own code. A part that failed on its own thread is asked for again in its turn, unless the network said why.
 *
 * As with [AddressesOnly] the mark is per thread, so other lookups at the same time are not touched.
 */
internal class AllAtOnce(private val inner: Downloader) : Downloader() {
    override fun execute(request: Request): Response {
        val url = request.url()
        recording.get()?.let { kept -> return inner.execute(request).also { kept[pathOf(url)] = it } }
        val lookup = current.get() ?: return inner.execute(request)
        return when (val path = pathOf(url)) {
            NEXT -> lookup.related.answer(path)
            VISITOR, PLAYER -> if (lookup.answered) lookup.web.answer(path) else null
            else -> null
        } ?: inner.execute(request).also { if (pathOf(url) == PLAYER) lookup.answered = true }
    }

    private class Lookup(val web: Future<Map<String, Response>>, val related: Future<Map<String, Response>>) { var answered = false }

    companion object {
        private const val VISITOR = "visitor_id"
        private const val PLAYER = "player"
        private const val NEXT = "next"
        private val current = ThreadLocal<Lookup>()
        private val recording = ThreadLocal<MutableMap<String, Response>>()
        private val threads = Executors.newCachedThreadPool { r -> Thread(r, "vela-details").apply { isDaemon = true } }

        private fun pathOf(url: String) = url.substringBefore('?').substringAfterLast('/')

        /** The answer to [path], waiting for it if it is on its way; null when it has to be asked for in the ordinary way. */
        private fun Future<Map<String, Response>>.answer(path: String): Response? = try { get()[path] } catch (e: ExecutionException) {
            (e.cause as? java.io.IOException)?.let { throw it }
            null
        }

        private fun ahead(ask: () -> Unit): Future<Map<String, Response>> = threads.submit(Callable {
            val kept = HashMap<String, Response>()
            recording.set(kept)
            try { ask() } finally { recording.remove() }
            kept
        })

        /** Runs [block], a NewPipe lookup of the whole page of [videoId] on this thread, with its independent parts asked for at the same time. */
        fun <T> run(videoId: String, block: () -> T): T {
            val language = NewPipe.getPreferredLocalization(); val country = NewPipe.getPreferredContentCountry()
            val web = ahead { YoutubeStreamHelper.getWebMetadataPlayerResponse(language, country, videoId) }
            val related = ahead {
                val body = YoutubeParsingHelper.prepareDesktopJsonBuilder(language, country).value("videoId", videoId).value("contentCheckOk", true).value("racyCheckOk", true).done()
                YoutubeParsingHelper.getJsonPostResponse(NEXT, JsonWriter.string(body).toByteArray(Charsets.UTF_8), language)
            }
            current.set(Lookup(web, related))
            try { return block() } finally { current.remove(); web.cancel(true); related.cancel(true) }
        }
    }
}
