package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A strip of chips (filters, topics, sort orders): the same scroller as the carousels, running through the gutters, no snapping. */
@Composable
fun ChipRow(modifier: Modifier = Modifier, bleed: Boolean = true, state: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(), content: LazyListScope.() -> Unit) {
    val gutter = Spacing.gutter
    // [bleed]: the parent is padded by the gutter (a list's content padding), so the row reaches through it; otherwise the row sits in the full width and only pads itself.
    HScrollRow(if (bleed) modifier.bleed(gutter) else modifier, Arrangement.spacedBy(Spacing.sm), PaddingValues(horizontal = gutter), state = state, content = content)
}

/** Scrolls [state]'s row just far enough that item [index] is whole in view, with the gutter beside it; nothing happens when it already is. */
suspend fun bringIntoView(state: androidx.compose.foundation.lazy.LazyListState, index: Int) {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) { state.animateScrollToItem(index); return }
    val margin = info.beforeContentPadding.toFloat()
    val start = item.offset - margin
    val end = item.offset + item.size - (info.viewportEndOffset - info.afterContentPadding)
    when {
        start < 0 -> state.animateScrollBy(start.toFloat())
        end > 0 -> state.animateScrollBy(end.toFloat())
    }
}
