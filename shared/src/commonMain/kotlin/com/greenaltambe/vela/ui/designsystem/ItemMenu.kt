@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.selection.toggleable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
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
import androidx.compose.runtime.key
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
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.SheetAnchor
import com.greenaltambe.vela.ui.components.SheetHandle
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.sheetIsPanel
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.LocalSeekColor
import com.greenaltambe.vela.ui.theme.SheetStyle
import com.greenaltambe.vela.ui.theme.TileStyle
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlinx.coroutines.delay

/** The list behind an action, such as the playlists behind "Save to playlist". [content] stands above the list, for what is not a row, such as a slider. */
@Immutable
class VelaActionPage(val title: String, val groups: List<List<VelaAction>> = emptyList(), /** What is chosen now, at the end of the title's line. */ val value: String? = null, val content: (@Composable () -> Unit)? = null)

/** The page that the titles in [path] lead to, or null for the first one. */
internal fun List<List<VelaAction>>.pageAt(path: List<String>): VelaActionPage? {
    var groups = this
    var page: VelaActionPage? = null
    for (title in path) { page = groups.flatten().firstNotNullOfOrNull { a -> a.page?.takeIf { it.title == title } } ?: return null; groups = page.groups }
    return page
}

/**
 * Everything that can be done with one item, such as a video: the form every three-dot menu takes.
 *
 * With touch it is a sheet low on the screen: the [subject] (what it acts on), up to four [quick] actions as tiles, then [groups] of rows. With a mouse it is a
 * menu beside [anchor], or at the pointer without one, with the same actions in the same order. An action with a [VelaAction.page] opens that list: in place
 * of the first one in the sheet, with a way back, and beside it in the menu. [main] is for a menu that prepares something, such as a download: one filled button under
 * the rows, with its `supporting` text above it. Keep it to about seven rows, the harsh one last, and leave out what does not apply. With [headed] the mouse's menu shows
 * the [subject] too and hangs under [anchor], their right edges in line: for the menu of a button that stands for the subject, such as the account's.
 */
@Composable
fun VelaItemMenu(
    onDismiss: () -> Unit, quick: List<VelaAction>, groups: List<List<VelaAction>>, modifier: Modifier = Modifier, anchor: IntRect? = null, title: String? = null,
    main: VelaAction? = null, headed: Boolean = false, subject: @Composable () -> Unit,
) {
    val shown = groups.filter { it.isNotEmpty() }
    if (LocalVelaPlatform.current.pointer) AnchoredMenu(onDismiss, listOf(quick).filter { it.isNotEmpty() } + shown, anchor, modifier, title, main, subject.takeIf { headed })
    else ItemSheet(onDismiss, quick, shown, modifier, title, main = main, subject = subject)
}


// ---- touch: the sheet ----

/**
 * The room under a floating sheet, outside and inside it, over the system's [inset]. The thin gesture bar lies over the sheet's own margin, so the sheet keeps the
 * same distance from all three edges; the taller row of buttons stays clear of it.
 */
internal fun sheetBottom(inset: Dp, s: SheetStyle): Pair<Dp, Dp> = if (inset > GESTURE_BAR_MAX) inset + s.margin to s.padding else s.margin to maxOf(s.padding, inset - s.margin)

private val GESTURE_BAR_MAX = 32.dp

