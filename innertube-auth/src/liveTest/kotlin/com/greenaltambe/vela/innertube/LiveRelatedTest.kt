package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.AccountGovernor
import kotlinx.serialization.json.*
import org.junit.Test
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration

/**
 * The watch page's suggestions as the test account sees them (`next`, read-only) against the same call without cookies. Prints counts only, never
 * ids or titles. Also checks that the call leaves no entry in the account's watch history.
 */
class LiveRelatedTest {
    private val web = WebClient.bundled()
    private val http = HttpClient.newHttpClient()
    private val signed = InnertubeClient(AuthSession(LiveCookies.jarOrSkip(), AccountGovernor("live-related")))
    private val p = Duration.parse("20s")

    private fun anonymous(id: String): JsonElement {
        val payload = buildJsonObject { put("context", web.context()); put("videoId", id) }
        val req = HttpRequest.newBuilder(URI("https://www.youtube.com/youtubei/v1/next?prettyPrint=false"))
            .header("Content-Type", "application/json").header("User-Agent", web.userAgent).header("Origin", "https://www.youtube.com")
            .POST(HttpRequest.BodyPublishers.ofString(payload.toString())).build()
        return Json { isLenient = true; ignoreUnknownKeys = true }.parseToJsonElement(http.send(req, HttpResponse.BodyHandlers.ofString()).body())
    }

    @Test fun personalAgainstAnonymous() {
        for ((n, id) in listOf("dQw4w9WgXcQ", "uXuQF_PPg5U", "qzK2hSTWCZU", "9bZkp7q19f0").withIndex()) {
            val t0 = System.nanoTime()
            val page = signed.call("next", buildJsonObject { put("videoId", id) }, patience = p)
            val ms = (System.nanoTime() - t0) / 1_000_000
            val mine = InnertubeParsers.related(page); val anon = InnertubeParsers.related(anonymous(id))
            val shared = mine.map { it.id }.toSet().intersect(anon.map { it.id }.toSet()).size
            println("video $n: signed ${mine.size} in $ms ms, anonymous ${anon.size}, shared $shared, signed-out page ${InnertubeParsers.isSignedOutPage(page)}, itself listed ${mine.any { it.id == id }}")
            println("  signed fields: views ${mine.count { it.viewCount != null }}, published ${mine.count { it.publishedText != null }}, duration ${mine.count { it.durationSeconds != null }}, channel ${mine.count { it.channelName.isNotBlank() }}, thumbnail ${mine.count { it.thumbnailUrl != null }}, watched ${mine.count { it.watchedPercent != null }}, live ${mine.count { it.isLive }}")
            assertTrue(mine.isNotEmpty(), "video $n: the signed-in list is empty")
            assertFalse(InnertubeParsers.isSignedOutPage(page))
            Thread.sleep(1_500)
        }
    }

    /** "Me at the zoo": read its suggestions as the account, wait, and look at the history's first page. */
    @Test fun readingSuggestionsLeavesNoHistory() {
        val id = "jNQXAC9IVRw"
        fun history() = InnertubeParsers.videos(signed.browse("FEhistory", Duration.parse("70s"))).map { it.id }
        val before = history()
        if (id in before) { println("already in the history: skipped"); return }
        signed.call("next", buildJsonObject { put("videoId", id) }, patience = p)
        Thread.sleep(20_000)
        val after = history()
        println("history first page: ${before.size} before, ${after.size} after; video listed after: ${id in after}; first entry changed: ${before.firstOrNull() != after.firstOrNull()}")
        assertFalse(id in after, "reading the suggestions put the video in the watch history")
    }
}
