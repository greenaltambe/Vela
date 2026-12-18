package com.greenaltambe.vela.ui.nav

import com.greenaltambe.vela.core.settings.*

/** The navigation as the shell and the player sheet see it: the fixed tabs (Shorts only while Shorts are on) and whether the wide rail is collapsed. */
data class NavConfig(
    val tabs: List<NavTab> = NavTabs.default,
    val railCollapsed: Boolean = false,
    val hideBarOnScroll: Boolean = false,
    /** Each tab's name under its icon (bottom bar and folded side bar); off = icons only. */
    val showLabels: Boolean = true,
    /** The bottom bar is see-through with a blur of the page behind it (phones and narrow windows). */
    val translucentBar: Boolean = false,
    /** The tapped tab's icon pops and settles. */
    val animateIcons: Boolean = true,
    /** The bottom bar is a pill over the page (phones and narrow windows). */
    val floatingBar: Boolean = false,
    /** What the round button beside the floating bar opens; null with the full-width bar or when the viewer wants none. */
    val detached: NavTab? = null,
    /** History, Downloads and the playlists are in the open side bar (wide windows). */
    val sideLibrary: Boolean = true,
) {
    /** The tab that shows as selected on [route], or null (Settings and its pages have none). Downloads is its own tab only when the list has it. */
    fun selected(route: Route): NavTab? {
        if (route == Route.Downloads && NavTab.DOWNLOADS in tabs) return NavTab.DOWNLOADS
        if (route is Route.Search && NavTab.SEARCH in tabs) return NavTab.SEARCH
        val tab = when (route.topLevel()) {
            Route.Home -> NavTab.HOME
            Route.Shorts -> NavTab.SHORTS
            Route.Explore -> NavTab.EXPLORE
            Route.Subscriptions -> NavTab.SUBSCRIPTIONS
            Route.Library -> NavTab.LIBRARY
            else -> return null
        }
        return tab.takeIf { it in tabs }
    }

    /** The same for the bottom bar, whose detached button may be the one that is selected. */
    fun selectedInBottomBar(route: Route): NavTab? = when {
        detached == NavTab.DOWNLOADS && route == Route.Downloads -> detached
        detached == NavTab.SEARCH && route is Route.Search -> detached
        else -> selected(route)
    }

    companion object {
        fun of(s: SettingsResolver) = NavConfig(
            tabs = NavTabs.default.filter {
                (it != NavTab.HOME || s.resolve(LookSettings.showHome)) && (it != NavTab.SHORTS || s.shortsEnabled()) && (it != NavTab.EXPLORE || s.resolve(LookSettings.showExplore))
            },
            railCollapsed = s.resolve(LookSettings.railCollapsed),
            hideBarOnScroll = s.resolve(LookSettings.hideBarOnScroll),
            showLabels = s.resolve(LookSettings.showNavLabels),
            translucentBar = s.resolve(LookSettings.translucentNavBar),
            animateIcons = s.resolve(LookSettings.animateNavIcons),
            floatingBar = s.resolve(LookSettings.bottomBar) == BottomBarStyle.FLOATING,
            detached = s.resolve(LookSettings.detachedButton).tab.takeIf { s.resolve(LookSettings.bottomBar) == BottomBarStyle.FLOATING },
            sideLibrary = s.resolve(LookSettings.sideLibrary),
        )
    }
}

/** Where a tab goes; Search has no page of its own as a tab, it opens the search view. */
fun NavTab.route(): Route = when (this) {
    NavTab.HOME -> Route.Home
    NavTab.SHORTS -> Route.Shorts
    NavTab.EXPLORE -> Route.Explore
    NavTab.SUBSCRIPTIONS -> Route.Subscriptions
    NavTab.LIBRARY -> Route.Library
    NavTab.DOWNLOADS -> Route.Downloads
    NavTab.SEARCH -> Route.Search()
}

fun Navigator.openTab(tab: NavTab) { if (tab == NavTab.SEARCH) push(Route.Search()) else selectTab(tab.route()) }