@Composable
internal fun ItemSheet(onDismiss: () -> Unit, quick: List<VelaAction>, groups: List<List<VelaAction>>, modifier: Modifier, title: String?, start: List<String> = emptyList(), main: VelaAction? = null, foot: (@Composable () -> Unit)? = null, subject: (@Composable () -> Unit)?) {
    var open by remember { mutableStateOf(start) }
    val window = LocalWindowInfo.current.containerSize
    val body = @Composable { bottom: Dp ->
        PlatformBackHandler(open.isNotEmpty()) { open = open.dropLast(1) }
        ItemSheetBody(open, { open = it }, onDismiss, quick, groups, bottom, main, foot, subject)
    }
    val s = VelaTheme.styles.sheet
    if (sheetIsPanel(window.width, window.height)) { SideCard(onDismiss, modifier, title) { Box(Modifier.padding(top = s.padding)) { body(s.padding) } }; return }

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.Transparent, tonalElevation = 0.dp,
        dragHandle = null, contentWindowInsets = { WindowInsets(0, 0, 0, 0) }, sheetMaxWidth = s.maxWidth,
        // Back leaves the second list first.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = open.isEmpty()),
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

/** The same sheet on a phone held sideways: a floating card low at the end of the screen, no wider than it needs to be, so that the video beside it stays in view. */
@Composable
private fun SideCard(onDismiss: () -> Unit, modifier: Modifier, title: String?, content: @Composable () -> Unit) {
    val s = VelaTheme.styles.sheet
    val motion = LocalMotion.current
    val visible = remember { MutableTransitionState(motion.reduced).apply { targetState = true } }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))) {
            Box(Modifier.fillMaxSize().clearAndSetSemantics { }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onDismiss() } })
            AnimatedVisibility(visible, Modifier.align(Alignment.BottomEnd), enter = if (motion.reduced) fadeIn() else slideInHorizontally { it / 4 } + fadeIn()) {
                Surface(
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(s.margin).then(modifier).width(VelaTheme.styles.player.menuWidth).semantics { if (title != null) paneTitle = title },
                    shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface,
                ) { content() }
            }
        }
    }
}

