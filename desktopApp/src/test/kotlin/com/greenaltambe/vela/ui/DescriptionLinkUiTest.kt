@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.text.LinkAnnotation
import com.greenaltambe.vela.extractor.ChannelPage
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorError
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoInfo
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DescriptionLinkUiTest {
    private val raw = "Channel: <a href=\"http://www.youtube.com/Zerkaa\">zerkaa</a><br>Photos: <a href=\"http://www.instagram.com/Zerkaa\">Instagram: Zerkaa</a>"
    private val id = "UCuAXFkgsw1L7xaCfnd5JJOw"
    private class Outside : UriHandler { val opened = mutableListOf<String>(); override fun openUri(uri: String) { opened += uri } }

    private fun ComposeUiTest.openDescription(f: Fixture, outside: Outside) {
        setContent { CompositionLocalProvider(LocalUriHandler provides outside) { AppUnderTest(f) } }; waitForIdle()
        f.navigator.replaceWithVideo(FakeData.videos[0]); waitForIdle()
        onNodeWithTag("video.titleBlock").performClick(); waitForIdle()
    }

    private fun fixture(found: Boolean, asked: MutableList<String>) = buildFixture(withDownloads = false, extractorOverride = object : Extractor by FakeExtractor() {
        override suspend fun videoInfo(videoId: String) = ExtractorResult.Success(VideoInfo(videoId, "A video", raw, "UC1", "Someone", 600, 1000, 10))
        override suspend fun channel(channelId: String): ExtractorResult<ChannelPage> {
            asked += channelId
            return if (found) ExtractorResult.Success(ChannelPage(id, "Zerkaa")) else ExtractorResult.Failure(ExtractorError.Unplayable("no such channel"))
        }
    })

    private fun ComposeUiTest.click(address: String) {
        onNodeWithTag("video.description").performFirstLinkClick { (it.item as? LinkAnnotation.Url)?.url?.contains(address) == true }; waitForIdle()
    }

    @Test fun aYoutubeChannelLinkOpensItsPageInTheApp() = runDesktopComposeUiTest(400, 800) {
        val asked = mutableListOf<String>(); val outside = Outside(); val f = fixture(true, asked)
        openDescription(f, outside)
        click("youtube.com")
        waitUntil { f.navigator.current is Route.Channel }
        assertEquals(id, (f.navigator.current as Route.Channel).id)
        assertEquals("/Zerkaa", asked.first())
        assertTrue(outside.opened.isEmpty())
    }

    @Test fun otherLinksGoToTheSystem() = runDesktopComposeUiTest(400, 800) {
        val outside = Outside(); val f = fixture(true, mutableListOf())
        openDescription(f, outside)
        click("instagram.com")
        assertEquals(listOf("http://www.instagram.com/Zerkaa"), outside.opened)
    }

    @Test fun aChannelThatCannotBeFoundOffersTheBrowser() = runDesktopComposeUiTest(400, 800) {
        val outside = Outside(); val f = fixture(false, mutableListOf())
        openDescription(f, outside)
        click("youtube.com")
        onNodeWithTag("channel.link.browser").performClick(); waitForIdle()
        assertEquals(listOf("http://www.youtube.com/Zerkaa"), outside.opened)
    }
}
