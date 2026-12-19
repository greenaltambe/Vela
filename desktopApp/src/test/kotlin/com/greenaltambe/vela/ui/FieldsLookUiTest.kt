package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.extractor.ChannelItem
import com.greenaltambe.vela.extractor.ChannelLanding
import com.greenaltambe.vela.extractor.ChannelPage
import com.greenaltambe.vela.extractor.ChannelTab
import com.greenaltambe.vela.extractor.ChannelTabKind
import com.greenaltambe.vela.extractor.ChannelTabPage
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorCapabilities
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every page with a field uses the two shared ones: the pill to search in and the card with its label inside. Pictures of all of them. */
@OptIn(ExperimentalTestApi::class)
class FieldsLookUiTest {
    private class Channel : Extractor by FakeExtractor() {
        private val tabs = listOf(ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true), ChannelTab(ChannelTabKind.SEARCH, "Search"))
        override val capabilities = ExtractorCapabilities(channelTabs = true, channelTabFilters = true)
        override suspend fun channelLanding(channelId: String): ExtractorResult<ChannelLanding> =
            ExtractorResult.Success(ChannelLanding(header = ChannelPage(channelId, "Field Notes", "Invented", subscriberCount = 1000), tabs = tabs, initialPage = ChannelTabPage(items = listOf(ChannelItem.Video(FakeData.videos[0])))))
    }

    private fun DesktopComposeUiTest.settle() { repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }
    private fun DesktopComposeUiTest.tap(tag: String) { onAllNodesWithTag(tag).onFirst().performClick(); settle() }
    private fun DesktopComposeUiTest.type(tag: String, text: String) { onNodeWithTag(tag).performClick(); onNodeWithTag(tag).performTextInput(text); settle() }

    private val pages: List<Triple<String, Route, DesktopComposeUiTest.() -> Unit>> = listOf(
        Triple("settings", Route.Settings) {},
        Triple("blocklist", Route.Blocklist) { type("blocklist.input", "spoiler") },
        Triple("channel-search", Route.Channel("UC1", "Field Notes")) { tap("channel.tab.search"); onNodeWithTag("channel.search.field").performScrollTo(); settle() },
        Triple("sync", Route.Sync) { tap("sync.mode.webdav"); tap("sync.dav.service.NEXTCLOUD");  },
        Triple("feed", Route.Home) { tap("home.feed.new"); type("feed.name", "Boards") },
        Triple("search", Route.Search()) { },
    )

    @Test fun everyFieldIsOneOfTheTwo() {
        for ((name, platform, size) in listOf(Triple("phone", VelaPlatform.ANDROID, 360 to 780), Triple("phone-dark", VelaPlatform.ANDROID, 360 to 780), Triple("desktop", VelaPlatform.DESKTOP, 1200 to 760)))
            for ((page, route, open) in pages) runDesktopComposeUiTest(size.first, if (page == "sync") 1500 else size.second) {
                val f = buildFixture(withDownloads = false, extractorOverride = Channel(), webDavFactory = { _, _, _ -> error("not asked") })
                f.settings.set(LookSettings.theme, if (name == "phone-dark") ThemeMode.DARK else ThemeMode.LIGHT)
                if (route == Route.Home) f.navigator.selectTab(route) else f.navigator.push(route)
                setContent { CompositionLocalProvider(LocalVelaPlatform provides platform) { AppUnderTest(f) } }
                waitForIdle(); settle(); open()
                screenshot("fields/$name-$page")
                val heights = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText)).fetchSemanticsNodes().map { it.size.height }
                assertTrue(heights.isNotEmpty(), "$name $page has a field")
                val allowed = if (platform.pointer) setOf(40, 52) else setOf(48, 60)
                assertTrue(heights.all { h -> allowed.any { kotlin.math.abs(it - h) <= 3 } }, "$name $page: $heights")
            }
    }
}
