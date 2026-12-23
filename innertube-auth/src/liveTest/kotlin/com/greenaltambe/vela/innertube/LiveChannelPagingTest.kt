package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.extractor.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Every tab of two large channels against the real service, no account: a tab that says it has a next page must deliver new items on it. */
class LiveChannelPagingTest {
    @Test fun everyTabWithANextPageDeliversIt() = runBlocking {
        val browse = ChannelBrowse()
        var paged = 0
        for (channel in listOf("UCBJycsmduvYEL83R_U4JriQ", "UC8butISFwT-Wl7EV0hUK0BQ")) {
            val landing = assertIs<ExtractorResult.Success<ChannelLanding>>(browse.landing(channel)).value
            for (tab in landing.tabs.filter { it.kind != ChannelTabKind.STORE }) {
                val first = if (tab.kind == ChannelTabKind.SEARCH) browse.search(channel, "the") else browse.tab(channel, tab)
                var page = (first as? ExtractorResult.Success)?.value ?: continue
                val sizes = arrayListOf(page.items.size)
                val seen = page.items.toMutableSet()
                while (sizes.size < 3) {
                    val token = page.nextToken ?: break
                    page = assertIs<ExtractorResult.Success<ChannelTabPage>>(browse.tab(channel, tab, null, token)).value
                    sizes += page.items.size
                    assertTrue(page.items.any(seen::add), "${tab.kind} of $channel: page ${sizes.size} brought nothing new")
                    paged++
                }
                println("PAGING $channel ${tab.kind} $sizes more=${page.nextToken != null}")
            }
        }
        assertTrue(paged >= 10, "only $paged further pages loaded")
    }
}
