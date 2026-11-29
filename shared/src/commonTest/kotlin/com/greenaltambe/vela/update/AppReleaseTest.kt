package com.greenaltambe.vela.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppReleaseTest {
    private fun v(s: String) = AppVersion.parse(s)!!

    @Test fun versionsOrderLikeTheReleases() {
        val order = listOf("0.6.1-alpha.2", "0.6.1-beta.2", "0.6.1-beta.10", "0.6.1-rc.1", "0.6.1", "0.6.2-beta.1", "0.7.0", "1.0.0")
        order.zipWithNext().forEach { (a, b) -> assertTrue(v(a) < v(b), "$a < $b") }
        assertEquals(v("v0.6.1-beta.7"), v("0.6.1-beta.7"))
        listOf("", "nightly", "1.2", "1.2.3-preview", "1.2.3-beta", "1.2.3.4").forEach { assertNull(AppVersion.parse(it), it) }
    }

    @Test fun everythingBelowOneIsCalledBeta() {
        assertEquals("0.7.0 (beta)", versionLabel("0.7.0"))
        assertEquals("1.0.0", versionLabel("1.0.0"))
        assertEquals("0.6.1-beta.9", versionLabel("0.6.1-beta.9"), "it says so already")
        assertEquals("nightly", versionLabel("nightly"))
    }

    private val site = "https://github.com/o/r"
    private fun release(tag: String, prerelease: Boolean = false, draft: Boolean = false, host: String = site) =
        """{"tag_name":"$tag","draft":$draft,"prerelease":$prerelease,"html_url":"$host/releases/tag/$tag","assets":[{"name":"a.apk","browser_download_url":"$host/releases/download/$tag/a.apk"}]}"""
    private fun newer(vararg releases: String, current: String = "0.7.0") = newerRelease("[${releases.joinToString()}]", v(current), "o/r")

    @Test fun theHighestNewerReleaseIsTakenWhateverTheOrder() {
        val found = newer(release("v0.8.0"), release("v0.10.0"), release("v0.9.0"))!!
        assertEquals("0.10.0", found.version)
        assertEquals("$site/releases/tag/v0.10.0", found.pageUrl)
        assertEquals("$site/releases/download/v0.10.0/a.apk", found.files["a.apk"])
    }

    @Test fun theLastOldNumberIsOfferedTheNewOnes() {
        assertEquals("0.7.0", newer(release("v0.7.0"), release("v0.6.1-beta.9", prerelease = true), current = "0.6.1-beta.9")?.version)
    }

    @Test fun sameOlderDraftAndUnreadableTagsAreNotOffered() {
        assertNull(newer(release("v0.7.0"), release("v0.6.0"), release("v0.9.0", draft = true), release("nightly")))
    }

    @Test fun releasesMarkedOrNumberedAsPreReleasesAreNotOffered() {
        assertNull(newer(release("v0.8.0", prerelease = true), release("v0.8.1-rc.1")))
        assertEquals("0.7.1", newer(release("v0.8.0", prerelease = true), release("v0.7.1"))?.version)
    }

    @Test fun addressesOutsideTheRepositoryAreDropped() {
        val found = newer(release("v0.8.0", host = "https://evil.example/o/r"))!!
        assertEquals(emptyMap(), found.files)
        assertEquals("$site/releases", found.pageUrl)
    }

    @Test fun anAnswerThatIsNotAListFails() {
        assertFailsWith<IllegalArgumentException> { newerRelease("""{"message":"Not Found"}""", v("1.0.0"), "o/r") }
    }

    @Test fun theChecksumListingIsReadByExactName() {
        val a = "a".repeat(64); val b = "B".repeat(64)
        val sums = "$a  Vela-1.apk\r\n$b *Vela-1.apk.sig\nshort  other\n"
        assertEquals(a, checksumFor(sums, "Vela-1.apk"))
        assertEquals(b.lowercase(), checksumFor(sums, "Vela-1.apk.sig"))
        assertNull(checksumFor(sums, "Vela-1"))
        assertNull(checksumFor(sums, "other"))
    }
}
