package com.greenaltambe.vela.net

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateFilesTest {
    private val folder = File(Files.createTempDirectory("vela-update").toFile(), "updates")
    private val files = UpdateFiles({ folder })

    @Test fun theFileIsHashedWhileItArrivesAndNamedOnlyWhenKept() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse().setBody("abc"))
            val seen = mutableListOf<Pair<Long, Long?>>()
            val hash = files.fetch(server.url("/a").toString(), "a.apk") { d, t -> seen += d to t }
            // sha256("abc")
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash)
            assertFalse(File(folder, "a.apk").exists())
            assertEquals(3L to 3L, seen.last())
            assertEquals("abc", files.keep("a.apk").readText())
            assertEquals(listOf("a.apk"), folder.list()!!.toList())
        }
    }

    @Test fun anErrorAnswerFailsDiscardRemovesAndPathsAreRefused() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse().setResponseCode(404))
            assertFailsWith<IOException> { files.fetch(server.url("/a").toString(), "a.apk") { _, _ -> } }
            server.enqueue(MockResponse().setBody("abc"))
            files.fetch(server.url("/a").toString(), "a.apk") { _, _ -> }
            files.discard("a.apk")
            assertTrue(folder.list()!!.isEmpty())
            listOf("../a", "x/a", "", ".hidden").forEach { assertFailsWith<IllegalArgumentException>(it) { files.keep(it) } }
        }
    }
}
