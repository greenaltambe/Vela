@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.SheetAnchor
import com.greenaltambe.vela.ui.components.SheetHandle
import com.greenaltambe.vela.ui.components.VelaSheet
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.sheetIsPanel
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.SheetStyle
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlinx.coroutines.delay

/** The list behind an action, such as the playlists behind "Save to playlist". */
@Immutable
class VelaActionPage(val title: String, val groups: List<List<VelaAction>>)

/**
 * Everything that can be done with one item, such as a video: the form every three-dot menu takes.
 *
 * With touch it is a sheet low on the screen: the [subject] (what it acts on), up to four [quick] actions as tiles, then [groups] of rows. With a mouse it is a
 * menu beside [anchor], or at the pointer without one, with the same actions in the same order. An action with a [VelaAction.page] opens that list: in place
 * of the first one in the sheet, with a way back, and beside it in the menu. Keep it to about seven rows, the harsh one last, and leave out what does not apply.
 */
@Composable
fun VelaItemMenu(
    onDismiss: () -> Unit, quick: List<VelaAction>, groups: List<List<VelaAction>>, modifier: Modifier = Modifier, anchor: IntRect? = null, title: String? = null,
    subject: @Composable () -> Unit,
) {
    val shown = groups.filter { it.isNotEmpty() }
    if (LocalVelaPlatform.current.pointer) AnchoredMenu(onDismiss, listOf(quick).filter { it.isNotEmpty() } + shown, anchor, modifier, title)
    else ItemSheet(onDismiss, quick, shown, modifier, title, subject)
}

private fun VelaAction.tagged(): Modifier = if (tag == null) Modifier else Modifier.testTag(tag)

// ---- touch: the sheet ----

/**
 * The room under a floating sheet, outside and inside it, over the system's [inset]. The thin gesture bar lies over the sheet's own margin, so the sheet keeps the
 * same distance from all three edges; the taller row of buttons stays clear of it.
 */
internal fun sheetBottom(inset: Dp, s: SheetStyle): Pair<Dp, Dp> = if (inset > GESTURE_BAR_MAX) inset + s.margin to s.padding else s.margin to maxOf(s.padding, inset - s.margin)

private val GESTURE_BAR_MAX = 32.dp

@Composable
private fun ItemSheet(onDismiss: () -> Unit, quick: List<VelaAction>, groups: List<List<VelaAction>>, modifier: Modifier, title: String?, subject: @Composable () -> Unit) {
    var open by remember { mutableStateOf<String?>(null) }
    val window = LocalWindowInfo.current.containerSize
    val body = @Composable { bottom: Dp ->
        PlatformBackHandler(open != null) { open = null }
        ItemSheetBody(open, { open = it }, onDismiss, quick, groups, bottom, subject)
    }
    if (sheetIsPanel(window.width, window.height)) { VelaSheet(onDismiss, modifier, title) { body(0.dp) }; return }

    val s = VelaTheme.styles.sheet
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.Transparent, tonalElevation = 0.dp,
        dragHandle = null, contentWindowInsets = { WindowInsets(0, 0, 0, 0) }, sheetMaxWidth = s.maxWidth,
        // Back leaves the second list first.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = open == null),
    ) {
        val (outside, inside) = sheetBottom(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), s)
        val highest = with(LocalDensity.current) { window.height.toDp() } - WindowInsets.statusBars.asPaddingValues().calculateTopPadding() - s.margin - outside
        Surface(
            Modifier.padding(start = s.margin, end = s.margin, bottom = outside).then(modifier).fillMaxWidth().heightIn(max = highest).semantics { if (title != null) paneTitle = title },
            shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column { SheetHandle(); body(inside) }
        }
    }
}

