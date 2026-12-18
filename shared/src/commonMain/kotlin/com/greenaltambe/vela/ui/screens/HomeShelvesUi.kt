package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.greenaltambe.vela.home.HomeFilter
import com.greenaltambe.vela.ui.components.ChipRow
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaCard
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaMenu
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * The row above Home. With an account feed YouTube's own chips in YouTube's order (All, your custom feeds, topics, Live, ...), with the Filter menu after
 * All (what the loaded list is narrowed by: All videos, Unwatched, Under 10 min), then the viewer's own feeds and "New feed", which also offers a
 * feed on YouTube where the account can have one (YouTube's own "create" chip is not drawn). An open custom feed has "Edit" beside it. A chip that
 * answered with nothing is left out for the rest of the session.
 */
@Composable
internal fun HomeChips(
    chips: List<com.greenaltambe.vela.auth.HomeChip>, selected: String?, onSelect: (String?) -> Unit, withChips: Boolean,
    filter: HomeFilter, onFilter: (HomeFilter) -> Unit, hidden: Set<String>, modifier: Modifier = Modifier, own: OwnFeedChips? = null,
    youtube: YouTubeFeedChips? = null,
) {
    val shown = chips.filter { it.kind != com.greenaltambe.vela.auth.HomeChipKind.CREATE_CUSTOM_FEED && it.label !in hidden }
    // Before the chips have loaded (or if YouTube sent none) the feed itself is still there as "All".
    val all = com.greenaltambe.vela.auth.HomeChip("All", null, true, com.greenaltambe.vela.auth.HomeChipKind.ALL)
    val row = when {
        // Without YouTube's chips, "All" is only needed as the way back from a feed of one's own.
        !withChips -> if (own?.feeds.isNullOrEmpty()) emptyList() else listOf(all)
        shown.any { it.kind == com.greenaltambe.vela.auth.HomeChipKind.ALL } -> shown
        else -> listOf(all) + shown
    }
    ChipRow(modifier.fillMaxWidth().testTag("home.chips"), bleed = false) {
        // After "All", which is where a thumb expects to find the way back; first where there is no All.
        if (row.isEmpty()) item(key = "filter") { FilterButton(filter, onFilter) }
        for (c in row) {
            val isAll = c.kind == com.greenaltambe.vela.auth.HomeChipKind.ALL
            val open = own?.selected == null && (if (isAll) selected == null else selected == c.label)
            item(key = "c-${c.kind}-${c.label}") {
                VelaChip(c.label, open, { onSelect(if (isAll) null else c.label) }, Modifier.testTag("home.chip.${if (isAll) "ALL" else c.label}"))
            }
            if (isAll) item(key = "filter") { FilterButton(filter, onFilter) }
            if (open && youtube != null && c.feed != null) item(key = "c-edit") { VelaChip("Edit", false, { youtube.onEdit(c) }, Modifier.testTag("home.chip.edit"), AppIcons.edit) }
        }
        if (own != null) {
            for (f in own.feeds) {
                item(key = "own-${f.id}") { VelaChip(f.name, own.selected == f.id, { own.onOpen(f.id) }, Modifier.testTag("home.feed.${f.id}")) }
                if (own.selected == f.id) item(key = "own-edit") { VelaChip("Edit", false, { own.onEdit(f) }, Modifier.testTag("home.feed.edit"), AppIcons.edit) }
            }
            item(key = "own-new") { NewFeedChip(own.onNew, youtube?.onNew) }
        }
    }
}

/** "New feed": straight to a feed of one's own, or, where the account can have one, first asking which kind. */
@Composable
private fun NewFeedChip(onOwn: () -> Unit, onYouTube: (() -> Unit)?) {
    var asking by remember { mutableStateOf(false) }
    Box {
        VelaChip("New feed", false, { if (onYouTube == null) onOwn() else asking = true }, Modifier.testTag("home.feed.new"), AppIcons.add)
        if (onYouTube != null) VelaMenu(asking, { asking = false }, listOf(
            VelaAction("On YouTube", supporting = "Describe it; YouTube picks the videos", tag = "home.feed.new.youtube", onClick = onYouTube),
            VelaAction("On this device", supporting = "Your own rules", tag = "home.feed.new.own", onClick = onOwn),
        ))
    }
}

/** What the row can ask about YouTube's custom feeds; [onNew] is null where the account cannot make one now. */
internal class YouTubeFeedChips(val onNew: (() -> Unit)?, val onEdit: (com.greenaltambe.vela.auth.HomeChip) -> Unit)

/** The viewer's own feeds in the chip row: which one is open (null = none) and what the row can ask for. */
internal class OwnFeedChips(
    val feeds: List<com.greenaltambe.vela.feed.LocalFeed>, val selected: String?, val onOpen: (String) -> Unit, val onNew: () -> Unit,
    val onEdit: (com.greenaltambe.vela.feed.LocalFeed) -> Unit,
)

/** Narrows the loaded list; it applies on top of whichever chip is open. */
@Composable
private fun FilterButton(filter: HomeFilter, onFilter: (HomeFilter) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        VelaChip(if (filter == HomeFilter.ALL) "Filter" else filter.label, filter != HomeFilter.ALL, { open = true }, Modifier.testTag("home.filter"), opensMenu = true)
        VelaMenu(open, { open = false }, FILTER_CHOICES.map { f -> VelaAction(if (f == HomeFilter.ALL) "All videos" else f.label, selected = f == filter, tag = "home.filter.${f.name}") { onFilter(f) } })
    }
}

private val FILTER_CHOICES = listOf(HomeFilter.ALL, HomeFilter.UNWATCHED, HomeFilter.SHORT)

/** Incognito: Home leaves out everything built from the viewer's own viewing, so it says why it is nearly empty and where to go. */
@Composable
internal fun IncognitoHomeCard(onSearch: () -> Unit, onExplore: () -> Unit, modifier: Modifier = Modifier) = NoticeCard(
    "You are incognito", "Your usual videos and channels are not shown here. Search for something, or browse Explore.", modifier.testTag("home.incognito"),
    VelaAction("Search", tag = "home.incognito.search", onClick = onSearch), VelaAction("Browse Explore", tag = "home.incognito.explore", onClick = onExplore),
)

/** What takes the place of the feed when nobody is signed in: Home's own shelves stay, and this says where the feed would come from. */
@Composable
internal fun SignInCard(onSignIn: () -> Unit, onExplore: () -> Unit, modifier: Modifier = Modifier) = NoticeCard(
    "Your feed comes from your YouTube account", "Sign in to see what YouTube recommends for you. Until then Home shows what Vela can build from your history and subscriptions.", modifier.testTag("home.signin"),
    VelaAction("Sign in", tag = "home.signin.button", onClick = onSignIn), VelaAction("Browse Explore", tag = "home.signin.explore", onClick = onExplore),
)

/** What Home has to say in the place of videos, with what to do about it. The buttons go under each other when the text is large. */
@Composable
private fun NoticeCard(title: String, text: String, modifier: Modifier, first: VelaAction, second: VelaAction) = VelaCard(modifier.padding(vertical = VelaTheme.spacing.sm)) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
        VelaButton(first.label, first.onClick, Modifier.testTag(first.tag!!))
        VelaButton(second.label, second.onClick, Modifier.testTag(second.tag!!), ButtonKind.TEXT)
    }
}
