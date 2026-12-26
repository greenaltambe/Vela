package com.greenaltambe.vela.extractor.newpipe

import com.greenaltambe.vela.extractor.ExtractorError
import com.greenaltambe.vela.extractor.ExtractorResult
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.IOException
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A video's addresses are read without the requests that only add details, and the page's details are read once for everyone who wants them. */
class QuickLookupTest {
    private val asked: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private var player = playable()
    private var playerFailure: IOException? = null
    /** When set, the first requests wait for each other: a lookup that asks one thing after the other never gets past them. */
    private var together: java.util.concurrent.CountDownLatch? = null
    private var relatedFailure: Exception? = null

    private val fake = object : Downloader() {
        override fun execute(request: Request): Response {
            val path = request.url().substringBefore('?').substringAfterLast('/')
            asked += path
            together?.let { gate -> if (path == "next" || path == "visitor_id") { gate.countDown(); assertTrue(gate.await(5, java.util.concurrent.TimeUnit.SECONDS), "asked one after the other: $asked") } }
            val body = when (path) {
                "visitor_id" -> """{"responseContext":{"visitorData":"CgtpbnZlbnRlZDAwMCiAgICABg%3D%3D","note":"padding"}}"""
                "player" -> { playerFailure?.let { throw it }; player }
                "next" -> { relatedFailure?.let { relatedFailure = null; throw it }; NEXT }
                else -> throw IOException("unexpected request: ${request.url()}")
            }
            return Response(200, "OK", mapOf("content-type" to listOf("application/json")), body, request.url())
        }
    }
    private val extractor = NewPipeExtractor()
    private val before: Downloader = NewPipe.getDownloader()

    /** NewPipe asks for the web client's version once and remembers it in a static: a known one stands in for that, and none for the first lookup of all. */
    private fun webVersion(version: String?) {
        fun field(name: String) = YoutubeParsingHelper::class.java.getDeclaredField(name).apply { isAccessible = true }
        field("clientVersion").set(null, version); field("clientVersionExtracted").set(null, version != null)
    }

    @BeforeTest fun useFake() { webVersion("2.20260101.00.00"); NewPipe.init(AllAtOnce(AddressesOnly(fake)), NewPipe.getPreferredLocalization(), NewPipe.getPreferredContentCountry()) }
    @AfterTest fun restore() { webVersion(null); NewPipe.init(before, NewPipe.getPreferredLocalization(), NewPipe.getPreferredContentCountry()) }

    @Test fun streamsStopAtTheAnswerThatHoldsTheAddresses() = runBlocking {
        val set = assertIs<ExtractorResult.Success<com.greenaltambe.vela.extractor.StreamSet>>(extractor.streams(ID)).value
        assertEquals(listOf(136), set.videoStreams.map { it.itag })
        assertEquals(listOf(140), set.audioStreams.map { it.itag })
        assertEquals(listOf("visitor_id", "player"), asked.toList())
    }

    @Test fun theLengthNeedsNoMoreThanThat() = runBlocking {
        assertEquals(212L, assertIs<ExtractorResult.Success<Long>>(extractor.duration(ID)).value)
        assertEquals(listOf("visitor_id", "player"), asked.toList())
    }

    @Test fun theFirstLookupOfAllMayStillAskForWhatIsRemembered() = runBlocking {
        webVersion(null)
        extractor.streams(ID)
        assertTrue("sw.js_data" in asked, "the version is not withheld, or the lookup would fail: $asked")
        assertTrue("next" !in asked, "$asked")
    }

    @Test fun withoutAddressesTheWholePageIsTried() = runBlocking {
        player = playable(streams = false)
        assertIs<ExtractorResult.Failure>(extractor.streams(ID))
        assertEquals(1, asked.count { it == "next" }, "the page was read in full once: $asked")
    }

    @Test fun aVerdictOrNoNetworkIsNotAskedTwice() = runBlocking {
        player = """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm your age"},"videoDetails":{"videoId":"$ID","title":"T"},"padding":"0123456789"}"""
        assertIs<ExtractorResult.Failure>(extractor.streams(ID))
        assertEquals(1, asked.count { it == "player" }, "$asked")
        asked.clear(); playerFailure = HttpStatusException(429, "https://www.youtube.com")
        assertIs<ExtractorError.RateLimited>(assertIs<ExtractorResult.Failure>(extractor.streams(ID)).error)
        assertEquals(1, asked.count { it == "player" }, "$asked")
    }

