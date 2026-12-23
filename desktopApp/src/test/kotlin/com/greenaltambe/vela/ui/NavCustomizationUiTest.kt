@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import androidx.compose.runtime.CompositionLocalProvider
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.NavLayout
import com.greenaltambe.vela.core.settings.NavPlace
import com.greenaltambe.vela.core.settings.NavRules
import com.greenaltambe.vela.core.settings.NavTab
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.ShortsMode
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The navigation's own settings: which button is where, names under the icons, and everything around them (Shorts, shortcuts, rails). */
class NavCustomizationUiTest {
    private fun ComposeUiTest.tabs(prefix: String = "nav.tab.") = listOf("HOME", "SHORTS", "SUBSCRIPTIONS", "LIBRARY", "SEARCH", "EXPLORE", "NOTIFICATIONS", "DOWNLOADS").filter { onAllNodesWithTag("$prefix$it").fetchSemanticsNodes().isNotEmpty() }
    /** The names in the real bars, not those in the settings' picture of them. */
    private fun ComposeUiTest.labelCount() = onAllNodes(hasTestTag("nav.label") and !hasAnyAncestor(hasTestTag("customize.nav.preview")), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test fun fiveTabsFitANarrowPhoneEachWithItsNameInsideTheBarAndNotOverlapping() = runDesktopComposeUiTest(320, 700) {
        val f = buildFixture(withDownloads = false).fullBar()
        setContent { AppUnderTest(f) }; waitForIdle()
        assertEquals(listOf("HOME", "SHORTS", "SUBSCRIPTIONS", "LIBRARY", "SEARCH"), tabs())
        val bar = onNodeWithTag("component.bottom_nav").fetchSemanticsNode().boundsInRoot
        val bounds = tabs().map { onNodeWithTag("nav.tab.$it").fetchSemanticsNode().boundsInRoot }
        for (b in bounds) assertTrue(b.left >= bar.left - 1f && b.right <= bar.right + 1f, "a tab is outside the bar: $b in $bar")
        for ((a, b) in bounds.zipWithNext()) assertTrue(a.right <= b.left + 1f, "tabs overlap: $a / $b")
        assertEquals(5, labelCount())
        for (n in onAllNodesWithTag("nav.label", useUnmergedTree = true).fetchSemanticsNodes()) assertTrue(n.boundsInRoot.right <= bar.right + 1f && n.boundsInRoot.left >= bar.left - 1f, "a name is cut by the bar edge")
    }

    private fun ComposeUiTest.press(tag: String) { onNodeWithTag(tag, useUnmergedTree = true).performClick(); waitForIdle() }
    private fun ComposeUiTest.put(tab: String, place: String) { press("customize.nav.menu.$tab"); press("customize.nav.place.$place") }
    private fun Fixture.phone() = settings.resolve(LookSettings.phoneLayout)
    private fun ComposeUiTest.rowSays(tab: String, text: String) = onNode(hasText(text) and hasAnyAncestor(hasTestTag("customize.nav.row.$tab")), useUnmergedTree = true).assertExists("$tab: $text")

    @Test fun theNavigationPageListsEveryButtonWhereItIs() {
        for ((width, computer) in listOf(400 to false, 1000 to false, 1280 to true)) runDesktopComposeUiTest(width, 2400) {
            val f = buildFixture(withDownloads = false); f.navigator.push(Route.CustomizePage("navigation"))
            setContent { CompositionLocalProvider(LocalVelaPlatform provides if (computer) VelaPlatform.DESKTOP else VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
            onNodeWithTag("customize.nav.preview").assertExists()
            for (t in NavRules.of(computer).buttons) onNodeWithTag("customize.nav.row.$t").assertExists()
            rowSays("HOME", "Opens first"); rowSays("DOWNLOADS", "Still in the Library"); if (width == 400) rowSays("SEARCH", "Set apart")
            assertEquals(0, onAllNodesWithTag(if (computer) "customize.nav.row.SEARCH" else "customize.nav.row.EXPLORE").fetchSemanticsNodes().size)
            onNodeWithTag("setting.look.nav.showLabels", useUnmergedTree = true).assertExists()
            screenshot("nav-settings-$width")
            if (computer) { f.settings.set(LookSettings.translucentNavBar, true); waitForIdle(); screenshot("nav-settings-$width-translucent") }
            f.dir.deleteRecursively()
        }
    }

    @Test fun movingAButtonChangesTheRealBarsAtOnce() = runDesktopComposeUiTest(400, 2400) {
        val f = buildFixture(withDownloads = false); f.navigator.push(Route.CustomizePage("navigation"))
        setContent { AppUnderTest(f) }; waitForIdle()
        put("NOTIFICATIONS", "BOTTOM")
        onNodeWithText("The bottom bar is full. Move one of its five buttons first.").assertExists()
        assertEquals(NavRules.PHONE.default, f.phone(), "nothing moved")
        put("LIBRARY", "OFF"); put("NOTIFICATIONS", "BOTTOM")
        assertEquals(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.NOTIFICATIONS, NavTab.SEARCH), f.phone().bottom, "before the button that is set apart")
        assertEquals(listOf("HOME", "SHORTS", "SUBSCRIPTIONS", "SEARCH", "NOTIFICATIONS"), tabs())
        press("customize.nav.up.SUBSCRIPTIONS"); press("customize.nav.up.SUBSCRIPTIONS")
        assertEquals(NavTab.SUBSCRIPTIONS, f.phone().bottom.first()); rowSays("SUBSCRIPTIONS", "Opens first")
        put("HOME", "OFF"); put("SUBSCRIPTIONS", "TOP")
        onNodeWithText("Subscriptions has to stay: Home, Subscriptions or Library must be in the bottom bar.").assertExists()
        assertEquals(NavPlace.BOTTOM, f.phone().placeOf(NavTab.SUBSCRIPTIONS))
        screenshot("nav-settings-moved")
    }

    @Test fun oneUndoTakesAMoveBack() = runDesktopComposeUiTest(400, 2400) {
        val f = buildFixture(withDownloads = false); f.navigator.push(Route.CustomizePage("navigation"))
        setContent { AppUnderTest(f) }; waitForIdle()
        put("SEARCH", "TOP"); assertEquals(NavPlace.TOP, f.phone().placeOf(NavTab.SEARCH))
        onNodeWithText("Undo").performClick(); waitForIdle(); assertEquals(NavRules.PHONE.default, f.phone())
    }

    @Test fun hidingTheNamesLeavesIconsOnlyAndEveryTabStillWorksAndIsAnnounced() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false).fullBar()
        f.settings.set(LookSettings.showNavLabels, false)
        setContent { AppUnderTest(f) }; waitForIdle()
        assertEquals(0, labelCount(), "no names under the icons")
        assertEquals(5, tabs().size, "the same five tabs")
        // Screen readers still hear the name: the icon carries it.
        assertTrue(onAllNodesWithContentDescription("Subscriptions", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(), "the icon is described, by its whole name")
        onNodeWithTag("nav.tab.SEARCH").performClick(); waitForIdle()
        assertEquals(Route.Explore, f.navigator.current)
        onNodeWithTag("nav.tab.LIBRARY").performClick(); waitForIdle()
        assertEquals(Route.Library, f.navigator.current)
    }

    @Test fun withExploreOutOfSearchTheBrowseExploreButtonsStillOpenItAndNoTabLooksSelected() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false).fullBar()
        f.settings.set(LookSettings.exploreInSearch, false)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("home.signin.explore", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("home.signin.explore", useUnmergedTree = true).performClick(); waitForIdle()
        assertEquals(Route.Explore, f.navigator.current)
        for (t in tabs()) onNodeWithTag("nav.tab.$t").assertIsNotSelected()
        assertTrue(f.navigator.back() || true)
    }

