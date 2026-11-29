@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.text.LinkAnnotation
import com.greenaltambe.vela.extractor.Comment
import com.greenaltambe.vela.extractor.CommentSort
import com.greenaltambe.vela.extractor.CommentsPage
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorResult
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A YouTube link in a comment opens in Vela, as a description's does; any other goes to the system. */
class CommentLinkUiTest {
    private class Outside : UriHandler { val opened = mutableListOf<String>(); override fun openUri(uri: String) { opened += uri } }

    private val comments = listOf(Comment("c1", "@someone", "watch https://youtu.be/aqz-KE-bpKQ now"), Comment("c2", "@other", "see https://example.com/page"))

    private fun ComposeUiTest.openComments(f: Fixture, outside: Outside) {
        setContent { CompositionLocalProvider(LocalUriHandler provides outside) { AppUnderTest(f) } }; waitForIdle()
        f.navigator.replaceWithVideo(FakeData.videos[0]); waitForIdle()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("video.commentsButton", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("video.commentsButton", useUnmergedTree = true).performClick(); waitForIdle()
    }

    private fun fixture() = buildFixture(withDownloads = false, extractorOverride = object : Extractor by FakeExtractor() {
        override suspend fun comments(videoId: String, sort: CommentSort, continuation: String?) = ExtractorResult.Success(CommentsPage(comments, null))
    })

    private fun ComposeUiTest.click(address: String) {
        onAllNodes(hasText(address, substring = true), useUnmergedTree = true).onLast().performFirstLinkClick { (it.item as? LinkAnnotation.Url)?.url?.contains(address) == true }; waitForIdle()
    }

    @Test fun aYoutubeLinkInACommentOpensInTheApp() = runDesktopComposeUiTest(400, 800) {
        val outside = Outside(); val f = fixture()
        openComments(f, outside)
        click("youtu.be")
        // A video opens in the player sheet, which the navigator reports as what is playing, not as a page.
        waitUntil(timeoutMillis = 5_000) { f.navigator.nowPlaying?.id == "aqz-KE-bpKQ" }
        assertTrue(outside.opened.isEmpty())
    }

    @Test fun anotherSiteGoesToTheSystem() = runDesktopComposeUiTest(400, 800) {
        val outside = Outside(); val f = fixture()
        openComments(f, outside)
        click("example.com")
        assertEquals(listOf("https://example.com/page"), outside.opened)
    }
}
