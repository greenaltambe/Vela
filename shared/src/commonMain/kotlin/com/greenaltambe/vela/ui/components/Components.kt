package com.greenaltambe.vela.ui.components

import com.greenaltambe.vela.ui.theme.IconSlot
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithContent
import com.greenaltambe.vela.ui.theme.VelaTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.only
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.semantics.selected
import com.greenaltambe.vela.core.settings.NavTab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.ui.look.ComponentIds

/** Everything a card can say beyond the video itself. */
data class CardExtras(
    /** 0..1 of the video already watched, drawn as a thin bar along the thumbnail's bottom edge. */
    val watched: Float? = null,
    val downloaded: Boolean = false,
    /** Shown after the view count (RYD numbers). */
    val badge: String? = null,
)

/** Lets this item be [extra] wider than its parent on each side (it is centred over the parent): used to run a card through a list's side gutters. */
fun Modifier.bleed(extra: Dp): Modifier = this.layout { measurable, constraints ->
    val e = extra.roundToPx()
    val w = constraints.maxWidth + 2 * e
    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-e, 0) }
}

/** The channel's picture; until avatars are available it is the first letter on the surface colour. */
@Composable
fun Avatar(name: String, onClick: (() -> Unit)? = null, size: Dp = 36.dp, url: String? = null, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    Box(
        // The touch target is the full minimum size, but the press highlight is clipped to the circle (clip comes before clickable).
        Modifier.let { if (onClick != null) it.minimumInteractiveComponentSize() else it }
            .size(size).clip(shape).let { if (onClick != null) it.clickable(onClick = onClick) else it }.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) AsyncImage(url, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        else {
            // The letter belongs to the circle: larger text must not push it out.
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density)) { Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.bodyMedium, maxLines = 1) }
        }
    }
}

@Composable
fun ChannelRow(name: String, subtitle: String?, avatarUrl: String?, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = Spacing.minTouch).clip(MaterialTheme.shapes.medium).testTag(ComponentIds.CHANNEL_ROW).clickable(onClick = onClick).padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Avatar(name, url = avatarUrl, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}

/** What a tab shows in the bar and the rail. Labels are short enough for a 320 dp bar. */
data class NavEntry(val tab: NavTab, val label: String) {
    /** The name where there is room for it: the open side bar. */
    val fullLabel: String get() = if (tab == NavTab.SUBSCRIPTIONS) "Subscriptions" else label
}

fun navEntries(tabs: List<NavTab>) = tabs.map { NavEntry(it, when (it) {
    NavTab.HOME -> "Home"; NavTab.SHORTS -> "Shorts"; NavTab.SUBSCRIPTIONS -> "Subs"; NavTab.LIBRARY -> "Library"; NavTab.SEARCH -> "Search"; NavTab.DOWNLOADS -> "Downloads"; NavTab.EXPLORE -> "Explore"
}) }

@Composable
internal fun NavEntry.icon(selected: Boolean = false): ImageVector = when (tab) {
    NavTab.HOME -> AppIcons.of(IconSlot.HOME, selected)
    NavTab.SHORTS -> AppIcons.of(IconSlot.SHORTS, selected)
    NavTab.SUBSCRIPTIONS -> AppIcons.of(IconSlot.SUBSCRIPTIONS, selected)
    NavTab.LIBRARY -> AppIcons.of(IconSlot.LIBRARY, selected)
    NavTab.SEARCH -> AppIcons.search
    NavTab.DOWNLOADS -> AppIcons.of(IconSlot.DOWNLOAD, selected)
    NavTab.EXPLORE -> AppIcons.of(IconSlot.EXPLORE, selected)
}

/** One entry of a top bar's overflow menu. */
class MenuAction(val label: String, val onClick: () -> Unit)

/** True while a screen is drawn inside the right pane of the two-pane Settings: it has no Back arrow there (the list on the left is the way around). */
val LocalEmbeddedInPane = androidx.compose.runtime.compositionLocalOf { false }

