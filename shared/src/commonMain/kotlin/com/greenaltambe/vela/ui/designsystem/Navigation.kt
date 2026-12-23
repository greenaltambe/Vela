package com.greenaltambe.vela.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import com.greenaltambe.vela.ui.theme.Accent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.NavTab
import com.greenaltambe.vela.ui.components.NavEntry
import com.greenaltambe.vela.ui.components.WithDot
import com.greenaltambe.vela.ui.components.icon
import com.greenaltambe.vela.ui.components.spoken
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.nav.AnimatedNavIcon
import com.greenaltambe.vela.ui.nav.BarBackdrop
import com.greenaltambe.vela.ui.nav.frostedArea
import com.greenaltambe.vela.ui.nav.holdsClicks
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.floatingShadow

/** How a bar's names are shown: a name is always whole or not there at all. */
private enum class Names { ALL, CHOSEN, NONE }

@Composable
private fun barLabelStyle(chosen: Boolean): TextStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = if (chosen) FontWeight.Bold else FontWeight.SemiBold)

/**
 * The navigation of a phone or a narrow window, with at most five tabs. Along the edge of the screen, or [floating] over the page with one [detached] button
 * beside it. When the names do not fit under the icons, as with very large text, the full bar names the chosen tab only and the floating bar none; screen
 * readers always get them. The bar keeps clear of the system's own buttons by itself.
 */
@Composable
fun VelaBottomBar(
    entries: List<NavEntry>, selected: NavTab?, onSelect: (NavTab) -> Unit, modifier: Modifier = Modifier, showLabels: Boolean = true, animateIcons: Boolean = true,
    floating: Boolean = false, detached: NavEntry? = null,
    /** See-through, with the page behind it blurred where there is a [backdrop] to take it from. */
    translucent: Boolean = false, backdrop: BarBackdrop? = null,
    /** What a tap on the chosen tab does, for screen readers; null when it only goes to the top of the page. */
    chosenAction: (NavTab) -> String? = { null },
    /** What the floating bar fades into, so that it stands on the page's own colour. */
    ground: Color = VelaTheme.surfaces.page,
) = BoxWithConstraints(modifier.fillMaxWidth().testTag(ComponentIds.BOTTOM_NAV)) {
    // A blur that is added to a bar already on screen hangs the Haze library, so the bar is made anew when that changes.
    key(translucent, floating) { Bar(entries, selected, onSelect, showLabels, animateIcons, floating, detached, translucent, backdrop, chosenAction, ground) }
}

