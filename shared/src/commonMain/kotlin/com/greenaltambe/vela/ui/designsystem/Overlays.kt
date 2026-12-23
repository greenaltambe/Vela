@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.designsystem

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material3.TooltipState
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.components.LocalSheetPanel
import com.greenaltambe.vela.ui.components.VelaSheet
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * Something to do, in a [VelaItemMenu], a [VelaMenu], a [VelaActionSheet], or as a button of a [VelaDialog] or [VelaInfoSheet]. [selected] marks the current choice,
 * [tag] names it for tests. In a [VelaItemMenu], [short] is its name on a tile, [page] the list it opens instead of doing something, and
 * [avatar] the picture that stands for it in place of an icon, such as a channel's. [pictures] are small round ones where the icon would be, two of them one
 * behind the other, for a row that keeps its place among rows with icons; without any the [icon] shows. On a tile, [progress] puts a ring in the icon's place: how
 * much is done, or NaN while that is not known. With [checked] the row is a switch, and pressing it leaves the menu open. One that [stays] goes back to
 * the list before instead of closing the menu: a choice that is a part of something larger. [dot] marks news behind the row, such as an update. [note] is a quiet line
 * under the group that this row ends, in a sheet only. [hold] is what holding it does in a [VelaItemMenu], [VelaActionTiles] or a [VelaActionBar], or a right click on it.
 */
@Immutable
class VelaAction(
    val label: String, val icon: ImageVector? = null, val supporting: String? = null, val destructive: Boolean = false, val enabled: Boolean = true,
    val selected: Boolean = false, val tag: String? = null, val short: String? = null, val page: VelaActionPage? = null, val avatar: VelaAvatar? = null, val pictures: List<String> = emptyList(), val progress: Float? = null, val checked: Boolean? = null, /** What is chosen now, at the end of a row that leads to a list. */ val value: String? = null, val stays: Boolean = false, val dot: Boolean = false, val note: String? = null, val hold: VelaHold? = null, val onClick: () -> Unit = {},
)

/** The second thing a button does, when it is held. [label] says it to screen readers. */
@Immutable
class VelaHold(val label: String, val action: () -> Unit)

/** The round picture of a person or channel; without a [url], the first letter of the action's name. */
@Immutable
class VelaAvatar(val url: String?)

internal fun VelaAction.tagged(): Modifier = if (tag == null) Modifier else Modifier.testTag(tag)

/** A short question that has to be answered first. [confirm] closes nothing by itself; it is null while there is nothing to confirm yet. For choices from a list use [VelaActionSheet]. */
@Composable
fun VelaDialog(
    title: String, onDismiss: () -> Unit, confirm: VelaAction?, modifier: Modifier = Modifier, text: String? = null, dismissLabel: String? = "Cancel",
    dismissTag: String? = null, /** More to do, quieter than [confirm]. */ others: List<VelaAction> = emptyList(), icon: ImageVector? = null, content: (@Composable ColumnScope.() -> Unit)? = null,
) = BasicAlertDialog(onDismiss) { DialogCard(title, onDismiss, confirm, modifier, text, dismissLabel, dismissTag, others, icon, content) }

/** What a [VelaDialog] shows, without the window around it: previews and the gallery draw it in place. */
@Composable
internal fun DialogCard(
    title: String, onDismiss: () -> Unit, confirm: VelaAction?, modifier: Modifier = Modifier, text: String? = null, dismissLabel: String? = "Cancel",
    dismissTag: String? = null, /** More to do, quieter than [confirm]. */ others: List<VelaAction> = emptyList(), icon: ImageVector? = null, content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val s = VelaTheme.styles.dialog
    val space = VelaTheme.spacing
    Surface(modifier.widthIn(max = s.maxWidth).fillMaxWidth(), shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(space.lg), verticalArrangement = Arrangement.spacedBy(space.md)) {
            Row(horizontalArrangement = Arrangement.spacedBy(space.smd), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Icon(icon, null, Modifier.size(VelaTheme.styles.row.icon), tint = MaterialTheme.colorScheme.primary)
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            // The text scrolls and the buttons stay, so a long text or a large font never pushes them off the screen.
            if (text != null || content != null) Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(space.md)) {
                if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                content?.invoke(this)
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(space.sm, Alignment.End), verticalArrangement = Arrangement.spacedBy(space.xs)) {
                if (dismissLabel != null) VelaButton(dismissLabel, onDismiss, if (dismissTag == null) Modifier else Modifier.testTag(dismissTag), ButtonKind.TEXT)
                others.forEach { a -> VelaButton(a.label, a.onClick, a.tagged(), ButtonKind.TEXT, a.icon, a.enabled, a.destructive) }
                if (confirm != null) VelaButton(confirm.label, confirm.onClick, confirm.tagged(), icon = confirm.icon, enabled = confirm.enabled, destructive = confirm.destructive)
            }
        }
    }
}