    @Test fun theShortsRowOpensThePageThatTurnsShortsOffEverywhereOrOnlyTheirButton() = runDesktopComposeUiTest(400, 2400) {
        val f = buildFixture(withDownloads = false); f.navigator.push(Route.CustomizePage("navigation"))
        setContent { AppUnderTest(f) }; waitForIdle()
        put("SHORTS", "OFF"); assertEquals(Route.CustomizePage("shorts"), f.navigator.current)
        onNodeWithTag("customize.shorts.ON").assertIsSelected(); screenshot("nav-settings-shorts")
        press("customize.shorts.NO_BUTTON")
        assertEquals(ShortsMode.SHOW, f.settings.resolve(Settings.shortsMode), "Shorts stay everywhere else"); assertEquals(false, "SHORTS" in tabs())
        press("customize.shorts.OFF"); assertEquals(ShortsMode.HIDE, f.settings.resolve(Settings.shortsMode))
        press("customize.shorts.ON")
        assertEquals(ShortsMode.SHOW, f.settings.resolve(Settings.shortsMode)); assertEquals(NavTab.SHORTS, f.phone().bottom[1], "back after Home")
        // The Shorts settings page is about the same setting: switched there, this page and the list say so.
        f.settings.set(Settings.shortsMode, ShortsMode.HIDE); waitForIdle()
        onNodeWithTag("customize.shorts.OFF").assertIsSelected(); assertEquals(false, "SHORTS" in tabs())
        f.navigator.back(); waitForIdle(); rowSays("SHORTS", "Off throughout the app")
        onNodeWithTag("customize.nav.row.SHORTS").performClick(); waitForIdle(); press("customize.shorts.settings")
        assertEquals(Route.SettingsPage("shorts"), f.navigator.current)
    }

