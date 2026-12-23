package com.greenaltambe.vela.ui

import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.nav.NavConfig
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.nav.follow
import kotlin.test.*

class NavConfigTest {
    private fun SettingsResolver.phone(compact: Boolean = true) = NavConfig.of(this, computer = false, compact = compact)
    private fun SettingsResolver.computer(compact: Boolean = false) = NavConfig.of(this, computer = true, compact = compact)
    private fun fresh() = SettingsResolver(InMemorySettingsStore())

    @Test fun settingsIsNeverATabAndHasNoSelectedTab() {
        assertFalse(NavTab.entries.any { it.name == "SETTINGS" })
        val nav = NavConfig()
        for (r in listOf(Route.Settings, Route.Accounts, Route.Health, Route.Backup, Route.Customize, Route.Diagnostics)) assertNull(nav.selected(r), "$r")
    }

    @Test fun pagesBelongToTheirTabAndDownloadsIsItsOwnTabOnlyWhenListed() {
        val nav = NavConfig()
        assertEquals(NavTab.HOME, nav.selected(Route.Home)); assertEquals(NavTab.SUBSCRIPTIONS, nav.selected(Route.Subscriptions))
        assertEquals(NavTab.LIBRARY, nav.selected(Route.History)); assertEquals(NavTab.LIBRARY, nav.selected(Route.Downloads), "without a Downloads tab it belongs to Library")
        val withDownloads = NavConfig(bottom = listOf(NavTab.HOME, NavTab.DOWNLOADS))
        assertEquals(NavTab.DOWNLOADS, withDownloads.selected(Route.Downloads)); assertNull(withDownloads.selected(Route.Subscriptions), "a page whose tab is hidden shows none")
    }

