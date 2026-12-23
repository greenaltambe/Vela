@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.nav.ShortsFrom
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How Shorts stand on a phone held upright and sideways and in a wide window, and what their buttons, panel, menu and line do. */
class ShortsLookUiTest {
    private open class Tube : Extractor by FakeExtractor() {
        private val inner = FakeExtractor()
        override suspend fun shortsFeed(seed: String?, continuation: String?) = ExtractorResult.Success(Page((1..6).map { short(it) }, null))
        override suspend fun channelShorts(channelId: String, continuation: String?) = ExtractorResult.Success(Page((20..24).map { short(it).copy(channelId = channelId) }, null))
        override suspend fun trending(continuation: String?) = ExtractorResult.Success(Page(emptyList<VideoSummary>(), null))
        override suspend fun streams(videoId: String): ExtractorResult<StreamSet> = inner.streams(videoId)
        override suspend fun videoInfo(videoId: String) = ExtractorResult.Success(VideoInfo(videoId, "Looked up $videoId", "Baked in a cast iron pan.", "UCsalt", "Salt & Rope", 42, 120_000, 8_400))
    }

    private class Broken : Tube() {
        override suspend fun streams(videoId: String): ExtractorResult<StreamSet> = ExtractorResult.Failure(ExtractorError.ParseFailure("The video is private."))
    }

    private fun DesktopComposeUiTest.open(tube: Extractor = Tube(), platform: VelaPlatform = VelaPlatform.ANDROID, dark: Boolean = false, font: Float = 1f, route: Route? = null, downloads: Boolean = false): Fixture {
        val f = buildFixture(dark = dark, withDownloads = downloads, extractorOverride = tube, http = { r ->
            if ("votes" in r.url) com.greenaltambe.vela.core.http.HttpResponse(200, """{"id":"x","likes":12400,"dislikes":310,"viewCount":90000}""") else com.greenaltambe.vela.core.http.HttpResponse(404, "")
        })
        f.controller.startMs = 19_000; f.controller.durationMs = 42_000
        if (route == null) f.navigator.selectTab(Route.Shorts) else f.navigator.push(route)
        setContent {
            CompositionLocalProvider(LocalVelaPlatform provides platform, LocalDensity provides Density(1f, font)) { AppUnderTest(f) }
        }
        waitForIdle()
        waitUntil("a Short plays", 5_000) { f.controller.state.value.status == PlaybackStatus.PLAYING || tube is Broken }
        waitForIdle()
        return f
    }

