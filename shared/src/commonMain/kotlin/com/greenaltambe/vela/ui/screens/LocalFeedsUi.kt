package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.designsystem.VelaSwitchRow
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.feed.LocalFeed
import com.greenaltambe.vela.feed.LocalFeedSource
import com.greenaltambe.vela.feed.matchingChannels
import com.greenaltambe.vela.home.HomeFilter
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import com.greenaltambe.vela.ui.components.PrimaryButton
import com.greenaltambe.vela.ui.components.RefreshBox
import com.greenaltambe.vela.ui.components.SecondaryButton
import com.greenaltambe.vela.ui.components.VelaSearchField
import com.greenaltambe.vela.ui.components.VelaSheet
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing

/**
 * One of the viewer's own feeds in Home's place. What was loaded a moment ago is shown at once; changed rules, an old answer or a pull load again.
 * It goes through the same filters as every list, and Home's Filter button narrows it too.
 */
@Composable
internal fun LocalFeedPane(
    services: AppServices, navigator: Navigator, feed: LocalFeed, filter: HomeFilter, watched: Set<String>, store: HomeFeedStore?, onShowAll: () -> Unit,
    onEdit: () -> Unit, modifier: Modifier = Modifier,
) {
    val key = "${services.accounts.active.value.id}|${feed.id}"
    val kept = remember(key, feed) { store?.localList(key, feed, services.clock.now()) }
    var result by remember(key, feed) { mutableStateOf(kept) }
    var tick by remember(key, feed) { mutableStateOf(0) }
    var loading by remember(key, feed) { mutableStateOf(false) }
    LaunchedEffect(key, feed, tick) {
        if (tick == 0 && kept != null) return@LaunchedEffect
        loading = true
        val loaded = services.localFeedSource.load(feed)
        // A refresh that failed and found nothing leaves what was there.
        if (!(loaded.failed && loaded.videos.isEmpty() && result?.videos?.isNotEmpty() == true)) result = loaded
        if (!loaded.failed) store?.keepLocalList(key, feed, services.clock.now(), loaded)
        loading = false
    }
    val filtered = rememberFiltered(services, result?.videos.orEmpty(), DeArrowSurface.FEED)
    val shown = remember(filtered, filter, watched) { filtered.filter { filter.matches(it, watched) } }
    val current = result
    val state = when {
        current == null -> ListState.Loading
        shown.isNotEmpty() -> ListState.Ready
        current.videos.isEmpty() && current.failed -> ListState.Error("\"${feed.name}\" could not be loaded right now.") { tick++ }
        current.videos.isNotEmpty() && filter != HomeFilter.ALL -> ListState.Empty("Nothing here matches \"${filter.label}\".", "Show all", onAction = onShowAll)
        loading -> ListState.Loading
        else -> ListState.Empty("Nothing matches the rules of \"${feed.name}\" right now.", "Change the rules", onAction = onEdit)
    }
    RefreshBox(isRefreshing = loading && current != null, onRefresh = { tick++ }, modifier = modifier) {
        VideoCollection(services, navigator, shown, state, testTag = "home.localList", shortsFrom = com.greenaltambe.vela.ui.nav.ShortsFrom("Home", com.greenaltambe.vela.ui.nav.ShortsFrom.LIST), scrollToTopKey = key to filter, trailing = { v -> VideoMenu(services, v, sharedCard = true) }, sharedCards = true)
    }
}

private val NEWER = listOf(null to "Any time", 1 to "A day", 7 to "A week", 30 to "A month", 365 to "A year")
private val OLDER = listOf(null to "Any", 7 to "A week", 30 to "A month", 365 to "A year")

private enum class Picking { INCLUDE, EXCLUDE }