/** The inside of the sheet under its pull bar, with [bottom] as its lower margin; [foot] stands under the groups of the first page. [open] are the titles that lead to the page shown, none for the first one. */
@Composable
internal fun ItemSheetBody(
    open: List<String>, onOpen: (List<String>) -> Unit, onDismiss: () -> Unit, quick: List<VelaAction>, groups: List<List<VelaAction>>, bottom: Dp, main: VelaAction? = null, foot: (@Composable () -> Unit)? = null, subject: (@Composable () -> Unit)?,
) {
    val s = VelaTheme.styles.sheet
    val motion = LocalMotion.current
    val shift = with(LocalDensity.current) { VelaMotion.PAGE_SHIFT_MAX.roundToPx() }
    AnimatedContent(open, transitionSpec = { VelaMotion.pageTransition(motion, if (targetState.size > initialState.size) 1 else -1, shift) }, label = "menu page") { at ->
        val page = (listOf(quick) + groups).pageAt(at)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = s.padding, end = s.padding, bottom = bottom), verticalArrangement = Arrangement.spacedBy(s.gap)) {
            if (page == null) {
                if (subject != null) Box(Modifier.padding(bottom = s.padding - s.gap).testTag("menu.subject")) { subject() }
                if (quick.isNotEmpty()) QuickActions(quick, onDismiss)
            } else MenuRow(
                VelaAction(page.title, AppIcons.back, value = page.value, tag = "menu.back") {}, { onOpen(at.dropLast(1)) }, s.rowHeight, s.icon, s.avatar, s.rowAvatar, Modifier.clip(s.groupShape).semantics { heading() }, iconLabel = "Back", title = true,
            )
            page?.content?.invoke()
            (page?.groups?.filter { it.isNotEmpty() } ?: groups).forEach { group ->
                Column(Modifier.fillMaxWidth().clip(s.groupShape).background(VelaTheme.surfaces.sheetGroup).testTag("menu.group")) {
                    val wide = group.any { it.avatar != null }
                    group.forEach { a -> MenuRow(a, { press(a, at, onOpen, onDismiss) }, s.rowHeight, s.icon, s.avatar, s.rowAvatar, wide = wide, before = onDismiss) }
                }
                group.last().note?.let { Text(it, Modifier.padding(horizontal = VelaTheme.spacing.sm).padding(bottom = VelaTheme.spacing.xs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (page == null && main != null) MainButton(main, onDismiss)
            if (page == null) foot?.invoke()
        }
    }
}

/** What a row does in a menu whose lists open in place. */
private fun press(a: VelaAction, at: List<String>, onOpen: (List<String>) -> Unit, onDismiss: () -> Unit) {
    if (a.page != null) { onOpen(at + a.page.title); return }
    if (a.stays) onOpen(at.dropLast(1)) else if (a.checked == null) onDismiss()
    a.onClick()
}

@Composable
private fun MainButton(a: VelaAction, onDismiss: () -> Unit, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
    if (a.supporting != null) Text(a.supporting, Modifier.padding(horizontal = VelaTheme.spacing.xs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    VelaButton(a.label, { onDismiss(); a.onClick() }, a.tagged().fillMaxWidth(), icon = a.icon, enabled = a.enabled)
}

/** The actions used most, as tiles of one width: in one line, or two by two where a word would not fit its tile (large text, a narrow phone). */
@Composable
private fun QuickActions(actions: List<VelaAction>, onDismiss: () -> Unit) {
    val s = VelaTheme.styles.sheet
    VelaActionTiles(actions, Modifier.testTag("menu.tiles"), TileStyle(s.tileHeight, s.gap, s.groupShape, s.icon, TILE_SIDE, even = true), before = onDismiss)
}

private val TILE_SIDE = 2.dp

/** The chevron fills only the middle of its box. It is moved out by this share of the box, so that it ends as far from the edge as the icon at the start begins. */
private const val CHEVRON_REST = 5f / 24f

/** The room around a row's avatar, on every side. */
private val AVATAR_ROOM = 8.dp

/** A row of either form. Its icon or avatar is as far from the side as from the top of the row, so the first one sits evenly in its group's corner. Among rows with an avatar ([wide]) an icon stands in the middle of an avatar's place, so that the words stay in line. */
@Composable
private fun MenuRow(a: VelaAction, onClick: () -> Unit, height: Dp, icon: Dp, avatar: Dp, rowAvatar: Dp, modifier: Modifier = Modifier, iconLabel: String? = null, title: Boolean = false, source: MutableInteractionSource? = null, wide: Boolean = false, /** Before what a hold does: a menu closes first. */ before: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val side = if (a.avatar != null || wide) AVATAR_ROOM else (height - icon) / 2
    val end = (height - icon) / 2
    val touches = source ?: remember { MutableInteractionSource() }
    val ripple = androidx.compose.foundation.LocalIndication.current
    Row(
        modifier.then(a.tagged()).fillMaxWidth().held(a, before).then(
            if (a.checked != null) Modifier.toggleable(a.checked, touches, ripple, a.enabled, Role.Switch) { onClick() } else Modifier.clickable(touches, ripple, enabled = a.enabled, role = Role.Button, onClick = onClick),
        )
            .heightIn(min = if (a.avatar != null) avatar + AVATAR_ROOM * 2 else height).padding(start = side, end = end, top = VelaTheme.spacing.xs, bottom = VelaTheme.spacing.xs).alpha(if (a.enabled) 1f else DISABLED_ALPHA),
        horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (a.destructive) c.error else c.onSurface
        // A letter gets an outline: in the dark theme its circle has the colour of the group.
        if (a.avatar != null) Box(if (a.avatar.url == null) Modifier.border(1.dp, c.outline.copy(alpha = LETTER_OUTLINE), CircleShape) else Modifier) { Avatar(a.label, size = avatar, url = a.avatar.url) }
        else if (a.pictures.isNotEmpty()) Box(Modifier.size(icon), contentAlignment = Alignment.Center) { RowPictures(a, rowAvatar) }
        else if (a.icon != null) Icon(a.icon, iconLabel, (if (wide) Modifier.padding(horizontal = (avatar - icon) / 2) else Modifier).size(icon).testTag("menu.icon"), tint = if (a.destructive) c.error else if (title) c.onSurface else c.onSurfaceVariant)
        // With large text there is no room for both on one line: the value goes under the name.
        val valueBeside = LocalDensity.current.fontScale < VALUE_BELOW_FROM
        Column(Modifier.weight(1f)) {
            Text(a.label.colorEmoji(), style = if (title) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall, color = ink)
            val below = a.supporting ?: a.value.takeIf { !valueBeside }
            if (below != null) Text(below, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        if (a.value != null && valueBeside) Text(a.value, Modifier.widthIn(max = VALUE_WIDTH), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (a.dot) Box(Modifier.size(NEWS_DOT).background(LocalSeekColor.current ?: c.primary, VelaTheme.styles.button.shape).testTag("menu.dot"))
        if (a.page != null) Icon(AppIcons.chevronRight, null, Modifier.offset(x = icon * CHEVRON_REST).size(icon).testTag("menu.chevron"), tint = c.onSurfaceVariant)
        else if (a.checked != null) VelaSmallSwitch(a.checked)
        else if (a.selected) Icon(AppIcons.check, "Selected", Modifier.size(icon), tint = c.primary)
    }
}

private val NEWS_DOT = 8.dp
private const val LETTER_OUTLINE = 0.4f
private const val VALUE_BELOW_FROM = 1.3f
private val VALUE_WIDTH = 140.dp

/** The round pictures of [a] in the middle of where the icon would be. */
@Composable
private fun RowPictures(a: VelaAction, size: Dp) = VelaAvatars(a.pictures.map { a.label to it }, size, Modifier.testTag("menu.pictures"))

/** The round pictures of one or more people (a name and an address each) in a square of [size]: one fills it, of more the first two show, the first in front with a gap around it. */
@Composable
fun VelaAvatars(people: List<Pair<String, String?>>, size: Dp, modifier: Modifier = Modifier) {
    val place = modifier.requiredSize(size)
    if (people.size < 2) { Box(place) { people.firstOrNull()?.let { (name, url) -> Avatar(name, size = size, url = url) } }; return }
    val disc = size * STACKED
    val solid = MaterialTheme.colorScheme.onSurface
    // Drawn on a layer of its own, so that the gap shows the row behind it whatever its colour.
    Box(place.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        Box(Modifier.align(Alignment.TopEnd)) { Avatar(people[1].first, size = disc, url = people[1].second) }
        Box(
            Modifier.align(Alignment.BottomStart).drawBehind { drawCircle(solid, radius = this.size.minDimension / 2 + STACK_GAP.toPx(), blendMode = BlendMode.Clear) },
        ) { Avatar(people[0].first, size = disc, url = people[0].second) }
    }
}

/** Rows that belong together in a sheet, on one tinted card. Pressing one leaves the sheet open; what it does is up to the row. */
@Composable
fun VelaActionGroup(actions: List<VelaAction>, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.sheet
    Column(modifier.fillMaxWidth().clip(s.groupShape).background(VelaTheme.surfaces.sheetGroup)) { actions.forEach { a -> MenuRow(a, a.onClick, s.rowHeight, s.icon, s.avatar, s.rowAvatar) } }
}

/** A line that only tells something: no row to press. The [value] stands at its end, or under it with large text; [supporting] always under it. */
@Immutable
class VelaFact(val label: String, val value: String? = null, val supporting: String? = null)

/** Facts that belong together, on the same tinted card as a [VelaActionGroup], under a quiet [heading]. */
@Composable
fun VelaFactGroup(facts: List<VelaFact>, modifier: Modifier = Modifier, heading: String? = null) {
    val s = VelaTheme.styles.sheet
    val c = MaterialTheme.colorScheme
    val space = VelaTheme.spacing
    val beside = LocalDensity.current.fontScale < VALUE_BELOW_FROM
    Column(modifier.fillMaxWidth()) {
        if (heading != null) Text(heading, Modifier.padding(horizontal = space.sm, vertical = space.xs).semantics { heading() }, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        Column(Modifier.fillMaxWidth().clip(s.groupShape).background(VelaTheme.surfaces.sheetGroup).padding(vertical = space.xs)) {
            facts.forEach { f ->
                Row(Modifier.fillMaxWidth().padding(horizontal = (s.rowHeight - s.icon) / 2, vertical = space.sm).semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(space.smd), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.label, style = MaterialTheme.typography.titleSmall)
                        val below = f.supporting ?: f.value.takeIf { !beside }
                        if (below != null) Text(below, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    if (f.value != null && beside) Text(f.value, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Something to read with a few things to do, whose lists open in place, such as About: [subject] on top, [groups] of rows, [foot] under them. With touch it is the sheet
 * of [VelaItemMenu]; with a mouse a card in the middle of the window, with a Close button.
 */
@Composable
fun VelaPagedSheet(onDismiss: () -> Unit, groups: List<List<VelaAction>>, title: String, modifier: Modifier = Modifier, foot: (@Composable () -> Unit)? = null, subject: @Composable () -> Unit) {
    if (!LocalVelaPlatform.current.pointer) { ItemSheet(onDismiss, emptyList(), groups, modifier, title, foot = foot, subject = subject); return }
    var open by remember { mutableStateOf(emptyList<String>()) }
    // Esc goes one step back first.
    BasicAlertDialog({ if (open.isEmpty()) onDismiss() else open = open.dropLast(1) }) {
        val d = VelaTheme.styles.dialog
        val inner = VelaTheme.styles.sheet.padding
        val room = VelaTheme.spacing.smd
        Surface(modifier.widthIn(max = d.maxWidth).fillMaxWidth().semantics { paneTitle = title }, shape = d.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface) {
            Box {
                Box(Modifier.padding(start = room, end = room, top = room + inner, bottom = room)) { ItemSheetBody(open, { open = it }, onDismiss, emptyList(), groups, inner, foot = foot, subject = subject) }
                // In a box of its own: with a mouse the button's modifier goes to the tooltip inside, which this card would not place.
                Box(Modifier.align(Alignment.TopEnd).padding(room)) { VelaIconButton(AppIcons.close, "Close", onDismiss, Modifier.testTag("sheet.close")) }
            }
        }
    }
}

private const val STACKED = 0.72f
private val STACK_GAP = 1.5.dp

// ---- pages in place: the menu of something that goes on beside it ----

/**
 * A menu whose lists open in place, with a way back, in every form: for settings that lie more than one step deep, such as the player's. With touch it is the same
 * sheet as [VelaItemMenu]'s. With a mouse it is a card whose lower right corner stays at [corner] (window pixels), or one beside the pointer. With [beside] it is a card at the top right that
 * dims nothing, for what fills the screen; it is then drawn where it is called, over the whole of its parent, and its room to the sides is [margins].
 * [start] opens a list straight away.
 */
@Composable
fun VelaPagedMenu(
    onDismiss: () -> Unit, groups: List<List<VelaAction>>, modifier: Modifier = Modifier, title: String? = null, start: List<String> = emptyList(), corner: IntOffset? = null, beside: Boolean = false, margins: PaddingValues = PaddingValues(0.dp),
) {
    val shown = groups.filter { it.isNotEmpty() }
    val width = VelaTheme.styles.player.menuWidth
    val named = modifier.semantics { if (title != null) paneTitle = title }
    when {
        beside && !LocalVelaPlatform.current.pointer -> BoxWithConstraints(Modifier.fillMaxSize()) {
            var open by remember { mutableStateOf(start) }
            PlatformBackHandler(true) { if (open.isEmpty()) onDismiss() else open = open.dropLast(1) }
            Box(Modifier.fillMaxSize().clearAndSetSemantics { }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onDismiss() } })
            val s = VelaTheme.styles.sheet
            Surface(
                Modifier.align(Alignment.TopEnd).padding(margins).then(named).width(minOf(width, maxWidth)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } },
                shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = VelaTheme.styles.menu.shadow,
            ) { Box(Modifier.padding(top = s.padding)) { ItemSheetBody(open, { open = it }, onDismiss, emptyList(), shown, s.padding, subject = null) } }
        }
        LocalVelaPlatform.current.pointer -> {
            val gap = with(LocalDensity.current) { VelaTheme.spacing.xs.roundToPx() }
            var open by remember { mutableStateOf(start) }
            val focus = remember { FocusRequester() }
            val at = remember { SheetAnchor.last ?: IntOffset.Zero }
            // Esc goes one step back, a press anywhere else closes it whole.
            Popup(WholeWindow, onDismissRequest = { if (open.isEmpty()) onDismiss() else open = open.dropLast(1) }, properties = PopupProperties(focusable = true)) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().clearAndSetSemantics { }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onDismiss() } })
                    val s = VelaTheme.styles.menu
                    Surface(
                        Modifier.layout { measurable, constraints ->
                            val card = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = ((corner?.y ?: (constraints.maxHeight - gap)) - gap).coerceIn(0, constraints.maxHeight)))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                if (corner == null) card.place(menuPlace(IntRect(at, IntSize.Zero), IntSize(card.width, card.height), IntSize(constraints.maxWidth, constraints.maxHeight), gap))
                                else card.place((corner.x - card.width).coerceIn(gap, (constraints.maxWidth - card.width - gap).coerceAtLeast(gap)), corner.y - card.height)
                            }
                        }.width(width).then(named).focusRequester(focus).focusable().movesWithArrows(),
                        shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = s.shadow, border = VelaTheme.cardBorder,
                    ) { PagedCardBody(open, { open = it }, onDismiss, shown) }
                }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            }
        }
        else -> ItemSheet(onDismiss, emptyList(), shown, modifier, title, start, subject = null)
    }
}

/** The inside of the mouse's card: rows as in its other menus, and a list in place of the first page. [content] stands above the first page's rows; the card grows away from [hold]. */
@Composable
internal fun PagedCardBody(open: List<String>, onOpen: (List<String>) -> Unit, onDismiss: () -> Unit, groups: List<List<VelaAction>>, content: (@Composable () -> Unit)? = null, hold: Alignment = Alignment.BottomEnd) {
    val s = VelaTheme.styles.menu
    val icon = VelaTheme.styles.button.icon
    val motion = LocalMotion.current
    val shift = with(LocalDensity.current) { VelaMotion.PAGE_SHIFT_MAX.roundToPx() }
    AnimatedContent(open, transitionSpec = { VelaMotion.pageTransition(motion, if (targetState.size > initialState.size) 1 else -1, shift) }, contentAlignment = hold, label = "menu page") { at ->
        val page = groups.pageAt(at)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(s.padding)) {
            if (page != null) {
                MenuRow(VelaAction(page.title, AppIcons.back, value = page.value, tag = "menu.back") {}, { onOpen(at.dropLast(1)) }, s.rowHeight, icon, s.avatar, s.rowAvatar, Modifier.clip(s.itemShape).semantics { heading() }, iconLabel = "Back", title = true)
                page.content?.invoke()
            } else content?.invoke()
            (page?.groups?.filter { it.isNotEmpty() } ?: groups).forEachIndexed { i, group ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = s.padding), color = VelaTheme.surfaces.cardOutline)
                val wide = group.any { it.avatar != null }
                group.forEach { a ->
                    MenuRow(a, { press(a, at, onOpen, onDismiss) }, s.rowHeight, icon, s.avatar, s.rowAvatar, Modifier.clip(s.itemShape), wide = wide, before = onDismiss)
                }
            }
        }
    }
}

