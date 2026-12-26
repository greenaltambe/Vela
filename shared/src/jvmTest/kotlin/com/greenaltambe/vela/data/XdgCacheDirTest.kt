package com.greenaltambe.vela.data

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class XdgCacheDirTest {
    private val home: File = Files.createTempDirectory("vela-cache").toFile()
    @AfterTest fun clean() { home.deleteRecursively() }
    private fun dir(windows: Boolean = false, vararg env: Pair<String, String>) = XdgPaths.cacheDir(env.toMap()::get, home.path, windows)

    @Test fun itFollowsTheVariableAndIgnoresARelativeOne() {
        assertEquals(File(home, ".cache/vela"), dir()); assertTrue(dir().isDirectory)
        assertEquals(File(home, "c/vela"), dir(false, "XDG_CACHE_HOME" to "${home.path}/c"))
        assertEquals(File(home, ".cache/vela"), dir(false, "XDG_CACHE_HOME" to "c"))
        assertEquals(File(home, "local/vela/cache"), dir(true, "LOCALAPPDATA" to "${home.path}/local"))
    }
}
