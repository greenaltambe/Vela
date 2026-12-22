package com.greenaltambe.vela.ui.nav

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The room at the bottom of a page that is covered by the mini player's card and by a see-through or floating bottom bar. The shell lets the page run
 * underneath them; a scrolling list adds this to its bottom padding so its last item can be scrolled clear. Zero when nothing lies over the page (it ends
 * above a solid bar) and on pages the shell pads itself.
 */
val LocalBarInset = compositionLocalOf<Dp> { 0.dp }

/** Lets a page send the bottom bar away while something of its own has that room, such as the comments under a Short. */
@androidx.compose.runtime.Stable
class BarCover {
    var covered by androidx.compose.runtime.mutableStateOf(false)

    /** What the page itself has at its foot in the bar's place: messages stay above it. */
    var room by androidx.compose.runtime.mutableStateOf(0.dp)
}

val LocalBarCover = compositionLocalOf { BarCover() }

/** Whether the viewer asked for translucent bars (provided by the shell): what a page with a header of its own goes by. */
val LocalTranslucentBars = compositionLocalOf { false }

/**
 * The same at the top: the room a see-through top bar (and, on Home, the chip row under it) covers at the top of a page. Zero when the top bar is solid.
 */
val LocalTopBarInset = compositionLocalOf<Dp> { 0.dp }

/**
 * A place in the shell's see-through top area for what a page wants to hang right under the top bar (Home's chip strip), so both are blurred as one surface.
 * [active] says the area is see-through (the page then publishes its strip into [content] instead of drawing it itself); while [held] is true (the strip is slid away
 * on scroll) the room the page keeps for it is not re-measured, so lists do not jump.
 */
@androidx.compose.runtime.Stable
class TopExtras(val active: Boolean) {
    var content by androidx.compose.runtime.mutableStateOf<(@androidx.compose.runtime.Composable () -> Unit)?>(null)
    var held by androidx.compose.runtime.mutableStateOf(false)
}

val LocalTopExtras = compositionLocalOf<TopExtras?> { null }

/** A list's [base] padding with the room the see-through bars cover added at its start and end, so the first and the last row can be scrolled clear of them. */
@Composable
fun barPadding(base: PaddingValues): PaddingValues {
    val top = LocalTopBarInset.current
    val bottom = LocalBarInset.current
    if (top == 0.dp && bottom == 0.dp) return base
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = base.calculateStartPadding(direction), end = base.calculateEndPadding(direction),
        top = base.calculateTopPadding() + top, bottom = base.calculateBottomPadding() + bottom,
    )
}

/**
 * The pages whose lists add these insets themselves, so they can show through the bars. The others are padded by the shell and simply end at the bars' edges:
 * the passing page that looks a channel up (and a video, which is never the page). A new page has to be put on one side or the other.
 */
fun Route.drawsUnderBar(): Boolean = when (this) {
    is Route.Video, is Route.ChannelLink -> false
    // Shorts run their picture under the bar where a screen is too short for both, and keep the words above it.
    Route.Shorts, is Route.ShortsPlayer -> true
    Route.Home, Route.Explore, Route.Subscriptions, Route.Library, Route.History, Route.Downloads, Route.Notifications, Route.ManageSubscriptions,
    Route.Settings, Route.Customize, Route.Accounts, Route.AccountActivity, Route.Health, Route.Backup, Route.Sync, Route.DownloadRules, Route.Blocklist, Route.WatchStats, Route.Diagnostics,
    is Route.Search, is Route.Channel, is Route.ChannelPlaylist, is Route.Playlist, is Route.HomeShelf, is Route.SettingsPage, is Route.CustomizePage,
    -> true
}

/** Whether the shell draws the top bar of this page. The other pages have a bar of their own: a search field, a collapsing title, or none. A new page has to be put on one side or the other. */
fun Route.usesShellBar(): Boolean = when (this) {
    Route.Home, Route.Explore, Route.Subscriptions, Route.Library, Route.Diagnostics, is Route.ChannelPlaylist, is Route.ChannelLink, is Route.HomeShelf -> true
    is Route.Video, Route.Shorts, is Route.ShortsPlayer, is Route.Search, is Route.Channel, is Route.Playlist,
    Route.History, Route.Downloads, Route.DownloadRules, Route.Notifications, Route.ManageSubscriptions,
    Route.Settings, Route.Customize, is Route.CustomizePage, is Route.SettingsPage, Route.Accounts, Route.AccountActivity, Route.Health, Route.Backup, Route.Sync, Route.Blocklist, Route.WatchStats,
    -> false
}
