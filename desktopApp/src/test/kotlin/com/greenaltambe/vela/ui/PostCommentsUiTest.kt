@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.ColorPalette
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The comments of a channel's post with a mouse: a column beside the posts, over their end in a narrow window, and never the post a second time. */
class PostCommentsUiTest {
    private fun DesktopComposeUiTest.settle() { repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }
    private fun DesktopComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size
    private fun DesktopComposeUiTest.box(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun posts(name: String, width: Int, height: Int = 1000, dark: Boolean = true, bars: Boolean = true, platform: VelaPlatform = VelaPlatform.DESKTOP, body: DesktopComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(width, height) {
        val said = listOf("The light in the last ten minutes was worth the wait.", "My grandfather tied that same knot for forty years. I sent him this and he watched it twice, then went to look for his old rope.", "Which harbour is this?", "More of the workshop please, and the dog.")
        val who = listOf("@tidewatcher", "@ropeandtar", "@northquay", "@elmandoak", "@slowboat", "@harbourcat")
        val comments = List(18) { i -> Comment("c$i", who[i % who.size], said[i % said.size], authorAvatarUrl = DrawnPictures.channel(who[i % who.size].drop(1).uppercase(), i), likeCount = 400L / (i + 1), publishedText = "${i + 1} days ago", replyCount = if (i % 3 == 0) 4 else 0, repliesContinuation = if (i % 3 == 0) "r$i" else null) }
        val list = List(4) { i ->
            ChannelPost(
                id = "post$i", authorName = "Salt and Rope", authorAvatarUrl = DrawnPictures.channel("Salt", 0), publishedText = "${i + 1} weeks ago", voteCountText = "${21 - i}K", detailBrowseParams = "p$i",
                text = if (i == 0) "What a week on the water this was.\n\nThank you for all the kind words about the last film. We read every one of them." else "Post number $i: which knot should the next film be about?",
                attachment = if (i == 0) PostAttachment.Image(DrawnPictures.video(1)) else PostAttachment.Poll(listOf(PollChoice("Bowline"), PollChoice("Sheet bend"), PollChoice("Cleat hitch")), "3K votes"),
            )
        }
        val extractor = object : Extractor by FakeExtractor() {
            override val capabilities = ExtractorCapabilities(channelTabs = true)
            override suspend fun channelLanding(channelId: String) = ExtractorResult.Success(ChannelLanding(
                ChannelPage(channelId, "Salt and Rope", "Slow films about boats, knots and the people who still use them.", avatarUrl = DrawnPictures.channel("Salt", 0), subscriberCount = 214_000, handle = "@saltandrope", videoCount = 312),
                listOf(ChannelTab(ChannelTabKind.POSTS, "Posts", selected = true), ChannelTab(ChannelTabKind.VIDEOS, "Videos")), ChannelTabPage(items = list.map { ChannelItem.Post(it) }),
            ))
            override suspend fun postDetail(browseParams: String) = ExtractorResult.Success(list[browseParams.drop(1).toInt()] to comments.map { it.copy(id = browseParams + it.id) })
            override suspend fun replies(videoId: String, commentId: String, continuation: String?) = ExtractorResult.Success(CommentsPage(listOf(Comment("r1", "@bob", "A reply here"))))
        }
        val f = buildFixture(dark = dark, withDownloads = false, extractorOverride = extractor)
        f.settings.set(LookSettings.translucentNavBar, bars); f.settings.set(LookSettings.colorScheme, ColorPalette.SAKURA)
        f.navigator.push(Route.Channel("UCsalt", "Salt and Rope"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides platform) { AppUnderTest(f) } }
        waitForIdle(); settle()
        onAllNodesWithTag("channel.postComments")[0].performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { count("channel.postComment") > 0 }; settle()
        screenshot("post-comments/$name")
        body(f)
    }

    private fun DesktopComposeUiTest.beside(width: Int) {
        val panel = box("channel.postPanel"); val list = box("channel.list")
        assertTrue(list.right <= panel.left + 1f && panel.right >= width - 1f, "the posts stand beside the comments: $list, $panel")
        assertTrue(list.width >= 479f, "and keep room: $list")
        assertTrue(count("channel.postComment") >= 5, "many comments are in view")
        assertEquals(0, count("channel.postDetailSheet"))
        assertEquals(0, count("page.refresh"), "nothing lies on the posts' buttons")
        onNodeWithTag("channel.postPanel.about", useUnmergedTree = true).assertTextContains("What a week", substring = true)
        val pressed = onAllNodesWithTag("channel.postComments")[0].fetchSemanticsNode().boundsInRoot
        assertTrue(pressed.bottom <= 1000f && pressed.top >= box("channel.tabs").bottom - 1f, "the post that was pressed is still in view: $pressed")
    }

    @Test fun aWideWindowHasThemBesideThePosts() = posts("wide-1920", 1920) { f ->
        beside(1920)
        assertEquals(1, count("channel.identity"), "with room for the channel's own column too")
        // Another post's button shows that post's comments in the same place.
        onAllNodesWithTag("channel.postComments")[1].performScrollTo().performClick(); settle()
        onNodeWithTag("channel.postPanel.about", useUnmergedTree = true).assertTextContains("Post number 1", substring = true)
        // Replies open in it; Escape goes back one step at a time and stays on the channel.
        onAllNodesWithTag("comment.repliesToggle")[0].performClick(); settle()
        assertEquals(1, count("channel.postThread")); screenshot("post-comments/wide-replies")
        val page = f.navigator.current
        onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.Escape) }; settle()
        assertTrue(count("channel.postThread") == 0 && count("channel.postPanel") == 1, "back to the comments")
        onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.Escape) }; settle()
        assertEquals(0, count("channel.postPanel")); assertEquals(page, f.navigator.current)
    }

    @Test fun light() = posts("wide-light", 1400, dark = false) { beside(1400) }

    @Test fun anOrdinaryWindowGivesThemTheChannelsColumn() = posts("wide-1200", 1200) {
        beside(1200)
        assertEquals(0, count("channel.identity"))
        onNodeWithTag("channel.postPanel.close").performClick(); settle()
        assertTrue(count("channel.postPanel") == 0 && count("channel.identity") == 1, "closed, the page is as it was")
        onAllNodesWithTag("channel.postComments")[0].performScrollTo().performClick(); settle()
        onNodeWithTag("channel.tab.videos").performClick(); settle()
        assertEquals(0, count("channel.postPanel"), "another tab closes them")
    }

    @Test fun aNarrowWindowHasThemOverTheEndOfTheList() = listOf(true, false).forEach { bars ->
        posts("medium-800-${if (bars) "clear" else "solid"}", 800, bars = bars) {
            val panel = box("channel.postPanel")
            val bar = onAllNodesWithTag("topbar", useUnmergedTree = true).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
            assertTrue(panel.right >= 799f && panel.top >= bar - 1f, "under the bar, at the end: $panel, $bar")
        }
    }

    @Test fun aPhoneKeepsTheSheet() = posts("phone", 360, 800, platform = VelaPlatform.ANDROID) {
        assertTrue(count("channel.postDetailSheet") == 1 && count("channel.postPanel") == 0)
    }
}