/** A sheet to read, with one or two things to do at the bottom in reach of the thumb. The first of [actions] is the main one. */
@Composable
fun VelaInfoSheet(title: String, onDismiss: () -> Unit, modifier: Modifier = Modifier, actions: List<VelaAction> = emptyList(), /** What it is about, in one quiet line. */ about: String? = null,
    /** For a sheet to fill in: its two [actions] share a line, the main one at the end, and stay above the keyboard. */ form: Boolean = false,
    /** False when the [content] has a long list that scrolls by itself. */ scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit,
) = VelaSheet(onDismiss, modifier, title) { InfoSheetBody(title, actions, about, form, scrolls, content) }

@Composable
internal fun ColumnScope.InfoSheetBody(title: String, actions: List<VelaAction>, about: String? = null, form: Boolean = false, scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val space = VelaTheme.spacing
    val under = if (com.greenaltambe.vela.ui.components.LocalSheetPanel.current) space.sm else space.md
    SheetTitle(title, about)
    Column(
        Modifier.weight(1f, fill = false).then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(horizontal = VelaTheme.styles.row.padding).padding(bottom = if (actions.isEmpty()) under else space.md),
        verticalArrangement = Arrangement.spacedBy(space.smd), content = content,
    )
    val keyboard = if (form) Modifier.imePadding() else Modifier
    if (form && !largeText) Row(keyboard.padding(horizontal = VelaTheme.styles.row.padding).padding(bottom = under), horizontalArrangement = Arrangement.spacedBy(space.sm)) {
        actions.asReversed().forEach { a -> VelaButton(a.label, a.onClick, a.tagged().weight(1f), if (a === actions.first()) ButtonKind.PRIMARY else ButtonKind.SECONDARY, a.icon, a.enabled, a.destructive) }
    } else if (actions.isNotEmpty()) Column(keyboard.padding(horizontal = VelaTheme.styles.row.padding).padding(bottom = under), verticalArrangement = Arrangement.spacedBy(space.sm)) {
        actions.forEachIndexed { i, a ->
            VelaButton(a.label, a.onClick, a.tagged().fillMaxWidth(), if (i == 0) ButtonKind.PRIMARY else ButtonKind.SECONDARY, a.icon, a.enabled, a.destructive)
        }
    }
}

/** A sheet to pick something from: a list of [actions], which scrolls when it is long. Choosing one closes the sheet. [header] shows what it is about. */
@Composable
fun VelaActionSheet(actions: List<VelaAction>, onDismiss: () -> Unit, modifier: Modifier = Modifier, title: String? = null, header: (@Composable () -> Unit)? = null) =
    VelaSheet(onDismiss, modifier, title) { ActionSheetBody(actions, onDismiss, title, header) }

@Composable
internal fun ColumnScope.ActionSheetBody(actions: List<VelaAction>, onDismiss: () -> Unit, title: String?, header: (@Composable () -> Unit)?) {
    if (title != null) SheetTitle(title)
    header?.invoke()
    // A long list (the hours, the countries) opens with the current choice in view.
    val state = rememberLazyListState(if (actions.size > LONG_LIST) (actions.indexOfFirst { it.selected } - 2).coerceAtLeast(0) else 0)
    LazyColumn(Modifier.weight(1f, fill = false), state, contentPadding = PaddingValues(bottom = VelaTheme.spacing.sm)) {
        items(actions) { a ->
            VelaListItem(
                a.label, a.tagged(), supporting = a.supporting, icon = a.icon, enabled = a.enabled, destructive = a.destructive, onClick = { onDismiss(); a.onClick() },
                trailing = if (a.selected) ({ Icon(AppIcons.check, "Selected", Modifier.size(VelaTheme.styles.row.icon), tint = MaterialTheme.colorScheme.primary) }) else null,
            )
        }
    }
}