    private fun DesktopComposeUiTest.box(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
    private fun DesktopComposeUiTest.there(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun uprightTheBarStandsUnderThePicture() = runDesktopComposeUiTest(400, 860) {
        open(); screenshot("shorts/upright")
        val bar = box("nav.pill")
        listOf("shorts.like", "shorts.dislike", "shorts.comments", "shorts.share", "shorts.menu", "shorts.channel", "shorts.title").forEach { t ->
            assertTrue(box(t).bottom <= bar.top, "$t ends at ${box(t).bottom}, the bar begins at ${bar.top}")
            assertTrue(box(t).bottom <= 400 * 16 / 9f + 1, "$t is on the picture")
        }
        assertFalse(there("shorts.mute"), "the volume keys mute on a phone"); assertFalse(there("shorts.back"))
        listOf("shorts.like", "shorts.comments", "shorts.menu").forEach { assertTrue(box(it).height >= 48f && box(it).width >= 48f, "$it can be hit: ${box(it)}") }
    }

    @Test fun onAShortPhoneTheWordsStayAboveTheBar() = runDesktopComposeUiTest(360, 640) {
        open(); screenshot("shorts/upright-short-phone")
        val bar = box("nav.pill")
        assertTrue(box("shorts.menu").bottom <= bar.top); assertTrue(box("shorts.title").bottom <= bar.top)
        assertTrue(box("shorts.progress").bottom <= bar.top)
    }

    @Test fun largeTextAndDarkTheme() = runDesktopComposeUiTest(360, 780) {
        open(font = 2f, dark = true); screenshot("shorts/upright-large-text")
        assertTrue(box("shorts.subscribe").top >= box("shorts.channel").bottom - 1, "Subscribe stands under the name")
        assertTrue(box("shorts.title").right <= box("shorts.like").left)
    }

    @Test fun subscribeGoesOnceUsed() = runDesktopComposeUiTest(400, 860) {
        val f = open()
        onNodeWithTag("shorts.subscribe").performClick(); mainClock.advanceTimeBy(600); waitForIdle()
        assertTrue(f.services.subscriptions.isSubscribed("UCs1"))
        assertFalse(there("shorts.subscribe"))
    }

    @Test fun pausedItShowsThePlayersDisc() = runDesktopComposeUiTest(400, 860) {
        val f = open()
        onNodeWithTag("shorts.pager").performTouchInput { click(Offset(150f, 300f)) }; mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(PlaybackStatus.PAUSED, f.controller.state.value.status)
        onNodeWithTag("shorts.play").assertExists(); screenshot("shorts/paused")
        onNodeWithTag("shorts.play").performClick(); waitForIdle()
        assertEquals(PlaybackStatus.PLAYING, f.controller.state.value.status)
    }

    @Test fun theLineIsHeldAndDrawn() = runDesktopComposeUiTest(400, 860) {
        val f = open()
        val y = 400 * 16 / 9f - 6
        onRoot().performTouchInput { down(Offset(200f, y)); advanceEventTime(300) }; mainClock.advanceTimeBy(300); waitForIdle()
        onRoot().performTouchInput { moveBy(Offset(100f, 0f)) }; mainClock.advanceTimeBy(400); waitForIdle()
        onNodeWithTag("shorts.time", useUnmergedTree = true).assertTextEquals("0:29 / 0:42"); screenshot("shorts/held-line")
        assertEquals(PlaybackStatus.PAUSED, f.controller.state.value.status)
        assertFalse(there("shorts.like"), "nothing else is in the way")
        onRoot().performTouchInput { up() }; mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(29_500L, f.controller.state.value.positionMs)
        assertEquals(PlaybackStatus.PLAYING, f.controller.state.value.status)
        assertFalse(there("shorts.options"), "holding the line does not open the menu")
        // A swipe up that begins on the line still goes on to the next Short.
        onRoot().performTouchInput { swipe(Offset(200f, y), Offset(205f, y - 450), 120) }
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeBy(50); f.services.player!!.session.media.value?.videoId == "s2" }
    }

    @Test fun aboutAndCommentsShareAPanelUnderThePicture() = runDesktopComposeUiTest(400, 860) {
        open()
        onNodeWithTag("shorts.comments").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle(); screenshot("shorts/comments")
        val panel = box("shorts.panel")
        assertTrue(panel.top >= 280f && panel.left == 8f && panel.right == 392f, "$panel")
        assertTrue(panel.bottom > 840f, "the bar made way: $panel")
        onNodeWithTag("shorts.panel.about").performClick(); mainClock.advanceTimeBy(600); waitForIdle(); screenshot("shorts/about")
        onNodeWithText("Baked in a cast iron pan.", substring = true).assertExists()
        onNodeWithTag("shorts.panel.close").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle()
        assertFalse(there("shorts.panel")); assertTrue(there("nav.pill"))
        onNodeWithTag("shorts.title").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle()
        onNodeWithText("Baked in a cast iron pan.", substring = true).assertExists()
    }

    @Test fun theMenuHasTheFormOfEveryVideosMenu() = runDesktopComposeUiTest(400, 860) {
        val f = open()
        onNodeWithTag("shorts.menu").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle(); screenshot("shorts/menu")
        listOf("shorts.watchLater", "shorts.save", "shorts.open", "shorts.speed", "shorts.copyLink", "shorts.goToChannel", "shorts.less").forEach { onNodeWithTag(it).assertExists() }
        onNodeWithTag("shorts.less").performScrollTo().performClick(); mainClock.advanceTimeBy(600); waitForIdle()
        onNodeWithTag("shorts.block").performClick(); waitForIdle()
        assertTrue(f.services.blocklist.isBlocked("UCs1"))
        waitUntil("the blocked one is passed over", 5_000) { mainClock.advanceTimeBy(50); f.services.player!!.session.media.value?.videoId == "s2" }
    }

    @Test fun holdingDownloadInTheMenuOpensTheOptions() {
        for (platform in listOf(VelaPlatform.ANDROID, VelaPlatform.DESKTOP)) runDesktopComposeUiTest(if (platform.pointer) 1280 else 400, 860) {
            val f = open(platform = platform, downloads = true)
            val before = f.services.downloads!!.manager.items.value.map { it.id }
            onNodeWithTag("shorts.menu").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle()
            val button = onNodeWithTag("video.download", useUnmergedTree = true)
            if (platform.pointer) button.performMouseInput { rightClick() } else button.performTouchInput { longClick(durationMillis = 900) }
            mainClock.advanceTimeBy(1_000); waitForIdle(); screenshot("shorts/download-options-${platform.pointer}")
            assertTrue(there("download.confirm")); assertFalse(there("shorts.save"), "the menu closed")
            assertEquals(before, f.services.downloads!!.manager.items.value.map { it.id }, "holding starts nothing by itself")
        }
    }

    @Test fun savingOpensThePlaylistsAfterTheMenu() = runDesktopComposeUiTest(400, 860) {
        open()
        onNodeWithTag("shorts.menu").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle()
        onNodeWithTag("shorts.save").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle(); screenshot("shorts/save")
        onNodeWithText("New playlist").assertExists()
    }

    @Test fun fromAListTheWayBackTakesTheBarsPlace() = runDesktopComposeUiTest(400, 860) {
        val f = open(route = Route.ShortsPlayer(short(1), listOf(short(2)), from = ShortsFrom("rustic bread", ShortsFrom.RESULTS)))
        screenshot("shorts/from-search")
        assertFalse(there("nav.pill"))
        onNodeWithTag("shorts.from").assertTextEquals("rustic bread"); onNodeWithTag("shorts.next").assertTextEquals("Next: the other results")
        assertTrue(box("shorts.back").top >= 400 * 16 / 9f, "under the picture: ${box("shorts.back")}"); assertEquals(60f, box("shorts.back").width)
        onNodeWithTag("shorts.pager").performTouchInput { swipeUp() }
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeBy(50); f.services.player!!.session.media.value?.videoId == "s2" }
        waitForIdle(); onNodeWithTag("shorts.next").assertTextEquals("Next: more Shorts")
        onNodeWithTag("shorts.back").performClick(); mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(Route.Home, f.navigator.current)
    }

