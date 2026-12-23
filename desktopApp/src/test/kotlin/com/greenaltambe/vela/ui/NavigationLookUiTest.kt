@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bars, the side bar and the minimised video: their two forms, their margins, and what happens to them with large text. */
class NavigationLookUiTest {
    private val five = listOf("HOME", "SHORTS", "SUBSCRIPTIONS", "LIBRARY", "SEARCH")
    private val four = five - "SEARCH"

    private fun Fixture.mini() = apply { navigator.push(Route.Video(FakeData.videos[0])); navigator.back() }
    private fun Fixture.floatingBar(apart: Boolean = true) = apply { settings.set(LookSettings.bottomBar, BottomBarStyle.FLOATING); settings.set(LookSettings.lastApart, apart) }
    private fun ComposeUiTest.at(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size
    private fun near(expected: Float, actual: Float, what: String) = assertTrue(abs(expected - actual) < 1.5f, "$what: expected $expected, was $actual")

    @Composable private fun TextSize(scale: Float, content: @Composable () -> Unit) = CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale), content = content)
    @Composable private fun Desktop(content: @Composable () -> Unit) = CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.DESKTOP, content = content)

    @Test fun theFloatingBarKeepsItsMarginsAndEveryTabIsAFingertipWide() {
        for ((width, margin, gap) in listOf(Triple(320, 8f, 4f), Triple(360, 16f, 8f), Triple(412, 16f, 8f))) runDesktopComposeUiTest(width, 780) {
            val f = buildFixture(withDownloads = false).mini()
            setContent { AppUnderTest(f) }; waitForIdle()
            val pill = at("nav.pill"); val button = at("nav.detached"); val card = at("component.mini_player")
            near(margin, pill.left, "left of the pill at $width"); near(width - margin, button.right, "right of the button at $width"); near(gap, button.left - pill.right, "between the two at $width")
            near(780f - 16f, pill.bottom, "above the edge of the screen"); near(button.width, button.height, "a round button")
            near(16f, card.left, "left of the mini player"); near(8f, pill.top - card.bottom, "between the mini player and the bar")
            assertEquals(0, count("nav.label"), "icons only"); assertEquals(0, count("nav.tab.EXPLORE"), "Explore is behind the Search button")
            for (t in four + "SEARCH") at("nav.tab.$t").let { assertTrue(it.width >= 47.9f && it.height >= 48f, "$t is ${it.width} x ${it.height} at $width") }
            val marker = at("nav.marker"); near(4f, marker.left - pill.left, "the marker inside the pill's end"); near(4f, marker.top - pill.top, "over the marker"); near(4f, pill.bottom - marker.bottom, "and under it")
            assertTrue(marker.width >= marker.height - 1f, "never narrower than round: $marker")
            screenshot("nav-floating-$width")
            near(56f, pill.height, "height")
            f.settings.set(LookSettings.showNavLabels, true); waitForIdle(); screenshot("nav-floating-names-$width")
            near(4f, at("nav.marker").left - at("nav.pill").left, "with names too"); assertEquals(4, count("nav.label"), "all names at $width")
            f.settings.set(LookSettings.showNavLabels, false); waitForIdle()
            onNodeWithTag("nav.tab.LIBRARY").performClick(); waitForIdle(); mainClock.advanceTimeBy(1500); waitForIdle()
            near(4f, at("nav.pill").right - at("nav.marker").right, "the marker at the other end")
            f.dir.deleteRecursively()
        }
    }

    @Test fun theTintOfOneTabNeverReachesTheNextOne() {
        for (width in listOf(320, 360, 412)) for (apart in listOf(true, false)) runDesktopComposeUiTest(width, 780) {
            val f = buildFixture(withDownloads = false).floatingBar(apart)
            setContent { AppUnderTest(f) }; waitForIdle()
            val places = (if (apart) four else five).map { onNodeWithTag("nav.tab.$it").performClick(); waitForIdle(); mainClock.advanceTimeBy(1500); waitForIdle(); at("nav.marker") }
            places.zipWithNext { a, b -> near(4f, b.left - a.right, "between two places at $width, apart=$apart") }
            f.dir.deleteRecursively()
        }
    }

    @Test fun aFingerOnATabPaintsNothingBesideTheChosenOne() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(dark = true, withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val shorts = at("nav.tab.SHORTS")
        fun corner() = captureToImage().toPixelMap().let { it[(shorts.center.x - 20).toInt(), shorts.center.y.toInt()] }
        val before = corner()
        onNodeWithTag("nav.tab.SHORTS").performTouchInput { down(center) }; mainClock.advanceTimeBy(400); waitForIdle()
        screenshot("nav-pressed"); assertEquals(before, corner(), "no patch under the finger")
        onNodeWithTag("nav.tab.SHORTS").performTouchInput { cancel() }
    }

    @Test fun theTintSlidesCalmlyAndNeverPastItsPlace() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val from = at("nav.marker").left
        mainClock.autoAdvance = false
        onNodeWithTag("nav.tab.LIBRARY").performClick()
        val path = (1..40).map { mainClock.advanceTimeBy(16); at("nav.marker").left }
        val end = path.last(); near(4f, at("nav.pill").right - at("nav.marker").right, "where it ends")
        assertTrue(path.any { it > from + 10f && it < end - 10f }, "it slides: $path")
        path.zipWithNext { a, b -> assertTrue(b >= a - 0.1f, "never back: $path") }
        assertTrue(path.indexOfFirst { it >= end - 0.5f } <= 20, "there within a third of a second: $path")
    }

    @Test fun theSearchButtonIsATabLikeTheOthersAndHoldsExplore() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val bar = at("nav.pill")
        mainClock.autoAdvance = false
        onNodeWithTag("nav.tab.SEARCH").performClick(); mainClock.advanceTimeBy(80)
        screenshot("nav-search-moving")
        assertEquals(1, count("destination.Home")); assertEquals(1, count("destination.Explore"), "both pages move, as between any two tabs")
        assertEquals(bar, at("nav.pill"), "the bar stays where it is"); assertTrue(at("destination.Explore").left > 0f, "the last tab comes from the right")
        mainClock.autoAdvance = true; waitForIdle()
        assertEquals(Route.Explore, f.navigator.current); onNodeWithTag("nav.tab.SEARCH").assertIsSelected(); assertEquals(0, count("nav.marker"))
        onNode(hasText("Search") and hasAnyAncestor(hasTestTag("topbar")), useUnmergedTree = true).assertExists()
        onNodeWithTag("search.field").assertDoesNotExist(); onNodeWithTag("explore.topics", useUnmergedTree = true).assertExists(); screenshot("nav-search")
        // The field, and the button again, go on to typing.
        onNodeWithTag("explore.search", useUnmergedTree = true).performClick(); waitForIdle()
        assertTrue(f.navigator.current is Route.Search); onNodeWithTag("nav.tab.SEARCH").assertIsSelected(); onNodeWithTag("search.field").assertExists(); screenshot("nav-search-typing")
        onNodeWithTag("nav.tab.SEARCH").performClick(); waitForIdle(); assertEquals(Route.Explore, f.navigator.current)
        assertEquals("Search", onNodeWithTag("nav.tab.SEARCH").fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label, "a screen reader says what it does")
        onNodeWithTag("nav.tab.SEARCH").performClick(); waitForIdle(); assertTrue(f.navigator.current is Route.Search)
        assertTrue(f.navigator.back()); waitForIdle(); assertEquals(Route.Explore, f.navigator.current)
        onNodeWithTag("nav.tab.HOME").performClick(); waitForIdle(); assertEquals(Route.Home, f.navigator.current)
        // Without Explore the button opens the typing view at once.
        f.settings.set(LookSettings.exploreInSearch, false); waitForIdle(); onNodeWithTag("nav.tab.SEARCH").performClick(); waitForIdle(); assertTrue(f.navigator.current is Route.Search)
    }

    @Test fun theNamesKeepClearOfTheEdgesInBothForms() {
        for (width in listOf(320, 360, 412)) runDesktopComposeUiTest(width, 780) {
            val f = buildFixture(withDownloads = false).fullBar()
            setContent { AppUnderTest(f) }; waitForIdle()
            fun names() = onAllNodesWithTag("nav.label", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.sortedBy { it.left }
            near(8f, at("nav.tab.HOME").left, "the tabs start inside the bar"); near(width - 8f, at("nav.tab.SEARCH").right, "and end inside it")
            assertTrue(names().let { it.first().left >= 16f && it.last().right <= width - 16f }, "full bar at $width: ${names()}")
            f.floatingBar(); waitForIdle()
            val pill = at("nav.pill"); val row = names()
            // The pill's ends are round: near its lower edge the first 8 dp are not bar any more.
            assertTrue(row.first().left >= pill.left + 10f && row.last().right <= pill.right - 9f, "floating bar at $width: $pill $row")
            row.zipWithNext { a, b -> assertTrue(b.left - a.right >= 4f, "two names run together at $width: $row") }
            f.dir.deleteRecursively()
        }
    }

    @Test fun theLastButtonStandsApartOnlyBesideTheFloatingBar() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = true).fullBar()
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("nav.tab.SEARCH").assertExists(); onNodeWithTag("nav.search").assertDoesNotExist(); assertEquals(0, count("nav.detached"), "in the full bar it is a button like the others")
        f.floatingBar(); waitForIdle(); assertEquals(1, count("nav.detached"))
        // Whatever is last: here the downloads, with Search in the top bar.
        f.settings.set(LookSettings.phoneLayout, NavLayout(listOf(NavTab.HOME, NavTab.LIBRARY, NavTab.DOWNLOADS), listOf(NavTab.SEARCH, NavTab.NOTIFICATIONS))); waitForIdle()
        onNodeWithTag("nav.search").assertExists()
        onNodeWithTag("nav.tab.DOWNLOADS").performClick(); waitForIdle()
        assertEquals(Route.Downloads, f.navigator.current); onNodeWithTag("nav.tab.DOWNLOADS").assertIsSelected(); onNodeWithTag("nav.back").assertDoesNotExist()
        screenshot("nav-floating-downloads")
        f.floatingBar(apart = false); waitForIdle()
        assertEquals(0, count("nav.detached")); screenshot("nav-floating-joined")
    }

    @Test fun theButtonsOfTheTopBarOpenAboveThePageWhichBackReturnsTo() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = true)
        f.settings.set(LookSettings.phoneLayout, NavLayout(listOf(NavTab.HOME, NavTab.LIBRARY), listOf(NavTab.SEARCH, NavTab.DOWNLOADS)))
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("nav.tab.LIBRARY").performClick(); waitForIdle()
        onNodeWithTag("nav.top.DOWNLOADS").performClick(); waitForIdle(); assertEquals(Route.Downloads, f.navigator.current)
        onNodeWithTag("nav.back").performClick(); waitForIdle(); assertEquals(Route.Library, f.navigator.current)
        onNodeWithTag("nav.search").performClick(); waitForIdle(); assertEquals(Route.Explore, f.navigator.current)
        onNodeWithTag("nav.search").performClick(); waitForIdle(); assertTrue(f.navigator.current is Route.Search)
        f.navigator.back(); f.navigator.back(); waitForIdle(); assertEquals(Route.Library, f.navigator.current)
    }

    @Test fun unreadNotificationsShowADotInEveryBar() {
        for (width in listOf(360, 1000)) runDesktopComposeUiTest(width, 800) {
            val f = buildFixture(withDownloads = false)
            f.services.notifications.add(com.greenaltambe.vela.data.NotificationKind.UPLOAD, "upload-1", "Harbour at dawn", kotlin.time.Clock.System.now())
            setContent { AppUnderTest(f) }; waitForIdle(); waitUntil(timeoutMillis = 3_000) { count("nav.notifications.unread") > 0 }
            onNodeWithTag("nav.notifications").assertExists()
            f.settings.set(LookSettings.phoneLayout, NavLayout(listOf(NavTab.HOME, NavTab.LIBRARY, NavTab.NOTIFICATIONS), emptyList())); waitForIdle()
            assertEquals(1, count("nav.notifications.unread"), "at $width"); onNodeWithTag("nav.notifications").assertDoesNotExist()
            assertTrue(onAllNodesWithContentDescription("Notifications, unread", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() || width == 1000, "a screen reader hears it")
            screenshot("nav-unread-$width")
            onNodeWithTag(if (width == 360) "nav.tab.NOTIFICATIONS" else "rail.tab.NOTIFICATIONS").performClick(); waitForIdle(); assertEquals(Route.Notifications, f.navigator.current)
            f.dir.deleteRecursively()
        }
    }

    @Test fun aNarrowDesktopWindowHasThePhonesBarMadeOfItsSideBar() = runDesktopComposeUiTest(480, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { Desktop { AppUnderTest(f) } }; waitForIdle()
        for (t in five) onNodeWithTag("nav.tab.$t").assertExists()
        assertEquals(1, count("nav.detached")); screenshot("nav-desktop-narrow")
        onNodeWithTag("nav.tab.SEARCH").performClick(); waitForIdle(); assertEquals(Route.Explore, f.navigator.current)
    }

    @Test fun choosingExploreAgainOpensTheSearch() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { Desktop { AppUnderTest(f) } }; waitForIdle()
        onNodeWithTag("rail.tab.EXPLORE").performClick(); waitForIdle()
        assertEquals(Route.Explore, f.navigator.current)
        onNodeWithTag("rail.tab.EXPLORE").performClick(); waitForIdle()
        assertTrue(f.navigator.current is Route.Search); f.navigator.back(); waitForIdle()
        assertEquals(Route.Explore, f.navigator.current)
    }

    @Test fun withVeryLargeTextTheFullBarNamesTheChosenTabAndTheFloatingOneNone() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = false).fullBar().mini()
        setContent { TextSize(2f) { AppUnderTest(f) } }; waitForIdle()
        val names = onAllNodesWithTag("nav.label", useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(1, names.size, "only the chosen tab has its name")
        val home = at("nav.tab.HOME"); val bar = at("component.bottom_nav")
        assertTrue(names[0].boundsInRoot.let { it.left >= home.left && it.right <= home.right }, "whole, inside its tab")
        for (t in five) { assertTrue(at("nav.tab.$t").let { it.width >= 47.9f && it.right <= bar.right }, t); if (t != "HOME") assertTrue(onNodeWithTag("nav.tab.$t").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().isNotEmpty(), "$t is announced") }
        assertEquals(0, count("mini.channel"), "the mini player has the title only")
        screenshot("nav-full-200")
        f.floatingBar(); waitForIdle()
        assertEquals(0, count("nav.label")); screenshot("nav-floating-200")
    }

    @Test fun everyPagesTopBarHasTheSameHeightAndItsTitleInLineWithThePage() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = true)
        setContent { AppUnderTest(f) }; waitForIdle()
        val height = at("topbar").height
        fun title(text: String) = onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag("topbar")), useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
        for ((route, name) in listOf(Route.Home to "Home", Route.Explore to "Search", Route.Subscriptions to "Subscriptions", Route.Library to "Library")) {
            f.navigator.selectTab(route); waitForIdle()
            near(height, at("topbar").height, "$name's bar"); near(16f, title(name).left, "$name's title")
            assertEquals(0, count("topbar.logo"), "no mark on a phone"); near(360f - 16f + 8f, at("profile.button").right, "the profile button, whose picture ends 8 dp before it")
        }
        for (route in listOf(Route.Settings, Route.History, Route.Downloads, Route.SettingsPage("playback"), Route.Customize)) {
            f.navigator.push(route); waitForIdle(); near(height, at("topbar").height, "$route's bar")
        }
        f.navigator.push(Route.Settings); waitForIdle(); screenshot("nav-top-settings")
        f.navigator.push(Route.History); waitForIdle(); screenshot("nav-top-history")
    }

    @Test fun theMiniPlayerIsACardWithItsPictureAndTwoButtons() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = false).fullBar().mini()
        setContent { AppUnderTest(f) }; waitForIdle()
        val card = at("component.mini_player"); val bar = at("component.bottom_nav")
        near(16f, card.left, "left"); near(344f, card.right, "right"); near(56f, card.height, "height"); near(8f, bar.top - card.bottom, "gap")
        for (t in listOf("mini.toggle", "mini.close")) assertTrue(onNodeWithTag(t, useUnmergedTree = true).fetchSemanticsNode().touchBoundsInRoot.let { it.width >= 47.9f && it.height >= 47.9f }, t)
        assertEquals(1, count("mini.channel")); assertEquals(0, count("mini.next"), "no room for more on a phone")
        for (p in listOf(Route.Home, Route.Explore, Route.Subscriptions, Route.Library)) { f.navigator.selectTab(p); waitForIdle(); screenshot("nav-full-${p::class.simpleName}") }
    }

    @Test fun theProgressLineIsTheLowestEdgeOfTheMiniPlayerAndGoesWithTheFirstMovement() = runDesktopComposeUiTest(360, 780) {
        val f = buildFixture(withDownloads = false).floatingBar().mini()
        setContent { AppUnderTest(f) }; waitForIdle()
        runOnUiThread { f.controller.state.value = f.controller.state.value.let { it.copy(positionMs = it.durationMs * 9 / 10) } }; mainClock.advanceTimeBy(1000); waitForIdle()
        fun red(y: Int) = onRoot().captureToImage().toPixelMap()[150, y].let { it.red > 0.6f && it.green < 0.4f && it.blue < 0.4f }
        val card = at("component.mini_player"); val last = card.bottom.toInt() - 1
        assertTrue(red(last), "no edge under the line"); screenshot("nav-mini-line")
        val sheet = f.navigator.playerSheetState!!
        runOnUiThread { kotlinx.coroutines.runBlocking { sheet.snapProgress(0.03f) } }; waitForIdle(); screenshot("nav-mini-opening-3")
        val top = at("mini.progress"); assertTrue((top.top.toInt() - 2..top.bottom.toInt() + 2).none { red(it) }, "the line is gone as soon as the card opens")
        for (p in listOf(0.1f, 0.3f)) { runOnUiThread { kotlinx.coroutines.runBlocking { sheet.snapProgress(p) } }; waitForIdle(); screenshot("nav-mini-opening-${(p * 100).toInt()}") }
        runOnUiThread { kotlinx.coroutines.runBlocking { sheet.snapProgress(0f) } }; waitForIdle(); assertTrue(red(last), "and back with the closed card")
    }

    @Test fun theMiniPlayersPictureFollowsItsCorners() {
        val s = com.greenaltambe.vela.ui.theme.VelaStyles.of(VelaPlatform.ANDROID).miniBar
        val density = Density(1f); val card = s.shape.topStart.toPx(androidx.compose.ui.geometry.Size(328f, 56f), density)
        near(card - s.padding.value, s.pictureRadius.value, "the two curves run side by side")
    }

    @Test fun whenTheBarSlidesAwayTheMiniPlayerStaysClearOfTheEdge() {
        for (floating in listOf(false, true)) runDesktopComposeUiTest(360, 780) {
            val f = buildFixture(withDownloads = false).mini(); f.settings.set(LookSettings.hideBarOnScroll, true); if (!floating) f.fullBar()
            f.navigator.selectTab(Route.Explore)
            setContent { AppUnderTest(f) }; waitForIdle(); waitUntil(timeoutMillis = 3_000) { count("card.title") > 0 }
            onNodeWithTag("explore.list", useUnmergedTree = true).performTouchInput { swipeUp(durationMillis = 300) }; mainClock.advanceTimeBy(1500); waitForIdle()
            near(780f - 16f, at("component.mini_player").bottom, "floating=$floating"); screenshot("nav-hidden-$floating")
            f.dir.deleteRecursively()
        }
    }

    @Test fun theOpenSideBarHasTheLibraryAndTheSettingsAndMarksOneRow() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = true); f.services.playlists.create("Evening talks", f.services.clock.now())
        setContent { Desktop { AppUnderTest(f) } }; waitForIdle()
        for (t in listOf("history", "downloads", "settings")) onNodeWithTag("rail.link.$t").assertExists()
        onNodeWithText("Evening talks").assertExists(); screenshot("nav-desktop")
        onNodeWithTag("rail.link.history").performClick(); waitForIdle()
        assertEquals(Route.History, f.navigator.current); onNodeWithTag("rail.link.history").assertIsSelected(); onNodeWithTag("rail.tab.LIBRARY").assertIsNotSelected()
        assertTrue(f.navigator.back()); waitForIdle(); assertEquals(Route.Library, f.navigator.current)
        f.settings.set(LookSettings.sideLibrary, false); waitForIdle(); onNodeWithTag("rail.link.history").assertDoesNotExist()
        onNodeWithTag("rail.toggle").performClick(); waitForIdle()
        near(800f - 8f, at("rail.link.settings").bottom, "settings at the bottom"); screenshot("nav-desktop-folded")
        onNodeWithTag("rail.link.settings").performClick(); waitForIdle(); assertEquals(Route.Settings, f.navigator.current)
    }

    @Test fun aTabletHasTheSameSideBarWithAButtonToFoldIt() = runDesktopComposeUiTest(1000, 1200) {
        val f = buildFixture(withDownloads = false).mini()
        setContent { AppUnderTest(f) }; waitForIdle()
        assertTrue(at("rail.tab.HOME").height >= 48f); screenshot("nav-tablet")
        near(1200f - 16f, at("component.mini_player").bottom, "the mini player stands on no bar")
        onNodeWithTag("rail.toggle").performClick(); waitForIdle(); screenshot("nav-tablet-folded")
    }

    @Test fun aWideMiniPlayerHasItsPlayButtonInTheMiddleAndChangesTheVideoWhereItIs() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false).mini(); f.settings.set(Settings.miniPlayerStyle, MiniPlayerStyle.BAR)
        setContent { Desktop { AppUnderTest(f) } }; waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
        val card = at("component.mini_player"); near(card.center.x, at("mini.toggle").center.x, "the play button"); near(64f, card.height, "height")
        screenshot("nav-desktop-minibar")
        val before = f.navigator.nowPlaying?.id
        onNodeWithTag("mini.next", useUnmergedTree = true).performClick(); mainClock.advanceTimeBy(1000); waitForIdle()
        assertTrue(f.navigator.nowPlaying?.id != before, "another video"); assertTrue(f.navigator.playerSheetState!!.isCollapsed, "still minimised")
        onNodeWithTag("mini.previous", useUnmergedTree = true).performClick(); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(before, f.navigator.nowPlaying?.id); assertTrue(f.navigator.playerSheetState!!.isCollapsed)
        onNodeWithTag("mini.expand", useUnmergedTree = true).performClick(); mainClock.advanceTimeBy(1500); waitForIdle()
        assertTrue(f.navigator.playerSheetState!!.isExpanded)
    }

    @Test fun theFloatingVideoIsOnlyAPictureUntilTheMouseIsOnItAndRemembersItsPlace() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false).mini()
        setContent { Desktop { AppUnderTest(f) } }; waitForIdle(); mainClock.advanceTimeBy(1000)
        f.services.player!!.session.play(); waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(0, count("pip.toggle"), "at rest only the picture"); screenshot("nav-pip-rest")
        val window = at("component.mini_player"); near(1280f - 16f, window.right, "right"); near(800f - 16f, window.bottom, "bottom")
        onNodeWithTag("component.mini_player").performMouseInput { moveTo(center + Offset(0f, 60f)) }; mainClock.advanceTimeBy(1000); waitForIdle()
        for (t in listOf("pip.expand", "pip.close", "pip.previous", "pip.toggle", "pip.next", "pip.title")) onNodeWithTag(t, useUnmergedTree = true).assertExists()
        near(8f, window.right - at("pip.close").right, "close from the edge"); near(4f, at("pip.close").left - at("pip.expand").right, "between the two")
        near(16f, at("pip.toggle").left - at("pip.previous").right, "previous and play"); near(16f, at("pip.next").left - at("pip.toggle").right, "play and next"); screenshot("nav-pip-hover")
        // The right edge, though the window rests on the right.
        onNodeWithTag("component.mini_player").performMouseInput { moveTo(Offset(width - 3f, height / 2f)); press(); moveBy(Offset(-40f, 0f)); moveBy(Offset(-40f, 0f)); release() }; mainClock.advanceTimeBy(1500); waitForIdle()
        val smaller = at("component.mini_player"); near(window.width - 80f, smaller.width, "the width follows the mouse"); near(1280f - 16f, smaller.right, "and it goes back to its corner")
        onNodeWithTag("component.mini_player").performMouseInput { moveTo(Offset(60f, 60f)); press(); moveBy(Offset(-500f, -200f)); moveBy(Offset(-300f, -300f)); release() }; mainClock.advanceTimeBy(1500); waitForIdle()
        val saved = f.settings.resolve(Settings.floatingVideoPlace); assertEquals("TOP_LEFT:280", saved)
        val again = com.greenaltambe.vela.ui.player.FloatingPip(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined), saved)
        assertEquals("TOP_LEFT", again.corner.name); assertEquals(280f, again.width(240f, 720f, 360f))
        assertTrue(!com.greenaltambe.vela.sync.SettingsDomain.syncable(Settings.floatingVideoPlace.key) && !com.greenaltambe.vela.backup.BackupService.backedUp(Settings.floatingVideoPlace.key), "this device only")
    }

    @Test fun theSettingsPageShowsThePreviewAndGreysOutWhatNeedsTheFloatingBar() = runDesktopComposeUiTest(400, 2200) {
        val f = buildFixture(withDownloads = false).fullBar(); f.navigator.push(Route.CustomizePage("navigation"))
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("customize.nav.preview").assertExists()
        onNodeWithText("Only with the floating bar.", useUnmergedTree = true).assertExists(); screenshot("nav-settings-full")
        f.floatingBar(); waitForIdle()
        onNodeWithText("Only with the floating bar.", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag("setting.device.miniPlayerStyle", useUnmergedTree = true).assertExists(); screenshot("nav-settings-floating")
    }

    @Test fun picturesInTheDark() {
        picturesOnly()
        for ((w, h) in listOf(360 to 780, 1280 to 800)) runDesktopComposeUiTest(w, h) {
            val f = buildFixture(dark = true, withDownloads = false).floatingBar().mini(); f.settings.set(Settings.miniPlayerStyle, MiniPlayerStyle.BAR)
            setContent { if (w > 1000) Desktop { AppUnderTest(f) } else AppUnderTest(f) }; waitForIdle(); screenshot("nav-dark-$w")
            f.settings.set(LookSettings.translucentNavBar, true); waitForIdle(); screenshot("nav-dark-translucent-$w")
            if (w < 1000) { f.settings.set(LookSettings.bottomBar, BottomBarStyle.FULL); waitForIdle(); screenshot("nav-dark-full-translucent-$w") }
            f.dir.deleteRecursively()
        }
    }
}