/** The inside of the sheet under its pull bar, with [bottom] as its lower margin. [open] is the title of the page shown, or null for the first one. */
@Composable
internal fun ItemSheetBody(
    open: String?, onOpen: (String?) -> Unit, onDismiss: () -> Unit, quick: List<VelaAction>, groups: List<List<VelaAction>>, bottom: Dp, subject: @Composable () -> Unit,
) {
    val s = VelaTheme.styles.sheet
    val motion = LocalMotion.current
    val shift = with(LocalDensity.current) { VelaMotion.PAGE_SHIFT_MAX.roundToPx() }
    AnimatedContent(open, transitionSpec = { VelaMotion.pageTransition(motion, if (targetState != null) 1 else -1, shift) }, label = "menu page") { at ->
        val page = if (at == null) null else (quick + groups.flatten()).firstNotNullOfOrNull { a -> a.page?.takeIf { it.title == at } }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = s.padding, end = s.padding, bottom = bottom), verticalArrangement = Arrangement.spacedBy(s.gap)) {
            if (page == null) {
                Box(Modifier.padding(bottom = s.padding - s.gap).testTag("menu.subject")) { subject() }
                if (quick.isNotEmpty()) QuickActions(quick, onDismiss)
            } else MenuRow(
                VelaAction(page.title, AppIcons.back, tag = "menu.back") {}, { onOpen(null) }, s.rowHeight, s.icon, s.avatar, s.rowAvatar, Modifier.clip(s.groupShape).semantics { heading() }, iconLabel = "Back", title = true,
            )
            (page?.groups?.filter { it.isNotEmpty() } ?: groups).forEach { group ->
                Column(Modifier.fillMaxWidth().clip(s.groupShape).background(VelaTheme.surfaces.sheetGroup).testTag("menu.group")) {
                    group.forEach { a -> MenuRow(a, { if (a.page != null) onOpen(a.page.title) else { onDismiss(); a.onClick() } }, s.rowHeight, s.icon, s.avatar, s.rowAvatar) }
                }
            }
        }
    }
}

