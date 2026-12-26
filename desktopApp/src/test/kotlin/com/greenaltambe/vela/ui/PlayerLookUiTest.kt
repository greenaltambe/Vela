@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.http.HttpResponse
import com.greenaltambe.vela.core.settings.SegmentActionSetting
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.VelaPlatform
import com.greenaltambe.vela.ui.platform.WindowControls
import org.junit.Test
import java.awt.Color
import java.awt.Polygon
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The player in every mode: one edge for icons, time and line; only Play in a circle; and the settings as one list in the form of each mode. */
class PlayerLookUiTest {
    private val poster = File("build/tmp/player-poster.png").also { f ->
        f.parentFile.mkdirs()
        ImageIO.write(BufferedImage(640, 360, BufferedImage.TYPE_INT_RGB).also { img ->
            val g = img.createGraphics()
            fun fill(c: Int, y: Int, h: Int) { g.color = Color(c); g.fillRect(0, y, 640, h) }
            fun shape(c: Int, vararg p: Int) { g.color = Color(c); g.fillPolygon(Polygon(p.filterIndexed { n, _ -> n % 2 == 0 }.toIntArray(), p.filterIndexed { n, _ -> n % 2 == 1 }.toIntArray(), p.size / 2)) }
            fill(0x9FD0DC, 0, 216); fill(0x2F7F93, 216, 144); shape(0xFFFFFF, 312, 56, 312, 224, 192, 224); shape(0xE9564A, 332, 88, 332, 224, 436, 224); shape(0x17323D, 168, 240, 472, 240, 428, 292, 216, 292)
            g.dispose()
        }, "png", f)
    }.toURI().toString()
    private val video = VideoSummary("sail1", "Crossing the bay in a boat we built ourselves", "UCboat", "Harbour Workshop", poster, 1_845, 482_000)
    private val chapters = listOf(Chapter("Leaving", 0), Chapter("Open water", 250), Chapter("Fog", 700), Chapter("Landfall", 1_200), Chapter("What we learned", 1_500))

    private inner class Sea(val live: Boolean = false, val subtitles: Boolean = true) : Extractor by FakeExtractor() {
        override suspend fun videoInfo(videoId: String): ExtractorResult<VideoInfo> =
            ExtractorResult.Success(VideoInfo(video.id, video.title, "A long day on the water.", "UCboat", video.channelName, 1_845, if (live) 3_100 else 482_000, 21_000, isLive = live, chapters = if (live) emptyList() else chapters))
        override suspend fun streams(videoId: String): ExtractorResult<StreamSet> = FakeExtractor().streams(videoId).map { if (subtitles) it.copy(captions = listOf(CaptionTrack("en", "English", "https://c/en"), CaptionTrack("de", "German", "https://c/de"))) else it }
    }

    private class Window(override val isFullscreen: Boolean) : WindowControls { override fun toggleFullscreen() {} }

