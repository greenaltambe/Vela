@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.http.HttpResponse
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.VelaPlatform
import com.greenaltambe.vela.ui.platform.WindowControls
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** The video page as it was drawn: what lies where on a phone upright and sideways, on a desktop window and in full screen, and what its panel does. */
class VideoPageUiTest {
    private val now = Clock.System.now()
    private val video = VideoSummary("sail1", "How we rebuilt a 1932 sailing boat with hand tools in a small shed", "UCboat", "Harbour Workshop", null, 1_845, 482_000, uploadedAt = now - 2.days)
    private val nexts = listOf(
        VideoSummary("n1", "Steaming oak planks without a steam box", "UCboat", "Harbour Workshop", null, 1_120, 210_000, uploadedAt = now - 20.days),
        VideoSummary("n2", "Every knot a small boat needs, shown slowly", "UCknot", "Rope and Rig", null, 914, 1_300_000, uploadedAt = now - 300.days),
        VideoSummary("n3", "A week alone on the canal", "UCcanal", "Slow Water", null, 2_410, 96_000, uploadedAt = now - 6.days),
        VideoSummary("n4", "Caulking a wooden hull from start to finish", "UCboat", "Harbour Workshop", null, 1_733, 88_000, uploadedAt = now - 70.days),
        VideoSummary("n5", "Sharpening a plane iron in five minutes", "UCwood", "Bench Notes", null, 305, 640_000, uploadedAt = now - 30.days),
        VideoSummary("n6", "Why old sails are red", "UCknot", "Rope and Rig", null, 480, 51_000, uploadedAt = now - 11.days),
    )
    private val info = VideoInfo(
        video.id, video.title, "Two winters, one shed and no power tools. This is the whole story of the boat, from the day we found her to the day she sailed.\n\n0:00 Finding her\n4:10 New planks\n9:32 Raising the sail\n\nPlans: https://example.com/plans",
        "UCboat", video.channelName, 1_845, 482_000, 21_000, uploadDate = now - 2.days, subscriberCount = 318_000, tags = listOf("boats", "woodwork", "restoration"),
        chapters = listOf(Chapter("Finding her", 0), Chapter("New planks", 250), Chapter("Raising the sail", 572), Chapter("First water", 1_000), Chapter("What we learned", 1_500)),
    )
    private val comments = listOf(
        Comment("c1", "@mira.paints", "The moment the sail goes up at 9:32 gave me goosebumps. Two winters of work in one minute.", 2_100, "1 day ago", replyCount = 14, isPinned = true, repliesContinuation = "r1", isHearted = true),
        Comment("c2", "@oldtiller", "My grandfather had the same boat. Thank you for showing the joints up close.", 842, "2 days ago", replyCount = 3, repliesContinuation = "r2"),
        Comment("c3", "@harbourworkshop", "Plans are linked in the description.", 96, "2 days ago", isByCreator = true),
    )

    private open inner class Boats : Extractor by FakeExtractor() {
        override suspend fun videoInfo(videoId: String): ExtractorResult<VideoInfo> = ExtractorResult.Success(info)
        override suspend fun related(videoId: String): ExtractorResult<List<VideoSummary>> = ExtractorResult.Success(nexts)
        override suspend fun comments(videoId: String, sort: CommentSort, continuation: String?): ExtractorResult<CommentsPage> = ExtractorResult.Success(CommentsPage(comments, null, totalCount = 1_200))
    }

    private fun fixture(dark: Boolean = false, extractor: Extractor = Boats(), downloads: Boolean = true) = buildFixture(
        dark, withDownloads = downloads, extractorOverride = extractor,
        http = { if ("votes" in it.url) HttpResponse(200, """{"id":"sail1","likes":21000,"dislikes":312,"rating":4.9,"viewCount":482000}""") else HttpResponse(404, "") },
    )

    private class Window(override val isFullscreen: Boolean) : WindowControls { override fun toggleFullscreen() {} }