@Composable
private fun BoxWithConstraintsScope.Bar(
    entries: List<NavEntry>, selected: NavTab?, onSelect: (NavTab) -> Unit, showLabels: Boolean, animateIcons: Boolean, floating: Boolean, detached: NavEntry?,
    translucent: Boolean, backdrop: BarBackdrop?, chosenAction: (NavTab) -> String?, ground: Color,
) {
    val s = VelaTheme.styles.bottomBar
    val surfaces = VelaTheme.surfaces
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val label = barLabelStyle(true)
    val sizes = remember(entries, label, density) { entries.map { measurer.measure(it.label, label, maxLines = 1).size } }
    val widest = with(density) { (sizes.maxOfOrNull { it.width } ?: 0).toDp() }
    val nameHeight = with(density) { (sizes.maxOfOrNull { it.height } ?: 0).toDp() }
    val withNames = s.marker.height + NAME_GAP + nameHeight

    val item: @Composable RowScope.(NavEntry, Names, Boolean) -> Unit = { e, names, roomForNames ->
        val chosen = e.tab == selected
        val named = names == Names.ALL || (names == Names.CHOSEN && chosen)
        BarItem(
            e, chosen, named, beside = names == Names.CHOSEN, large = !roomForNames, animate = animateIcons, onClick = { onSelect(e.tab) }, action = if (chosen) chosenAction(e.tab) else null,
            modifier = (if (names == Names.CHOSEN && !chosen) Modifier.width(s.target) else Modifier.weight(1f)).testTag("nav.tab.${e.tab.name}"),
        )
    }

    if (!floating) {
        val tabWidth = (maxWidth - s.sidePadding * 2) / entries.size.coerceAtLeast(1)
        // Beside its icon a name has what the other tabs leave.
        val besideRoom = maxWidth - s.sidePadding * 2 - s.target * (entries.size - 1) - s.largeIcon - ICON_GAP - MARGIN_BESIDE * 2
        val fits = widest <= tabWidth - NAME_MARGIN
        val names = when { !showLabels -> Names.NONE; fits -> Names.ALL; selected != null && widest <= besideRoom -> Names.CHOSEN; else -> Names.NONE }
        val look = if (translucent) Modifier.frostedArea(backdrop, surfaces.bottomBar, edge = surfaces.cardOutline, edgeAtBottom = false)
            else Modifier.background(surfaces.bottomBar).drawWithContent { drawContent(); drawRect(surfaces.cardOutline, size = Size(size.width, 1.dp.toPx())) }
        Row(
            Modifier.fillMaxWidth().then(look).holdsClicks().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))
                .height(if (names == Names.ALL) maxOf(s.height, withNames + NAME_MARGIN * 2) else s.height).padding(horizontal = s.sidePadding),
            verticalAlignment = Alignment.CenterVertically,
        ) { entries.forEach { item(it, names, !showLabels || fits) } }
        return
    }

    val narrow = maxWidth < s.narrow
    val margin = if (narrow) s.narrowMargin else s.margin
    val gap = if (narrow) s.narrowGap else s.gap
    val count = entries.size.coerceAtLeast(1)
    val room = maxWidth - margin * 2
    // The marker is as tall as the pill but for the inset, so the two curves run side by side; its places do not touch each other.
    fun tab(height: Dp) = minOf((room - (if (detached != null) gap + height else 0.dp)) / count, s.maxTab)
    fun marker(height: Dp) = (tab(height) * count - s.inset * 2 - s.apart * (count - 1)) / count
    val tall = maxOf(s.namedPillHeight, s.namedIcon + nameHeight + NAME_GAP + (s.inset + NAME_MARGIN) * 2)
    val fits = widest <= marker(tall) - s.nameRoom
    val named = showLabels && fits
    val height = if (named) tall else s.pillHeight
    val tab = tab(height)
    val chosenSize = DpSize(marker(height), height - s.inset * 2)
    val icon = when { named -> s.namedIcon; showLabels -> s.largeIcon; else -> s.icon }
    val markerAt = { i: Float -> if (count < 2) (tab - chosenSize.width) / 2 else s.inset + (tab * count - s.inset * 2 - chosenSize.width) * i / (count - 1) }
    val look: @Composable () -> Modifier = {
        val outline = Modifier.border(s.outline, surfaces.cardOutline, s.shape)
        if (translucent) Modifier.clip(s.shape).frostedArea(backdrop, surfaces.floating).then(outline) else Modifier.floatingShadow(s.shadow, s.shape).background(surfaces.floating, s.shape).then(outline)
    }
    // The page fades out under the bar, so that no half-covered line of text runs along its edges. Through glass it is meant to be seen.
    val fade = if (translucent) Modifier else Modifier.background(Brush.verticalGradient(0f to ground.copy(alpha = 0f), FADE_END to ground.copy(alpha = FADE)))
    // The accents, or a soft tint in a scheme that keeps the bar quiet.
    val marking: Brush = Accent.look?.fillBrush ?: SolidColor(surfaces.chosen)
    // Clear of the line of gesture navigation, as of the system's buttons.
    val below = if (WindowInsets.navigationBars.getBottom(density) > 0) s.gap else s.margin
    Row(
        Modifier.fillMaxWidth().then(fade).windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)).padding(start = margin, end = margin, bottom = below).height(height),
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
    ) {
        Box(Modifier.width(tab * count).fillMaxHeight().then(look()).holdsClicks().testTag("nav.pill")) {
            val at = entries.indexOfFirst { it.tab == selected }
            val motion = LocalMotion.current
            val place = remember { Animatable(at.coerceAtLeast(0).toFloat()) }
            val shown by tintShown(at >= 0)
            // It moves with the page, in the same time. Coming back from the detached button there is nothing to slide from, so it fades in where it belongs.
            LaunchedEffect(at) { if (at >= 0) { if (motion.reduced || shown == 0f) place.snapTo(at.toFloat()) else place.animateTo(at.toFloat(), VelaMotion.tween(motion)) } }
            if (at >= 0 || shown > 0f) Box(
                Modifier.offset { IntOffset(markerAt(place.value).roundToPx(), s.inset.roundToPx()) }.size(chosenSize).graphicsLayer { alpha = shown }.background(marking, s.shape).testTag("nav.marker"),
            )
            Row(Modifier.fillMaxSize()) {
                entries.forEachIndexed { i, e ->
                    val lean = markerAt(i.toFloat()) + chosenSize.width / 2 - tab * i - tab / 2
                    FloatingItem(e, e.tab == selected, named, icon, chosenSize, animateIcons, { onSelect(e.tab) }, if (e.tab == selected) chosenAction(e.tab) else null, Modifier.weight(1f).testTag("nav.tab.${e.tab.name}"), lean)
                }
            }
        }
        if (detached != null) {
            val chosen = detached.tab == selected
            val size = DpSize(chosenSize.height, chosenSize.height)
            Box(Modifier.width(height).fillMaxHeight().then(look()).testTag("nav.detached"), contentAlignment = Alignment.Center) {
                val shown by tintShown(chosen)
                Box(Modifier.size(size).graphicsLayer { alpha = shown }.background(marking, s.shape))
                FloatingItem(detached, chosen, false, if (named) s.icon else icon, size, animateIcons, { onSelect(detached.tab) }, if (chosen) chosenAction(detached.tab) else null, Modifier.fillMaxSize().testTag("nav.tab.${detached.tab.name}"))
            }
        }
    }
}