    @Test fun theMarkDoesNotOutliveALookup() = runBlocking {
        extractor.streams(ID); asked.clear()
        assertIs<ExtractorResult.Success<*>>(extractor.videoInfo(ID))
        assertTrue("next" in asked, "$asked")
    }

    @Test fun detailsAndRelatedVideosComeFromOneLookup() = runBlocking {
        val info = async { extractor.videoInfo(ID) }; val related = async { extractor.related(ID) }
        assertIs<ExtractorResult.Success<*>>(info.await()); assertIs<ExtractorResult.Success<*>>(related.await())
        assertIs<ExtractorResult.Success<*>>(extractor.related(ID))
        assertEquals(1, asked.count { it == "next" }, "$asked")
    }

    @Test fun theIndependentPartsOfThePageAreAskedForAtTheSameTime() = runBlocking {
        together = java.util.concurrent.CountDownLatch(3)
        val info = assertIs<ExtractorResult.Success<com.greenaltambe.vela.extractor.VideoInfo>>(extractor.videoInfo(ID)).value
        assertEquals("An invented video", info.title)
        assertEquals(listOf("next", "player", "player", "visitor_id", "visitor_id"), asked.sorted(), "the same five requests as before")
    }

    @Test fun aPartThatFailedAheadIsAskedForAgain() = runBlocking {
        relatedFailure = IllegalStateException("a slip on the other thread")
        assertIs<ExtractorResult.Success<*>>(extractor.videoInfo(ID))
        assertEquals(2, asked.count { it == "next" }, "$asked")
    }

    @Test fun anIncognitoLookupIsNotKept() = runBlocking {
        kotlinx.coroutines.withContext(com.greenaltambe.vela.privacy.PrivateRequest) { extractor.videoInfo(ID); extractor.videoInfo(ID) }
        extractor.videoInfo(ID)
        assertEquals(3, asked.count { it == "next" }, "$asked")
    }

    private companion object {
        const val ID = "aaaaaaaaaaa"
        const val NEXT = """{"contents":{"twoColumnWatchNextResults":{"results":{"results":{"contents":[
            {"videoPrimaryInfoRenderer":{"title":{"runs":[{"text":"An invented video"}]}}},
            {"videoSecondaryInfoRenderer":{"owner":{"videoOwnerRenderer":{"title":{"runs":[{"text":"Boats"}]},"navigationEndpoint":{"browseEndpoint":{"browseId":"UCaaaaaaaaaaaaaaaaaaaaaa"}}}}}}]}},
            "secondaryResults":{"secondaryResults":{"results":[]}}}}}"""

        fun playable(streams: Boolean = true) = """{"playabilityStatus":{"status":"OK"},
            "videoDetails":{"videoId":"$ID","title":"An invented video","lengthSeconds":"212","author":"Boats","channelId":"UCaaaaaaaaaaaaaaaaaaaaaa","viewCount":"5","thumbnail":{"thumbnails":[]}},
            "streamingData":{"expiresInSeconds":"21540","adaptiveFormats":[${if (streams) FORMATS else ""}]}}"""
        const val FORMATS = """
            {"itag":136,"url":"https://r1.googlevideo.com/videoplayback?itag=136&c=VISIONOS&expire=1900000000","mimeType":"video/mp4; codecs=\"avc1.4d401f\"","bitrate":1000000,"width":1280,"height":720,"fps":30,"qualityLabel":"720p","initRange":{"start":"0","end":"9"},"indexRange":{"start":"10","end":"19"},"contentLength":"1000","approxDurationMs":"212000"},
            {"itag":140,"url":"https://r1.googlevideo.com/videoplayback?itag=140&c=VISIONOS&expire=1900000000","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","bitrate":130000,"initRange":{"start":"0","end":"9"},"indexRange":{"start":"10","end":"19"},"contentLength":"1000","approxDurationMs":"212000","audioSampleRate":"44100","audioChannels":2}"""
    }
}