    @Test fun aLinkOpensTheShortAndGoesOnWithItsChannel() = runDesktopComposeUiTest(400, 860) {
        val f = buildFixture(extractorOverride = Tube())
        f.navigator.shortsInPlayer = true
        assertTrue(f.navigator.openYoutubeLink("https://youtube.com/shorts/aaaaaaaaaaa"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        waitUntil("its title was looked up", 5_000) { onAllNodesWithText("Looked up aaaaaaaaaaa").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("shorts.from").assertTextEquals("From a link"); onNodeWithTag("shorts.next").assertTextEquals("Next: more from this channel")
        mainClock.advanceTimeBy(500); waitForIdle()
        onNodeWithTag("shorts.pager").performTouchInput { swipeUp() }
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeBy(50); f.services.player!!.session.media.value?.videoId == "s20" }
    }

    @Test fun oneThatCannotBePlayedSaysSo() = runDesktopComposeUiTest(400, 860) {
        open(Broken())
        waitUntil(timeoutMillis = 10_000) { mainClock.advanceTimeBy(100); there("shorts.failed") }
        waitForIdle(); screenshot("shorts/cannot-be-played")
        onNodeWithText("This Short cannot be played", useUnmergedTree = true).assertExists(); onNodeWithTag("shorts.retry").assertExists()
    }

    @Test fun sidewaysNothingLiesOnThePicture() = runDesktopComposeUiTest(800, 360) {
        open(); screenshot("shorts/sideways")
        val left = (800 - 360 * 9 / 16f) / 2; val right = 800 - left
        assertFalse(there("nav.pill")); assertFalse(there("nav.side"))
        assertTrue(box("shorts.title").right <= left); assertTrue(box("shorts.like").left >= right)
        assertTrue(box("shorts.like").top >= 0f && box("shorts.menu").bottom <= 360f)
        onNodeWithTag("shorts.comments").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle(); screenshot("shorts/sideways-comments")
        assertTrue(box("shorts.menu").right <= box("shorts.panel").left)
    }

    @Test fun sidewaysFromAList() = runDesktopComposeUiTest(800, 360) {
        open(route = Route.ShortsPlayer(short(1), listOf(short(2)), from = ShortsFrom("Watch later", ShortsFrom.LIST))); screenshot("shorts/sideways-from-list")
        assertEquals(44f, box("shorts.back").width); assertTrue(box("shorts.back").top < 60f)
    }

    private fun wide(dark: Boolean) = runDesktopComposeUiTest(1280, 800) {
        val f = open(platform = VelaPlatform.DESKTOP, dark = dark)
        val n = if (dark) "dark" else "light"
        screenshot("shorts/desktop-$n")
        assertTrue(box("shorts.like").left > box("shorts.title").right, "the buttons stand beside the picture")
        onNodeWithTag("shorts.pager").performMouseInput { moveTo(Offset(centerX, centerY)) }; mainClock.advanceTimeBy(600); waitForIdle(); screenshot("shorts/desktop-$n-hover")
        onNodeWithTag("shorts.mute").performClick(); waitForIdle(); assertTrue(f.services.player!!.session.muted.value)
        val before = box("shorts.channel").width
        onNodeWithTag("shorts.comments").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle(); screenshot("shorts/desktop-$n-comments")
        assertEquals(before, box("shorts.channel").width); arrowsStandClear()
        assertTrue(box("shorts.like").right < box("shorts.panel").left)
        onNodeWithTag("shorts.panel.close").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle()
        onNodeWithTag("shorts.menu").performClick(); mainClock.advanceTimeBy(600); waitForIdle(); screenshot("shorts/desktop-$n-menu")
        onNodeWithTag("shorts.speed").assertExists()
    }

    /** Both arrows are on screen and lie on nothing else. */
    private fun DesktopComposeUiTest.arrowsStandClear() {
        listOf("shorts.previous", "shorts.nextShort").forEach { t ->
            onNodeWithTag(t).assertIsDisplayed()
            val arrow = box(t)
            listOf("shorts.like", "shorts.dislike", "shorts.comments", "shorts.share", "shorts.menu", "shorts.channel", "shorts.title", "shorts.progress", "shorts.panel", "shorts.back").filter { there(it) }.forEach { o ->
                assertFalse(arrow.overlaps(box(o)), "$t at $arrow lies on $o at ${box(o)}")
            }
        }
    }

    /** With the panel open, on either part, the arrows and the Up and Down keys go on to other Shorts, in a wide window and in small ones. */
    @Test fun theArrowsStayBesideAnOpenPanel() {
        for ((w, h) in listOf(1920 to 1000, 1280 to 800, 1000 to 900, 700 to 800, 700 to 420)) runDesktopComposeUiTest(w, h) {
            val f = open(platform = VelaPlatform.DESKTOP, route = Route.ShortsPlayer(short(1), listOf(short(2), short(3)), from = ShortsFrom("Watch later", ShortsFrom.LIST)))
            fun playing(id: String) { waitUntil("$id plays at $w x $h", 5_000) { mainClock.advanceTimeBy(50); f.services.player!!.session.media.value?.videoId == id }; mainClock.advanceTimeBy(600); waitForIdle() }
            fun press(key: Key) { onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }; waitForIdle() }
            arrowsStandClear()
            onNodeWithTag("shorts.comments").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle(); screenshot("shorts/desktop-arrows-$w-$h")
            arrowsStandClear()
            onNodeWithTag("shorts.nextShort").performClick(); playing("s2")
            press(Key.DirectionDown); playing("s3")
            press(Key.DirectionUp); playing("s2")
            onNodeWithTag("shorts.panel.about").performClick(); mainClock.advanceTimeBy(600); waitForIdle(); arrowsStandClear()
            press(Key.DirectionDown); playing("s3")
            onNodeWithTag("shorts.previous").performClick(); playing("s2")
            assertTrue(there("shorts.panel"), "the panel stays open")
        }
    }

    /** Space and K play and pause whatever was clicked last, with the panel closed and open. */
    @Test fun spaceAndKPlayAndPauseWhereverTheFocusIs() = runDesktopComposeUiTest(1280, 800) {
        val f = open(platform = VelaPlatform.DESKTOP, route = Route.ShortsPlayer(short(1), listOf(short(2), short(3)), from = ShortsFrom("Watch later", ShortsFrom.LIST)))
        fun settle() { mainClock.advanceTimeBy(1_000); waitForIdle() }
        val wrong = mutableListOf<String>()
        fun works(after: String) = listOf(Key.Spacebar to "Space", Key.K to "K").forEach { (key, name) ->
            val before = f.controller.state.value.status
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }; settle()
            if (f.controller.state.value.status == before) wrong += "$name after $after"
            else { onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }; settle(); if (f.controller.state.value.status != before) wrong += "$name again after $after" }
        }
        works("opening")
        onNodeWithTag("shorts.pager").performMouseInput { click(Offset(centerX, centerY)) }; settle(); works("a click on the picture")
        onNodeWithTag("shorts.pager").performMouseInput { click(Offset(centerX, centerY)) }; settle()
        onNodeWithTag("shorts.mute").performClick(); settle(); works("mute")
        onNodeWithTag("shorts.nextShort").performClick(); settle(); works("the next arrow")
        onNodeWithTag("shorts.menu").performClick(); settle(); onNodeWithTag("shorts.copyLink").performClick(); settle(); assertFalse(there("shorts.options")); works("the menu")
        onNodeWithTag("shorts.comments").performClick(); settle(); works("opening Comments")
        onNodeWithTag("shorts.panel.about").performClick(); settle(); works("About")
        assertTrue(there("shorts.panel"), "the keys press nothing in the panel")
        onNodeWithTag("shorts.panel.close").performClick(); settle(); works("closing the panel")
        onNodeWithTag("nav.searchField").performClick(); settle()
        onNodeWithTag("shorts.pager").performMouseInput { click(Offset(centerX, centerY)) }; settle(); works("the search field and a click on the picture")
        assertEquals(emptyList(), wrong)
    }

    /** The page that is left must not stop the Short of the page that took its place, also where a video was opened in between. */
    @Test fun theShortsTabPlaysAfterAShortFromAList() {
        for (video in listOf(false, true)) runDesktopComposeUiTest(1280, 800) {
            val f = open(platform = VelaPlatform.DESKTOP, route = Route.ShortsPlayer(short(9), listOf(short(8)), from = ShortsFrom("Watch later", ShortsFrom.LIST)))
            if (video) { f.navigator.push(Route.Video(FakeData.videos[0])); mainClock.advanceTimeBy(1_000); waitForIdle() }
            f.navigator.selectTab(Route.Shorts)
            repeat(30) { mainClock.advanceTimeBy(100); waitForIdle() }
            assertEquals("s1", f.services.player!!.session.media.value?.videoId, "video in between: $video")
            assertEquals(PlaybackStatus.PLAYING, f.controller.state.value.status, "video in between: $video")
            assertEquals(null, f.navigator.nowPlaying, "no mini player over a Short")
            onRoot().performKeyInput { pressKey(Key.Spacebar) }; waitForIdle()
            assertEquals(PlaybackStatus.PAUSED, f.controller.state.value.status)
        }
    }

    @Test fun theShortsKeysLeaveTheSearchFieldAlone() = runDesktopComposeUiTest(1280, 800) {
        val f = open(platform = VelaPlatform.DESKTOP)
        onNodeWithTag("shorts.comments").performClick(); mainClock.advanceTimeBy(1_000); waitForIdle()
        onNodeWithTag("nav.searchField").performClick(); waitForIdle()
        listOf(Key.DirectionDown, Key.K, Key.M).forEach { k -> onNodeWithTag("nav.searchField").performKeyInput { pressKey(k) } }
        mainClock.advanceTimeBy(1_000); waitForIdle()
        assertEquals("s1", f.services.player!!.session.media.value?.videoId); assertEquals(PlaybackStatus.PLAYING, f.controller.state.value.status)
        assertFalse(f.services.player!!.session.muted.value)
    }

    @Test fun theTabIsNamedAfterTheShortOnScreen() = runDesktopComposeUiTest(1280, 800) {
        val f = open(platform = VelaPlatform.DESKTOP, route = Route.ShortsPlayer(short(1), listOf(short(2)), from = ShortsFrom("Watch later", ShortsFrom.LIST)))
        assertEquals(short(1).title, com.greenaltambe.vela.tabTitle(f.navigator, front = true))
        onNodeWithTag("shorts.nextShort").performClick()
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeBy(50); com.greenaltambe.vela.tabTitle(f.navigator, front = true) == short(2).title }
    }

    @Test fun desktopLight() = wide(false)
    @Test fun desktopDark() = wide(true)

    /** With a mouse the lists of the menu open beside it, also those that are more than rows: the speed's slider, and the caption style, which opens in place. */
    @Test fun theMenusListsOnADesktop() = runDesktopComposeUiTest(1280, 800) {
        val tube = object : Tube() {
            override suspend fun streams(videoId: String) = super.streams(videoId).map { it.copy(captions = listOf(CaptionTrack("en", "English", "https://example.invalid/en.vtt"))) }
        }
        val f = open(tube, VelaPlatform.DESKTOP)
        fun settle() { mainClock.advanceTimeBy(600); waitForIdle() }
        fun rest(tag: String) { onNodeWithTag(tag).performMouseInput { moveTo(center) }; settle() }
        onNodeWithTag("shorts.menu").performClick(); settle()

        rest("shorts.speed"); screenshot("shorts/desktop-menu-speed")
        val side = box("menu.side"); val slider = box("player.speed.slider"); val chips = onAllNodesWithTag("player.speed.chip").fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(12, chips.size)
        (chips + slider).forEach { assertTrue(it.width > 0 && it.height > 0 && it.left >= side.left && it.right <= side.right && it.top >= side.top && it.bottom <= side.bottom, "$it is inside $side") }
        onNode(hasTestTag("player.speed.chip") and hasText("1.5×")).performClick(); settle()
        assertEquals(1.5f, f.services.player!!.session.overrides.value.speed)
        assertTrue(there("menu.side"), "another speed can be tried")

        rest("shorts.captionsMenu"); screenshot("shorts/desktop-menu-captions")
        assertFalse(there("player.speed.slider")); onNodeWithText("English").assertExists()
        rest("shorts.captionStyle"); assertTrue(there("menu.side"), "resting on a row that leads on does not close the list")
        onNodeWithTag("shorts.captionStyle").performClick(); settle(); screenshot("shorts/desktop-menu-caption-style")
        listOf("caption.preview", "caption.creatorStyle").forEach { onNodeWithTag(it, useUnmergedTree = true).assertIsDisplayed() }
        onNodeWithTag("menu.back").performClick(); settle()
        onNodeWithText("English").performClick(); settle()
        assertEquals("English", f.services.player!!.session.activeCaption.value?.label); assertFalse(there("shorts.options"))

        onNodeWithTag("shorts.menu").performClick(); settle(); rest("shorts.less"); screenshot("shorts/desktop-menu-less")
        onNodeWithTag("shorts.block").assertIsDisplayed()
    }

    @Test fun desktopArrowsAndWayBack() = runDesktopComposeUiTest(1280, 800) {
        val f = open(platform = VelaPlatform.DESKTOP, route = Route.ShortsPlayer(short(1), listOf(short(2)), from = ShortsFrom("Watch later", ShortsFrom.LIST)))
        screenshot("shorts/desktop-from-list")
        onNode(hasAnyAncestor(hasTestTag("shorts.previous")) and isNotEnabled(), useUnmergedTree = true).assertExists()
        onNodeWithTag("shorts.nextShort").performClick()
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeBy(50); f.services.player!!.session.media.value?.videoId == "s2" }
        onNodeWithTag("shorts.back").performClick(); waitForIdle(); assertEquals(Route.Home, f.navigator.current)
    }

    private companion object {
        fun short(i: Int) = VideoSummary("s$i", "Rustic bread in one pan, number $i of the series with all the steps", "UCs$i", "Salt & Rope", isShort = true)
    }
}