/** A button's icon, outlined or filled, with its dot. Without a visible name it is [described] for screen readers. */
@Composable
private fun EntryIcon(entry: NavEntry, chosen: Boolean, animate: Boolean, described: String?, tint: Color, modifier: Modifier) =
    WithDot(entry.dot) { AnimatedNavIcon(chosen, animate, described, tint, modifier) { on -> entry.icon(on) } }

/** How much of the tint behind the chosen tab shows: it fades where it cannot slide. */
@Composable
private fun tintShown(chosen: Boolean): State<Float> = animateFloatAsState(if (chosen) 1f else 0f, VelaMotion.tween(LocalMotion.current, VelaMotion.Level.QUICK), label = "tint")

/**
 * One tab of the floating bar. The bar draws the marker behind the chosen one; [lean] moves what the tab shows to the middle of its marker. A finger on it makes
 * its icon a little smaller and draws no patch of its own, so the chosen tab's is the only one in the bar. A mouse or the keyboard on it shows a tint.
 */
@Composable
private fun FloatingItem(
    entry: NavEntry, chosen: Boolean, named: Boolean, icon: Dp, marker: DpSize, animate: Boolean, onClick: () -> Unit, action: String?, modifier: Modifier, lean: Dp = 0.dp,
) {
    val presses = remember { MutableInteractionSource() }
    val motion = LocalMotion.current
    val tint by animateColorAsState(if (chosen) Accent.look?.onFill ?: MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "tab colour")
    val pressed by presses.collectIsPressedAsState()
    val hovered by presses.collectIsHoveredAsState()
    val focused by presses.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (pressed) VelaMotion.ICON_PRESS_SCALE else 1f, VelaMotion.tween(motion, VelaMotion.Level.PRESS), label = "pressed")
    val pointed = if (!pressed && (focused || (hovered && !chosen))) Modifier.background(VelaTheme.surfaces.chosen, VelaTheme.styles.bottomBar.shape) else Modifier
    Box(modifier.pressable(chosen, presses, onClick, action), contentAlignment = Alignment.Center) {
        Column(
            Modifier.offset(x = lean).requiredSize(marker).then(pointed).graphicsLayer { scaleX = scale; scaleY = scale },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            EntryIcon(entry, chosen, animate, if (named) null else entry.spoken, tint, Modifier.size(icon))
            if (named) { Spacer(Modifier.height(NAME_GAP)); BarName(entry.label, chosen, tint) }
        }
    }
}

