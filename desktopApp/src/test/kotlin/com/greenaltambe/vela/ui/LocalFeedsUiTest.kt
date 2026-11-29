@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The viewer's own feeds on Home: made from the chip row, shown in Home's place, edited, deleted, and hidden in incognito. */
class LocalFeedsUiTest {
    private fun DesktopComposeUiTest.has(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun DesktopComposeUiTest.waitForTag(tag: String) = waitUntil(timeoutMillis = 5_000) { has(tag) }
    private fun DesktopComposeUiTest.tap(tag: String) { waitForTag(tag); onNodeWithTag(tag).performClick(); waitForIdle() }

    /** The sheet is a window of its own: [screenshot] only knows the page's. */
    private fun DesktopComposeUiTest.sheetScreenshot(name: String) {
        val dir = System.getProperty("vela.screens.dir") ?: return
        val roots = onAllNodes(androidx.compose.ui.test.isRoot())
        val image = roots[roots.fetchSemanticsNodes().size - 1].captureToImage()
        val data = org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG) ?: return
        java.io.File(dir, "$name.png").also { it.parentFile.mkdirs(); it.writeBytes(data.bytes) }
    }

    @Test fun aFeedIsMadeShownEditedAndDeleted() = runDesktopComposeUiTest(900, 1600) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        tap("home.feed.new")
        onNodeWithTag("feed.name").performTextInput("Boards")
        onNodeWithTag("feed.words").performTextInput("keyboard, build")
        sheetScreenshot("feed-editor")
        tap("feed.save")
        val saved = f.services.localFeeds.all().single()
        assertEquals(listOf("keyboard", "build"), saved.words)
        waitForTag("home.localList"); waitForTag("home.feed.edit")
        waitUntil(timeoutMillis = 5_000) { onAllNodes(androidx.compose.ui.test.hasText(FakeData.videos.first().title, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        screenshot("feed-open")

        // "All" goes back to Home's own list, and the feed opens again from its chip.
        tap("home.chip.ALL"); waitUntil(timeoutMillis = 5_000) { !has("home.localList") }
        tap("home.feed.${saved.id}"); waitForTag("home.localList")

        // A rule that nothing passes is said, with the way to change it.
        tap("home.feed.edit")
        onNodeWithTag("feed.shortest").performScrollTo().performTextInput("9999")
        tap("feed.save")
        waitUntil(timeoutMillis = 5_000) { onAllNodes(androidx.compose.ui.test.hasText("Nothing matches", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Change the rules").performClick(); waitForTag("feed.sheet")
        tap("feed.delete")
        assertTrue(f.services.localFeeds.all().isEmpty())
        waitUntil(timeoutMillis = 5_000) { !has("home.localList") }
    }

    @Test fun incognitoHidesTheViewersFeeds() = runDesktopComposeUiTest(900, 1600) {
        val f = buildFixture(withDownloads = false)
        val id = f.services.localFeeds.save(com.greenaltambe.vela.feed.LocalFeed(name = "Mine", words = listOf("x")))!!.id
        setContent { AppUnderTest(f) }; waitForIdle()
        tap("home.feed.$id"); waitForTag("home.localList")
        f.services.incognito.set(true); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { !has("home.feed.$id") && !has("home.localList") && !has("home.feed.new") }
        f.services.incognito.set(false); waitForIdle()
        waitForTag("home.feed.$id")
    }
}