    private fun player(width: Int, height: Int, full: Boolean = false, touch: Boolean = width < 1000, font: Float = 1f, live: Boolean = false, subtitles: Boolean = true, dark: Boolean = false, skip: String? = null, first: PlaybackStatus = PlaybackStatus.PLAYING, check: ComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(width, height) {
        val f = buildFixture(dark, withDownloads = false, extractorOverride = Sea(live, subtitles), http = {
            if (skip != null && "skipSegments" in it.url) HttpResponse(200, """[{"videoID":"sail1","segments":[{"UUID":"u1","segment":[700,900],"category":"$skip","actionType":"skip","videoDuration":1845}]}]""") else HttpResponse(404, "")
        })
        f.controller.status = first
        if (skip != null) f.settings.set(Settings.sponsorBlockActions.getValue(skip), SegmentActionSetting.PROMPT)
        f.navigator.push(Route.Video(video))
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f, font), LocalWindowControls provides Window(full), LocalVelaPlatform provides (if (touch) VelaPlatform.ANDROID else VelaPlatform.DESKTOP)) { AppUnderTest(f) } }
        settle(); waitUntil(timeoutMillis = 10_000) { has("player.seek") }; settle()
        check(f)
        f.dir.deleteRecursively()
    }

    @Test fun captionsKeepOutWhileTheVideoGetsSmaller() = runDesktopComposeUiTest(360, 793) {
        val f = buildFixture(withDownloads = false, extractorOverride = Sea(), http = { if ("//c/en" in it.url) HttpResponse(200, "WEBVTT\n\n00:00:00.000 --> 00:30:00.000\nLand ahead\n") else HttpResponse(404, "") })
        f.navigator.push(Route.Video(video))
        var full by androidx.compose.runtime.mutableStateOf(false)
        val window = object : WindowControls { override val isFullscreen get() = full; override fun toggleFullscreen() { full = !full } }
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalWindowControls provides window, LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }
        settle(); waitUntil(timeoutMillis = 10_000) { has("player.captions") }
        val session = f.services.player!!.session; val sheet = f.navigator.playerSheetState!!
        runOnUiThread { session.selectCaption(session.captions.value.first()) }
        waitUntil(timeoutMillis = 10_000) { has("player.caption") }; picture("captions-open")
        fun dragTo(p: Float) { runOnUiThread { kotlinx.coroutines.runBlocking { sheet.snapProgress(p) } }; settle() }
        dragTo(0.98f); picture("captions-dragged"); assertTrue(!has("player.caption"), "gone from the start of the way down")
        dragTo(1f); assertTrue(has("player.caption"), "a drag that springs back has them again")
        runOnUiThread { sheet.collapse() }; settle(); assertTrue(sheet.isCollapsed && !has("player.caption"), "none in the mini player")
        assertTrue(session.activeCaption.value != null, "but they are still switched on")
        runOnUiThread { sheet.expand() }; settle(); settle(); assertTrue(has("player.caption"), "back with the page")

        // Pulled down a little and up again with the finger still down: hidden until it lifts.
        // The finger is followed on the window, which does not move under it.
        val glass = onAllNodes(isRoot()).onFirst(); var at = 0f
        fun press(y: Float) { at = y; glass.performTouchInput { down(Offset(180f, y)) } }
        fun drag(by: Float) { repeat(10) { at += by / 10; glass.performTouchInput { moveTo(Offset(180f, at), delayMillis = 30) }; waitForIdle() } }
        fun lift() { glass.performTouchInput { advanceEventTime(400); up() }; settle(); settle() }
        press(100f); lift(); assertTrue(has("player.caption"), "a tap hides nothing")
        press(100f); drag(20f); assertTrue(sheet.progress > 0.9f && !has("player.caption"), "gone with the first movement: ${sheet.progress}"); lift(); assertTrue(has("player.caption"))
        press(100f); drag(150f); assertTrue(sheet.progress < 0.9f && !has("player.caption"), "pulled down: ${sheet.progress}")
        drag(-150f); assertTrue(sheet.progress > 0.98f && !has("player.caption"), "at full size again, and still hidden: ${sheet.progress}"); picture("captions-held")
        lift(); assertTrue(sheet.isExpanded && has("player.caption"), "back when the finger lifts")
        press(100f); drag(150f); drag(-90f); drag(400f); lift(); assertTrue(sheet.isCollapsed && !has("player.caption"), "let go low, it is minimised without them")
        runOnUiThread { sheet.expand() }; settle(); settle(); assertTrue(has("player.caption"), "and the hold is over")
        full = true; settle(); assertTrue(has("player.caption"), "in full screen")
        onNodeWithTag("player.surface", useUnmergedTree = true).performTouchInput { down(center); repeat(8) { moveBy(Offset(0f, 9f)) } }; waitForIdle()
        assertTrue(!has("player.caption"), "gone early in the swipe out of full screen")
        onNodeWithTag("player.surface", useUnmergedTree = true).performTouchInput { advanceEventTime(500); up() }; settle(); assertTrue(full && has("player.caption"), "a short swipe springs back")
        press(390f); drag(22f); assertTrue(!has("player.caption"), "at once in full screen too"); lift(); assertTrue(full && has("player.caption"))
        press(390f); drag(70f); assertTrue(!has("player.caption")); drag(-70f); assertTrue(!has("player.caption"), "held in full screen too")
        lift(); assertTrue(full && has("player.caption"), "and back when the finger lifts")
        mainClock.autoAdvance = false; full = false
        repeat(15) { mainClock.advanceTimeByFrame(); assertTrue(it < 2 || !has("player.caption"), "not while the window turns, frame $it") }
        mainClock.autoAdvance = true; settle(); assertTrue(!full && has("player.caption"), "back once it has turned")
        f.dir.deleteRecursively()
    }

    private fun ComposeUiTest.all(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    private fun ComposeUiTest.has(tag: String) = all(tag).isNotEmpty()
    private fun ComposeUiTest.box(tag: String): Rect = all(tag).first().boundsInRoot
    private fun ComposeUiTest.tap(tag: String) { onNodeWithTag(tag, useUnmergedTree = true).performClick(); settle() }
    private fun ComposeUiTest.settle() { waitForIdle(); mainClock.advanceTimeBy(700); waitForIdle() }
    private fun ComposeUiTest.picture(name: String) { (this as DesktopComposeUiTest).screenshot("player-$name") }
    private fun near(a: Float, b: Float, by: Float = 1.5f) = abs(a - b) <= by
    private fun ComposeUiTest.hold(at: Float) { onNodeWithTag("player.seek", useUnmergedTree = true).performTouchInput { down(Offset(width * 0.41f, centerY)); moveTo(Offset(width * (0.41f + at) / 2, centerY)); moveTo(Offset(width * at, centerY)) }; settle() }
    private fun ComposeUiTest.release() { onNodeWithTag("player.seek", useUnmergedTree = true).performTouchInput { up() }; settle() }

    /** The icons stand on [edge] from both sides of [picture]: a 24 dp icon in a 48 dp button starts 12 dp inside it (9 for a mouse). */
    private fun ComposeUiTest.onTheEdge(picture: Rect, edge: Float, around: Float, left: String, right: String) {
        assertTrue(near(box(left).left + around, picture.left + edge), "$left ${box(left)} in $picture")
        assertTrue(near(box(right).right - around, picture.right - edge), "$right ${box(right)} in $picture")
        assertTrue(near(box("player.time").left, picture.left + edge) || around == 9f, "time ${box("player.time")}")
    }

    @Test fun upright() = player(360, 793) { f ->
        val p = box("video.player"); picture("upright")
        onTheEdge(p, 16f, 12f, "player.back", "player.settings"); onTheEdge(p, 16f, 12f, "player.back", "player.fullscreen")
        assertTrue(near(box("player.playPause").center.x, 180f) && near(box("player.playPause").center.y, p.center.y))
        assertTrue(near(all("player.seek").first().let { it.positionInRoot.y + it.size.height / 2f }, p.bottom - 14f), "the line: ${box("player.seek")}")
        assertTrue(!has("player.speed") && !has("player.comments") && !has("player.mute"))
        hold(0.5f); picture("upright-drag")
        assertTrue(!has("player.playPause") && !has("player.back") && !has("player.time"), "only the line is left while it is dragged")
        assertTrue(has("scrubber.picture") && box("scrubber.picture").top >= p.top, "the picture is inside the player: ${box("scrubber.picture")}")
        onNodeWithTag("player.seek", useUnmergedTree = true).performTouchInput { moveTo(Offset(width * 0.99f, centerY)) }; settle(); assertTrue(box("scrubber.picture").right <= p.right - 15f); picture("upright-drag-end"); release()
        assertTrue(has("player.playPause")); assertTrue(f.controller.state.value.positionMs > 1_700_000)
        tap("player.settings"); picture("upright-gear"); tap("player.settings.speed"); picture("upright-gear-speed"); tap("menu.back")
        tap("player.settings.more"); picture("upright-gear-more"); tap("player.settings.captionStyle"); picture("upright-gear-style")
    }

    @Test fun hidden() {
        player(360, 793) { onNodeWithTag("player.surface", useUnmergedTree = true).performTouchInput { click(Offset(40f, 70f)) }; mainClock.advanceTimeBy(6_000); settle(); picture("upright-hidden"); assertTrue(!has("player.playPause") && has("player.hiddenLine")) }
    }

    @Test fun live() = player(360, 793, live = true) { f ->
        picture("live"); onNodeWithText("3.1K watching", useUnmergedTree = true).assertExists(); assertTrue(!has("player.goLive"))
        runOnUiThread { f.controller.state.value = f.controller.state.value.copy(liveOffsetMs = 95_000) }; settle(); picture("live-behind"); assertTrue(has("player.goLive"))
    }

    @Test fun bigTextNarrowAndDark() {
        player(360, 793, font = 2f) { picture("upright-200"); tap("player.settings"); picture("upright-200-gear") }
        player(320, 640) { picture("upright-320"); assertTrue(box("player.chapterTitle").right <= box("player.fullscreen").left + 12f) }
        player(360, 793, dark = true) { tap("player.settings"); picture("upright-gear-dark") }
        player(800, 360, full = true, font = 2f) { picture("full-200") }
        player(1280, 800, font = 2f) { picture("desktop-200") }
    }

    @Test fun fullScreen() = player(800, 360, full = true) {
        val p = Rect(0f, 0f, 800f, 360f); picture("full")
        onTheEdge(p, 32f, 12f, "player.back", "player.settings"); onTheEdge(p, 32f, 12f, "player.back", "player.fullscreen")
        assertTrue(box("player.comments").right <= box("player.speed").left + 1f && box("player.speed").right <= box("player.fullscreen").left + 1f)
        hold(0.6f); picture("full-drag"); release()
        tap("player.settings"); picture("full-gear")
        val card = box("player.menu"); assertTrue(card.width in 318f..322f && near(card.right, 780f) && card.top >= 8f && card.bottom <= 352f, "a card at the right: $card")
        tap("menu.subject".takeIf { has(it) } ?: "player.settings.quality"); picture("full-gear-quality"); tap("player.quality.720")
        tap("player.speed"); assertTrue(has("player.speed.chip")); picture("full-gear-speed")
        onAllNodes(isRoot()).onLast().performTouchInput { click(Offset(100f, 180f)) }; settle(); assertTrue(!has("player.menu"), "a tap beside it closes it")
        tap("player.comments"); picture("full-beside")
        assertTrue(!has("player.comments") && !has("player.speed") && !has("player.back") && has("player.settings") && has("player.fullscreen"), "fewer buttons beside the panel")
    }

    /** In every mode, with the longest name there is, and with large text. */
    @Test fun theSkipButtonCoversNothing() {
        val buttons = listOf("player.back", "player.close", "player.captions", "player.settings", "player.previous", "player.playPause", "player.next", "player.time", "player.chapterTitle", "player.comments", "player.speed", "player.fullscreen", "player.mute", "player.volume", "player.wide", "player.panel", "player.seek")
        data class Mode(val name: String, val w: Int, val h: Int, val full: Boolean = false, val touch: Boolean = true, val font: Float = 1f, val panel: String? = null)
        for (m in listOf(
            Mode("upright", 360, 793), Mode("narrow", 320, 640), Mode("upright-200", 360, 793, font = 2f), Mode("sideways", 800, 360), Mode("full", 800, 360, true), Mode("full-low", 640, 320, true), Mode("beside", 800, 360, true, panel = "player.comments"),
            Mode("desktop", 1280, 800, touch = false), Mode("desktop-full", 1280, 720, true, false), Mode("desktop-narrow", 1000, 640, touch = false),
        )) player(m.w, m.h, m.full, m.touch, m.font, skip = "interaction") {
            m.panel?.let { tap(it) }
            waitUntil(timeoutMillis = 5_000) { has("sponsorblock.prompt") }; settle(); picture("skip-${m.name}")
            val skip = box("sponsorblock.prompt")
            assertTrue(skip.width > 60f && skip.left >= 0f && has("player.playPause"), "${m.name}: $skip")
            for (b in buttons) for (n in all(b)) { val r = n.boundsInRoot; assertTrue(!r.overlaps(skip.deflate(0.5f)) || b == "player.seek" && n.positionInRoot.y + n.size.height / 2f - 10f >= skip.bottom, "${m.name}: $b $r under $skip") }
        }
    }

    /** Also before it ever played, as after the app is opened again: paused, with a picture. */
    @Test fun besideThePictureIsOnlyBlack() {
        for ((name, w, h) in listOf(Triple("upright", 360, 793), Triple("full", 800, 360), Triple("beside", 800, 360))) player(w, h, full = name != "upright", first = PlaybackStatus.PAUSED) { f ->
            if (name == "beside") tap("player.comments")
            runOnUiThread { (f.services.player as FakeHost).square = true }; settle(); mainClock.advanceTimeBy(6_000); settle(); picture("bars-$name")
            assertTrue(!has("player.poster"))
            val b = box("player.view"); val p = onRoot().captureToImage().toPixelMap()
            for (y in listOf(0.3f, 0.4f)) for (x in listOf(b.left + 4f, b.right - 4f)) p[x.toInt(), (b.top + b.height * y).toInt()].let { assertTrue(it.red < 0.1f && it.green < 0.1f && it.blue < 0.1f, "$name: $it at $x") }
            runOnUiThread { f.controller.state.value = com.greenaltambe.vela.player.PlayerState(PlaybackStatus.BUFFERING) }; settle(); picture("loading-$name"); assertTrue(has("player.poster"), "the poster until something has loaded")
        }
    }

    @Test fun previousAndNextStayInPlaceWhileHeld() = player(360, 793) {
        fun shot() = onNodeWithTag("video.player", useUnmergedTree = true).captureToImage().toPixelMap()
        val before = shot()
        onNodeWithTag("player.next", useUnmergedTree = true).performTouchInput { down(center) }; mainClock.advanceTimeBy(400); waitForIdle()
        val held = shot(); val b = box("player.next")
        fun white(p: androidx.compose.ui.graphics.PixelMap) = (b.left.toInt() until b.right.toInt()).flatMap { x -> (b.top.toInt() until b.bottom.toInt()).map { y -> x to y } }.filter { (x, y) -> p[x, y].let { it.red > 0.8f && it.green > 0.8f && it.blue > 0.8f } }
        assertEquals(white(before).minOf { it.first }, white(held).minOf { it.first }, "the icon does not move")
        onNodeWithTag("player.next", useUnmergedTree = true).performTouchInput { cancel() }
    }

    @Test fun theListsOfTheGear() {
        for ((name, w, h) in listOf(Triple("phone", 360, 793), Triple("full", 800, 360), Triple("desktop", 1280, 800))) player(w, h, full = name == "full", dark = name == "full") { f ->
            tap("player.settings"); tap("player.settings.speed")
            onAllNodesWithTag("player.speed.chip", useUnmergedTree = true).let { chips -> assertEquals(12, chips.fetchSemanticsNodes().size); chips[6].performScrollTo().performClick() }; settle()
            assertEquals(1.5f, f.controller.state.value.speed); assertTrue(has("player.speed.chip"), "the list stays, to try another"); picture("list-speed-$name")
            tap("menu.back"); tap("player.settings.captions"); picture("list-captions-$name"); tap("menu.back"); tap("player.settings.sleep"); picture("list-sleep-$name"); tap("menu.back")
            tap("player.settings.more"); tap("player.settings.captionStyle"); picture("list-style-$name")
        }
    }

    /** Holding the button, or a right click on it, opens the languages, and the style is one tap from there. */
    @Test fun theCaptionsButtonLeadsToTheStyle() {
        for ((name, w, h) in listOf(Triple("phone", 360, 793), Triple("full", 800, 360), Triple("desktop", 1280, 800))) player(w, h, full = name == "full", touch = name != "desktop") {
            val button = onNodeWithTag("player.captions", useUnmergedTree = true)
            if (name == "desktop") button.performMouseInput { rightClick() } else button.performTouchInput { longClick() }
            settle(); assertTrue(has("player.captions.track"), name); picture("hold-captions-$name")
            tap("player.settings.captionStyle"); assertTrue(has("caption.preview") && has("caption.creatorStyle"), name); picture("hold-captions-style-$name")
            tap("menu.back"); assertTrue(has("player.captions.track"), "Back goes to the languages")
        }
    }

    @Test fun withoutCaptionsThereIsNoButton() = player(360, 793, subtitles = false) {
        assertTrue(!has("player.captions")); tap("player.settings"); onNodeWithTag("player.settings.captions", useUnmergedTree = true).assertIsNotEnabled(); picture("upright-gear-no-captions")
    }

    @Test fun desktopWindow() = player(1280, 800) { f ->
        val p = box("video.player"); picture("desktop")
        onTheEdge(p, 20f, 9f, "player.previous", "player.fullscreen")
        val line = listOf("player.previous", "player.playPause", "player.next", "player.mute", "player.volume", "player.captions", "player.speed", "player.settings", "player.wide", "player.fullscreen").map { box(it) }
        assertTrue(line.zipWithNext().all { (a, b) -> a.right <= b.left + 1f }, "one line in order: $line")
        assertTrue(line.all { near(it.center.y, line[0].center.y) } && box("player.seek").center.y < line[0].top)
        onNodeWithTag("player.surface", useUnmergedTree = true).performMouseInput { click(Offset(width / 2f, height / 2f)) }; mainClock.advanceTimeBy(500); settle()
        assertEquals(PlaybackStatus.PAUSED, f.controller.state.value.status, "a click on the picture pauses")
        onNodeWithTag("player.seek", useUnmergedTree = true).performMouseInput { moveTo(Offset(width * 0.3f, centerY)) }; settle(); picture("desktop-hover"); assertTrue(has("scrubber.preview") && has("player.playPause"))
        tap("player.settings"); picture("desktop-gear")
        val card = box("player.menu"); assertTrue(near(card.right, p.right - 20f) && card.bottom < box("player.seek").center.y, "the card: $card in $p")
        tap("player.settings.speed"); picture("desktop-gear-speed"); assertTrue(near(box("player.menu").bottom, card.bottom) && near(box("player.menu").right, card.right), "its corner stays")
        tap("menu.back"); tap("player.settings.more"); picture("desktop-gear-more")
    }

    @Test fun wide() = player(1280, 800) { f ->
        val before = box("video.player")
        tap("player.wide"); picture("wide")
        val p = box("video.player")
        assertTrue(p.width > before.width + 200f && !has("video.panel"), "$before then $p")
        assertTrue(has("player.panel")); tap("player.panel"); picture("wide-panel")
        assertTrue(has("video.panel") && box("video.player").right < box("video.panel").left && !has("player.panel"))
        tap("video.panel.close"); assertTrue(!has("video.panel"))
        onRoot().performKeyInput { pressKey(Key.T) }; settle(); assertTrue(!f.navigator.wideVideo && has("video.panel"), "T goes back")
        onRoot().performKeyInput { pressKey(Key.T) }; settle(); assertTrue(f.navigator.wideVideo && !has("video.panel"), "and forth")
        runOnUiThread { f.navigator.playerSheetState!!.collapse() }; settle(); picture("wide-small")
    }

    @Test fun aCaptionSizeChangedInSettingsReachesTheOpenVideo() = player(360, 793) { f ->
        onNodeWithTag("player.captions", useUnmergedTree = true).performTouchInput { longClick() }; settle()
        assertTrue(onAllNodesWithText("Huge", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        runOnUiThread { f.settings.set(Settings.captionSize, com.greenaltambe.vela.core.settings.CaptionSize.HUGE) }; settle()
        assertTrue(onAllNodesWithText("Huge", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(), "the row of the caption style says so at once")
    }

    @Test fun inTheWideViewTheTranscriptOpensFromTheDescription() = player(1280, 800) {
        tap("player.wide"); assertTrue(!has("video.panel"))
        tap("video.descriptionCard"); assertTrue(has("video.descriptionSheet"), "the description is in the panel")
        onNodeWithTag("video.transcriptCard", useUnmergedTree = true).performScrollTo(); tap("video.transcriptCard"); picture("wide-transcript")
        assertTrue(has("video.panel.back"), "and the transcript over it")
        tap("video.panel.back"); assertTrue(has("video.descriptionSheet") && !has("video.panel.back"), "Back returns to the description")
        tap("video.panel.close"); assertTrue(!has("video.panel"))
    }

    @Test fun desktopFullScreen() = player(1280, 720, full = true, touch = false) {
        picture("desktop-full")
        assertTrue(!has("player.back") && !has("player.wide") && has("player.panel") && has("player.fullscreen-title"))
        onTheEdge(Rect(0f, 0f, 1280f, 720f), 28f, 9f, "player.previous", "player.fullscreen")
        tap("player.settings"); picture("desktop-full-gear"); onAllNodes(isRoot()).onLast().performMouseInput { click(Offset(200f, 300f)) }; settle(); assertTrue(!has("player.menu"))
        tap("player.panel"); picture("desktop-full-panel"); assertTrue(!has("player.panel") && has("video.panel"))
    }

    @Test fun narrowDesktop() = player(1000, 640, touch = false) { picture("desktop-narrow"); assertTrue(box("player.time").right <= box("player.settings").left) }
}