/** The up and down keys go from row to row. */
@Composable
private fun Modifier.movesWithArrows(): Modifier {
    val focus = LocalFocusManager.current
    return onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (e.key) {
            Key.DirectionDown -> focus.moveFocus(FocusDirection.Next)
            Key.DirectionUp -> focus.moveFocus(FocusDirection.Previous)
            else -> false
        }
    }
}

// ---- mouse: the menu beside the pointer ----

/** Where a menu of [size] goes: to the right of [anchor], or to its left where there is no room, level with its top as far as the window allows. */
internal fun menuPlace(anchor: IntRect, size: IntSize, window: IntSize, gap: Int): IntOffset {
    val right = anchor.right + gap
    // A button with a word has its menu under it, or over it where there is no room; beside three dots is where the dots can still be seen.
    if (anchor.height > 0 && anchor.width > anchor.height * 3 / 2) {
        val under = anchor.bottom + gap
        val y = if (under + size.height + gap <= window.height) under else anchor.top - gap - size.height
        return IntOffset(anchor.left.coerceIn(gap, (window.width - size.width - gap).coerceAtLeast(gap)), y.coerceIn(gap, (window.height - size.height - gap).coerceAtLeast(gap)))
    }
    val x = if (right + size.width + gap <= window.width) right else anchor.left - gap - size.width
    return IntOffset(x.coerceIn(gap, (window.width - size.width - gap).coerceAtLeast(gap)), anchor.top.coerceIn(gap, (window.height - size.height - gap).coerceAtLeast(gap)))
}

