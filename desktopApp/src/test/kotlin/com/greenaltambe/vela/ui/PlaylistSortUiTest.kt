@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.data.PlaylistListSort
import com.greenaltambe.vela.data.PlaylistVideoSort
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Sorting your own playlists: a playlist's videos (kept per playlist) and the Library's list of playlists (one setting). */
class PlaylistSortUiTest {
    private fun v(id: String, title: String) = VideoSummary(id, title, "UC$id", "Channel $id", null, 120)

    @Test fun aPlaylistsVideosCanBeSortedTheSortIsKeptAndPlayAllFollowsIt() = runDesktopComposeUiTest(1280, 1000) {
        val f = buildFixture(withDownloads = false)
        val now = kotlin.time.Clock.System.now()
        val id = f.services.playlists.create("Sort me", now)
        f.services.playlists.add(id, listOf(v("s1", "Cherry pie"), v("s2", "apple tart"), v("s3", "Banana bread")), now)
        f.navigator.selectTab(Route.Library)
        setContent { AppUnderTest(f) }; waitForIdle()
        runOnUiThread { f.navigator.push(Route.Playlist(id)) }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("playlist.row").fetchSemanticsNodes().size == 3 }
        fun order() = listOf("Cherry pie", "apple tart", "Banana bread").sortedBy { t -> onNodeWithText(t, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top }

        assertEquals(listOf("Cherry pie", "apple tart", "Banana bread"), order(), "playlist order at first")
        onNodeWithTag("playlist.sort").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("playlist.sort.title").performClick(); waitForIdle()
        assertEquals(listOf("apple tart", "Banana bread", "Cherry pie"), order(), "title A to Z, case ignored")
        assertEquals(PlaylistVideoSort.TITLE, f.services.playlists.get(id)!!.sort)

        // Moving makes no sense in a sorted list: the row menu offers playlist order instead.
        onAllNodesWithTag("playlist.itemMenu").onFirst().performClick(); waitForIdle()
        onNodeWithText("Move down").assertDoesNotExist()
        onNodeWithTag("playlist.showOrder").assertExists()
        onNodeWithTag("playlist.showOrder").performClick(); waitForIdle()
        assertEquals(PlaylistVideoSort.PLAYLIST, f.services.playlists.get(id)!!.sort)
        assertEquals(listOf("Cherry pie", "apple tart", "Banana bread"), order())

        // Kept when the page is opened again; Play all queues what is shown.
        onNodeWithTag("playlist.sort").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("playlist.sort.title").performClick(); waitForIdle()
        runOnUiThread { f.navigator.back() }; waitForIdle()
        runOnUiThread { f.navigator.push(Route.Playlist(id)) }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("playlist.row").fetchSemanticsNodes().size == 3 }
        assertEquals(listOf("apple tart", "Banana bread", "Cherry pie"), order())
        onNodeWithTag("playlist.playAll").performClick(); waitForIdle()
        assertEquals("s2", f.navigator.nowPlaying?.id)
        assertEquals(listOf("s3", "s1"), f.navigator.queue.map { it.id })
        assertEquals(listOf("s1", "s2", "s3"), f.services.playlists.items(id).map { it.videoId }, "the stored order is unchanged")
    }

    @Test fun mostPopularSaysWhichVideosHaveNoViewCount() = runDesktopComposeUiTest(1280, 1000) {
        val f = buildFixture(withDownloads = false)
        val now = kotlin.time.Clock.System.now()
        val id = f.services.playlists.create("By views", now)
        f.services.playlists.add(id, listOf(v("s1", "Unknown"), v("s2", "Few").copy(viewCount = 5), v("s3", "Many").copy(viewCount = 500)), now)
        f.navigator.selectTab(Route.Library)
        setContent { AppUnderTest(f) }; waitForIdle()
        runOnUiThread { f.navigator.push(Route.Playlist(id)) }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("playlist.row").fetchSemanticsNodes().size == 3 }
        onNodeWithTag("playlist.views").assertDoesNotExist()
        onNodeWithTag("playlist.sort").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("playlist.sort.popular").performClick(); waitForIdle()
        assertEquals(listOf("Many", "Few", "Unknown"), listOf("Unknown", "Few", "Many").sortedBy { t -> onNodeWithText(t, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top })
        onNodeWithText("1 video has no view count and comes last.").assertExists()
    }

    @Test fun theLibraryCanListPlaylistsByNameAndWatchLaterIsAShortcutNotARow() = runDesktopComposeUiTest(1280, 1400) {
        val f = buildFixture(withDownloads = false)
        val now = kotlin.time.Clock.System.now()
        f.services.playlists.create("zebra crossings", now)
        f.services.playlists.create("Apples", now + kotlin.time.Duration.parse("1s"))
        f.navigator.selectTab(Route.Library)
        setContent { AppUnderTest(f) }; waitForIdle()
        fun names() = onAllNodesWithTag(ComponentIds.PLAYLIST_ROW).fetchSemanticsNodes().map { n ->
            n to n.boundsInRoot
        }.sortedWith(compareBy({ it.second.top }, { it.second.left })).map { (n, _) ->
            onAllNodes(hasAnyAncestor(hasTestTag(ComponentIds.PLAYLIST_ROW)), useUnmergedTree = true).fetchSemanticsNodes()
                .filter { c -> generateSequence(c.parent) { it.parent }.any { it.id == n.id } }
                .flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }.firstOrNull()?.text.orEmpty()
        }
        val before = names()
        assertTrue("Watch later" !in before, "Watch later is a shortcut of its own: $before")
        onNodeWithTag("library.watchLater").assertExists()
        assertTrue(before.indexOf("zebra crossings") < before.indexOf("Apples"), "oldest first by default: $before")
        onNodeWithTag("library.sort").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("library.sort.name").performClick(); waitForIdle()
        val after = names()
                assertTrue(after.indexOf("Apples") < after.indexOf("zebra crossings"), "A to Z: $after")
        assertEquals(PlaylistListSort.NAME, f.services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.libraryPlaylistOrder))
    }
}
