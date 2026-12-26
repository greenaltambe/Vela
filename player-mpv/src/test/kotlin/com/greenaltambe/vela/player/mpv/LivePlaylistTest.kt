package com.greenaltambe.vela.player.mpv

import com.sun.net.httpserver.HttpServer
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import kotlin.test.*

class LivePlaylistTest {
    private val master = """
        #EXTM3U
        #EXT-X-INDEPENDENT-SEGMENTS
        #EXT-X-MEDIA:URI="https://m.example/sound/low.m3u8",TYPE=AUDIO,GROUP-ID="233",NAME="Default",DEFAULT=YES,AUTOSELECT=YES
        #EXT-X-MEDIA:URI="sound/high.m3u8",TYPE=AUDIO,GROUP-ID="234",NAME="Default",DEFAULT=YES,AUTOSELECT=YES
        #EXT-X-STREAM-INF:BANDWIDTH=600000,CODECS="avc1.4D4015,mp4a.40.5",RESOLUTION=426x240,FRAME-RATE=30,AUDIO="233",CLOSED-CAPTIONS=NONE
        https://m.example/240.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=5000000,CODECS="avc1.64002A,mp4a.40.2",RESOLUTION=1920x1080,FRAME-RATE=60,AUDIO="234",CLOSED-CAPTIONS=NONE
        /video/1080.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=4000000,CODECS="avc1.640028,mp4a.40.2",RESOLUTION=1920x1080,FRAME-RATE=30,AUDIO="234",SUBTITLES="s"
        https://m.example/1080p30.m3u8
    """.trimIndent()

    @Test fun onlyTheBestQualityAndItsSoundStay() {
        assertEquals("""
            #EXTM3U
            #EXT-X-INDEPENDENT-SEGMENTS
            #EXT-X-MEDIA:URI="https://m.example/live/sound/high.m3u8",TYPE=AUDIO,GROUP-ID="234",NAME="Default",DEFAULT=YES,AUTOSELECT=YES
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,CODECS="avc1.64002A,mp4a.40.2",RESOLUTION=1920x1080,FRAME-RATE=60,AUDIO="234"
            https://m.example/video/1080.m3u8
        """.trimIndent() + "\n", LivePlaylist.bestOnly(master, "https://m.example/live/index.m3u8"))
    }

    @Test fun qualitiesWithSoundInsideNeedNoTrack() {
        val one = LivePlaylist.bestOnly("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=9\na.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=10\nb.m3u8\n", "https://m.example/x/i.m3u8")!!
        assertEquals("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=10\nhttps://m.example/x/b.m3u8\n", one)
    }

    @Test fun aSingleQualityOrSomethingElseIsLeftAlone() {
        assertNull(LivePlaylist.bestOnly("#EXTM3U\n#EXTINF:5,\nseg1.ts\n", "https://m.example/i.m3u8"))
        assertNull(LivePlaylist.bestOnly("<html>", "https://m.example/i.m3u8"))
    }

    @Test fun theProxyServesTheShortListWithTheStreamsHeadersAndPassesTheRestOn() {
        var agent: String? = null
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { ex ->
                agent = ex.requestHeaders.getFirst("User-Agent")
                val (code, body) = when (ex.requestURI.path) { "/master" -> 200 to master; "/plain" -> 200 to "#EXTM3U\n#EXTINF:5,\nseg1.ts\n"; else -> 403 to "no" }
                ex.sendResponseHeaders(code, body.length.toLong()); ex.responseBody.use { it.write(body.toByteArray()) }
            }
            start()
        }
        val failures = mutableListOf<UpstreamFailure>()
        val proxy = ChunkingProxy(onFailure = { failures += it })
        try {
            val origin = "http://127.0.0.1:${server.address.port}"
            fun open(path: String) = (URL(proxy.registerLive("$origin/$path", mapOf("User-Agent" to "test-agent"))).openConnection() as HttpURLConnection).apply { instanceFollowRedirects = false }
            val short = open("master"); assertEquals(200, short.responseCode)
            assertEquals(1, short.inputStream.reader().readText().lines().count { it.startsWith("#EXT-X-STREAM-INF") }); assertEquals("test-agent", agent)
            val plain = open("plain"); assertEquals(302, plain.responseCode); assertEquals("$origin/plain", plain.getHeaderField("Location"))
            assertEquals(403, open("gone").responseCode); assertEquals(listOf<Int?>(403), failures.map { it.status })
        } finally { proxy.close(); server.stop(0) }
    }
}