/** Where a headed menu goes: under [anchor], their right edges in line, or over it where there is no room. */
internal fun menuUnder(anchor: IntRect, size: IntSize, window: IntSize, gap: Int): IntOffset {
    val under = anchor.bottom + gap
    val y = if (under + size.height + gap <= window.height) under else anchor.top - gap - size.height
    return IntOffset((anchor.right - size.width).coerceIn(gap, (window.width - size.width - gap).coerceAtLeast(gap)), y.coerceIn(gap, (window.height - size.height - gap).coerceAtLeast(gap)))
}

private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

/** How long the pointer rests on a row before its list opens, or the open one closes: long enough to cross a row on the way to the list. */
private const val HOVER_MS = 180L

@Composable
private fun AnchoredMenu(onDismiss: () -> Unit, groups: List<List<VelaAction>>, anchor: IntRect?, modifier: Modifier, title: String?, main: VelaAction? = null, head: (@Composable () -> Unit)? = null) {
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
    // The lists opened inside the side list, in place of its first page.
    var inside by remember(open) { mutableStateOf(emptyList<String>()) }
    // One window-sized layer for the menu and its side list: a press anywhere else closes both. Esc goes one step back.
    Popup(WholeWindow, onDismissRequest = { if (inside.isNotEmpty()) inside = inside.dropLast(1) else if (open != null) open = null else onDismiss() }, properties = PopupProperties(focusable = true)) {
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
                        main, head,
                    )
                    if (page != null) key(page.title) {
                        // A choice that stays, on the first page, asks for the page before it: that is the menu itself.
                        SideList(page, inside, { if (it.isEmpty() && inside.isEmpty()) open = null else inside = it }, onDismiss)
                    }
                }) { measurables, constraints ->
                    val window = IntSize(constraints.maxWidth, constraints.maxHeight)
                    val loose = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = (window.height - 2 * gap).coerceAtLeast(0))
                    val placed = measurables.map { it.measure(loose) }
                    val size = IntSize(placed[0].width, placed[0].height)
                    val first = if (head != null) menuUnder(at, size, window, gap) else menuPlace(at, size, window, gap)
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

