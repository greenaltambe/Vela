package com.greenaltambe.vela.ui.nav

import com.greenaltambe.vela.core.settings.*

/** The navigation as the shell and the player sheet see it: which buttons are where in this window, and how the bars look. */
data class NavConfig(
    /** The buttons of the bottom bar, or of the side bar of a wide window, in order. */
    val bottom: List<NavTab> = NavRules.PHONE.default.bottom,
    /** The buttons of the top bar, before the account picture. */
    val top: List<NavTab> = NavRules.PHONE.default.top,
    /** The page the app opens on: the first page at the bottom. Search and the notifications are no pages to begin with. */
    val opening: NavTab = NavTab.HOME,
    /** Where everything that leads Home goes: Home, or the first of the pages with the account picture when Home has no button. */
    val home: NavTab = NavTab.HOME,
    /** The Search button opens Explore with a search field above it, so that the bars need no button of their own for it. */
    val exploreInSearch: Boolean = true,
    /** The last button of the bottom bar stands beside the floating one. */
    val lastApart: Boolean = true,
    val railCollapsed: Boolean = false,
    val hideBarOnScroll: Boolean = false,
    /** Each button's name under its icon (bottom bar and folded side bar); off = icons only. */
    val showLabels: Boolean = false,
    /** The bars are see-through with a blur of the page behind them. */
    val translucentBar: Boolean = false,
    /** The chosen button's icon fills in softly. */
    val animateIcons: Boolean = true,
    /** The bottom bar is a pill over the page (phones and narrow windows). */
    val floatingBar: Boolean = true,
    /** History, Downloads and the playlists are in the open side bar (wide windows). */
    val sideLibrary: Boolean = true,
) {
    /** The round button beside the floating bar. */
    val detached: NavTab? get() = bottom.last().takeIf { floatingBar && lastApart && bottom.size > 1 }

    /** The bottom bar without the [detached] button. */
    val barTabs: List<NavTab> get() = if (detached == null) bottom else bottom.dropLast(1)

    /** What Ctrl+1 to 9 open: the buttons as they stand, the side bar's from the top down and then the top bar's. */
    val numbered: List<NavTab> get() = bottom + top

    /** The button at the bottom that shows as selected on [route], or null (Settings and its pages have none). */
    fun selected(route: Route): NavTab? = buttonOf(route, bottom)

    /** The same for the top bar. */
    fun selectedAtTop(route: Route): NavTab? = buttonOf(route, top)

    /** A page belongs to its own button when there is one, and else to the page it is a part of: Downloads to the Library. */
    private fun buttonOf(route: Route, among: List<NavTab>): NavTab? {
        val own = when (route) {
            Route.Downloads -> NavTab.DOWNLOADS
            Route.Notifications -> NavTab.NOTIFICATIONS
            is Route.Search -> NavTab.SEARCH
            else -> null
        }
        if (own != null && own in among) return own
        val tab = when (route.topLevel()) {
            Route.Home -> NavTab.HOME
            Route.Shorts -> NavTab.SHORTS
            Route.Explore -> if (exploreInSearch) NavTab.SEARCH else NavTab.EXPLORE
            Route.Subscriptions -> NavTab.SUBSCRIPTIONS
            Route.Library -> NavTab.LIBRARY
            else -> return null
        }
        return tab.takeIf { it in among }
    }

    /** The place of [route]'s button from start to end; -1 for a page without one. A change of page moves that way. */
    fun place(route: Route): Int = bottom.indexOf(selected(route))

    companion object {
        /**
         * For a [computer] or a touch device, in a [compact] window or a wide one. A computer's narrow window has the bottom bar of a phone, made of the first
         * buttons of its side bar, and Search.
         */
        fun of(s: SettingsResolver, computer: Boolean, compact: Boolean): NavConfig {
            val layout = s.resolve(NavRules.of(computer).setting).without(s.hiddenButtons())
            val narrow = computer && compact
            return NavConfig(
                bottom = if (narrow) (layout.bottom - NavTab.EXPLORE).take(NavRules.PHONE.bottomMax - 1) + NavTab.SEARCH else layout.bottom,
                top = if (narrow) layout.top - NavTab.EXPLORE else layout.top,
                opening = layout.bottom.first { it != NavTab.SEARCH && it != NavTab.NOTIFICATIONS },
                home = if (NavTab.HOME in layout.shown) NavTab.HOME else layout.bottom.first { it in NavRules.CORE },
                exploreInSearch = if (computer) narrow && NavTab.EXPLORE in layout.shown else NavTab.SEARCH in layout.shown && s.resolve(LookSettings.exploreInSearch),
                lastApart = s.resolve(LookSettings.lastApart),
                railCollapsed = s.resolve(LookSettings.railCollapsed),
                hideBarOnScroll = s.resolve(LookSettings.hideBarOnScroll),
                showLabels = s.resolve(LookSettings.showNavLabels),
                translucentBar = s.resolve(LookSettings.translucentNavBar),
                animateIcons = s.resolve(LookSettings.animateNavIcons),
                floatingBar = s.resolve(LookSettings.bottomBar) == BottomBarStyle.FLOATING,
                sideLibrary = s.resolve(LookSettings.sideLibrary),
            )
        }
    }
}

/** The page of a button; Search has the typing view. */
fun NavTab.route(): Route = when (this) {
    NavTab.HOME -> Route.Home
    NavTab.SHORTS -> Route.Shorts
    NavTab.EXPLORE -> Route.Explore
    NavTab.SUBSCRIPTIONS -> Route.Subscriptions
    NavTab.LIBRARY -> Route.Library
    NavTab.DOWNLOADS -> Route.Downloads
    NavTab.NOTIFICATIONS -> Route.Notifications
    NavTab.SEARCH -> Route.Search()
}

/** Where the app opens, and what stands for Home, follow the layout. */
fun Navigator.follow(nav: NavConfig) {
    openOn(nav.opening.route())
    homeStandIn = nav.home.takeIf { it != NavTab.HOME }?.route()
}

/**
 * A press of [tab]. At the bottom it changes the page. The notifications, the downloads and Search are pages of their own above the one that is open when
 * their button is at the top, so they have a Back arrow there. Explore is where looking for something starts, so choosing it again goes on to typing;
 * [covered] says a video lies over the page, which a press only takes away.
 */
fun Navigator.openTab(tab: NavTab, nav: NavConfig, covered: Boolean = false) {
    val explore = tab == NavTab.EXPLORE || (tab == NavTab.SEARCH && nav.exploreInSearch)
    val above = tab !in nav.bottom && (tab == NavTab.SEARCH || tab == NavTab.NOTIFICATIONS || tab == NavTab.DOWNLOADS)
    when {
        explore && current == Route.Explore && !covered -> push(Route.Search())
        explore -> if (above) push(Route.Explore) else selectTab(Route.Explore)
        tab == NavTab.SEARCH || above -> push(tab.route())
        else -> selectTab(tab.route())
    }
}
