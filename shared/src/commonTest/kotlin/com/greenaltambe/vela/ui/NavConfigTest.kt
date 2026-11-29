package com.greenaltambe.vela.ui

import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.nav.NavConfig
import com.greenaltambe.vela.ui.nav.Route
import kotlin.test.*

class NavConfigTest {
    @Test fun theTabsAreFixed() {
        assertEquals(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.EXPLORE, NavTab.LIBRARY), NavTabs.default)
    }

    @Test fun settingsIsNeverATabAndHasNoSelectedTab() {
        assertFalse(NavTab.entries.any { it.name == "SETTINGS" })
        val nav = NavConfig()
        for (r in listOf(Route.Settings, Route.Accounts, Route.Health, Route.Backup, Route.Customize, Route.Diagnostics)) assertNull(nav.selected(r), "$r")
    }

    @Test fun pagesBelongToTheirTabAndDownloadsIsItsOwnTabOnlyWhenListed() {
        val nav = NavConfig()
        assertEquals(NavTab.HOME, nav.selected(Route.Home)); assertEquals(NavTab.SUBSCRIPTIONS, nav.selected(Route.Subscriptions))
        assertEquals(NavTab.LIBRARY, nav.selected(Route.History)); assertEquals(NavTab.LIBRARY, nav.selected(Route.Downloads), "without a Downloads tab it belongs to Library")
        val withDownloads = NavConfig(tabs = listOf(NavTab.HOME, NavTab.DOWNLOADS))
        assertEquals(NavTab.DOWNLOADS, withDownloads.selected(Route.Downloads)); assertNull(withDownloads.selected(Route.Subscriptions), "a page whose tab is hidden shows none")
    }

    @Test fun exploreAndTheNamesFollowTheirSwitchesAndHomeSubsAndLibraryAreAlwaysThere() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertTrue(NavTab.EXPLORE in NavConfig.of(s).tabs); assertTrue(NavConfig.of(s).showLabels)
        s.set(LookSettings.showExplore, false); s.set(LookSettings.showNavLabels, false); s.set(Settings.shortsMode, ShortsMode.HIDE)
        val n = NavConfig.of(s)
        assertEquals(listOf(NavTab.HOME, NavTab.SUBSCRIPTIONS, NavTab.LIBRARY), n.tabs, "everything that can be switched off is off")
        assertFalse(n.showLabels)
        assertNull(n.selected(Route.Explore), "Explore reached by a button while its tab is off highlights no tab")
    }

    @Test fun homeCanBeHiddenAndTheAppThenBeginsAndReturnsAtSubscriptions() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertEquals(NavTab.HOME, NavConfig.of(s).tabs.first())
        s.set(LookSettings.showHome, false)
        assertEquals(listOf(NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.EXPLORE, NavTab.LIBRARY), NavConfig.of(s).tabs)

        // A fresh start: the page underneath is replaced, and what was opened before the screen stays on top of it.
        val fresh = com.greenaltambe.vela.ui.nav.Navigator(); fresh.push(Route.History); fresh.homeHidden = true
        assertEquals(Route.History, fresh.current); assertTrue(fresh.back()); assertEquals(Route.Subscriptions, fresh.current); assertFalse(fresh.back())
        // Whatever asks for Home afterwards gets Subscriptions.
        fresh.selectTab(Route.Library); fresh.selectTab(Route.Home); assertEquals(Route.Subscriptions, fresh.current)
        fresh.selectTab(Route.Library); fresh.push(Route.Home); assertEquals(Route.Subscriptions, fresh.current)
        fresh.replace(Route.Home); assertEquals(Route.Subscriptions, fresh.current)
        fresh.touchedIncognito = true; fresh.selectTab(Route.Library); fresh.leaveIncognito(); assertEquals(Route.Subscriptions, fresh.current)
        // Opened from Home with Subscriptions on top: no page twice in a row.
        val twice = com.greenaltambe.vela.ui.nav.Navigator(); twice.push(Route.Subscriptions); twice.homeHidden = true
        assertEquals(Route.Subscriptions, twice.current); assertFalse(twice.canGoBack)
        // Shown again: the viewer stays where they are, and Home works as before.
        fresh.homeHidden = false; assertEquals(Route.Subscriptions, fresh.current)
        fresh.selectTab(Route.Home); assertEquals(Route.Home, fresh.current)
    }

    @Test fun theBarIsSolidAndTheIconsAnimateUntilTheViewerChangesIt() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertFalse(NavConfig.of(s).translucentBar); assertTrue(NavConfig.of(s).animateIcons)
        s.set(LookSettings.translucentNavBar, true); s.set(LookSettings.animateNavIcons, false)
        assertTrue(NavConfig.of(s).translucentBar); assertFalse(NavConfig.of(s).animateIcons)
    }

    @Test fun theNavigationIsFixedAndOnlyTheRailStateIsRemembered() {
        val s = SettingsResolver(InMemorySettingsStore())
        val n = NavConfig.of(s)
        assertEquals(NavTabs.default, n.tabs); assertFalse(n.railCollapsed)
        s.set(LookSettings.railCollapsed, true)
        assertTrue(NavConfig.of(s).railCollapsed)
        s.set(Settings.shortsMode, ShortsMode.HIDE)
        assertFalse(NavTab.SHORTS in NavConfig.of(s).tabs, "Shorts is a tab only while Shorts are on")
    }
}