    @Test fun aPhoneBeginsWithTheFloatingBarAndSearchApartWhichHoldsExplore() {
        val s = fresh(); val n = s.phone()
        assertEquals(n, NavConfig(), "the same without any settings"); assertEquals(NavTab.SEARCH, n.detached); assertFalse(n.showLabels)
        assertEquals(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.LIBRARY), n.barTabs); assertEquals(listOf(NavTab.NOTIFICATIONS), n.top)
        assertEquals(NavTab.SEARCH, n.selected(Route.Explore)); assertEquals(NavTab.SEARCH, n.selected(Route.Search())); assertTrue(n.place(Route.Explore) > n.place(Route.Library))
        assertEquals(n, s.phone(compact = false), "a tablet and a phone on its side have the same buttons")
        s.set(LookSettings.bottomBar, BottomBarStyle.FULL); assertNull(s.phone().detached, "only the floating bar sets a button apart"); assertEquals(5, s.phone().barTabs.size)
        s.set(LookSettings.exploreInSearch, false); assertNull(s.phone().selected(Route.Explore), "Explore reached another way belongs to no button")
        s.set(LookSettings.phoneLayout, NavRules.PHONE.default.without(listOf(NavTab.SEARCH))); s.set(LookSettings.exploreInSearch, true); assertFalse(s.phone().exploreInSearch, "there is no Search to hold it")
    }

    @Test fun aComputerHasASideBarAndInANarrowWindowThePhonesBar() {
        val s = fresh()
        assertEquals(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.EXPLORE, NavTab.LIBRARY), s.computer().bottom); assertEquals(NavTab.EXPLORE, s.computer().selected(Route.Explore))
        assertEquals(NavRules.PHONE.default.bottom, s.computer(compact = true).bottom); assertEquals(NavTab.SEARCH, s.computer(compact = true).selected(Route.Explore))
        assertEquals(s.computer().bottom + NavTab.NOTIFICATIONS, s.computer().numbered)
        s.set(LookSettings.phoneLayout, NavLayout(listOf(NavTab.LIBRARY), emptyList())); assertEquals(5, s.computer().bottom.size, "the phones' layout is not the computers'")
    }

    @Test fun shortsOffInTheAppKeepTheirPlaceForLater() {
        val s = fresh(); s.set(Settings.shortsMode, ShortsMode.HIDE)
        assertFalse(NavTab.SHORTS in s.phone().numbered); assertEquals(ShortsShown.OFF, s.shortsShown(NavRules.PHONE))
        s.set(Settings.shortsMode, ShortsMode.SHOW); assertEquals(1, s.phone().bottom.indexOf(NavTab.SHORTS))
        assertNull(s.setShortsShown(NavRules.PHONE, ShortsShown.NO_BUTTON, "bottom bar")); assertEquals(ShortsMode.SHOW, s.resolve(Settings.shortsMode)); assertFalse(NavTab.SHORTS in s.phone().numbered)
        assertNull(s.setShortsShown(NavRules.PHONE, ShortsShown.OFF, "bottom bar")); assertNull(s.setShortsShown(NavRules.PHONE, ShortsShown.ON, "bottom bar"))
        assertEquals(NavRules.PHONE.default, s.resolve(LookSettings.phoneLayout), "back after Home")
        s.set(LookSettings.phoneLayout, NavLayout(listOf(NavTab.HOME, NavTab.SUBSCRIPTIONS, NavTab.LIBRARY, NavTab.DOWNLOADS, NavTab.SEARCH), listOf(NavTab.NOTIFICATIONS)))
        assertNull(s.setShortsShown(NavRules.PHONE, ShortsShown.ON, "bottom bar")); assertEquals(NavPlace.TOP, s.resolve(LookSettings.phoneLayout).placeOf(NavTab.SHORTS), "the only room left")
    }

    @Test fun theBarsHaveLimitsAndOnePageStays() {
        val r = NavRules.PHONE; val d = r.default
        assertEquals("The bottom bar is full. Move one of its five buttons first.", r.place(d, NavTab.DOWNLOADS, NavPlace.BOTTOM).refusal)
        assertNotNull(r.place(d, NavTab.DOWNLOADS, NavPlace.BOTTOM, hidden = setOf(NavTab.SHORTS)).layout, "a button that is not shown gives its room up")
        val two = r.place(d, NavTab.DOWNLOADS, NavPlace.TOP).layout!!; assertEquals("The top bar is full. Move one of its two buttons first.", r.place(two, NavTab.SEARCH, NavPlace.TOP).refusal)
        val one = NavLayout(listOf(NavTab.SHORTS, NavTab.LIBRARY), emptyList())
        for (to in listOf(NavPlace.TOP, NavPlace.OFF)) assertEquals("Library has to stay: Home, Subscriptions or Library must be in the bottom bar.", r.place(one, NavTab.LIBRARY, to).refusal)
        assertEquals(listOf(NavTab.SHORTS, NavTab.HOME, NavTab.LIBRARY), r.place(one, NavTab.HOME, NavPlace.BOTTOM, beforeLast = true).layout!!.bottom)
        assertEquals(listOf(NavTab.SUBSCRIPTIONS, NavTab.HOME, NavTab.SHORTS), r.move(NavLayout(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS), emptyList()), NavTab.SUBSCRIPTIONS, later = false, hidden = setOf(NavTab.SHORTS)).bottom)
        assertEquals(d, r.move(d, NavTab.HOME, later = false)); assertNotNull(NavRules.DESKTOP.place(NavRules.DESKTOP.default, NavTab.DOWNLOADS, NavPlace.BOTTOM).layout, "a side bar has room")
    }

    @Test fun aStoredLayoutIsReadCarefully() {
        val c = NavRules.PHONE.codec
        assertEquals(NavRules.PHONE.default, c.decode(c.encode(NavRules.PHONE.default)))
        assertEquals(NavLayout(listOf(NavTab.HOME, NavTab.LIBRARY), listOf(NavTab.SEARCH)), c.decode("HOME,NEW,HOME,LIBRARY,EXPLORE|SEARCH,HOME"), "unknown, twice, and not for a phone")
        for (bad in listOf("", "HOME", "SHORTS,SEARCH|HOME", "a|b|c")) assertNull(c.decode(bad), bad)
    }

    @Test fun theAppOpensOnTheFirstPageAndWithoutHomeReturnsToTheFirstPageWithTheAccount() {
        val s = fresh(); assertEquals(NavTab.HOME, s.phone().opening)
        s.set(LookSettings.phoneLayout, NavLayout(listOf(NavTab.SEARCH, NavTab.NOTIFICATIONS, NavTab.SHORTS, NavTab.LIBRARY), emptyList()))
        assertEquals(NavTab.SHORTS, s.phone().opening); assertEquals(NavTab.LIBRARY, s.phone().home)
        val nav = com.greenaltambe.vela.ui.nav.Navigator(); nav.follow(s.phone()); assertEquals(Route.Shorts, nav.current); assertFalse(nav.canGoBack)
        s.set(LookSettings.phoneLayout, NavRules.PHONE.default); nav.follow(s.phone()); assertEquals(Route.Shorts, nav.current, "a change moves nobody")
        nav.selectTab(Route.Home); assertEquals(Route.Home, nav.current)
    }

    @Test fun withoutHomeWhateverAsksForItGetsItsStandIn() {
        // A fresh start: the page underneath is replaced, and what was opened before the screen stays on top of it.
        val fresh = com.greenaltambe.vela.ui.nav.Navigator(); fresh.push(Route.History); fresh.homeStandIn = Route.Subscriptions
        assertEquals(Route.History, fresh.current); assertTrue(fresh.back()); assertEquals(Route.Subscriptions, fresh.current); assertFalse(fresh.back())
        // Whatever asks for Home afterwards gets Subscriptions.
        fresh.selectTab(Route.Library); fresh.selectTab(Route.Home); assertEquals(Route.Subscriptions, fresh.current)
        fresh.selectTab(Route.Library); fresh.push(Route.Home); assertEquals(Route.Subscriptions, fresh.current)
        fresh.replace(Route.Home); assertEquals(Route.Subscriptions, fresh.current)
        fresh.openOn(Route.Subscriptions); fresh.touchedIncognito = true; fresh.selectTab(Route.Library); fresh.leaveIncognito(); assertEquals(Route.Subscriptions, fresh.current)
        // Opened from Home with Subscriptions on top: no page twice in a row.
        val twice = com.greenaltambe.vela.ui.nav.Navigator(); twice.push(Route.Subscriptions); twice.homeStandIn = Route.Subscriptions
        assertEquals(Route.Subscriptions, twice.current); assertFalse(twice.canGoBack)
        // Shown again: the viewer stays where they are, and Home works as before.
        fresh.homeStandIn = null; assertEquals(Route.Subscriptions, fresh.current)
        fresh.selectTab(Route.Home); assertEquals(Route.Home, fresh.current)
    }

    @Test fun theBarIsSolidAndTheIconsAnimateUntilTheViewerChangesIt() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertFalse(s.phone().translucentBar); assertTrue(s.phone().animateIcons)
        s.set(LookSettings.translucentNavBar, true); s.set(LookSettings.animateNavIcons, false)
        assertTrue(s.phone().translucentBar); assertFalse(s.phone().animateIcons)
    }

    @Test fun theFoldedSideBarIsRemembered() {
        val s = fresh(); assertFalse(s.phone().railCollapsed)
        s.set(LookSettings.railCollapsed, true); assertTrue(s.phone().railCollapsed)
    }
}
