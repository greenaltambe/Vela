package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.extractor.ExtractorResult
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tier 3 against the real service, no cookies needed. Prints the matrix that goes into the report. */
class LiveAltClientTest {
    private val videos = mapOf("normal" to "dQw4w9WgXcQ", "music" to "kJQP7kiw5Fk", "short" to "jNQXAC9IVRw", "live" to "jfKfPfyJRdk", "age-restricted(anon)" to "HtVdAasjOgU")
    private val transport = OkHttpAuthTransport()

    private fun rangeStatus(url: String, ua: String): Int =
        transport.execute("GET", url, mapOf("User-Agent" to ua, "Range" to "bytes=0-1023"), null).code

    @Test fun eachEnabledProfileMeasuredPerVideo() {
        val profiles = ClientProfile.load().filter { it.enabled }
        for (p in profiles) for ((label, id) in videos) {
            val x = AltClientExtractor(transport, { listOf(p) })
            val r = runBlocking { x.streams(id) }
            val line = when (r) {
                is ExtractorResult.Success -> {
                    val s = r.value.videoStreams.firstOrNull()?.url ?: r.value.audioStreams.first().url
                    "streams=${r.value.videoStreams.size}v/${r.value.audioStreams.size}a hls=${r.value.hlsUrl != null} GET=${rangeStatus(s, p.userAgent)}"
                }
                is ExtractorResult.Failure -> "${r.error.reason}: ${r.error.message}"
            }
            println("MATRIX ${p.name} | $label | $line")
        }
    }

    /** Either streams whose end can be fetched, or a refusal that says why; never streams that stop after the start. */
    @Test fun orderedProfilesServeAWholeFileOrSaySo() {
        when (val r = runBlocking { AltClientExtractor(transport).streams("dQw4w9WgXcQ") }) {
            is ExtractorResult.Success -> {
                val url = r.value.audioStreams.first().url
                val length = Regex("[?&]clen=(\\d+)").find(url)!!.groupValues[1].toLong()
                val end = transport.execute("GET", url, r.value.headers + ("Range" to "bytes=${length - 1024}-${length - 1}"), null).code
                assertEquals(206, end)
                println("MATRIX served by client=${r.value.client}")
            }
            is ExtractorResult.Failure -> { println("MATRIX refused: ${r.error.message}"); assertTrue("only the start" in r.error.message) }
        }
    }
}
