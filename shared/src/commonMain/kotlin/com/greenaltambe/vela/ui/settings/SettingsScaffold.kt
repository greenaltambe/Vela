@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ListItemShapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import com.greenaltambe.vela.ui.designsystem.VelaGroupItem
import com.greenaltambe.vela.ui.designsystem.VelaGroupTitle
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.components.VelaTopBar

/**
 * The frame of every settings screen: Material's large flexible top bar whose big title collapses as the list scrolls, then one centred column
 * (at most 720 dp) with the same side margins everywhere: the compact ones, also in a pane of a wide window, so the cards line up with the title. [content] builds the lazy list; [listTag] names it for tests.
 */
@Composable
fun SettingsScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    listTag: String = "settings.list",
    state: LazyListState = rememberLazyListState(),
    /** Space between the items. The rows of a [settingsSection] have to touch, so it is none unless a screen lays out rows of its own. */
    gap: Dp = 0.dp,
    content: LazyListScope.() -> Unit,
) {
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    com.greenaltambe.vela.ui.components.OwnBarPage(
        modifier.fillMaxSize().nestedScroll(behavior.nestedScrollConnection),
        bar = { translucent -> VelaTopBar(title, onBack = onBack, actions = actions, large = true, scrollBehavior = behavior, translucent = translucent) },
    ) { place ->
        Box(place, contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 1000.dp).fillMaxSize().testTag(listTag), state = state, contentPadding = com.greenaltambe.vela.ui.nav.barPadding(PaddingValues(horizontal = VelaTheme.spacing.md, vertical = VelaTheme.spacing.sm)),
                verticalArrangement = Arrangement.spacedBy(gap), content = content,
            )
        }
    }
}

/** The shape of row [index] of [count] in a segmented stack: large corners at the ends of the stack, small ones where rows meet. */
@Composable
fun segmentedShape(index: Int, count: Int): Shape = ListItemDefaults.segmentedShapes(index, count).shape

/** For a Material `SegmentedListItem` inside a [settingsSection]: the group draws the card, so the row itself has no fill and no corners of its own. */
@Composable
fun groupedItemColors() = ListItemDefaults.segmentedColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent)

/** See [groupedItemColors]. */
fun groupedItemShapes() = ListItemShapes(RectangleShape, RectangleShape, RectangleShape, RectangleShape, RectangleShape, RectangleShape)

/** A section of a settings screen: its title, then [rows] in one card ([VelaGroupItem]). Each row stays an item of its own, so a long page is composed lazily. */
fun <T> LazyListScope.settingsSection(key: String, title: String, rows: List<T>, rowKey: (T) -> Any, row: @Composable (T) -> Unit) {
    if (title.isNotBlank()) item(key = "h-$key", contentType = "header") { VelaGroupTitle(title, Modifier.padding(top = VelaTheme.spacing.smd)) }
    itemsIndexed(rows, key = { _, r -> "$key-${rowKey(r)}" }, contentType = { _, _ -> "row" }) { i, r ->
        VelaGroupItem(i, rows.size, if (i == 0 && title.isBlank()) Modifier.padding(top = VelaTheme.spacing.sm) else Modifier) { row(r) }
    }
}