/** The actions used most, as tiles of one height: in one line, or two by two where a word would not fit its tile (large text, a narrow phone). */
@Composable
private fun QuickActions(actions: List<VelaAction>, onDismiss: () -> Unit) {
    val s = VelaTheme.styles.sheet
    val c = MaterialTheme.colorScheme
    val word = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val longest = remember(actions.map { it.short ?: it.label }, word, density) { actions.flatMap { (it.short ?: it.label).split(' ') }.maxOf { measurer.measure(it, word, density = density).size.width } }
    BoxWithConstraints(Modifier.testTag("menu.tiles")) {
        val room = with(density) { ((maxWidth - s.gap * (actions.size - 1)) / actions.size - TILE_SIDE * 2).roundToPx() }
        Column(verticalArrangement = Arrangement.spacedBy(s.gap)) {
            actions.chunked(if (longest > room) 2 else actions.size).forEach { line ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(s.gap)) {
                    line.forEach { a ->
                        Column(
                            a.tagged().weight(1f).fillMaxHeight().clip(s.groupShape).background(if (a.selected) c.primary else VelaTheme.surfaces.sheetGroup).semantics { if (a.selected) selected = true }
                                .clickable(enabled = a.enabled, role = Role.Button) { onDismiss(); a.onClick() }.heightIn(min = s.tileHeight).padding(horizontal = TILE_SIDE, vertical = s.gap),
                            verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xs, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val ink = if (a.selected) c.onPrimary else c.onSurface
                            if (a.icon != null) Icon(a.icon, null, Modifier.size(s.icon), tint = ink)
                            Text(a.short ?: a.label, style = word, color = ink, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

private val TILE_SIDE = 2.dp

/** The chevron fills only the middle of its box. It is moved out by this share of the box, so that it ends as far from the edge as the icon at the start begins. */
private const val CHEVRON_REST = 5f / 24f

/** The room around a row's avatar, on every side. */
private val AVATAR_ROOM = 8.dp

/** A row of either form. Its icon or avatar is as far from the side as from the top of the row, so the first one sits evenly in its group's corner. */
@Composable
private fun MenuRow(a: VelaAction, onClick: () -> Unit, height: Dp, icon: Dp, avatar: Dp, rowAvatar: Dp, modifier: Modifier = Modifier, iconLabel: String? = null, title: Boolean = false, source: MutableInteractionSource? = null) {
    val c = MaterialTheme.colorScheme
    val side = if (a.avatar != null) AVATAR_ROOM else (height - icon) / 2
    val end = (height - icon) / 2
    Row(
        modifier.then(a.tagged()).fillMaxWidth().clickable(source ?: remember { MutableInteractionSource() }, androidx.compose.foundation.LocalIndication.current, enabled = a.enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = if (a.avatar != null) avatar + AVATAR_ROOM * 2 else height).padding(start = side, end = end, top = VelaTheme.spacing.xs, bottom = VelaTheme.spacing.xs).alpha(if (a.enabled) 1f else DISABLED_ALPHA),
        horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (a.destructive) c.error else c.onSurface
        if (a.avatar != null) Avatar(a.label, size = avatar, url = a.avatar.url)
        else if (a.pictures.isNotEmpty()) Box(Modifier.size(icon), contentAlignment = Alignment.Center) { RowPictures(a, rowAvatar) }
        else if (a.icon != null) Icon(a.icon, iconLabel, Modifier.size(icon).testTag("menu.icon"), tint = if (a.destructive) c.error else if (title) c.onSurface else c.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(a.label.colorEmoji(), style = if (title) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall, color = ink)
            if (a.supporting != null) Text(a.supporting, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        if (a.page != null) Icon(AppIcons.chevronRight, null, Modifier.offset(x = icon * CHEVRON_REST).size(icon).testTag("menu.chevron"), tint = c.onSurfaceVariant)
        else if (a.selected) Icon(AppIcons.check, "Selected", Modifier.size(icon), tint = c.primary)
    }
}

/** The round pictures of [a] in a square of [size], in the middle of where the icon would be: one fills it, of two the first lies in front with a gap around it. */
@Composable
private fun RowPictures(a: VelaAction, size: Dp) {
    val place = Modifier.requiredSize(size).testTag("menu.pictures")
    if (a.pictures.size == 1) { Box(place) { Avatar(a.label, size = size, url = a.pictures[0]) }; return }
    val disc = size * STACKED
    val solid = MaterialTheme.colorScheme.onSurface
    // Drawn on a layer of its own, so that the gap shows the row behind it whatever its colour.
    Box(place.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        Box(Modifier.align(Alignment.TopEnd)) { Avatar(a.label, size = disc, url = a.pictures[1]) }
        Box(
            Modifier.align(Alignment.BottomStart).drawBehind { drawCircle(solid, radius = this.size.minDimension / 2 + STACK_GAP.toPx(), blendMode = BlendMode.Clear) },
        ) { Avatar(a.label, size = disc, url = a.pictures[0]) }
    }
}

private const val STACKED = 0.72f
private val STACK_GAP = 1.5.dp

// ---- mouse: the menu beside the pointer ----

/** Where a menu of [size] goes: to the right of [anchor], or to its left where there is no room, level with its top as far as the window allows. */
internal fun menuPlace(anchor: IntRect, size: IntSize, window: IntSize, gap: Int): IntOffset {
    val right = anchor.right + gap
    val x = if (right + size.width + gap <= window.width) right else anchor.left - gap - size.width
    return IntOffset(x.coerceIn(gap, (window.width - size.width - gap).coerceAtLeast(gap)), anchor.top.coerceIn(gap, (window.height - size.height - gap).coerceAtLeast(gap)))
}

private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

/** How long the pointer rests on a row before its list opens, or the open one closes: long enough to cross a row on the way to the list. */
private const val HOVER_MS = 180L

@Composable
private fun AnchoredMenu(onDismiss: () -> Unit, groups: List<List<VelaAction>>, anchor: IntRect?, modifier: Modifier, title: String?) {
    val density = LocalDensity.current
    val at = remember { anchor ?: (SheetAnchor.last ?: IntOffset.Zero).let { IntRect(it, IntSize.Zero) } }
    val gap = with(density) { VelaTheme.spacing.xs.roundToPx() }
    val rise = with(density) { VelaTheme.styles.menu.padding.roundToPx() }
    var open by remember { mutableStateOf<String?>(null) }
    var rowTop by remember { mutableStateOf(0) }
    var menu by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val motion = LocalMotion.current
    val visible = remember { MutableTransitionState(motion.reduced).apply { targetState = true } }
    val focus = remember { FocusRequester() }
    // One window-sized layer for the menu and its side list: a press anywhere else closes both.
    Popup(WholeWindow, onDismissRequest = { if (open != null) open = null else onDismiss() }, properties = PopupProperties(focusable = true)) {
        val page = groups.flatten().firstNotNullOfOrNull { a -> a.page?.takeIf { it.title == open } }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().clearAndSetSemantics { }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onDismiss() } })
            AnimatedVisibility(visible, enter = if (motion.reduced) fadeIn() else fadeIn() + scaleIn(initialScale = 0.98f)) {
                Layout({
                    MenuCard(
                        groups, onDismiss, open, { title, row ->
                            if (title != null && row != null) menu?.let { rowTop = it.localPositionOf(row, androidx.compose.ui.geometry.Offset.Zero).y.toInt() }
                            open = title
                        },
                        modifier.focusRequester(focus).focusable().onPlaced { menu = it }.semantics { if (title != null) paneTitle = title },
                    )
                    if (page != null) MenuCard(page.groups.filter { it.isNotEmpty() }, onDismiss, null, null, Modifier.testTag("menu.side").semantics { paneTitle = page.title })
                }) { measurables, constraints ->
                    val window = IntSize(constraints.maxWidth, constraints.maxHeight)
                    val loose = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = (window.height - 2 * gap).coerceAtLeast(0))
                    val placed = measurables.map { it.measure(loose) }
                    val first = menuPlace(at, IntSize(placed[0].width, placed[0].height), window, gap)
                    layout(window.width, window.height) {
                        placed[0].place(first)
                        // The side list's first row stands level with the row that opened it.
                        placed.getOrNull(1)?.let { side ->
                            val row = IntRect(IntOffset(first.x, first.y + rowTop - rise), IntSize(placed[0].width, 0))
                            side.place(menuPlace(row, IntSize(side.width, side.height), window, gap))
                        }
                    }
                }
            }
        }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
}

/** One card of the menu. [onOpen] opens the list behind a row, or closes it (null) when the pointer rests on a row without one. */
@Composable
private fun MenuCard(groups: List<List<VelaAction>>, onDismiss: () -> Unit, open: String?, onOpen: ((String?, LayoutCoordinates?) -> Unit)?, modifier: Modifier) {
    val s = VelaTheme.styles.menu
    val focus = LocalFocusManager.current
    Surface(
        Modifier.width(s.width).then(modifier).onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionDown -> focus.moveFocus(FocusDirection.Next)
                Key.DirectionUp -> focus.moveFocus(FocusDirection.Previous)
                else -> false
            }
        },
        shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = s.shadow, border = VelaTheme.cardBorder,
    ) { MenuCardBody(groups, onDismiss, open, onOpen) }
}

@Composable
internal fun MenuCardBody(groups: List<List<VelaAction>>, onDismiss: () -> Unit, open: String?, onOpen: ((String?, LayoutCoordinates?) -> Unit)?) {
    val s = VelaTheme.styles.menu
    Column(Modifier.verticalScroll(rememberScrollState()).padding(s.padding)) {
        groups.forEachIndexed { i, group ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = s.padding), color = VelaTheme.surfaces.cardOutline)
            group.forEach { a ->
                val source = remember { MutableInteractionSource() }
                val hovered by source.collectIsHoveredAsState()
                var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
                if (onOpen != null) LaunchedEffect(hovered) { if (hovered) { delay(HOVER_MS); if (a.page?.title != open) onOpen(a.page?.title, place) } }
                MenuRow(
                    a, { if (a.page != null) onOpen?.invoke(a.page.title, place) else { onDismiss(); a.onClick() } }, s.rowHeight, VelaTheme.styles.button.icon, s.avatar, s.rowAvatar,
                    Modifier.onPlaced { place = it }.clip(s.itemShape).background(if (a.page != null && a.page.title == open) VelaTheme.surfaces.field else Color.Transparent), source = source,
                )
            }
        }
    }
}
