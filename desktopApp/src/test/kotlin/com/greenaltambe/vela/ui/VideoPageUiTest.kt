@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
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

    /** Stands in for the computer's own clipboard, which a test must not touch. */
    private var copied: String? = null
    private val clipboard = object : androidx.compose.ui.platform.ClipboardManager {
        override fun setText(annotatedString: androidx.compose.ui.text.AnnotatedString) { copied = annotatedString.text }
        override fun getText() = copied?.let { androidx.compose.ui.text.AnnotatedString(it) }
    }

    private class Window(override val isFullscreen: Boolean) : WindowControls { override fun toggleFullscreen() {} }

    private fun page(width: Int, height: Int, dark: Boolean = false, font: Float = 1f, full: Boolean = false, touch: Boolean = width < 1000, f: Fixture = fixture(dark), check: ComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(width, height) {
        f.navigator.push(Route.Video(video))
        setContent {
            CompositionLocalProvider(androidx.compose.ui.platform.LocalClipboardManager provides clipboard, LocalDensity provides Density(1f, font), LocalWindowControls provides Window(full), LocalVelaPlatform provides (if (touch) VelaPlatform.ANDROID else VelaPlatform.DESKTOP)) { AppUnderTest(f) }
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

    @Test fun theHighlightOfRepliesHasEvenRoom() = page(360, 793, f = fixture(extractor = object : Boats() {
        override suspend fun comments(videoId: String, sort: CommentSort, continuation: String?): ExtractorResult<CommentsPage> = ExtractorResult.Success(CommentsPage(comments, "more", totalCount = 1_200))
    })) {
        tap("video.commentsButton")
        val pill = box("comment.repliesPill"); val target = box("comment.repliesToggle")
        assertTrue(pill.height in 30f..36f && target.height >= 47f && near(pill.width, target.width), "$pill in $target")
        val more = box("video.moreComments"); val list = box("comments.sheet")
        assertTrue(near(more.center.x, 180f) && more.width > 300f, "as wide as the list: $more in $list")
        onAllNodesWithTag("comment.repliesToggle", useUnmergedTree = true).onFirst().performTouchInput { down(center) }; mainClock.advanceTimeBy(300); picture("comments-pressed")
        onAllNodesWithTag("comment.repliesToggle", useUnmergedTree = true).onFirst().performTouchInput { cancel() }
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
        assertTrue(has("video.description") && !has("comments.sheet") && !has("video.panel.close"), "the description takes the column")
        tap("video.panel.next"); assertTrue(has("video.side") && !has("video.description"))
        runOnUiThread { f.navigator.playerSheetState!!.collapse() }; settle(); picture("desktop-small")
    }

    @Test fun theDescriptionIsCopiedWhole() = page(1280, 800) {
        tap("video.descriptionCard"); onNodeWithTag("video.descriptionCopy", useUnmergedTree = true).performScrollTo(); mainClock.autoAdvance = false
        onNodeWithTag("video.descriptionCopy", useUnmergedTree = true).performClick(); mainClock.advanceTimeBy(300)
        onNodeWithText("Copied", useUnmergedTree = true).assertExists()
        assertEquals(info.description, copied)
    }

    @Test fun desktopInTheDark() = page(1280, 800, dark = true) { picture("desktop-dark") }
    @Test fun desktopLarge() = page(1920, 1080) { picture("desktop-1920") }

    /** Of a window filled by the picture only a low strip is left under it: all of the description opens in the column, which is as high as the page. */
    @Test fun aLongDescriptionHasTheHeightOfTheWindow() {
        val long = (1..40).joinToString("\n") { "Line $it of what we did in the shed that winter, and why it took so long." }
        val boats = object : Boats() { override suspend fun videoInfo(videoId: String): ExtractorResult<VideoInfo> = ExtractorResult.Success(VideoInfo(video.id, video.title, long, "UCboat", video.channelName, 1_845, 482_000, 21_000)) }
        page(1920, 1000, f = fixture(extractor = boats)) {
            picture("desktop-long-closed")
            val card = box("video.descriptionCard"); assertTrue(card.bottom <= 1000f, "its beginning is in view: $card")
            tap("video.descriptionCard"); picture("desktop-long")
            val about = box("video.descriptionSheet"); assertTrue(about.height > 800f, "$about")
            assertTrue(about.left > box("video.player").right, "and the picture stays whole beside it")
        }
        page(1280, 800, f = fixture(extractor = boats)) { f ->
            runOnUiThread { f.navigator.wideVideo = true }; settle(); assertTrue(!has("video.panel"))
            tap("video.descriptionCard"); picture("wide-about")
            assertTrue(box("video.descriptionSheet").height > 600f && box("video.player").right < box("video.panel").left)
            assertEquals(1, all("video.actions").size, "the buttons under the picture are not repeated")
            tap("video.panel.close"); assertTrue(!has("video.panel"))
        }
    }
    @Test fun desktopNarrow() = page(1080, 720) { picture("desktop-1080"); assertTrue(box("video.share").right <= box("video.panel").left) }

    @Test fun fullScreen() = page(800, 360, full = true) {
        onNodeWithTag("player.surface", useUnmergedTree = true).performClick(); settle()
        tap("player.fullscreen-title"); picture("full-about")
        // The page's own buttons, as wide as the numbers under them.
        assertTrue(has("video.votes") && has("video.dislike") && has("video.save") && has("video.share") && has("video.download"))
        val tiles = box("video.actions"); assertTrue(near(tiles.left, box("video.panel").left + 12f, 3f) && near(tiles.right, box("video.panel").right - 12f, 3f), "$tiles in ${box("video.panel")}")
        tap("video.save"); picture("full-save"); assertTrue(has("video.save.new")); onNodeWithTag("video.save.watchLater", useUnmergedTree = true).performClick(); settle()
        val panel = box("video.panel")
        assertTrue(near(panel.top, 8f) && near(panel.right, 792f) && panel.width in 300f..350f, "a card beside the picture: $panel")
        tap("video.panel.next"); assertTrue(has("video.side")); picture("full-next")
        tap("video.panel.close"); assertTrue(!has("video.side"))
    }

    @Test fun backFromFullScreenThePageIsWhereItWas() = runDesktopComposeUiTest(800, 800) {
        val f = fixture(); f.navigator.push(Route.Video(video))
        var sideways by mutableStateOf(false); var full by mutableStateOf(false)
        val window = object : WindowControls { override val isFullscreen get() = full; override fun toggleFullscreen() { full = !full } }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalWindowControls provides window, LocalVelaPlatform provides VelaPlatform.ANDROID) {
                androidx.compose.foundation.layout.Box(if (sideways) androidx.compose.ui.Modifier.size(793.dp, 360.dp) else androidx.compose.ui.Modifier.size(360.dp, 793.dp)) { AppUnderTest(f) }
            }
        }
        settle(); waitUntil(timeoutMillis = 10_000) { has("video.titleBlock") }; settle()
        val before = box("video.titleBlock")
        // The phone turns a moment before or after the film fills the screen, on the way in and on the way out.
        sideways = true; settle(); full = true; settle(); assertTrue(has("player.fullscreen-title") || !has("video.titleBlock"))
        full = false; settle(); sideways = false; settle()
        assertEquals(before, box("video.titleBlock"), "the title is under the picture again")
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
        tap("video.download.progress"); picture("phone-download-menu")
        assertTrue(has("menu.group") && box("video.download.pause").top < box("video.download.cancel").top)
        tap("video.download.pause"); assertTrue(!has("video.download.pause")); tap("video.download.progress"); assertTrue(has("video.download.resume"))
        tap("video.download.cancel"); assertTrue(has("video.download"))
        tap("video.download"); onAllNodesWithText("Change", useUnmergedTree = true).onLast().performClick(); settle(); picture("phone-download-change"); assertTrue(has("download.confirm"))
    }

    @Test fun holdingDownloadOpensTheOptions() {
        page(360, 793) { f ->
            fun own() = f.services.downloads!!.manager.items.value.filter { it.videoId == video.id }
            onNodeWithTag("video.download", useUnmergedTree = true).performTouchInput { longClick(durationMillis = 900) }; settle(); picture("phone-download-hold")
            assertTrue(has("download.confirm")); assertEquals(0, own().size, "holding starts nothing by itself")
            tap("download.quality"); tap("download.quality.720"); tap("download.confirm")
            assertEquals(1, own().size)
            // While it runs, a hold offers to change it, and a tap still opens Pause and Cancel.
            val first = own().single().id
            onNodeWithTag("video.download.progress", useUnmergedTree = true).performTouchInput { longClick(durationMillis = 900) }; settle()
            assertTrue(has("download.confirm") && !has("video.download.menu")); tap("download.confirm")
            assertTrue(own().single().id != first, "the new choices take its place")
            tap("video.download.progress"); assertTrue(has("video.download.pause"))
        }
        page(1280, 800) { f ->
            onNodeWithTag("video.download", useUnmergedTree = true).performMouseInput { rightClick() }; settle(); picture("desktop-download-hold")
            assertTrue(has("download.confirm")); assertEquals(0, f.services.downloads!!.manager.items.value.count { it.videoId == video.id })
        }
    }

    @Test fun theRareThingsAreInTheThreeDots() = page(360, 793, f = fixture().also { it.settings.set(Settings.showContribute, true) }) { tap("video.more"); picture("phone-menu"); assertTrue(has("video.download.options")); tap("contribute.toggle"); picture("phone-contribute"); tap("contribute.close"); assertTrue(!has("contribute.close")) }

    private val crew = listOf(
        VideoChannel("UCboat", "Harbour Workshop", null, "318K subscribers"), VideoChannel("UCknot", "Rope and Rig", null, "94K subscribers"), VideoChannel("UCcanal", "Slow Water", null, "12K subscribers"),
    )
    private fun crewed(n: Int) = object : Boats() { override suspend fun videoChannels(videoId: String): ExtractorResult<List<VideoChannel>> = ExtractorResult.Success(crew.take(n)) }

    @Test fun subscribingKeepsTheButtonInItsPlaceAndShape() = page(360, 793) { f ->
        val before = box("video.subscribe"); picture("buttons-subscribe")
        tap("video.subscribe")
        assertTrue(f.services.subscriptions.isSubscribed("UCboat"))
        val after = box("video.subscribed"); picture("buttons-subscribed")
        assertTrue(near(before.height, after.height) && near(before.right, after.right) && near(before.top, after.top), "$before $after")
        tap("video.subscribed"); picture("buttons-bell")
        for (l in listOf("ALL", "PERSONALIZED", "NONE")) assertTrue(has("channel.bell.$l"))
        assertTrue(box("channel.bell.NONE").bottom < box("video.unsubscribe").top, "the harsh one is last")
        tap("channel.bell.NONE"); assertEquals(com.greenaltambe.vela.data.NotifyLevel.NONE, f.services.subscriptions.notifyLevel("UCboat"))
        picture("buttons-bell-off")
        tap("video.subscribed"); tap("video.unsubscribe"); assertTrue(!f.services.subscriptions.isSubscribed("UCboat") && has("video.subscribe"))
    }

    @Test fun theBellOnADesktop() = page(1280, 800) { tap("video.subscribe"); tap("video.subscribed"); picture("buttons-bell-desktop"); 
        val button = box("video.subscribed"); assertTrue(box("channel.bell.ALL").top > button.bottom || box("video.unsubscribe").bottom < button.top, "the menu does not cover its button") }

    @Test fun theChannelsHighlightHasRoomOnEverySide() = page(360, 793) {
        val who = box("video.channelRow"); val name = box("video.channel"); val button = box("video.subscribe")
        assertTrue(who.left < 16f && who.left >= 0f, "it reaches past the picture: $who")
        assertTrue(who.right > name.right && who.right <= button.left, "and ends before the button: $who $name $button")
    }

    @Test fun autoplayIsSwitchedByItsWholeLine() = page(360, 1200) { f ->
        val before = f.settings.resolve(Settings.autoplayNext)
        tap("video.upnext.autoplay"); assertEquals(!before, f.settings.resolve(Settings.autoplayNext))
    }

    @Test fun everySheetOfThePage() {
        for (dark in listOf(false, true)) page(360, 793, dark = dark) { f ->
            val d = if (dark) "-dark" else ""
            tap("video.save"); picture("buttons-save$d"); assertTrue(has("video.save.new"))
            onNodeWithTag("video.save.sheet", useUnmergedTree = true).assertExists()
        }
        page(360, 793) { f -> f.controller.seekTo(95_000); settle(); tap("video.share"); tap("video.share.atTime"); picture("buttons-share"); assertTrue(has("video.share.copy"), "a switch leaves the sheet open") }
        page(360, 793, dark = true) { tap("video.share"); picture("buttons-share-dark") }
        page(360, 793) {
            tap("video.more"); tap("video.download.options"); picture("buttons-download")
            tap("download.quality"); picture("buttons-download-quality"); tap("download.quality.720"); assertTrue(has("download.confirm") && has("download.quality"), "a quality leads back to the choices")
            tap("download.audioOnly"); assertTrue(!has("download.preferAvc") && has("download.confirm")); picture("buttons-download-sound")
        }
        page(1280, 800) { tap("video.share"); picture("buttons-share-desktop") }
        page(1280, 800) { tap("video.save"); picture("buttons-save-desktop") }
    }

    @Test fun aCollaborationNamesItsChannels() {
        page(360, 793, f = fixture(extractor = crewed(2))) { f ->
            onNodeWithText("Harbour Workshop and Rope and Rig", useUnmergedTree = true).assertExists(); picture("buttons-collab")
            tap("video.channelRow"); assertTrue(has("video.channels.UCknot")); picture("buttons-collab-list")
            tap("video.channels.subscribe.UCknot"); assertTrue(f.services.subscriptions.isSubscribed("UCknot") && !f.services.subscriptions.isSubscribed("UCboat"))
            tap("video.channels.UCknot"); assertEquals("UCknot", (f.navigator.current as Route.Channel).id)
        }
        page(360, 793, f = fixture(extractor = crewed(3))) {
            onNodeWithText("Harbour Workshop and 2 more", useUnmergedTree = true).assertExists()
            tap("video.titleBlock"); assertEquals(3, all("video.channelCard").size)
            onAllNodesWithTag("video.channelCard", useUnmergedTree = true).onLast().performScrollTo(); settle(); picture("buttons-collab-about")
        }
        page(1280, 800, f = fixture(extractor = crewed(3))) { picture("buttons-collab-desktop") }
    }

    @Test fun aLoneChannelIsShownWithItsPictureInAbout() = page(360, 793) {
        tap("video.titleBlock"); assertEquals(1, all("video.channelCard").size)
        onNodeWithTag("video.channelCard", useUnmergedTree = true).performScrollTo(); settle(); picture("buttons-about")
    }
}
