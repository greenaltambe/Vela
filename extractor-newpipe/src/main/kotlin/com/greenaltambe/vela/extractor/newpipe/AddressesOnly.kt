package com.greenaltambe.vela.extractor.newpipe

import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.io.IOException

/**
 * Lets a video start before NewPipe has read the rest of its page. NewPipe asks YouTube five things one after the other for a video: the second answer
 * (the `player` call) holds the stream addresses, the captions, the length and the verdict (age-restricted, removed, ...); the others only add details
 * and related videos. Inside [run], everything after that answer is not sent: NewPipe treats the web client's details as optional, and gets an empty
 * page in place of the related videos. So only what comes from the `player` answer may be read from an extractor fetched this way.
 *
 * NewPipe works on the calling thread only, so the mark is per thread: other lookups at the same time are not touched.
 */
internal class AddressesOnly(private val inner: Downloader) : Downloader() {
    override fun execute(request: Request): Response {
        val lookup = current.get() ?: return inner.execute(request)
        if (!lookup.answered) return inner.execute(request).also { if (isPlayerCall(request.url())) lookup.answered = true }
        val url = request.url()
        return when {
            NEXT_PATH in url -> Response(200, "OK", emptyMap(), EMPTY_PAGE, url)
            // The web client's details: NewPipe goes on without them.
            isPlayerCall(url) || VISITOR_PATH in url -> throw IOException("Left out: only the addresses are wanted")
            // Whatever NewPipe looks up once and remembers (the web client's version, on the first lookup since the app started).
            else -> inner.execute(request)
        }
    }

    private class Lookup { var answered = false }

    companion object {
        private val current = ThreadLocal<Lookup>()
        private const val NEXT_PATH = "/youtubei/v1/next"
        private const val VISITOR_PATH = "/youtubei/v1/visitor_id"
        /** NewPipe refuses an answer shorter than 50 characters. */
        private const val EMPTY_PAGE = """{"responseContext":{"note":"left out by Vela, only the addresses were wanted"}}"""

        private fun isPlayerCall(url: String) = "/youtubei/v1/player" in url

        /** Runs [block], a NewPipe lookup of one video on this thread, without the requests that only add details. */
        fun <T> run(block: () -> T): T {
            current.set(Lookup())
            try { return block() } finally { current.remove() }
        }
    }
}
