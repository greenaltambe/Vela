package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.components.onHold
import com.greenaltambe.vela.ui.theme.TileStyle
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * The few things done most with what a page or a menu is about, as tiles with a word under each icon, all in reach without scrolling sideways. Where the words do not
 * fit in one line (large text, a narrow phone) the tiles take two, the first one the longer. [before] is for a menu, which closes first.
 */
@Composable
fun VelaActionTiles(actions: List<VelaAction>, modifier: Modifier = Modifier, style: TileStyle = VelaTheme.styles.tile, before: () -> Unit = {}) {
    val word = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val needed = remember(actions.map { it.short ?: it.label }, word, density) {
        with(density) { actions.map { a -> (a.short ?: a.label).split(' ').maxOf { measurer.measure(it, word, density = density).size.width }.toDp() + 1.dp } }
    }
    BoxWithConstraints(modifier) {
        val widths = tileWidths(needed.map { it + style.side * 2 }, maxWidth - style.gap * (actions.size - 1), style.even)
        val perLine = if (widths != null) actions.size else (actions.size + 1) / 2
        Column(verticalArrangement = Arrangement.spacedBy(style.gap)) {
            actions.chunked(perLine).forEach { line ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(style.gap)) {
                    line.forEachIndexed { i, a -> Tile(a, style, Modifier.weight(widths?.get(i)?.value ?: 1f), before) }
                }
            }
        }
    }
}

/** The width of each tile in one line of [room], or null when the words need more than that: all the same, but a long word gets what it needs from the others. */
internal fun tileWidths(needed: List<Dp>, room: Dp, even: Boolean): List<Dp>? {
    val same = room / needed.size
    if (needed.all { it <= same }) return List(needed.size) { same }
    if (even) return null
    val long = needed.filter { it > same }
    val rest = (room - long.fold(0.dp) { a, b -> a + b }) / (needed.size - long.size).coerceAtLeast(1)
    return if (long.size == needed.size || needed.any { it <= same && it > rest }) null else needed.map { if (it > same) it else rest }
}

/**
 * Short choices of one kind, such as speeds, as tiles of one size with the chosen one filled: at most [columns] in a line, and fewer where the words need it. Choosing
 * leaves the menu open, so the next one can be tried.
 */
@Composable
fun VelaChoiceTiles(options: List<VelaAction>, columns: Int, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.sheet
    val c = MaterialTheme.colorScheme
    val word = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(options.map { it.label }, word, density) { with(density) { options.maxOf { measurer.measure(it.label, word, density = density).size.width }.toDp() } + CHOICE_ROOM }
    BoxWithConstraints(modifier) {
        val perLine = (columns downTo 1).firstOrNull { (maxWidth - s.gap * (it - 1)) / it >= widest } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(s.gap)) {
            options.chunked(perLine).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(s.gap)) {
                    line.forEach { a ->
                        Box(
                            a.tagged().weight(1f).clip(s.groupShape).background(if (a.selected) c.primary else VelaTheme.surfaces.sheetGroup)
                                .selectable(a.selected, enabled = a.enabled, role = Role.RadioButton, onClick = a.onClick).heightIn(min = s.rowHeight),
                            contentAlignment = Alignment.Center,
                        ) { Text(a.label, style = word, color = if (a.selected) c.onPrimary else c.onSurface, maxLines = 1) }
                    }
                    repeat(perLine - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val CHOICE_ROOM = 8.dp

@Composable
private fun Tile(a: VelaAction, s: TileStyle, modifier: Modifier, before: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val ink = if (a.selected) c.onPrimary else c.onSurface
    Column(
        a.tagged().then(modifier).fillMaxHeight().clip(s.shape).background(if (a.selected) c.primary else VelaTheme.surfaces.sheetGroup).described(a)
            .held(a, before).clickable(enabled = a.enabled, role = Role.Button) { before(); a.onClick() }.heightIn(min = s.height).padding(horizontal = 2.dp, vertical = VelaTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xs, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ActionIcon(a, s.icon, ink)
        Text(a.short ?: a.label, style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center)
    }
}

/** The action's icon, or a ring while it is at work. The word beside it says what it is. */
@Composable
private fun ActionIcon(a: VelaAction, size: Dp, ink: Color, label: String? = null) {
    val p = a.progress
    when {
        p == null -> a.icon?.let { Icon(it, label, Modifier.size(size), tint = ink) }
        p.isNaN() -> CircularProgressIndicator(Modifier.size(size), color = ink, strokeWidth = RING)
        else -> CircularProgressIndicator({ p }, Modifier.size(size), color = ink, strokeWidth = RING, trackColor = ink.copy(alpha = 0.2f))
    }
}

private val RING = 2.5.dp


/** A tile may show only a number or a short word: screen readers hear the whole name. */
private fun Modifier.described(a: VelaAction) = semantics { if (a.selected) selected = true; if (a.short != null && a.short != a.label) contentDescription = a.label }

/** Holding it, or a right click, does the action's [VelaAction.hold], after [before]. */
internal fun Modifier.held(a: VelaAction, before: () -> Unit = {}) = if (a.hold == null || !a.enabled) this else onHold(a.hold.label) { before(); a.hold.action() }

/**
 * The same actions as one line of buttons, for a page with a mouse. [joined] ones share one pill, such as like and dislike; then those with their word, then
 * [icons], which have a tooltip. They go on to a second line where one is not enough.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VelaActionBar(joined: List<VelaAction>, words: List<VelaAction>, icons: List<VelaAction>, modifier: Modifier = Modifier, last: (@Composable () -> Unit)? = null) {
    val gap = VelaTheme.spacing.sm
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap), itemVerticalAlignment = Alignment.CenterVertically) {
        if (joined.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(JOINT)) {
            joined.forEachIndexed { i, a ->
                val round = CornerSize(50); val tight = CornerSize(JOINT_CORNER)
                val start = if (i == 0) round else tight; val end = if (i == joined.lastIndex) round else tight
                ActionPill(a, RoundedCornerShape(start, end, end, start), wide = true)
            }
        }
        words.forEach { ActionPill(it, VelaTheme.styles.button.shape, wide = true) }
        icons.forEach { VelaTooltip(it.label) { ActionPill(it, VelaTheme.styles.button.shape, wide = false) } }
        last?.invoke()
    }
}

private val JOINT = 2.dp
private val JOINT_CORNER = 5.dp

@Composable
internal fun ActionPill(a: VelaAction, shape: Shape, wide: Boolean) {
    val s = VelaTheme.styles.button
    val c = MaterialTheme.colorScheme
    val ink = if (a.selected) c.onPrimary else c.onSurface
    Row(
        a.tagged().clip(shape).background(if (a.selected) c.primary else VelaTheme.surfaces.sheetGroup).described(a).held(a).clickable(enabled = a.enabled, role = Role.Button, onClick = a.onClick)
            .heightIn(min = s.minHeight).widthIn(min = s.minHeight).padding(horizontal = if (wide) VelaTheme.spacing.smd else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xs, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIcon(a, s.icon, ink, if (wide) null else a.label)
        if (wide) Text(a.short ?: a.label, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
    }
}