/** The list beside the menu: what stands above its rows, such as a slider, then the rows. A list behind one of them opens in place, with a way back. */
@Composable
private fun SideList(page: VelaActionPage, open: List<String>, onOpen: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val s = VelaTheme.styles.menu
    Surface(
        Modifier.width(s.width).testTag("menu.side").semantics { paneTitle = page.title }.movesWithArrows(),
        shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = s.shadow, border = VelaTheme.cardBorder,
    ) { PagedCardBody(open, onOpen, onDismiss, page.groups.filter { it.isNotEmpty() }, page.content, Alignment.TopStart) }
}

/** One card of the menu. [onOpen] opens the list behind a row, or closes it (null) when the pointer rests on a row without one. */
@Composable
private fun MenuCard(groups: List<List<VelaAction>>, onDismiss: () -> Unit, open: String?, onOpen: ((String?, LayoutCoordinates?) -> Unit)?, modifier: Modifier, main: VelaAction? = null, head: (@Composable () -> Unit)? = null) {
    val s = VelaTheme.styles.menu
    Surface(
        Modifier.width(if (head != null) s.headedWidth else s.width).then(modifier).movesWithArrows(),
        shape = s.shape, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = s.shadow, border = VelaTheme.cardBorder,
    ) { MenuCardBody(groups, onDismiss, open, onOpen, main, head) }
}