private fun Modifier.pressable(chosen: Boolean, presses: MutableInteractionSource, onClick: () -> Unit, action: String?): Modifier =
    fillMaxHeight().selectable(chosen, presses, null, role = Role.Tab, onClick = onClick).then(if (action == null) Modifier else Modifier.semantics { onClick(label = action) { onClick(); true } })

/** One tab: its icon on a filled pill when it is chosen, the name under it, or [beside] it within the pill. */
@Composable
private fun BarItem(entry: NavEntry, chosen: Boolean, named: Boolean, beside: Boolean, large: Boolean, animate: Boolean, onClick: () -> Unit, action: String?, modifier: Modifier) {
    val s = VelaTheme.styles.bottomBar
    val c = MaterialTheme.colorScheme
    val presses = remember { MutableInteractionSource() }
    val fill: Brush = if (chosen) Accent.brush else SolidColor(Color.Transparent)
    val icon = if (large) s.largeIcon else s.icon
    val tint = if (chosen) Accent.onBrush else c.onSurfaceVariant
    val marker = Modifier.clip(CircleShape).background(fill).indication(presses, ripple())
    Box(modifier.pressable(chosen, presses, onClick, action), contentAlignment = Alignment.Center) {
        if (beside) Row(marker.height(s.target).then(if (chosen) Modifier.fillMaxWidth() else Modifier.width(s.target)), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            EntryIcon(entry, chosen, animate, if (named) null else entry.spoken, tint, Modifier.size(icon))
            if (named) { Spacer(Modifier.width(ICON_GAP)); BarName(entry.label, true, Accent.onBrush) }
        } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NAME_GAP)) {
            Box(marker.then(if (large) Modifier.size(s.target) else Modifier.size(s.marker)), contentAlignment = Alignment.Center) {
                EntryIcon(entry, chosen, animate, if (named) null else entry.spoken, tint, Modifier.size(icon))
            }
            if (named) BarName(entry.label, chosen, if (chosen) c.onSurface else c.onSurfaceVariant)
        }
    }
}

@Composable
private fun BarName(text: String, chosen: Boolean, color: Color) = Text(text, Modifier.testTag("nav.label"), color = color, style = barLabelStyle(chosen), maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)

private val NAME_GAP = 3.dp

/** How much of the page is gone under the floating bar, and how far down that is reached. */
private const val FADE = 0.92f
private const val FADE_END = 0.7f
private val NAME_MARGIN = 4.dp
private val ICON_GAP = 8.dp
private val MARGIN_BESIDE = 8.dp

/** A row of the side bar that is not a tab: a page of the library, a playlist, the settings. */
class SideBarLink(val id: String, val label: String, val icon: ImageVector, val selected: Boolean = false, val onClick: () -> Unit)

/**
 * The navigation of a wide window, the same on a desktop, a tablet and a phone held sideways; only the height of its rows follows the device. Open, it has the
 * tabs with their names, then the viewer's [library]; folded, the tabs with small names, or icons alone when those do not fit. [footer] stays at the bottom, and
 * the rows above it scroll when the window is low. [onToggle] adds the button that folds it, where no bar above has one.
 */