/**
 * The bar at the top of every screen, the standard Material top app bar: back (when there is somewhere to go back to),
 * the title on one line, search, an overflow menu and the profile button. It takes the status-bar and display-cutout insets itself.
 * It has the same height on every page, and its title starts in line with the page under it.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelaTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    /** The bell: opens the notifications page; [unread] puts a dot on it. */
    onNotifications: (() -> Unit)? = null,
    unread: Boolean = false,
    menu: List<MenuAction> = emptyList(),
    actions: @Composable () -> Unit = {},
    /** The profile button (avatar), at the right end; shown only where there is no Back button. */
    profile: (@Composable () -> Unit)? = null,
    /** See-through: the bar paints no background of its own, its parent frosts the area behind it (the bar and what hangs under it are one surface). */
    translucent: Boolean = false,
    /** The "Region for content" code, shown small after the title: given where the title is the app's name. */
    region: String? = null,
) {
    val back = if (LocalEmbeddedInPane.current) null else onBack
    val colors = if (!translucent) androidx.compose.material3.TopAppBarDefaults.topAppBarColors()
        else androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent, scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent)
    TopAppBar(
        // Material starts the title 16 dp in; here it stands in line with the page under it.
        title = { Box(if (back != null) Modifier else Modifier.offset(x = Spacing.gutter - Spacing.md)) { TitleWithRegion(title, region) } },
        expandedHeight = VelaTheme.styles.topBar.height,
        modifier = modifier.testTag("topbar"),
        colors = colors,
        navigationIcon = { if (back != null) IconButton(onClick = back, modifier = Modifier.testTag("nav.back")) { Icon(AppIcons.back, "Back") } },
        actions = {
            actions()
            if (onSearch != null) {
                if (com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer) TopBarSearchField(onSearch, "", Modifier.width(360.dp).padding(end = Spacing.sm))
                else IconButton(onClick = onSearch, modifier = Modifier.testTag("nav.search")) { Icon(AppIcons.search, "Search") }
            }
            if (onNotifications != null) IconButton(onClick = onNotifications, modifier = Modifier.testTag("nav.notifications")) {
                androidx.compose.material3.BadgedBox(badge = { if (unread) androidx.compose.material3.Badge(Modifier.testTag("nav.notifications.unread"), containerColor = com.greenaltambe.vela.ui.theme.LocalSeekColor.current ?: MaterialTheme.colorScheme.error) }) {
                    Icon(AppIcons.of(IconSlot.NOTIFICATIONS, unread), if (unread) "Notifications, unread" else "Notifications")
                }
            }
            if (menu.isNotEmpty()) {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { open = true }, modifier = Modifier.testTag("nav.overflow")) { Icon(AppIcons.more, "More options") }
                    DropdownMenu(open, { open = false }) {
                        menu.forEach { a -> DropdownMenuItem(text = { Text(a.label, maxLines = 1) }, onClick = { open = false; a.onClick() }) }
                    }
                }
            }
            // Material ends its bar 4 dp from the edge; the button brings the rest of the margin.
            if (back == null && profile != null) Box(Modifier.padding(end = profileMargin() - Spacing.xs)) { profile() }
        },
    )
}


/** A bar's title with the region code raised beside it, as a website marks the country it is showing. */
@Composable
private fun TitleWithRegion(title: String, region: String?, style: androidx.compose.ui.text.TextStyle = androidx.compose.material3.LocalTextStyle.current) {
    if (region == null) { Text(title, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis); return }
    val name = com.greenaltambe.vela.core.settings.Settings.contentRegion.choices.firstOrNull { it.raw == region }?.label ?: region
    Row(verticalAlignment = Alignment.Top) {
        Text(title, Modifier.weight(1f, fill = false), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            region, Modifier.padding(start = 3.dp).testTag("topbar.region").semantics { contentDescription = "Region for content: $name" },
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
        )
    }
}

/** The main button: Material's expressive filled button (medium size, its shape morphs while pressed) with a text label. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = modifier.heightIn(min = ButtonDefaults.MediumContainerHeight), enabled = enabled,
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
    ) { Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** The quieter button next to a [PrimaryButton]: Material's expressive outlined button, same size. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SecondaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = modifier.heightIn(min = ButtonDefaults.MediumContainerHeight), enabled = enabled,
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
    ) { Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** A text button: Material's own. */
@Composable
fun LinkButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(onClick = onClick, modifier = modifier, enabled = enabled) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}


/**
 * The desktop top bar's search: a pill that opens the search page, which has the recent searches and the suggestions. The page's own field
 * takes the same place and grows from this one (see SearchScreen), so the bar seems to widen into the page.
 */
