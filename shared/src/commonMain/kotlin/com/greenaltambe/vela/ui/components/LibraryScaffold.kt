@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.ui.theme.pageGround
import com.greenaltambe.vela.ui.screens.inWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.designsystem.VideoColumns
import com.greenaltambe.vela.ui.designsystem.videoColumns
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlinx.coroutines.launch
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing

/** One entry of a page's overflow menu. */
class PageAction(val label: String, val tag: String, val onClick: () -> Unit)

/**
 * The frame of a library list (History, Downloads, a playlist): the top bar every page has with a back arrow, the title, an
 * optional subtitle (left out when very large text leaves the bar no room for it) and an overflow menu; when rows are selected the bar becomes a "N selected" bar with [selectionActions] and Back clears the
 * selection. The list is centred and capped in width, so it looks the same on a phone and on a wide desktop window. A list of [videos] with large pictures
 * (Customize) takes the whole width there, and [content] gets the columns to lay them out in with [mediaItems]; everywhere else it gets null.
 */
@Composable
fun LibraryScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** Null for a page the navigation opened, which has nothing to go back to. */
    onBack: (() -> Unit)?,
    menu: List<PageAction> = emptyList(),
    barActions: @Composable RowScope.() -> Unit = {},
    selectionCount: Int = 0,
    onClearSelection: () -> Unit = {},
    selectionActions: @Composable RowScope.() -> Unit = {},
    /** What selecting does, as a bar of named actions at the foot of the page, where the thumb is. [selectionActions] then keeps only Select all. */
    selectionBar: List<com.greenaltambe.vela.ui.designsystem.SelectionAction> = emptyList(),
    listTag: String,
    state: LazyListState = rememberLazyListState(),
    /** A column of its own to the left of the list (a playlist's header on a wide window). */
    side: (@Composable () -> Unit)? = null,
    /** A column of its own to the right of the list (shortcuts, on a wide window); the list is then capped narrower so a row is never a long line. */
    endSide: (@Composable () -> Unit)? = null,
    /** For a list with [listHeading]s: which heading the row with this key belongs under. Shown below a translucent bar once that heading has scrolled away. */
    headingOf: ((Any) -> String?)? = null,
    videos: Boolean = false,
    content: LazyListScope.(columns: VideoColumns?) -> Unit,
) {
    PlatformBackHandler(enabled = selectionCount > 0, onBack = onClearSelection)
    // The selection bar takes the bottom bar's place while rows are chosen.
    val cover = com.greenaltambe.vela.ui.nav.LocalBarCover.current
    val barShown = selectionCount > 0 && selectionBar.isNotEmpty()
    val barRoom = com.greenaltambe.vela.ui.theme.VelaTheme.styles.bottomBar.let { it.namedPillHeight + it.margin * 2 }
    androidx.compose.runtime.DisposableEffect(cover) { onDispose { cover.covered = false; cover.room = 0.dp } }
    androidx.compose.runtime.SideEffect { cover.covered = barShown; cover.room = if (barShown) barRoom else 0.dp }
    val bar: @Composable (Boolean) -> Unit = { translucent ->
        // One bar for both states, so choosing a row does not change the bar's height and nothing under it jumps: the title, the back button and the
        // actions cross-fade between "History" and "2 selected".
        val selecting = selectionCount > 0
        val clear = androidx.compose.ui.graphics.Color.Transparent
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = clear, scrolledContainerColor = clear),
            title = {
                androidx.compose.animation.AnimatedContent(selecting, transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() }, label = "barTitle") { sel ->
                    Text(if (sel) "$selectionCount selected" else title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag(if (sel) "library.selectionTitle" else "library.title"))
                }
            },
            // The subtitle line stays while selecting (a hint in its place), so the bar keeps its height and the list does not move.
            subtitle = {
                val sub = if (selecting) "Tap videos to select more" else subtitle
                if (sub != null && LocalDensity.current.fontScale <= 1.3f) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            modifier = (if (translucent) Modifier else Modifier.pageGround()).testTag(if (selecting) "library.selectionBar" else "topbar"),
            navigationIcon = {
                androidx.compose.animation.AnimatedContent(selecting, transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() }, label = "barNav") { sel ->
                    if (sel) IconButton(onClick = onClearSelection, modifier = Modifier.testTag("library.selection.close")) { Icon(AppIcons.close, "Clear selection") }
                    else if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.testTag("nav.back")) { Icon(AppIcons.back, "Back") }
                }
            },
            actions = {
                androidx.compose.animation.AnimatedContent(selecting, transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() }, label = "barActions") { sel ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (sel) selectionActions() else {
                            barActions()
                            if (menu.isNotEmpty()) PageMenuButton(menu, title, "library.menu")
                        }
                    }
                }
            },
            expandedHeight = com.greenaltambe.vela.ui.theme.VelaTheme.styles.topBar.height,
        )
    }
    OwnBarPage(modifier.fillMaxSize(), bar = { bar(it) }) { place ->
        val rows: @Composable (Modifier, VideoColumns?) -> Unit = { listModifier, columns ->
            LazyColumn(
                listModifier.testTag(listTag), state = state,
                contentPadding = com.greenaltambe.vela.ui.nav.barPadding(androidx.compose.foundation.layout.PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.sm, bottom = 96.dp)),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs), content = { content(columns) },
            )
        }
        val grid = videos && VelaTheme.styles.video.large && LocalWindowSize.current != WindowSizeClass.COMPACT
        val widest = if (grid) Dp.Unspecified else ROWS_MAX
        val gutter = Spacing.gutter
        val list: @Composable (Modifier) -> Unit = { listModifier ->
            if (grid) BoxWithConstraints(listModifier) { rows(Modifier.fillMaxSize(), videoColumns(maxWidth - gutter * 2)) } else rows(listModifier, null)
        }
        Box(place, contentAlignment = Alignment.TopCenter) {
            if (endSide != null) Row(Modifier.widthIn(max = 1180.dp).fillMaxSize()) {
                list(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(ENDSIDE_WIDTH).fillMaxHeight().verticalScroll(rememberScrollState()).padding(end = Spacing.gutter, top = Spacing.sm + com.greenaltambe.vela.ui.nav.LocalTopBarInset.current)) { endSide() }
            }
            else if (side == null) list(Modifier.widthIn(max = widest).fillMaxSize())
            else Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.width(PLAYLIST_HEADER_WIDTH).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = Spacing.gutter, top = Spacing.sm + com.greenaltambe.vela.ui.nav.LocalTopBarInset.current, bottom = 96.dp + com.greenaltambe.vela.ui.nav.LocalBarInset.current).testTag("playlist.side"),
                ) { side() }
                list(Modifier.weight(1f).fillMaxHeight())
            }
            if (headingOf != null && com.greenaltambe.vela.ui.nav.LocalTranslucentBars.current) FloatingHeading(state, headingOf, widest)
            if (barShown) com.greenaltambe.vela.ui.designsystem.VelaSelectionBar(selectionBar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** How wide a list of rows may be. */
private val ROWS_MAX = 1040.dp
private val ENDSIDE_WIDTH = 300.dp

/** The heading of the rows now passing under the bar, floating just below it; hidden while a heading of the list itself is there. */
@Composable
private fun BoxScope.FloatingHeading(state: LazyListState, headingOf: (Any) -> String?, widest: Dp) {
    val top = com.greenaltambe.vela.ui.nav.LocalTopBarInset.current
    val density = LocalDensity.current
    val topPx = with(density) { top.roundToPx() }
    val heightPx = with(density) { 40.dp.roundToPx() }
    val of by rememberUpdatedState(headingOf)
    val heading by remember(state, topPx, heightPx) {
        derivedStateOf {
            val info = state.layoutInfo
            // Where a row is on the screen: its offset counts from below the list's top padding.
            val rows = info.visibleItemsInfo.map { it to it.offset + info.beforeContentPadding }
            if (rows.any { (row, y) -> row.contentType == HEADING && y + row.size / 2 >= topPx && y < topPx + heightPx }) null
            else rows.firstOrNull { (row, y) -> y + row.size > topPx + heightPx / 2 }?.let { (row, _) -> of(row.key) }
        }
    }
    heading?.let { com.greenaltambe.vela.ui.screens.DayLabel(it, Modifier.align(Alignment.TopCenter).widthIn(max = widest).padding(top = top).padding(horizontal = Spacing.gutter).testTag("list.heading"), floating = true) }
}

/**
 * Removing rows with a way back: the rows are hidden at once and an Undo toast shows; the real delete runs after the toast is gone, unless Undo
 * was pressed. Replaces swipe-to-delete and instant deletes.
 */
class DeferredRemoval<K>(private val scope: kotlinx.coroutines.CoroutineScope, private val toasts: com.greenaltambe.vela.ui.look.UndoToasts) {
    val hidden = androidx.compose.runtime.mutableStateListOf<K>()

    fun remove(keys: List<K>, message: String, commit: () -> Unit) {
        hidden.addAll(keys)
        toasts.show(message) { hidden.removeAll(keys.toSet()) }
        scope.launch {
            kotlinx.coroutines.delay(5_600)
            if (keys.all { it in hidden }) commit()
            hidden.removeAll(keys.toSet())
        }
    }
}

/** The overflow button of a page's top bar. Its [menu] opens as the app's action menu: a card at the button with a mouse, a sheet with a thumb. [tag] names the button. */
@Composable
fun PageMenuButton(menu: List<PageAction>, title: String?, tag: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    var place by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    Box(modifier.onGloballyPositioned { place = it }) {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag(tag)) { Icon(AppIcons.more, "More options") }
        if (open) com.greenaltambe.vela.ui.designsystem.VelaItemMenu(
            { open = false }, emptyList(), listOf(menu.map { a -> com.greenaltambe.vela.ui.designsystem.VelaAction(a.label, tag = a.tag) { a.onClick() } }),
            Modifier.testTag("$tag.sheet"), place?.inWindow(), title,
        ) { Text(title ?: "Options", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}
