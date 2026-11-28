package com.greenaltambe.vela.update

import com.greenaltambe.vela.core.http.ApiClient
import com.greenaltambe.vela.core.http.HttpRequest
import com.greenaltambe.vela.core.http.HttpResponse
import com.greenaltambe.vela.core.http.HttpTransport
import com.greenaltambe.vela.core.http.InMemoryApiCache
import com.greenaltambe.vela.core.http.TransportException
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdaterTest {
    private val base = "https://github.com/o/r/releases/download/v1.1.0"
    private val good = "c".repeat(64)

    private class Net(var releases: String, var sums: String) : HttpTransport {
        var offline = false
        val asked = mutableListOf<String>()
        override suspend fun execute(request: HttpRequest): HttpResponse {
            asked += request.url
            if (offline) throw TransportException("offline")
            return HttpResponse(200, if (request.url.endsWith(CHECKSUMS_FILE)) sums else releases)
        }
    }

    private class Platform(var hash: String) : UpdatePlatform {
        val fetched = mutableListOf<String>(); val kept = mutableListOf<String>(); val discarded = mutableListOf<String>(); val opened = mutableListOf<String>()
        var supported = true
        var fail = false
        override fun fileName(version: String) = if (supported) "Vela-$version.apk" else null
        override suspend fun fetch(url: String, name: String, onProgress: (Long, Long?) -> Unit): String { fetched += url; if (fail) error("cut off"); onProgress(1, 2); return hash }
        override fun keep(name: String) = "/d/$name".also { kept += name }
        override fun discard(name: String) { discarded += name }
        override fun open(path: String): String? { opened += path; return null }
    }

    private class Time(var at: Instant = Instant.parse("2026-01-01T00:00:00Z")) : Clock { override fun now() = at }

    private val list = """[{"tag_name":"v1.1.0","html_url":"https://github.com/o/r/releases/tag/v1.1.0","assets":[
        {"name":"Vela-1.1.0.apk","browser_download_url":"$base/Vela-1.1.0.apk"},{"name":"SHA256SUMS","browser_download_url":"$base/SHA256SUMS"}]}]"""

    private val net = Net(list, "$good  Vela-1.1.0.apk\n")
    private val platform = Platform(good)
    private val store = InMemorySettingsStore()
    private val settings = SettingsResolver(InMemorySettingsStore())
    private val time = Time()
    private fun TestScope.updater(version: String = "1.0.0") =
        AppUpdater(version, ApiClient(net, InMemoryApiCache(), time, retries = 0), store, settings, platform, this, time, "o/r")

    @Test fun theStartCheckAsksOnceADayAndAnnouncesUntilDismissed() = runTest {
        val u = updater()
        u.checkOnStart(); advanceUntilIdle()
        assertEquals("1.1.0", u.state.value.release?.version)
        assertTrue(u.state.value.announce)
        assertEquals(1, net.asked.size)

        // A restart the same day: nothing is asked, the answer is remembered and still announced.
        time.at += 23.hours
        val again = updater()
        again.checkOnStart(); advanceUntilIdle()
        assertTrue(again.state.value.announce)
        assertEquals(1, net.asked.size)

        again.dismiss()
        time.at += 2.hours
        val later = updater()
        later.checkOnStart(); advanceUntilIdle()
        assertEquals(2, net.asked.size)
        assertFalse(later.state.value.announce, "a dismissed version is not announced again")
        assertNotNull(later.state.value.release)
    }

    @Test fun switchedOffNothingIsAskedByItselfButTheButtonWorks() = runTest {
        settings.set(Settings.updatesCheck, false)
        val u = updater()
        u.checkOnStart(); advanceUntilIdle()
        assertTrue(net.asked.isEmpty())
        u.checkNow(); advanceUntilIdle()
        assertEquals("1.1.0", u.state.value.release?.version)
        assertFalse(u.state.value.announce, "whoever pressed the button is looking at the answer")
    }

    @Test fun aFailedCheckSaysSoKeepsWhatWasKnownAndIsTriedAgain() = runTest {
        val u = updater()
        u.checkNow(); advanceUntilIdle()
        net.offline = true
        u.checkNow(); advanceUntilIdle()
        assertTrue(u.state.value.problem!!.startsWith("Could not check"))
        assertEquals("1.1.0", u.state.value.release?.version)
        assertFalse(u.state.value.checking)
    }

    @Test fun anUnexpectedAnswerIsAProblemNotACrash() = runTest {
        net.releases = "<html>"
        val u = updater()
        u.checkNow(); advanceUntilIdle()
        assertTrue(u.state.value.problem!!.startsWith("Could not check"))
        assertNull(u.state.value.checkedAt)
    }

    @Test fun theRememberedReleaseGoesOnceItIsInstalled() = runTest {
        updater().checkNow(); advanceUntilIdle()
        assertNull(updater("1.1.0").state.value.release)
    }

    @Test fun aMatchingDownloadIsKeptAndOpened() = runTest {
        val u = updater()
        u.checkNow(); advanceUntilIdle()
        u.download(); u.download(); advanceUntilIdle()
        assertEquals(listOf("$base/Vela-1.1.0.apk"), platform.fetched, "a second press while downloading does nothing")
        assertEquals("/d/Vela-1.1.0.apk", u.state.value.file)
        assertEquals(listOf("/d/Vela-1.1.0.apk"), platform.opened)
        assertTrue(platform.discarded.isEmpty())
        assertFalse(u.state.value.downloading)
        u.openDownloaded()
        assertEquals(2, platform.opened.size)
    }

    @Test fun aWrongChecksumAndACutDownloadAreRemovedAndNeverOpened() = runTest {
        val u = updater()
        u.checkNow(); advanceUntilIdle()
        platform.hash = "d".repeat(64)
        u.download(); advanceUntilIdle()
        assertTrue("checksum" in u.state.value.problem!!)
        platform.fail = true
        u.download(); advanceUntilIdle()
        assertTrue("cut off" in u.state.value.problem!!)
        assertEquals(2, platform.discarded.size)
        assertTrue(platform.kept.isEmpty() && platform.opened.isEmpty())
        assertNull(u.state.value.file)
    }

    @Test fun nothingIsDownloadedWithoutAChecksumForTheFile() = runTest {
        net.sums = "$good  something-else\n"
        val u = updater()
        u.checkNow(); advanceUntilIdle()
        u.download(); advanceUntilIdle()
        assertTrue(platform.fetched.isEmpty())
        assertTrue("does not list" in u.state.value.problem!!)
    }

    @Test fun aCopyThatCannotUpdateItselfOnlyGetsThePage() = runTest {
        platform.supported = false
        val u = updater()
        u.checkNow(); advanceUntilIdle()
        assertFalse(u.canDownload(u.state.value.release!!))
        u.download(); advanceUntilIdle()
        assertTrue(platform.fetched.isEmpty())
    }
}