@Composable
private fun TopBarSearchField(onOpen: () -> Unit, text: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.height(40.dp).clip(CircleShape).background(cs.surfaceContainerHigh).clickable(onClickLabel = "Search", onClick = onOpen).padding(start = Spacing.md, end = Spacing.sm).testTag("nav.searchBar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text.ifBlank { "Search" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (text.isBlank()) cs.onSurfaceVariant else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // The hint that "/" opens search from anywhere, drawn like a keyboard key.
        Box(
            Modifier.padding(end = Spacing.sm).border(1.dp, cs.outlineVariant, MaterialTheme.shapes.extraSmall).padding(horizontal = 7.dp, vertical = 1.dp)
                .semantics { contentDescription = "Press slash to search" }.testTag("nav.searchHint"),
        ) { Text("/", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) }
        Icon(AppIcons.search, "Search")
    }
}


/** The room after the profile button that puts its picture, smaller than what can be pressed, at the page's margin. */
@Composable
private fun profileMargin(): Dp = VelaTheme.styles.topBar.let { it.endMargin - (Spacing.minTouch - it.avatar) / 2 }

/** The thin line a bar that is not see-through ends with. */
private fun Modifier.bottomLine(color: androidx.compose.ui.graphics.Color): Modifier = drawWithContent { drawContent(); val h = 1.dp.toPx(); drawRect(color, androidx.compose.ui.geometry.Offset(0f, size.height - h), androidx.compose.ui.geometry.Size(size.width, h)) }

/**
 * The desktop's top bar, on every page like a website's: the menu button (folds the side bar), the app's mark and name (to the Home page), the
 * search pill in the middle (opens the search page, which is where the suggestions and recent searches are), the bell and the profile.
 */
@Composable
fun DesktopTopBar(
    onToggleSideBar: () -> Unit, onHome: () -> Unit, onBack: (() -> Unit)?, showSearch: Boolean, onSearch: () -> Unit,
    unread: Boolean, onNotifications: () -> Unit, profile: @Composable () -> Unit, modifier: Modifier = Modifier, searchText: String = "", region: String? = null,
    /** Laid over the page: it paints no background of its own, and what is beneath it frosts the page. */
    translucent: Boolean = false,
    /** The live search pill of the desktop (see [DesktopSearchPill]); without it the pill only opens the search page. */
    searchPill: (@Composable (Modifier) -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    // Three places in one box (weights left gaps when the pill is capped): the menu and mark at the left edge, the pill in the middle of the bar, the bell and profile at the right edge.
    Box(modifier.fillMaxWidth().height(VelaTheme.styles.topBar.height).then(if (translucent) Modifier else Modifier.background(cs.background).bottomLine(VelaTheme.surfaces.cardOutline)).padding(start = Spacing.sm).testTag("topbar")) {
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.testTag("nav.back")) { Icon(AppIcons.back, "Back") }
            IconButton(onClick = onToggleSideBar, modifier = Modifier.testTag("rail.toggle")) { Icon(AppIcons.menu, "Show or hide the navigation") }
            Row(
                Modifier.clip(CircleShape).clickable(onClickLabel = "Home", onClick = onHome).padding(horizontal = Spacing.sm, vertical = Spacing.xs).testTag("topbar.logo"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                com.greenaltambe.vela.ui.look.VelaMark(size = 30.dp)
                TitleWithRegion("Vela", region, style = MaterialTheme.typography.titleLarge)
            }
        }
        if (showSearch) searchPill?.invoke(Modifier.align(Alignment.Center).fillMaxWidth(0.42f).widthIn(min = 200.dp, max = 560.dp)) ?: TopBarSearchField(onSearch, searchText, Modifier.align(Alignment.Center).fillMaxWidth(0.42f).widthIn(min = 200.dp, max = 560.dp))
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onNotifications, modifier = Modifier.testTag("nav.notifications")) {
                androidx.compose.material3.BadgedBox(badge = { if (unread) androidx.compose.material3.Badge(Modifier.testTag("nav.notifications.unread"), containerColor = com.greenaltambe.vela.ui.theme.LocalSeekColor.current ?: cs.error) }) {
                    Icon(AppIcons.of(IconSlot.NOTIFICATIONS, unread), if (unread) "Notifications, unread" else "Notifications")
                }
            }
            Box(Modifier.padding(end = profileMargin())) { profile() }
        }
    }
}