@Composable
fun VelaSideBar(
    entries: List<NavEntry>, selected: NavTab?, collapsed: Boolean, onSelect: (NavTab) -> Unit, modifier: Modifier = Modifier, showLabels: Boolean = true, animateIcons: Boolean = true,
    library: List<SideBarLink> = emptyList(), footer: SideBarLink? = null, onToggle: (() -> Unit)? = null,
) {
    val s = VelaTheme.styles.sideBar
    val surfaces = VelaTheme.surfaces
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val small = barLabelStyle(true)
    val namesFit = remember(entries, footer?.label, small, density) {
        val room = with(density) { (s.foldedWidth - s.padding * 2).toPx() }
        (entries.map { it.label } + listOfNotNull(footer?.label)).all { measurer.measure(it, small, maxLines = 1).size.width <= room }
    }
    val smallNames = showLabels && namesFit
    // With large text the open bar grows until its own names fit. A playlist's name may still be cut off.
    val full = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
    val besideName = (s.padding + s.rowPadding) * 2 + s.icon + VelaTheme.spacing.md
    val openWidth = remember(entries, footer?.label, full, density, besideName, s) {
        val name = (entries.map { it.fullLabel } + listOfNotNull(footer?.label)).maxOfOrNull { measurer.measure(it, full, maxLines = 1).size.width } ?: 0
        (with(density) { name.toDp() } + besideName + 1.dp).coerceIn(s.width, s.maxWidth)
    }
    val row: @Composable (String, Boolean, String, () -> Unit, @Composable (Color, String?) -> Unit) -> Unit = { tag, chosen, name, onClick, icon ->
        if (collapsed) FoldedRow(tag, chosen, name.takeIf { smallNames }, onClick) { icon(it, if (smallNames) null else name) }
        else OpenRow(tag, chosen, name, onClick) { icon(it, null) }
    }
    Column(
        modifier.testTag(ComponentIds.SIDE_RAIL).fillMaxHeight().background(surfaces.sideBar).sideBarEdge()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)).width(if (collapsed) s.foldedWidth else openWidth).padding(s.padding),
        verticalArrangement = Arrangement.spacedBy(s.gap),
    ) {
        if (onToggle != null) IconButton(onToggle, Modifier.padding(start = if (collapsed) (s.foldedWidth - s.padding * 2 - VelaTheme.styles.target) / 2 else 0.dp).testTag("rail.toggle")) {
            Icon(AppIcons.menu, if (collapsed) "Open the side bar" else "Fold the side bar")
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(s.gap)) {
            entries.forEach { e ->
                val chosen = e.tab == selected
                row("rail.tab.${e.tab.name}", chosen, if (collapsed) e.label else e.fullLabel, { onSelect(e.tab) }) { tint, described -> EntryIcon(e, chosen, animateIcons, if (described == null) null else e.spoken, tint, Modifier.size(s.icon)) }
            }
            if (!collapsed && library.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(horizontal = s.rowPadding, vertical = VelaTheme.spacing.sm), color = surfaces.cardOutline)
                library.forEach { l -> row("rail.link.${l.id}", l.selected, l.label, l.onClick) { tint, _ -> Icon(l.icon, null, Modifier.size(s.icon), tint) } }
            }
        }
        footer?.let { l -> row("rail.link.${l.id}", l.selected, l.label, l.onClick) { tint, described -> Icon(l.icon, described, Modifier.size(s.icon), tint) } }
    }
}

@Composable
private fun sideRow(tag: String, chosen: Boolean, onClick: () -> Unit): Modifier =
    Modifier.fillMaxWidth().clip(VelaTheme.styles.sideBar.shape).background(if (chosen) VelaTheme.surfaces.sideBarSelected else Color.Transparent).selectable(chosen, role = Role.Tab, onClick = onClick).testTag(tag)

@Composable
private fun OpenRow(tag: String, chosen: Boolean, name: String, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    val s = VelaTheme.styles.sideBar
    val ink = MaterialTheme.colorScheme.onSurface
    Row(sideRow(tag, chosen, onClick).heightIn(min = s.rowHeight).padding(horizontal = s.rowPadding), horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.md), verticalAlignment = Alignment.CenterVertically) {
        icon(ink)
        Text(name, Modifier.testTag("nav.label"), ink, style = MaterialTheme.typography.bodyMedium, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FoldedRow(tag: String, chosen: Boolean, name: String?, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        sideRow(tag, chosen, onClick).heightIn(min = VelaTheme.styles.sideBar.foldedRowHeight).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NAME_MARGIN, Alignment.CenterVertically),
    ) {
        icon(ink)
        if (name != null) BarName(name, chosen, ink)
    }
}

/** The thin line where the side bar ends and the page begins, next to their two shades. */
@Composable
private fun Modifier.sideBarEdge(): Modifier {
    val line = VelaTheme.surfaces.cardOutline
    return drawWithContent {
        drawContent()
        val w = 1.dp.toPx()
        drawRect(line, Offset(if (layoutDirection == LayoutDirection.Ltr) size.width - w else 0f, 0f), Size(w, size.height))
    }
}
