package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.core.settings.VideoListSize
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Customize > Size > Video lists: with Large every list has its pictures on top, as wide as a phone's page or a grid's column; the queue stays small. */
@OptIn(ExperimentalTestApi::class)
class LargeVideoListsUiTest {
    private fun DesktopComposeUiTest.settle() { repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }

    private fun page(name: String, desktop: Boolean = false, size: VideoListSize = VideoListSize.LARGE, font: Float = 1f, open: (Fixture) -> Unit, check: DesktopComposeUiTest.(Fixture) -> Unit) =
        runDesktopComposeUiTest(if (desktop) 1280 else 360, 800) {
            val f = buildFixture(withDownloads = true)
            f.settings.set(LookSettings.theme, ThemeMode.LIGHT)
            f.settings.set(LookSettings.videoLists, size)
            open(f)
            setContent { CompositionLocalProvider(LocalVelaPlatform provides if (desktop) VelaPlatform.DESKTOP else VelaPlatform.ANDROID, LocalDensity provides Density(1f, font)) { AppUnderTest(f) } }
            waitForIdle(); settle()
            screenshot("large/$name")
            check(f)
        }

    /** The pictures inside [tag], as (left, width). */
    private fun DesktopComposeUiTest.pictures(tag: String) = onAllNodes(hasTestTag("card.thumbnail") and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot.left to it.boundsInRoot.width }

    private fun DesktopComposeUiTest.assertPageWide(tag: String) {
        val all = pictures(tag)
        assertTrue(all.isNotEmpty(), "no pictures in $tag")
        all.forEach { (left, width) -> assertEquals(16f, left, 1f, "$tag starts at the margin"); assertEquals(328f, width, 1f, "$tag fills the page") }
    }

    private fun DesktopComposeUiTest.assertGrid(tag: String) {
        val all = pictures(tag)
        assertTrue(all.map { it.first.toInt() }.distinct().size > 1, "$tag has more than one column: $all")
        assertTrue(all.all { abs(it.second - all[0].second) <= 1f && it.second in 200f..340f }, "$tag has cards of one size: $all")
    }

    private fun library(f: Fixture, route: Route) { f.navigator.selectTab(Route.Library); f.navigator.push(route) }
    private fun mine(f: Fixture) = Route.Playlist(f.services.playlists.all().first { !it.isWatchLater }.id)

    @Test fun historyPhone() = page("history-phone", open = { library(it, Route.History) }) {
        assertPageWide("history.list")
        onAllNodesWithTag("history.row").onFirst().performTouchInput { longClick() }; settle()
        screenshot("large/history-selecting")
        onNodeWithTag("history.deleteSelected").assertIsDisplayed()
    }
    @Test fun downloadsPhone() = page("downloads-phone", open = { library(it, Route.Downloads) }) { assertPageWide("downloads.list") }
    @Test fun downloadsLargeText() = page("downloads-200", font = 2f, open = { library(it, Route.Downloads) }) { assertPageWide("downloads.list") }
    @Test fun playlistPhone() = page("playlist-phone", open = { library(it, mine(it)) }) { assertPageWide("playlist.list") }
    @Test fun subscriptionsPhone() = page("subscriptions-phone", open = { it.navigator.selectTab(Route.Subscriptions) }) { assertPageWide("subs.feed") }
    @Test fun searchPhone() = page("search-phone", open = { it.navigator.push(Route.Search("home server")) }) { assertPageWide("search.list") }

    @Test fun historyDesktop() = page("history-desktop", desktop = true, open = { library(it, Route.History) }) { assertGrid("history.list") }
    @Test fun downloadsDesktop() = page("downloads-desktop", desktop = true, open = { library(it, Route.Downloads) }) { assertGrid("downloads.list") }
    @Test fun playlistDesktop() = page("playlist-desktop", desktop = true, open = { library(it, mine(it)) }) { assertGrid("playlist.list") }

    @Test fun upNextIsLargeAndTheQueueStaysSmall() = page("video-desktop", desktop = true, open = { it.navigator.push(Route.Video(FakeData.videos[0])) }) { f ->
        val before = onAllNodes(hasTestTag("card.thumbnail"), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot.width }
        // Home's own cards are still there behind the video.
        assertTrue(before.count { it in 371f..373f } >= 2, "Up next is as wide as its column: $before")
        f.navigator.addToQueue(FakeData.videos[2]); f.navigator.addToQueue(FakeData.videos[3]); settle()
        screenshot("large/video-desktop-queue")
        assertTrue(pictures("queue.row").let { q -> q.isNotEmpty() && q.all { it.second < 160f } }, "the queue is small: ${pictures("queue.row")}")
    }

    @Test fun smallIsAsBefore() = page("history-small", size = VideoListSize.SMALL, open = { library(it, Route.History) }) {
        assertTrue(pictures("history.list").let { p -> p.isNotEmpty() && p.all { it.second in 115f..117f } })
    }

    @Test fun theSettingIsUnderSize() = page("customize-phone", size = VideoListSize.SMALL, open = { it.navigator.selectTab(Route.Settings); it.navigator.push(Route.Customize) }) {
        assertEquals(VideoListSize.SMALL, it.settings.resolve(LookSettings.videoLists))
        onNodeWithTag("customize.list").performScrollToNode(hasTestTag("setting.look.cardSize")); settle()
        onNode(hasText("Large") and hasAnyAncestor(hasTestTag("setting.look.videoLists"))).performClick(); settle()
        screenshot("large/customize-phone-size")
        assertEquals(VideoListSize.LARGE, it.settings.resolve(LookSettings.videoLists))
    }
}
