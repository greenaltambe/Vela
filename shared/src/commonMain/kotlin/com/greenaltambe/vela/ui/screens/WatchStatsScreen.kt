@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.EmptyState
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.settings.SettingsScaffold
import com.greenaltambe.vela.ui.settings.segmentedItemColors
import com.greenaltambe.vela.ui.settings.settingsSection
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.wellbeing.WatchStats
import com.greenaltambe.vela.wellbeing.formatWatchTime
import com.greenaltambe.vela.wellbeing.watchStats

/** What the statistics page shows, read off the main thread: the numbers and a name for each top channel. */
private class StatsView(val stats: WatchStats, val channelNames: Map<String, String>)

/**
 * Watch statistics (W15 in docs/WELLBEING.md): this week's time per day, today, the week against the one before, late nights and the channels
 * watched most. Everything comes from this device's watch history and stays here; channel names come from what Vela already holds (subscriptions,
 * the subscription feed), never from a request.
 */
@Composable
fun WatchStatsScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val now = services.clock.now()
    val offset = services.utcOffsetMinutes()
    val view = rememberAsync(services.activeId, first = { null as StatsView? }, compute = {
        val stats = watchStats(services.history.since(WatchStats.since(now, offset)), now, offset, incognitoMs = services.wellbeing.incognitoDays.all())
        val wanted = stats.topChannels.mapTo(HashSet()) { it.channelId }
        val names = HashMap<String, String>()
        services.subscriptions.all().forEach { if (it.channelId in wanted && it.name.isNotBlank()) names[it.channelId] = it.name }
        services.feed.entries.value.forEach { e -> val v = e.video; if (v.channelId in wanted && v.channelId !in names && v.channelName.isNotBlank()) names[v.channelId] = v.channelName }
        StatsView(stats, names)
    })
    SettingsScaffold("Watch statistics", modifier, onBack = { navigator.back() }, listTag = "stats.list") {
        settingsSection("about", "", listOf("about"), { it }) { _, shape ->
            InfoRow(
                if (services.isPrivate) "Incognito: these are the numbers of your ordinary history. Nothing watched here is added."
                else "From the watch history on this device; nothing is sent anywhere. Incognito time counts in the day totals, without its videos. A viewing counts on the day and hour it ended.",
                shape,
            )
        }
        val v = view ?: return@SettingsScaffold
        val s = v.stats
        if (s.isEmpty) {
            item(key = "empty") { EmptyState("Nothing watched in the last two weeks.", modifier = Modifier.testTag("stats.empty")) }
            return@SettingsScaffold
        }
        settingsSection("week", "This week", listOf("totals", "chart"), { it }) { row, shape ->
            Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                if (row == "totals") Totals(s, Modifier.padding(Spacing.md))
                else DayBars(s, Modifier.padding(Spacing.md))
            }
        }
        settingsSection("late", "Late at night", listOf("late"), { it }) { _, shape ->
            InfoRow(
                if (s.lateNightMs == 0L) "Nothing between ${WatchStats.LATE_START_HOUR}:00 and ${WatchStats.LATE_END_HOUR}:00 this week."
                else "${formatWatchTime(s.lateNightMs)} between ${WatchStats.LATE_START_HOUR}:00 and ${WatchStats.LATE_END_HOUR}:00 this week, on ${s.lateNights} ${if (s.lateNights == 1) "night" else "nights"}.",
                shape, Modifier.testTag("stats.late"),
            )
        }
        if (s.topChannels.isNotEmpty()) settingsSection("channels", "Watched most this week", s.topChannels, { it.channelId }) { c, shape ->
            val name = v.channelNames[c.channelId] ?: "A channel you are not subscribed to"
            SegmentedListItem(
                onClick = { navigator.push(Route.Channel(c.channelId, v.channelNames[c.channelId].orEmpty())) }, shapes = ListItemShapes(shape, shape, shape, shape, shape, shape), colors = segmentedItemColors(),
                leadingContent = { Avatar(name, size = 40.dp) },
                supportingContent = { Text("${c.videos} ${if (c.videos == 1) "video" else "videos"}", maxLines = 1) },
                trailingContent = { Text(formatWatchTime(c.watchedMs), style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.testTag("stats.channel"),
            ) { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun Totals(s: WatchStats, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Figure("Today", formatWatchTime(s.todayMs), null, Modifier.weight(1f).testTag("stats.today"))
        val change = when {
            s.previousWeekMs == 0L -> null
            s.weekMs >= s.previousWeekMs -> "${formatWatchTime(s.weekMs - s.previousWeekMs)} more than the week before"
            else -> "${formatWatchTime(s.previousWeekMs - s.weekMs)} less than the week before"
        }
        Figure("Last 7 days", formatWatchTime(s.weekMs), change, Modifier.weight(1f).testTag("stats.week"))
    }
}

@Composable
private fun Figure(label: String, value: String, note: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

/** One bar per day, oldest left; today's bar in the main colour, the others quieter. Each bar says its day and time to a screen reader. */
@Composable
private fun DayBars(s: WatchStats, modifier: Modifier = Modifier) {
    val most = s.days.maxOf { it.watchedMs }.coerceAtLeast(1L)
    Row(modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Bottom) {
        s.days.forEachIndexed { i, d ->
            val today = i == s.days.lastIndex
            Column(
                Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "${d.label}: ${formatWatchTime(d.watchedMs)}" }.testTag("stats.day"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val fraction = (d.watchedMs.toFloat() / most).coerceIn(0f, 1f)
                    if (d.watchedMs > 0) Box(
                        Modifier.fillMaxWidth().fillMaxHeight(fraction.coerceAtLeast(0.03f)).background(
                            if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                        ),
                    )
                }
                Text(d.label, style = MaterialTheme.typography.labelSmall, color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(top = Spacing.xs))
            }
        }
    }
}