/**
 * Makes a feed (when [feed] is null) or changes one: its name and rules, its place among the chips, and Delete with Undo. Saving rules that could never
 * match, or a name that is blank or taken, says so instead of closing.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LocalFeedSheet(services: AppServices, feed: LocalFeed?, onDismiss: () -> Unit, onSaved: (LocalFeed) -> Unit, onDeleted: () -> Unit) {
    val store = services.localFeeds
    val toasts = LocalUndoToasts.current
    var draft by remember(feed?.id) { mutableStateOf(feed ?: LocalFeed(name = "")) }
    var words by remember(feed?.id) { mutableStateOf(feed?.words.orEmpty().joinToString(", ")) }
    var shortest by remember(feed?.id) { mutableStateOf(feed?.minMinutes?.toString().orEmpty()) }
    var longest by remember(feed?.id) { mutableStateOf(feed?.maxMinutes?.toString().orEmpty()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    fun rules() = draft.copy(words = words.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }, minMinutes = shortest.toIntOrNull(), maxMinutes = longest.toIntOrNull())
    VelaSheet(onDismiss, Modifier.testTag("feed.sheet")) {
        val pick = picking
        if (pick != null) {
            val chosen = if (pick == Picking.INCLUDE) draft.include else draft.exclude
            FeedChannels(services, if (pick == Picking.INCLUDE) "Only these channels" else "Never these channels", chosen, { picked ->
                draft = if (pick == Picking.INCLUDE) draft.copy(include = picked) else draft.copy(exclude = picked); problem = null
            }) { picking = null }
        } else Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(if (feed == null) "New feed" else "Edit feed", style = MaterialTheme.typography.headlineSmall)
            // The rules scroll; the buttons stay.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("feed.rules"), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(draft.name, { draft = draft.copy(name = it); problem = null }, singleLine = true, label = { Text("Name") }, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().testTag("feed.name"))
                OutlinedTextField(
                    words, { words = it; problem = null }, label = { Text("Search words") }, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().testTag("feed.words"),
                    supportingText = { Text("Separate with commas, up to ${LocalFeedSource.MAX_WORDS}. They are searched on YouTube. Empty: your subscriptions.") },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    MinutesField("At least (min)", shortest, { shortest = it; problem = null }, Modifier.weight(1f).testTag("feed.shortest"))
                    MinutesField("At most (min)", longest, { longest = it; problem = null }, Modifier.weight(1f).testTag("feed.longest"))
                }
                AgeChoice("Published within", NEWER, draft.newerThanDays, "feed.newer") { draft = draft.copy(newerThanDays = it); problem = null }
                AgeChoice("Older than", OLDER, draft.olderThanDays, "feed.older") { draft = draft.copy(olderThanDays = it); problem = null }
                com.greenaltambe.vela.ui.designsystem.VelaCardGroup {
                    VelaSwitchRow("Live now only", draft.liveOnly, { draft = draft.copy(liveOnly = it) }, Modifier.testTag("feed.live"))
                    VelaSwitchRow("Hide watched", draft.hideWatched, { draft = draft.copy(hideWatched = it) }, Modifier.testTag("feed.hideWatched"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = { picking = Picking.INCLUDE }, modifier = Modifier.weight(1f).testTag("feed.include")) { Text(if (draft.include.isEmpty()) "Only channels…" else "Only ${draft.include.size}", maxLines = 1) }
                    OutlinedButton(onClick = { picking = Picking.EXCLUDE }, modifier = Modifier.weight(1f).testTag("feed.exclude")) { Text(if (draft.exclude.isEmpty()) "Never channels…" else "Never ${draft.exclude.size}", maxLines = 1) }
                }
                if (feed != null) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text("Place in the row", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { store.move(feed.id, -1) }, modifier = Modifier.testTag("feed.earlier")) { Text("Earlier") }
                    TextButton(onClick = { store.move(feed.id, 1) }, modifier = Modifier.testTag("feed.later")) { Text("Later") }
                }
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("feed.problem")) }
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                if (feed != null) TextButton(
                    onClick = { val before = store.all(); store.delete(feed.id); onDeleted(); onDismiss(); toasts.show("${feed.name} deleted") { store.restore(before) } },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), modifier = Modifier.testTag("feed.delete"),
                ) { Icon(AppIcons.delete, null, Modifier.size(18.dp)); Text("  Delete") }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End)) {
                    SecondaryButton("Cancel", onDismiss)
                    PrimaryButton("Save", {
                        val next = rules()
                        val wrong = next.contradiction()
                        if (wrong != null) problem = wrong else {
                            val saved = store.save(next)
                            if (saved == null) problem = if (next.name.isBlank()) "Give the feed a name" else "There is already a feed with this name" else { onSaved(saved); onDismiss() }
                        }
                    }, modifier = Modifier.testTag("feed.save"))
                }
            }
        }
    }
}

@Composable
private fun MinutesField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value, { typed -> onChange(typed.filter { it.isDigit() }.take(4)) }, singleLine = true, label = { Text(label, maxLines = 1) }, shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgeChoice(title: String, choices: List<Pair<Int?, String>>, chosen: Int?, tag: String, onChoose: (Int?) -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            for ((days, label) in choices) FilterChip(selected = chosen == days, onClick = { onChoose(days) }, label = { Text(label) }, modifier = Modifier.testTag("$tag.${days ?: "any"}"))
        }
    }
}

/** The subscribed channels (and any already chosen), ticked or not. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeedChannels(services: AppServices, title: String, chosen: Set<String>, onChange: (Set<String>) -> Unit, onDone: () -> Unit) {
    val channels = remember {
        val subscribed = services.subscriptions.all()
        // A chosen channel that is no longer subscribed to stays in the list, so it can be unticked.
        val others = chosen.filter { id -> subscribed.none { it.channelId == id } }.map { Triple(it, it, null as String?) }
        (subscribed.map { Triple(it.channelId, it.name, it.avatarUrl) } + others).sortedWith(compareBy({ it.first !in chosen }, { it.second.lowercase() }))
    }
    var query by remember { mutableStateOf("") }
    val shown = remember(channels, query) { matchingChannels(channels, query) { it.second } }
    val focus = LocalFocusManager.current
    Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (channels.isEmpty()) Text("You are not subscribed to any channel yet.", style = MaterialTheme.typography.bodyMedium)
        else {
            VelaSearchField(query, { query = it }, onSubmit = { focus.clearFocus() }, modifier = Modifier.fillMaxWidth(), placeholder = "Search your channels", compact = true, tag = "feed.channelSearch")
            Box(Modifier.weight(1f, fill = false).height(320.dp).fillMaxWidth()) {
                LazyColumn(Modifier.testTag("feed.channels"), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    items(shown, key = { it.first }) { (id, name, avatar) ->
                        ChannelCheckRow(name, avatar, id in chosen, { onChange(if (id in chosen) chosen - id else chosen + id) }, Modifier.testTag("feed.channel.$id"))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.End) {
            PrimaryButton("Done", onDone, modifier = Modifier.testTag("feed.channelsDone"))
        }
    }
}