    private fun page(width: Int, height: Int, dark: Boolean = false, font: Float = 1f, full: Boolean = false, touch: Boolean = width < 1000, f: Fixture = fixture(dark), check: ComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(width, height) {
        f.navigator.push(Route.Video(video))
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, font), LocalWindowControls provides Window(full), LocalVelaPlatform provides (if (touch) VelaPlatform.ANDROID else VelaPlatform.DESKTOP)) { AppUnderTest(f) }
        }
        waitForIdle(); mainClock.advanceTimeBy(1_500); waitForIdle()
        if (!full) waitUntil(timeoutMillis = 10_000) { has("video.title") || has("video.titleBlock") }
        check(f)
        f.dir.deleteRecursively()
    }

    private fun ComposeUiTest.all(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    private fun ComposeUiTest.has(tag: String) = all(tag).isNotEmpty()
    private fun ComposeUiTest.box(tag: String) = all(tag).first().boundsInRoot
    private fun ComposeUiTest.tap(tag: String) { onNodeWithTag(tag, useUnmergedTree = true).performClick(); settle() }
    private fun ComposeUiTest.settle() { waitForIdle(); mainClock.advanceTimeBy(800); waitForIdle() }
    private fun ComposeUiTest.picture(name: String) { (this as DesktopComposeUiTest).screenshot("page-$name") }
    private fun near(a: Float, b: Float, by: Float = 1.5f) = abs(a - b) <= by

    @Test fun upright() = page(360, 793) { f ->
        picture("phone")
        val player = box("video.player")
        assertTrue(near(player.left, 0f) && near(player.width, 360f) && near(player.height, 202.5f), "edge to edge, 16:9: $player")
        val tiles = listOf("video.votes", "video.dislike", "video.save", "video.share", "video.download").map { box(it) }
        assertTrue(near(tiles.first().left, 16f) && near(tiles.last().right, 344f), "the tiles fill the line and none is out of sight: $tiles")
        assertEquals(1, tiles.map { it.top }.distinct().size)
        assertTrue(tiles.all { it.height >= 48f })
        assertTrue(box("video.titleBlock").top < box("video.channelRow").top && box("video.channelRow").top < tiles[0].top && tiles[0].top < box("video.commentsButton").top)
        onNodeWithText("1.2K", substring = true, useUnmergedTree = true).assertExists()
        onNodeWithText("3 of 5", substring = true, useUnmergedTree = true).assertExists()
        // About, then over to the comments and the chapters in the same panel.
        tap("video.titleBlock"); picture("phone-about")
        val panel = box("video.panel")
        assertTrue(near(panel.top, player.bottom) && near(panel.bottom, 793f), "the panel fills the room under the picture: $panel")
        tap("video.panel.comments"); picture("phone-comments"); assertTrue(has("comments.sheet"))
        tap("video.panel.chapters"); picture("phone-chapters"); assertTrue(has("chapters.list"))
        onNodeWithText("First water", useUnmergedTree = true).performClick(); settle()
        assertEquals(1_000_000, f.controller.state.value.positionMs); assertTrue(has("chapters.list"), "a chapter goes there and the panel stays")
        tap("video.panel.close"); assertTrue(!has("chapters.list"))
        tap("video.commentsButton"); assertTrue(has("comments.sheet"))
        onNodeWithTag("video.panel.handle", useUnmergedTree = true).performTouchInput { swipeDown(startY = centerY, endY = centerY + 350f, durationMillis = 200) }; settle()
        assertTrue(!has("comments.sheet"), "pulled down, it closes")
        assertTrue(f.navigator.playerSheetState!!.isExpanded, "and the page stays open")
    }

    @Test fun uprightInTheDark() = page(360, 793, dark = true) { picture("phone-dark"); tap("video.commentsButton"); picture("phone-comments-dark") }

    @Test fun theQueueStandsBeforeWhatComesNext() = page(360, 1200, f = fixture()) { f ->
        runOnUiThread { f.navigator.addToQueue(nexts[1]); f.navigator.addToQueue(nexts[2]) }; settle()
        picture("phone-queue")
        assertEquals(2, all("queue.row").size)
        assertTrue(box("queue.list").top < box("video.upnext.autoplay").top)
        tap("queue.clear"); assertTrue(!has("queue.list")); assertTrue(f.navigator.queue.isEmpty())
        onNodeWithText("Undo", useUnmergedTree = true).performClick(); settle()
        assertEquals(2, f.navigator.queue.size)
    }

    @Test fun bigTextLosesNothing() = page(360, 793, font = 2f) {
        picture("phone-200")
        val tiles = listOf("video.votes", "video.dislike", "video.save", "video.share", "video.download").map { box(it) }
        assertTrue(tiles.all { it.left >= 15f && it.right <= 345f }, "$tiles")
        assertEquals(2, tiles.map { it.top }.distinct().size, "three and two")
        tap("video.titleBlock"); picture("phone-200-about")
        assertTrue(box("video.panel.close").right <= 360f)
    }

    @Test fun narrow() = page(320, 640) { picture("phone-320"); assertTrue(box("video.download").right <= 305f) }

    @Test fun aPhoneHeldSideways() = page(800, 360) {
        picture("sideways")
        val player = box("video.player"); val list = box("video.list")
        assertTrue(player.right < list.left + 1f && player.width > 400f, "the page is beside the picture: $player, $list")
        assertTrue(box("video.titleBlock").top >= player.bottom && box("video.titleBlock").bottom <= 360f, "the title is under the picture")
        assertTrue(box("video.channelRow").left > player.right)
        tap("video.titleBlock"); picture("sideways-about")
        assertTrue(box("video.panel").left >= player.right - 1f, "the panel takes the right side")
    }

    @Test fun aTabletHeldUprightIsOneColumn() = page(800, 1280) {
        picture("tablet")
        assertTrue(box("video.titleBlock").top >= box("video.player").bottom && !has("video.side"))
    }

    @Test fun desktop() = page(1280, 800) { f ->
        picture("desktop")
        val player = box("video.player"); val side = box("video.panel")
        assertTrue(player.right < side.left && side.right <= 1280f, "$player $side")
        assertTrue(has("video.side") && !has("video.panel.close"))
        // The side bar is folded here and the page under it is not.
        assertTrue(player.left < 120f, "the side bar folded: the picture starts at ${player.left}")
        assertTrue(!f.settings.resolve(com.greenaltambe.vela.core.settings.LookSettings.railCollapsed), "the setting is left alone")
        tap("video.panel.comments"); assertTrue(has("comments.sheet")); picture("desktop-comments")
        tap("video.titleBlock"); picture("desktop-about")
        assertTrue(has("video.description") && has("comments.sheet"), "the description opens in place, beside the comments")
        onNodeWithTag("video.descriptionLess", useUnmergedTree = true).performScrollTo(); settle(); tap("video.descriptionLess"); assertTrue(!has("video.description"))
        runOnUiThread { f.navigator.playerSheetState!!.collapse() }; settle(); picture("desktop-small")
    }

    @Test fun desktopInTheDark() = page(1280, 800, dark = true) { picture("desktop-dark") }
    @Test fun desktopLarge() = page(1920, 1080) { picture("desktop-1920") }
    @Test fun desktopNarrow() = page(1080, 720) { picture("desktop-1080"); assertTrue(box("video.share").right <= box("video.panel").left) }

    @Test fun fullScreen() = page(800, 360, full = true) {
        onNodeWithTag("player.surface", useUnmergedTree = true).performClick(); settle()
        tap("player.fullscreen-title"); picture("full-about")
        val panel = box("video.panel")
        assertTrue(near(panel.top, 8f) && near(panel.right, 792f) && panel.width in 300f..350f, "a card beside the picture: $panel")
        tap("video.panel.next"); assertTrue(has("video.side")); picture("full-next")
        tap("video.panel.close"); assertTrue(!has("video.side"))
    }

    @Test fun whatIsHiddenIsNowhere() = page(360, 793, f = fixture().also { it.settings.set(Settings.hideComments, true); it.settings.set(Settings.hideRelated, true) }) {
        assertTrue(!has("video.commentsButton") && !has("video.upnext.autoplay"))
        tap("video.titleBlock"); assertTrue(!has("video.panel.comments") && has("video.panel.chapters"))
    }

    @Test fun aFailedListSaysSoAndTriesAgain() {
        var works = false
        val flaky = object : Boats() { override suspend fun related(videoId: String) = if (works) super.related(videoId) else ExtractorResult.Failure(ExtractorError.Network("down")) }
        page(360, 1200, f = fixture(extractor = flaky)) {
            onNodeWithText("The next videos could not be loaded.", useUnmergedTree = true).assertExists()
            works = true
            tap("error.retry"); onNodeWithText(nexts[0].title, useUnmergedTree = true).assertExists()
        }
    }

    @Test fun theButtonFollowsTheDownload() = page(360, 793) { f ->
        tap("video.download")
        assertEquals(1, f.services.downloads!!.manager.items.value.count { it.videoId == video.id })
        assertTrue(has("video.download.progress")); picture("phone-download")
        onNodeWithText("Change", useUnmergedTree = true).performClick(); settle(); picture("phone-download-change")
    }

    @Test fun theRareThingsAreInTheThreeDots() = page(360, 793, f = fixture().also { it.settings.set(Settings.showContribute, true) }) { tap("video.more"); picture("phone-menu"); assertTrue(has("video.download.options")); tap("contribute.toggle"); picture("phone-contribute"); tap("contribute.close"); assertTrue(!has("contribute.close")) }
}
