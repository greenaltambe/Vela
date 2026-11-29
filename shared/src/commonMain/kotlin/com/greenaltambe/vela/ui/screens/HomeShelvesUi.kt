package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.items
import com.greenaltambe.vela.ui.components.ExpressiveChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.home.HomeFilter
import com.greenaltambe.vela.ui.components.ActionChip
import com.greenaltambe.vela.ui.components.ChipRow

/**
 * The row above Home. First a Filter button (what the loaded list is narrowed by: All videos, Unwatched, Under 10 min), then, with an account feed,
 * YouTube's own chips in YouTube's order (All, your custom feeds, topics, Live, ...), then the viewer's own feeds and "New feed", which also offers a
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
        item(key = "filter") { FilterButton(filter, onFilter) }
        for (c in row) {
            val isAll = c.kind == com.greenaltambe.vela.auth.HomeChipKind.ALL
            val open = own?.selected == null && (if (isAll) selected == null else selected == c.label)
            item(key = "c-${c.kind}-${c.label}") {
                ExpressiveChip(selected = open, label = c.label, onClick = { onSelect(if (isAll) null else c.label) }, modifier = Modifier.testTag("home.chip.${if (isAll) "ALL" else c.label}"))
            }
            if (open && youtube != null && c.feed != null) item(key = "c-edit") { ActionChip(com.greenaltambe.vela.ui.theme.AppIcons.edit, "Edit", { youtube.onEdit(c) }, Modifier.testTag("home.chip.edit")) }
        }
        if (own != null) {
            for (f in own.feeds) {
                item(key = "own-${f.id}") { ExpressiveChip(own.selected == f.id, f.name, { own.onOpen(f.id) }, Modifier.testTag("home.feed.${f.id}")) }
                if (own.selected == f.id) item(key = "own-edit") { ActionChip(com.greenaltambe.vela.ui.theme.AppIcons.edit, "Edit", { own.onEdit(f) }, Modifier.testTag("home.feed.edit")) }
            }
            item(key = "own-new") { NewFeedChip(own.onNew, youtube?.onNew) }
        }
    }
}

/** "New feed": straight to a feed of one's own, or, where the account can have one, first asking which kind. */
@Composable
private fun NewFeedChip(onOwn: () -> Unit, onYouTube: (() -> Unit)?) {
    var asking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        ActionChip(com.greenaltambe.vela.ui.theme.AppIcons.add, "New feed", { if (onYouTube == null) onOwn() else asking = true }, Modifier.testTag("home.feed.new"))
        if (onYouTube != null) androidx.compose.material3.DropdownMenu(expanded = asking, onDismissRequest = { asking = false }) {
            @Composable fun choice(title: String, detail: String, tag: String, action: () -> Unit) = androidx.compose.material3.DropdownMenuItem(
                text = {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.material3.Text(title)
                        androidx.compose.material3.Text(detail, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                onClick = { asking = false; action() }, modifier = Modifier.testTag(tag),
            )
            choice("On YouTube", "Describe it; YouTube picks the videos", "home.feed.new.youtube", onYouTube)
            choice("On this device", "Your own rules", "home.feed.new.own", onOwn)
        }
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
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        ExpressiveChip(selected = filter != HomeFilter.ALL, label = if (filter == HomeFilter.ALL) "Filter" else filter.label, onClick = { open = true }, modifier = Modifier.testTag("home.filter"), icon = com.greenaltambe.vela.ui.theme.AppIcons.tune)
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (f in FILTER_CHOICES) androidx.compose.material3.DropdownMenuItem(
                text = { androidx.compose.material3.Text(if (f == HomeFilter.ALL) "All videos" else f.label) },
                trailingIcon = { if (f == filter) androidx.compose.material3.Icon(com.greenaltambe.vela.ui.theme.AppIcons.check, null) },
                onClick = { onFilter(f); open = false }, modifier = Modifier.testTag("home.filter.${f.name}"),
            )
        }
    }
}

private val FILTER_CHOICES = listOf(HomeFilter.ALL, HomeFilter.UNWATCHED, HomeFilter.SHORT)

/** Incognito: Home leaves out everything built from the viewer's own viewing, so it says why it is nearly empty and where to go. */
@androidx.compose.runtime.Composable
internal fun IncognitoHomeCard(onSearch: () -> Unit, onExplore: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth().padding(horizontal = com.greenaltambe.vela.ui.theme.Spacing.gutter, vertical = com.greenaltambe.vela.ui.theme.Spacing.md)
            .clip(androidx.compose.material3.MaterialTheme.shapes.large)
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(com.greenaltambe.vela.ui.theme.Spacing.md).testTag("home.incognito"),
        verticalArrangement = Arrangement.spacedBy(com.greenaltambe.vela.ui.theme.Spacing.sm),
    ) {
        androidx.compose.material3.Text("You are incognito", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        androidx.compose.material3.Text(
            "Your usual videos and channels are not shown here. Search for something, or browse Explore.",
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(com.greenaltambe.vela.ui.theme.Spacing.sm)) {
            androidx.compose.material3.Button(onClick = onSearch, modifier = Modifier.testTag("home.incognito.search")) { androidx.compose.material3.Text("Search") }
            androidx.compose.material3.TextButton(onClick = onExplore, modifier = Modifier.testTag("home.incognito.explore")) { androidx.compose.material3.Text("Browse Explore") }
        }
    }
}

/** What takes the place of the feed when nobody is signed in: Home's own shelves stay, and this says where the feed would come from. */
@Composable
internal fun SignInCard(onSignIn: () -> Unit, onExplore: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth().padding(horizontal = com.greenaltambe.vela.ui.theme.Spacing.gutter, vertical = com.greenaltambe.vela.ui.theme.Spacing.md)
            .clip(androidx.compose.material3.MaterialTheme.shapes.large)
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(com.greenaltambe.vela.ui.theme.Spacing.md).testTag("home.signin"),
        verticalArrangement = Arrangement.spacedBy(com.greenaltambe.vela.ui.theme.Spacing.sm),
    ) {
        androidx.compose.material3.Text("Your feed comes from your YouTube account", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        androidx.compose.material3.Text(
            "Sign in to see what YouTube recommends for you. Until then Home shows what Vela can build from your history and subscriptions.",
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(com.greenaltambe.vela.ui.theme.Spacing.sm)) {
            androidx.compose.material3.Button(onClick = onSignIn, modifier = Modifier.testTag("home.signin.button")) { androidx.compose.material3.Text("Sign in") }
            androidx.compose.material3.TextButton(onClick = onExplore, modifier = Modifier.testTag("home.signin.explore")) { androidx.compose.material3.Text("Browse Explore") }
        }
    }
}
