package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.theme.IconSlot
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.PagedList
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.extractor.videoPagedList
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import com.greenaltambe.vela.ui.components.HScrollRow
import com.greenaltambe.vela.ui.designsystem.VelaSearchButton
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.theme.Spacing
import kotlinx.coroutines.launch
import kotlin.time.Instant

/**
 * One pill of Explore. YouTube removed its Trending page, so there is no "Trending" here. A pill with a [kiosk] shows that named list of the
 * extractor (real lists: live streams, trending gaming, trending podcasts); the others are a search for the topic. Each has a fixed icon, so the row
 * reads differently from Home's chips even where a word is the same.
 */
data class ExploreTopic(val label: String, val icon: IconSlot, val kiosk: String? = null)

/** In this order; Live is last on purpose (it is not what most people come to Explore for), and the first one is where Explore opens. */
val ExploreTopics = listOf(
    ExploreTopic("Gaming", IconSlot.TOPIC_GAMING, kiosk = "trending_gaming"),
    ExploreTopic("Podcasts", IconSlot.TOPIC_PODCASTS, kiosk = "trending_podcasts_episodes"),
    ExploreTopic("Music", IconSlot.TOPIC_MUSIC),
    ExploreTopic("News", IconSlot.TOPIC_NEWS),
    ExploreTopic("Sports", IconSlot.TOPIC_SPORTS),
    ExploreTopic("Movies", IconSlot.TOPIC_MOVIES),
    ExploreTopic("Learning", IconSlot.TOPIC_LEARNING),
    ExploreTopic("Cooking", IconSlot.TOPIC_COOKING),
    ExploreTopic("Tech", IconSlot.TOPIC_TECH),
    ExploreTopic("Live", IconSlot.TOPIC_LIVE, kiosk = "live"),
)
private val DEFAULT_TOPIC = ExploreTopics.first().label

/** Explore's last state, kept while the shell lives: the open topic, each topic's loaded videos and scroll position. */
class ExploreStore {
    class Entry(var videos: PagedList<VideoSummary> = videoPagedList(), var at: Instant? = null, val scroll: ScrollMemory = ScrollMemory())
    var topic: String = DEFAULT_TOPIC
    private val entries = HashMap<String, Entry>()
    fun entry(topic: String) = entries.getOrPut(topic) { Entry() }
    fun clear() { entries.clear(); topic = DEFAULT_TOPIC }
    fun fresh(topic: String, now: Instant) = entry(topic).takeIf { e -> e.videos.items.isNotEmpty() && e.at?.let { (now - it).inWholeMilliseconds < 30 * 60 * 1000L } == true }
}

val LocalExploreStore = staticCompositionLocalOf<ExploreStore?> { null }

/**
 * Explore: topic pills (Gaming, Podcasts, Music, ... Live), each with an icon, above the matching videos. Switching pills keeps what each already loaded.
 * With [onSearch] it is the page of a phone's Search button, and begins with a search field.
 */
@Composable
fun ExploreScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier, onSearch: (() -> Unit)? = null) {
    val store = LocalExploreStore.current ?: remember { ExploreStore() }
    var topic by remember { mutableStateOf(store.topic) }
    val entry = store.entry(topic)
    var videos by remember(topic) { mutableStateOf(entry.videos) }
    var state by remember(topic) { mutableStateOf<ListState>(if (store.fresh(topic, services.clock.now()) != null) ListState.Ready else ListState.Loading) }
    var loading by remember(topic) { mutableStateOf(false) }
    var pulling by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load(more: Boolean) {
        if (loading) return
        loading = true
        if (!more && videos.items.isEmpty()) state = ListState.Loading
        val t = topic
        scope.launch {
            val token = videos.continuation.takeIf { more }
            val kiosk = ExploreTopics.firstOrNull { it.label == t }?.kiosk
            val result = if (kiosk != null) services.extractor.kiosk(kiosk, token) else services.extractor.search(t, token)
            when (result) {
                is ExtractorResult.Success -> {
                    videos = if (more) videos.append(result.value) else videos.replace(result.value)
                    state = if (videos.items.isEmpty()) ListState.Empty("Nothing found for $t.", "Refresh") { load(false) } else ListState.Ready
                    entry.videos = videos; if (!more) entry.at = services.clock.now()
                }
                is ExtractorResult.Failure -> if (videos.items.isEmpty()) state = ListState.Error("Could not load $t: ${result.error.message}") { load(false) }
            }
            loading = false
        }
    }
    LaunchedEffect(loading) { if (!loading) pulling = false }
    LaunchedEffect(topic) { store.topic = topic; if (store.fresh(topic, services.clock.now()) == null) load(more = false) }

    val shown = rememberFiltered(services, videos.items, DeArrowSurface.FEED)
    com.greenaltambe.vela.ui.components.RefreshBox(isRefreshing = pulling && loading, onRefresh = { pulling = true; load(more = false) }, modifier = modifier) {
        VideoCollection(
            services, navigator, shown, state, Modifier, testTag = "explore.list", sharedCards = true, trailing = { v -> VideoMenu(services, v, sharedCard = true) }, shortsFrom = com.greenaltambe.vela.ui.nav.ShortsFrom("Explore", com.greenaltambe.vela.ui.nav.ShortsFrom.LIST), scroll = entry.scroll,
            header = {
                val ownTitle = com.greenaltambe.vela.ui.layout.LocalWindowSize.current != com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT && com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (ownTitle) com.greenaltambe.vela.ui.designsystem.VelaPageTitle("Explore", Modifier.padding(top = com.greenaltambe.vela.ui.theme.VelaTheme.spacing.md).testTag("explore.title"))
                    if (onSearch != null) VelaSearchButton(onSearch, Modifier.testTag("explore.search"))
                    com.greenaltambe.vela.ui.components.ChipRow(Modifier.testTag("explore.topics")) {
                        items(ExploreTopics) { t -> com.greenaltambe.vela.ui.designsystem.VelaChip(t.label, topic == t.label, { topic = t.label }, Modifier.testTag("explore.topic.${t.label}"), com.greenaltambe.vela.ui.theme.AppIcons.of(t.icon)) }
                    }
                }
            },
            onEndReached = { if (videos.continuation != null && !loading && state == ListState.Ready) load(more = true) },
            footer = if (videos.continuation != null) ({ if (loading) com.greenaltambe.vela.ui.designsystem.VelaVideoSkeleton(row = com.greenaltambe.vela.ui.layout.LocalWindowSize.current == com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT) else com.greenaltambe.vela.ui.designsystem.VelaButton("Load more", { load(more = true) }, kind = com.greenaltambe.vela.ui.designsystem.ButtonKind.SECONDARY) }) else null,
        )
    }
}
