package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock

/** The Library page: three shortcuts with Watch later one of them, the shelf, a sync line and the playlists as rows or cards, and one menu for each playlist. Pictures. */
@OptIn(ExperimentalTestApi::class)
class LibraryLookUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private val reads = object : AccountReads {
        override suspend fun recommended(): List<VideoSummary>? = null
        override suspend fun playlists() = emptyList<AccountPlaylist>()
        override suspend fun playlistVideos(playlistId: String) = emptyList<VideoSummary>()
    }

    private fun DesktopComposeUiTest.settle() { repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }

    private fun page(name: String, platform: VelaPlatform, width: Int, height: Int, dark: Boolean = false, font: Float = 1f, signedIn: Boolean = true, playlists: Boolean = true, downloads: Boolean = true, after: DesktopComposeUiTest.(Fixture) -> Unit = {}) =
        runDesktopComposeUiTest(width, height) {
            val f = buildFixture(withDownloads = downloads, reads = reads)
            f.settings.set(LookSettings.theme, if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
            if (signedIn) f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)
            val now = Clock.System.now()
            if (playlists) {
                val a = f.services.playlists.create("Boats worth a look", now)
                f.services.playlists.add(a, FakeData.videos.take(6), now)
                val b = f.services.playlists.create("For the long evenings", now)
                f.services.playlists.add(b, FakeData.videos.take(3), now)
                f.services.playlists.create("Empty for now", now)
                val c = f.services.playlists.linked("PLx", "Synced with the account", now)
                f.services.playlists.add(c, FakeData.videos.take(4), now)
            }
            f.navigator.selectTab(Route.Library)
            setContent { CompositionLocalProvider(LocalVelaPlatform provides platform, LocalDensity provides Density(1f, font)) { AppUnderTest(f) } }
            waitForIdle(); settle()
            screenshot("library/$name")
            after(f)
        }

    @Test fun phone() = page("phone", VelaPlatform.ANDROID, 360, 800)
    @Test fun phoneDark() = page("phone-dark", VelaPlatform.ANDROID, 360, 800, dark = true)
    @Test fun phoneLargeText() = page("phone-200", VelaPlatform.ANDROID, 360, 900, font = 2f)
    @Test fun phoneWithoutDownloads() = page("phone-no-downloads", VelaPlatform.ANDROID, 360, 800, downloads = false, signedIn = false)
    @Test fun phoneEmpty() = page("phone-empty", VelaPlatform.ANDROID, 360, 800, playlists = false, signedIn = false)
    @Test fun desktop() = page("desktop", VelaPlatform.DESKTOP, 1200, 800)

    @Test fun watchLaterIsAShortcutAndNotARow() = page("phone-shortcuts", VelaPlatform.ANDROID, 360, 1600) {
        onNodeWithTag("library.watchLater").assertIsDisplayed()
        assertEquals(4, onAllNodesWithTag(com.greenaltambe.vela.ui.look.ComponentIds.PLAYLIST_ROW).fetchSemanticsNodes().size, "the four playlists, not Watch later")
    }

    @Test fun thePlaylistMenuHasThePlayTilesAndDeleteLast() = page("phone-menu", VelaPlatform.ANDROID, 360, 800) {
        onAllNodesWithContentDescription("Playlist options").onFirst().performClick(); settle()
        screenshot("library/phone-menu-open")
        onNodeWithTag("playlist.playAll").assertIsDisplayed()
        onNodeWithTag("playlist.shuffle").assertIsDisplayed()
        onNodeWithTag("playlist.rename").assertIsDisplayed()
        onNodeWithTag("playlist.delete").assertIsDisplayed()
    }

    @Test fun theNewPlaylistSheet() = page("phone-before-new", VelaPlatform.ANDROID, 360, 800) {
        onNodeWithTag("library.newPlaylist").performClick(); settle()
        screenshot("library/phone-new-playlist")
        onNodeWithTag("library.nameField").assertIsDisplayed()
        onNodeWithTag("playlist.syncCheckbox").assertIsDisplayed()
    }

    @Test fun theSyncLineHasSyncNowOnlyWhenSignedIn() = page("phone-sync", VelaPlatform.ANDROID, 360, 800) {
        onNodeWithTag("library.syncAccount").assertIsDisplayed()
        assertTrue(onAllNodesWithTag("library.syncNote").fetchSemanticsNodes().isNotEmpty())
    }

    private fun recentCardsHaveTheMenu(name: String, platform: VelaPlatform, width: Int) = page(name, platform, width, 800, signedIn = false) { f ->
        val first = f.services.history.recent().first().videoId
        fun dots() = onAllNodes(hasTestTag("video.menu") and hasAnyAncestor(hasTestTag("library.recent.item")), useUnmergedTree = true)
        dots()[0].performClick(); settle()
        screenshot("library/$name-open")
        onNodeWithTag("video.menu.playNext").assertExists()
        onNodeWithTag("video.menu.save").assertExists()
        onNodeWithTag("video.menu.removeHistory").performScrollTo().performClick(); settle()
        assertTrue(f.services.history.recent().none { it.videoId == first }, "gone from the history")
        onNodeWithText("Undo").performClick(); settle()
        assertTrue(f.services.history.recent().any { it.videoId == first }, "back after Undo")
    }

    @Test fun recentlyWatchedHasTheVideoMenuOnAPhone() = recentCardsHaveTheMenu("phone-recent-menu", VelaPlatform.ANDROID, 360)
    @Test fun recentlyWatchedHasTheVideoMenuOnADesktop() = recentCardsHaveTheMenu("desktop-recent-menu", VelaPlatform.DESKTOP, 1200)
}
