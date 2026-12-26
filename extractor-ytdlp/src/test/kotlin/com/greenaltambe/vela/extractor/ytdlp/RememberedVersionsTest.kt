package com.greenaltambe.vela.extractor.ytdlp

import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

class RememberedVersionsTest {
    private val dir = Files.createTempDirectory("vela-versions").toFile()
    @AfterTest fun clean() { dir.deleteRecursively() }

    private val program = java.io.File(dir, "yt-dlp").apply { writeText("one") }
    private var says = "2026.11.23"
    private var stored: String? = null
    private val runner = FakeRunner { ProcessOutput(0, says + "\n", "") }
    private fun start() = RememberedVersions(runner, { stored }, { stored = it })
    private suspend fun RememberedVersions.version() = run(listOf(program.path, "--version"), 5.seconds, 4096).stdout.trim()

    @Test fun theNextStartDoesNotRunTheProgram() = runTest {
        assertEquals("2026.11.23", start().run { version(); version() })
        assertEquals("2026.11.23", start().version())
        assertEquals(1, runner.commands.size)
    }

    @Test fun anUpdatedProgramIsAskedAgain() = runTest {
        start().version(); says = "2026.12.20"; program.writeText("another")
        assertEquals("2026.12.20", start().version())
    }

    @Test fun aChangeTheFileDoesNotShowIsFoundAfterTheStart() = runTest {
        start().version(); says = "2026.12.20"
        val s = start(); assertEquals("2026.11.23", s.version()); s.recheck()
        assertEquals("2026.12.20", start().version())
    }

    @Test fun onlyTheVersionQuestionIsAnsweredFromMemoryAndAFailureIsNotKept() = runTest {
        val s = start(); s.version()
        s.run(listOf(program.path, "--dump-single-json", "x"), 5.seconds, 4096); assertEquals(2, runner.commands.size)
        stored = null
        val broken = FakeRunner.failing(1, "boom")
        assertEquals(1, RememberedVersions(broken, { stored }, { stored = it }).run(listOf(program.path, "--version"), 5.seconds, 4096).exitCode)
        assertNull(stored)
    }
}