@Composable
private fun SheetTitle(title: String, about: String? = null) {
    val space = VelaTheme.spacing
    // Sideways and on desktop the sheet has a Close button in this corner.
    val side = VelaTheme.styles.row.padding
    val end = if (LocalSheetPanel.current) space.xl * 2 else side
    Column(Modifier.fillMaxWidth().padding(start = side, end = end, bottom = space.smd)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (about != null) Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** More choices than this are a list to search in. */
private const val LONG_LIST = 12

/** Picks one of [options] in a sheet, with a search field when there are many. The options' own `selected` marks the current one; [last] follows them. */
@Composable
fun VelaChoiceSheet(title: String, options: List<VelaAction>, onDismiss: () -> Unit, modifier: Modifier = Modifier, last: VelaAction? = null, searchTag: String = "choice.search") {
    var query by remember { mutableStateOf("") }
    val shown = if (query.isBlank()) options else options.filter { it.label.contains(query, ignoreCase = true) }
    VelaActionSheet(
        shown + listOfNotNull(last), onDismiss, modifier, title,
        header = if (options.size <= LONG_LIST) null else ({
            com.greenaltambe.vela.ui.components.VelaSearchField(
                query, { query = it }, {}, Modifier.fillMaxWidth().padding(horizontal = VelaTheme.styles.row.padding).padding(bottom = VelaTheme.spacing.sm), placeholder = "Search", tag = searchTag,
            )
        }),
    )
}

/** A small menu next to what opened it; put both in one `Box`. For a chip's choices or a few actions. Long lists go in a [VelaActionSheet]. */
@Composable
fun VelaMenu(expanded: Boolean, onDismiss: () -> Unit, actions: List<VelaAction>, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.menu
    DropdownMenu(expanded, onDismiss, modifier, shape = s.shape, containerColor = VelaTheme.surfaces.floating, tonalElevation = 0.dp, shadowElevation = s.shadow, border = VelaTheme.cardBorder) {
        MenuBody(actions, onDismiss)
    }
}

@Composable
internal fun MenuBody(actions: List<VelaAction>, onDismiss: () -> Unit) {
    val space = VelaTheme.spacing
    val c = MaterialTheme.colorScheme
    actions.forEach { a ->
        Row(
            a.tagged().fillMaxWidth().clickable(enabled = a.enabled, role = Role.Button) { onDismiss(); a.onClick() }
                .heightIn(min = VelaTheme.styles.menu.rowHeight).padding(horizontal = space.md, vertical = space.xs).alpha(if (a.enabled) 1f else DISABLED_ALPHA),
            horizontalArrangement = Arrangement.spacedBy(space.smd), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (a.icon != null) Icon(a.icon, null, Modifier.size(VelaTheme.styles.button.icon), tint = if (a.destructive) c.error else c.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(a.label, style = MaterialTheme.typography.bodyLarge, color = if (a.destructive) c.error else c.onSurface)
                if (a.supporting != null) Text(a.supporting, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            if (a.selected) Icon(AppIcons.check, "Selected", Modifier.size(VelaTheme.styles.button.icon), tint = c.primary)
        }
    }
}

/** A short message that goes away by itself: what happened, and at most one thing to do about it. Every toast in the app has this one look. */
@Composable
fun VelaToast(message: String, modifier: Modifier = Modifier, icon: ImageVector? = null, action: VelaAction? = null, onDismiss: (() -> Unit)? = null) {
    val s = VelaTheme.styles.toast
    val space = VelaTheme.spacing
    val c = MaterialTheme.colorScheme
    Surface(modifier.widthIn(max = s.maxWidth).semantics { liveRegion = LiveRegionMode.Polite }, shape = s.shape, color = c.inverseSurface, contentColor = c.inverseOnSurface, shadowElevation = s.shadow) {
        Row(
            Modifier.heightIn(min = VelaTheme.styles.row.minHeight).padding(start = space.md, end = if (action == null && onDismiss == null) space.md else space.xs, top = space.xs, bottom = space.xs),
            horizontalArrangement = Arrangement.spacedBy(space.smd), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(VelaTheme.styles.button.icon))
            Text(message, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            // The bar is dark in a light theme and light in a dark one, so what is pressed on it takes the bar's own text colour.
            if (action != null) ToastButton({ action.onClick() }) { Text(action.label, Modifier.padding(horizontal = space.smd), style = MaterialTheme.typography.labelLarge, color = c.inversePrimary, maxLines = 1) }
            if (onDismiss != null) ToastButton(onDismiss) { Icon(AppIcons.close, "Dismiss", Modifier.size(VelaTheme.styles.button.icon)) }
        }
    }
}

@Composable
private fun ToastButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val s = VelaTheme.styles
    PlatformTarget { Surface(onClick, Modifier.heightIn(min = s.target).widthIn(min = s.target), shape = s.button.shape, color = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.inverseOnSurface) {
        Row(Modifier.heightIn(min = s.target), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { content() }
    } }
}

/** A quiet explanation of [content], on hover with a mouse and on a long press with touch. Never the only place where something is said. */
@Composable
fun VelaTooltip(text: String, modifier: Modifier = Modifier, title: String? = null, content: @Composable () -> Unit) {
    val shown = rememberTooltipState()
    val state = remember(shown) { StillTooltipState(shown) }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = {
            val s = VelaTheme.styles.tooltip
            PlainTooltip(
                Modifier.border(VelaTheme.cardBorder, s.shape), maxWidth = s.maxWidth, shape = s.shape,
                contentColor = MaterialTheme.colorScheme.onSurface, containerColor = VelaTheme.surfaces.floating, shadowElevation = s.shadow,
            ) { TooltipBody(text, title) }
        },
        state = state, modifier = modifier.onGloballyPositioned { state.anchorAt(it.positionInWindow().round()) }, content = content,
    )
}

/**
 * A tooltip only while what it explains stands still. It waits a moment, so cards that pass under the pointer in a scrolling row do not each show theirs,
 * and it goes the moment its anchor moves. That is needed, not only calmer: a lazy row that takes back a card with its tooltip still open breaks the
 * window at the next layout ("LayoutCoordinate operations are only valid when isAttached is true", Compose 1.12.2).
 */
private class StillTooltipState(private val shown: TooltipState) : TooltipState by shown {
    private var hidden by mutableStateOf(false)
    private var place: IntOffset? = null
    private var moves = 0
    private var waiting: Job? = null

    override val isVisible: Boolean get() = shown.isVisible && !hidden

    override suspend fun show(mutatePriority: MutatePriority) {
        val wait = if (mutatePriority == MutatePriority.UserInput) HOVER_MS else SETTLE_MS
        coroutineScope {
            val still = launch { do { val before = moves; delay(wait) } while (before != moves) }
            waiting = still
            still.join()
            if (still.isCancelled) return@coroutineScope
            hidden = false
            shown.show(mutatePriority)
        }
    }

    /** Gone at once, without the fade: the fade would keep it open while its card may be taken back. */
    override fun dismiss() {
        waiting?.cancel()
        hidden = true
        shown.dismiss()
    }

    fun anchorAt(at: IntOffset) {
        val moved = place != null && place != at
        place = at
        if (!moved) return
        moves++
        if (isVisible) dismiss()
    }

    private companion object {
        const val HOVER_MS = 400L
        const val SETTLE_MS = 100L
    }
}

@Composable
internal fun TooltipBody(text: String, title: String?) = Column(Modifier.padding(vertical = VelaTheme.spacing.xs)) {
    if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
    Text(text, style = MaterialTheme.typography.bodySmall, color = if (title != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
}
