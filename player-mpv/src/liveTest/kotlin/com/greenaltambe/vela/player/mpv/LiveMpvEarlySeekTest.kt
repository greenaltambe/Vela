package com.greenaltambe.vela.player.mpv

import com.greenaltambe.vela.player.PlaybackMetadata
import com.greenaltambe.vela.player.PlaybackPlan
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.PlayerEvent
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.assertEquals

/**
 * Real libmpv, no network: a seek sent while the file is still opening, as when SponsorBlock skips a segment at the very start or a key is pressed
 * early. It has to land, and must never end the viewing with an error.
 */
class LiveMpvEarlySeekTest {
    /** A silent mono WAV file. */
    private fun silence(seconds: Int): File {
        val rate = 8000
        val data = rate * 2 * seconds
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(data)
        return File.createTempFile("vela-silence", ".wav").apply { deleteOnExit(); writeBytes(b.array()) }
    }

    @Test fun aSeekWhileTheFileOpensLandsAndIsNoError() {
        val backend = MpvLibrary.load()
        assumeTrue("SKIPPED: libmpv not loadable: ${backend.exceptionOrNull()?.message}", backend.isSuccess)
        val file = silence(120)
        val controller = MpvPlayerController(backend.getOrThrow(), MpvConfig(chunkedRanges = false, extraOptions = mapOf("ao" to "null")))
        val events = EventCollector(controller)
        var landed = 0
        val loads = 10
        try {
            repeat(loads) { i ->
                events.events.clear()
                controller.load(PlaybackPlan.Local(file.path, hasVideo = false), 0, true, PlaybackMetadata())
                controller.seekTo(30_000)
                // The state shows the target at once, so mpv itself is asked where it is.
                val end = System.currentTimeMillis() + 5_000
                fun real() = controller.property("time-pos")?.toDoubleOrNull()
                while (System.currentTimeMillis() < end && controller.state.value.status != PlaybackStatus.ERROR && (real() ?: 0.0) < 30.0) Thread.sleep(20)
                Thread.sleep(300)
                val errors = events.events.filterIsInstance<PlayerEvent.Error>().map { it.error.message }
                val at = real()
                if (errors.isEmpty() && at != null && at >= 30.0) landed++
                println("load ${i + 1}: status=${controller.state.value.status} mpv at=${at} errors=$errors")
            }
        } finally { events.stop(); controller.release() }
        println("landed $landed of $loads")
        assertEquals(loads, landed)
    }
}
