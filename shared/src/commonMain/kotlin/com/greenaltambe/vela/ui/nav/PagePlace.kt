package com.greenaltambe.vela.ui.nav

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Where a page's list was scrolled to when another page covered it, and what was typed in its search field. */
class PagePlace(val index: Int, val offset: Int, val search: String = "")

/** The place of the page [route] in [navigator]'s stack: it lasts as long as the page is in the stack, so Back finds the page as it was and opening it anew starts at the top. */
class PlaceKeeper(private val navigator: Navigator, private val route: Route) {
    val place: PagePlace? get() = navigator.placeOf(route)
    fun keep(place: PagePlace) = navigator.keepPlace(route, place)
}

/** Provided around each settings page; null for a page that does not keep its place this way. */
val LocalPlaceKeeper = staticCompositionLocalOf<PlaceKeeper?> { null }

/** The list state of a page that Back returns to where it was left (see [LocalPlaceKeeper]). [search]: what its search field holds, kept with it. */
@Composable
fun rememberPageListState(search: () -> String = { "" }): LazyListState {
    val keeper = LocalPlaceKeeper.current ?: return rememberLazyListState()
    val from = remember(keeper) { keeper.place }
    val state = rememberLazyListState(from?.index ?: 0, from?.offset ?: 0)
    DisposableEffect(keeper, state) {
        onDispose { keeper.keep(PagePlace(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset, search())) }
    }
    // A page that reads its rows after it opens (Watch statistics) is too short at first to stand where it was: it goes there once they are in.
    if (from != null) LaunchedEffect(keeper, state) {
        val rows = snapshotFlow { state.layoutInfo.totalItemsCount }
        if (rows.first { it > 0 } > from.index) return@LaunchedEffect
        withTimeoutOrNull(3_000) { rows.first { it > from.index } } ?: return@LaunchedEffect
        if (!state.isScrollInProgress) state.scrollToItem(from.index, from.offset)
    }
    return state
}
