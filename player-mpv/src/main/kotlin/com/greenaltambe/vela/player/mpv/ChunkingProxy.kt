package com.greenaltambe.vela.player.mpv

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** A failure the server (not mpv) saw: [status] is the HTTP status, or null for I/O errors. */
data class UpstreamFailure(val role: StreamRole, val status: Int?, val message: String)

/** `Range: bytes=start-end` (end inclusive, null = to the end), or null if absent or not a single simple range. */
internal fun parseRange(header: String?): Pair<Long, Long?>? {
    val m = Regex("""bytes=(\d+)-(\d*)""").matchEntire(header?.trim() ?: return null) ?: return null
    return m.groupValues[1].toLong() to m.groupValues[2].takeIf { it.isNotEmpty() }?.toLong()
}

/** `bytes a-b/total` from an upstream `Content-Range`, as (a, b, total); total is null for `*`. */
internal fun parseContentRange(header: String?): Triple<Long, Long, Long?>? {
    val m = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""").matchEntire(header?.trim() ?: return null) ?: return null
    return Triple(m.groupValues[1].toLong(), m.groupValues[2].toLong(), m.groupValues[3].toLongOrNull())
}

/**
 * A loopback HTTP server that mpv reads instead of googlevideo. googlevideo throttles open-ended requests to about
 * 5 Mbit/s but serves bounded ones at line rate (measured in task 07), and ffmpeg's HTTP client has no way to bound
 * requests, so the proxy turns mpv's `Range: bytes=N-` into a series of [chunkSize] ranges upstream, the same trick
 * as the Android `ChunkedDataSource`. It also applies each stream's own headers (mpv can only set one global set),
 * relays upstream HTTP statuses unchanged so mpv's error text names the real status, and reports failures to
 * [onFailure] because a truncated stream looks like a clean EOF to mpv.
 */
class ChunkingProxy(
    private val chunkSize: Long = 10L * 1024 * 1024,
    /**
     * Waits before trying a request again after a network error (a failed name lookup, a refused or dropped connection; never an HTTP status).
     * A home router's DNS misses about 1 lookup in 110 (measured in report 235), and one miss used to end playback. Together they outlast the
     * JVM's 10 s cache of failed lookups, so the last try asks the resolver again.
     */
    private val retryDelaysMs: List<Long> = listOf(1_000, 3_000, 8_000),
    private val onFailure: (UpstreamFailure) -> Unit = {},
) : AutoCloseable {
    private class Registered(val url: String, val headers: Map<String, String>, val role: StreamRole, val epoch: Int)

    private val streams = ConcurrentHashMap<Int, Registered>()
    private val nextId = AtomicInteger(1)
    private val epoch = AtomicInteger(0)
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 16)
    private val executor = Executors.newCachedThreadPool { r -> Thread(r, "vela-proxy").apply { isDaemon = true } }

    val bytesServed = AtomicLong()
    @Volatile var lastChunkBitsPerSecond: Long = 0
        private set
    val upstreamRequests = AtomicInteger()

    init {
        server.executor = executor
        server.createContext("/s/") { ex -> handle(ex) }
        server.createContext("/live/") { ex -> handleLive(ex) }
        server.start()
    }

    /** Forget every registered stream, e.g. at the start of a new load; failures of older loads are then ignored. */
    fun reset() {
        epoch.incrementAndGet()
        streams.clear()
    }

    /** The loopback URL mpv should open for [url]. */
    fun register(role: StreamRole, url: String, headers: Map<String, String>): String {
        val id = nextId.getAndIncrement()
        streams[id] = Registered(url, headers, role, epoch.get())
        return "http://127.0.0.1:${server.address.port}/s/$id"
    }

    /** The loopback URL of the HLS stream [url] with only the quality that plays in it (see [LivePlaylist]). Its pictures and sound still come straight from YouTube. */
    fun registerLive(url: String, headers: Map<String, String>): String {
        val id = nextId.getAndIncrement()
        streams[id] = Registered(url, headers, StreamRole.Muxed, epoch.get())
        return "http://127.0.0.1:${server.address.port}/live/$id.m3u8"
    }

    private fun handleLive(ex: HttpExchange) {
        val stream = ex.requestURI.path.removePrefix("/live/").removeSuffix(".m3u8").toIntOrNull()?.let { streams[it] }
        try {
            if (stream == null) { ex.sendResponseHeaders(404, -1); return }
            val upstream = (URL(stream.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 20_000
                stream.headers.forEach { (k, v) -> setRequestProperty(k, v) }
                upstreamRequests.incrementAndGet()
            }
            val code = upstream.responseCode
            if (code !in 200..299) { report(stream, code, "HTTP error $code ${upstream.responseMessage.orEmpty()}"); ex.sendResponseHeaders(code, -1); return }
            val one = LivePlaylist.bestOnly(upstream.inputStream.use { it.readBytes() }.decodeToString(), upstream.url.toString())
            if (one == null) { // Not a list of qualities: mpv reads the original.
                ex.responseHeaders["Location"] = listOf(stream.url)
                ex.sendResponseHeaders(302, -1)
                return
            }
            val body = one.encodeToByteArray()
            ex.responseHeaders["Content-Type"] = listOf("application/vnd.apple.mpegurl")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.write(body)
        } catch (e: Exception) {
            report(stream, null, "live playlist: ${(e as? IOException)?.let(::describe) ?: e}")
            runCatching { ex.sendResponseHeaders(502, -1) }
        } finally {
            ex.close()
        }
    }

    override fun close() {
        server.stop(0)
        executor.shutdownNow()
    }

    private fun handle(ex: HttpExchange) {
        val id = ex.requestURI.path.removePrefix("/s/").toIntOrNull()
        val stream = id?.let { streams[it] }
        try {
            if (stream == null) { ex.sendResponseHeaders(404, -1); return }
            serve(ex, stream)
        } catch (e: IOException) {
            // mpv hung up (seek, stop): normal.
        } catch (e: Exception) {
            report(stream, null, e.toString())
        } finally {
            ex.close()
        }
    }

    private fun report(stream: Registered?, status: Int?, message: String) {
        if (stream != null && stream.epoch == epoch.get()) onFailure(UpstreamFailure(stream.role, status, message))
    }

    private fun open(stream: Registered, from: Long, toInclusive: Long): HttpURLConnection =
        (URL(stream.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            stream.headers.forEach { (k, v) -> setRequestProperty(k, v) }
            setRequestProperty("Range", "bytes=$from-$toInclusive")
            upstreamRequests.incrementAndGet()
        }

    /**
     * Opens [from]..[toInclusive] and reads the status, trying again after [retryDelaysMs] when the network fails. Throws the last
     * [IOException] when every try failed, or at once when the stream belongs to a load that has been replaced.
     */
    private fun connect(stream: Registered, from: Long, toInclusive: Long): Pair<HttpURLConnection, Int> {
        var attempt = 0
        while (true) {
            val c = open(stream, from, toInclusive)
            try {
                return c to c.responseCode
            } catch (e: IOException) {
                c.disconnect()
                if (attempt >= retryDelaysMs.size || stream.epoch != epoch.get()) throw e
                Thread.sleep(retryDelaysMs[attempt++])
                if (stream.epoch != epoch.get()) throw e
            }
        }
    }

    private fun serve(ex: HttpExchange, stream: Registered) {
        val requested = parseRange(ex.requestHeaders.getFirst("Range"))
        val start = requested?.first ?: 0L
        val head = ex.requestMethod.equals("HEAD", ignoreCase = true)

        var conn: HttpURLConnection
        var chunkEnd: Long
        val total: Long
        val contentType: String?
        try {
            val (opened, code) = connect(stream, start, start + chunkSize - 1)
            conn = opened
            if (code !in 200..299) {
                // Relay the status; mpv logs "HTTP error 403 Forbidden" and we tell the controller.
                report(stream, code, "HTTP error $code ${conn.responseMessage.orEmpty()}")
                ex.sendResponseHeaders(code, -1)
                return
            }
            contentType = conn.contentType
            if (code == 206) {
                val cr = parseContentRange(conn.getHeaderField("Content-Range"))
                chunkEnd = cr?.second ?: (start + conn.contentLengthLong - 1)
                total = cr?.third ?: (chunkEnd + 1)
            } else {
                // Server ignored Range: it is sending everything from byte 0.
                total = conn.contentLengthLong
                chunkEnd = total - 1
                if (start > 0) conn.inputStream.skipNBytes(start)
            }
        } catch (e: IOException) {
            report(stream, null, "connect failed: ${describe(e)}")
            ex.sendResponseHeaders(502, -1)
            return
        }
        if (start >= total) { ex.sendResponseHeaders(416, -1); return }

        val last = minOf(requested?.second ?: (total - 1), total - 1)
        val length = last - start + 1
        contentType?.let { ex.responseHeaders["Content-Type"] = listOf(it) }
        ex.responseHeaders["Accept-Ranges"] = listOf("bytes")
        if (head) ex.responseHeaders["Content-Length"] = listOf(length.toString()) // -1 below means "no body", not "no length"
        if (requested != null) {
            ex.responseHeaders["Content-Range"] = listOf("bytes $start-$last/$total")
            ex.sendResponseHeaders(206, if (head) -1 else length)
        } else {
            ex.sendResponseHeaders(200, if (head) -1 else length)
        }
        if (head) { conn.disconnect(); return }

        var position = start
        var retries = 0
        while (true) {
            val t0 = System.nanoTime()
            var got = 0L
            try {
                val upstream: InputStream = conn.inputStream
                val buffer = ByteArray(64 * 1024)
                while (position <= minOf(chunkEnd, last)) {
                    val n = upstream.read(buffer, 0, minOf(buffer.size.toLong(), minOf(chunkEnd, last) - position + 1).toInt())
                    if (n < 0) throw IOException("upstream ended early at $position of ${minOf(chunkEnd, last)}")
                    try { ex.responseBody.write(buffer, 0, n) } catch (e: IOException) { throw ClientGone() }
                    position += n; got += n
                }
                bytesServed.addAndGet(got)
                val ns = System.nanoTime() - t0
                if (ns > 0 && got > 100_000) lastChunkBitsPerSecond = got * 8 * 1_000_000_000L / ns
                conn.disconnect()
            } catch (e: ClientGone) {
                conn.disconnect(); return
            } catch (e: IOException) {
                conn.disconnect()
                if (retries++ >= 2) { report(stream, null, "upstream read failed: ${e.message}"); ex.close(); return }
                bytesServed.addAndGet(got)
                conn = reopen(stream, position, ex) ?: return
                chunkEnd = minOf(position + chunkSize - 1, total - 1)
                continue
            }
            if (position > last) return
            // Next chunk.
            chunkEnd = minOf(position + chunkSize - 1, total - 1)
            val code = try { connect(stream, position, chunkEnd).also { conn = it.first }.second } catch (e: IOException) { report(stream, null, "chunk request failed: ${describe(e)}"); ex.close(); return }
            if (code != 206 && code != 200) {
                report(stream, code, "HTTP error $code ${conn.responseMessage.orEmpty()} on chunk at $position")
                ex.close(); return
            }
        }
    }

    private fun reopen(stream: Registered, position: Long, ex: HttpExchange): HttpURLConnection? {
        val (c, code) = try { connect(stream, position, position + chunkSize - 1) } catch (e: IOException) { report(stream, null, "reconnect failed: ${describe(e)}"); ex.close(); return null }
        if (code != 206 && code != 200) { report(stream, code, "HTTP error $code on reconnect at $position"); ex.close(); return null }
        return c
    }

    /** An [java.net.UnknownHostException]'s message is only the host name; say what went wrong. */
    private fun describe(e: IOException): String =
        if (e is java.net.UnknownHostException) "could not look up ${e.message} (DNS)" else e.message ?: e.toString()

    /** The write to mpv failed (it seeked or stopped), as opposed to the upstream read failing. */
    private class ClientGone : IOException()
}