@Composable
internal fun MenuCardBody(groups: List<List<VelaAction>>, onDismiss: () -> Unit, open: String?, onOpen: ((String?, LayoutCoordinates?) -> Unit)?, main: VelaAction? = null, head: (@Composable () -> Unit)? = null) {
    val s = VelaTheme.styles.menu
    Column(Modifier.verticalScroll(rememberScrollState()).padding(s.padding)) {
        if (head != null) Box(Modifier.padding(s.padding)) { head() }
        groups.forEachIndexed { i, group ->
            val wide = group.any { it.avatar != null }
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = s.padding), color = VelaTheme.surfaces.cardOutline)
            group.forEach { a ->
                val source = remember { MutableInteractionSource() }
                val hovered by source.collectIsHoveredAsState()
                var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
                if (onOpen != null) LaunchedEffect(hovered) { if (hovered) { delay(HOVER_MS); if (a.page?.title != open) onOpen(a.page?.title, place) } }
                MenuRow(
                    a, { if (a.page != null) onOpen?.invoke(a.page.title, place) else { if (a.stays) onOpen?.invoke(null, null) else if (a.checked == null) onDismiss(); a.onClick() } }, s.rowHeight, VelaTheme.styles.button.icon, s.avatar, s.rowAvatar,
                    Modifier.onPlaced { place = it }.clip(s.itemShape).background(if (a.page != null && a.page.title == open) VelaTheme.surfaces.field else Color.Transparent), source = source, wide = wide, before = onDismiss,
                )
            }
        }
        if (main != null) MainButton(main, onDismiss, Modifier.padding(top = s.padding))
    }
}