    @Test fun theCustomizeHubListsTheNavigationPageWithASummary() = runDesktopComposeUiTest(400, 900) {
        val f = buildFixture(withDownloads = false).fullBar(); f.navigator.push(Route.Customize)
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("customize.list").performScrollToNode(hasTestTag("customize.row.navigation"))
        onNodeWithText("6 buttons · names shown", useUnmergedTree = true).assertExists()
        onNodeWithTag("customize.row.navigation", useUnmergedTree = true).performClick(); waitForIdle()
        assertEquals(Route.CustomizePage("navigation"), f.navigator.current)
    }

    @Test fun onAWideWindowTheFoldedRailDropsItsNamesButTheUnfoldedOneKeepsThem() = runDesktopComposeUiTest(1200, 800) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.showNavLabels, false)
        setContent { AppUnderTest(f) }; waitForIdle()
        assertEquals(5, tabs("rail.tab.").size)
        assertTrue(labelCount() >= 5, "unfolded: names are the content of the rail")
        onNodeWithTag("rail.toggle").performClick(); waitForIdle()
        f.settings.set(LookSettings.railCollapsed, true); waitForIdle()
        assertEquals(0, labelCount(), "folded with names off: icons only")
        onNodeWithTag("rail.tab.SEARCH").performClick(); waitForIdle()
        assertEquals(Route.Explore, f.navigator.current)
    }

    private fun ComposeUiTest.barBounds() = onNodeWithTag("component.bottom_nav").fetchSemanticsNode().boundsInRoot

    @Test fun aSolidBarKeepsThePageAboveItAndATranslucentOneLetsThePageRunUnderIt() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false).fullBar(); f.navigator.selectTab(Route.Explore)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("explore.list", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val solidPage = onNodeWithTag("explore.list", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(solidPage.bottom <= barBounds().top + 1f, "solid: the page ends above the bar")
        f.settings.set(LookSettings.translucentNavBar, true); waitForIdle()
        val page = onNodeWithTag("explore.list", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(page.bottom >= barBounds().bottom - 1f, "translucent: the page runs to the bottom of the window, under the bar (page ends ${page.bottom}, bar ends ${barBounds().bottom})")
    }

    @Test fun underATranslucentBlurredBarTheLastCardCanStillBeScrolledClearOfIt() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.translucentNavBar, true)
        f.navigator.selectTab(Route.Explore)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("explore.list", useUnmergedTree = true).performScrollToIndex(FakeData.videos.size - 1); waitForIdle()
        val lastBottom = onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
        assertTrue(lastBottom <= barBounds().top + 2f, "the last card ends at ${lastBottom}, above the bar at ${barBounds().top}")
    }

    @Test fun aPageTheShellPadsItselfStaysClearOfATranslucentBar() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.translucentNavBar, true)
        // Looking a channel up: nothing to scroll, so the shell ends the page at the bar.
        f.navigator.push(Route.ChannelLink("@nobody", "https://www.youtube.com/@nobody"))
        setContent { AppUnderTest(f) }; waitForIdle()
        assertTrue(bounds("channel.link").bottom <= barBounds().top + 2f, "the page ends above the bar")
    }

    private fun ComposeUiTest.bounds(tag: String) = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test fun theTopBarIsAlsoSeeThroughAndTheFirstCardStartsBelowIt() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false); f.navigator.selectTab(Route.Explore)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val solidList = bounds("explore.list"); val solidBar = bounds("topbar")
        assertTrue(solidList.top >= solidBar.bottom - 1f, "solid: the page starts below the top bar")
        f.settings.set(LookSettings.translucentNavBar, true); waitForIdle()
        val bar = bounds("topbar"); val list = bounds("explore.list")
        assertTrue(list.top <= bar.top + 1f, "translucent: the page starts at the top of the window, under the bar (list ${list.top}, bar ${bar.top})")
        // A card the list has composed ahead of the screen is not placed yet (its bounds are zero): only placed ones count.
        val firstCard = onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().filter { it.boundsInRoot.height > 0f }.minOf { it.boundsInRoot.top }
        assertTrue(firstCard >= bar.bottom - 1f, "the first card starts below the bar: card $firstCard, bar ends ${bar.bottom}")
    }

    @Test fun onHomeTheChipStripSitsUnderTheTopBarAndOverTheList() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.translucentNavBar, true)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("home.chips", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val bar = bounds("topbar"); val chips = bounds("home.chips"); val list = bounds("home.list")
        assertTrue(chips.top >= bar.bottom - 1f, "the chips start below the top bar: chips ${chips.top}, bar ends ${bar.bottom}")
        assertTrue(list.top <= bar.top + 1f, "the list runs from the top of the window, under both")
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("home.signin", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(bounds("home.signin").top >= chips.bottom - 1f, "the first thing of the list starts below the chips, not behind them")
    }

    @Test fun solidBarsKeepHomesChipsAboveTheListAsBefore() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("home.chips", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(bounds("home.list").top >= bounds("home.chips").bottom - 1f, "solid: the list starts below the chips")
    }

    @Test fun theMiniPlayerStandsJustAboveATranslucentBar() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.translucentNavBar, true)
        f.navigator.push(Route.Video(FakeData.videos[0])); f.navigator.back()
        setContent { AppUnderTest(f) }; waitForIdle()
        val m = onNodeWithTag("component.mini_player").fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(barBounds().top - 8f - m.bottom) < 2f, "mini bottom ${m.bottom}, bar top ${barBounds().top}")
    }

    @Test fun theIconAnimationRunsToACleanEndOnEveryTapAndCanBeSwitchedOff() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false).fullBar()
        setContent { AppUnderTest(f) }; waitForIdle()
        for (t in listOf("SUBSCRIPTIONS", "SEARCH", "LIBRARY", "HOME")) { onNodeWithTag("nav.tab.$t").performClick(); waitForIdle(); onNodeWithTag("nav.tab.$t").assertIsSelected() }
        // Two quick taps: the first animation is cut short by the second.
        onNodeWithTag("nav.tab.LIBRARY").performClick(); onNodeWithTag("nav.tab.SUBSCRIPTIONS").performClick(); waitForIdle()
        onNodeWithTag("nav.tab.SUBSCRIPTIONS").assertIsSelected(); onNodeWithTag("nav.tab.LIBRARY").assertIsNotSelected()
        f.settings.set(LookSettings.animateNavIcons, false); waitForIdle()
        onNodeWithTag("nav.tab.HOME").performClick(); waitForIdle()
        onNodeWithTag("nav.tab.HOME").assertIsSelected()
    }

    @Test fun theNavigationPageOffersTheTranslucentAndAnimationSwitchesAndTheSummaryNamesTheBackground() = runDesktopComposeUiTest(400, 3000) {
        val f = buildFixture(withDownloads = false).fullBar(); f.navigator.push(Route.CustomizePage("navigation"))
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("setting.look.nav.translucent.switch", useUnmergedTree = true).assertExists()
        onNodeWithTag("setting.look.nav.animateIcons.switch", useUnmergedTree = true).assertExists()
        assertEquals(0, onAllNodesWithTag("setting.look.nav.barOpacity", useUnmergedTree = true).fetchSemanticsNodes().size, "no Glass choice any more")
        f.settings.set(LookSettings.translucentNavBar, true)
        f.navigator.back(); f.navigator.push(Route.Customize); waitForIdle()
        onNodeWithTag("customize.list").performScrollToNode(hasTestTag("customize.row.navigation"))
        onNodeWithText("6 buttons · names shown · translucent", useUnmergedTree = true).assertExists()
    }

    @Test fun resettingThePageBringsBackTheFloatingBarWithExploreInSearchAndNoNames() = runDesktopComposeUiTest(400, 900) {
        val f = buildFixture(withDownloads = false).fullBar()
        f.settings.set(LookSettings.exploreInSearch, false); f.settings.set(LookSettings.phoneLayout, NavLayout(listOf(NavTab.HOME), emptyList()))
        f.navigator.push(Route.CustomizePage("navigation"))
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("customize.menu", useUnmergedTree = true).performClick(); waitForIdle()
        onNodeWithTag("customize.resetPage", useUnmergedTree = true).performClick(); waitForIdle()
        assertEquals(true, f.settings.resolve(LookSettings.exploreInSearch)); assertEquals(false, f.settings.resolve(LookSettings.showNavLabels))
        assertEquals(listOf("HOME", "SHORTS", "SUBSCRIPTIONS", "LIBRARY", "SEARCH"), tabs()); assertEquals(0, labelCount())
    }
}
