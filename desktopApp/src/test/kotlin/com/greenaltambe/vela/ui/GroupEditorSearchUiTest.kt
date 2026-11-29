@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.time.Clock

class GroupEditorSearchUiTest {
    private fun ComposeUiTest.exists(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** The sheet is a window of its own (a second root), so [screenshot] cannot take it. */
    private fun ComposeUiTest.sheetScreenshot(name: String) {
        val dir = System.getProperty("vela.screens.dir") ?: return
        val data = Image.makeFromBitmap(onAllNodes(isRoot())[1].captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG) ?: return
        File(dir, "$name.png").also { it.parentFile.mkdirs(); it.writeBytes(data.bytes) }
    }

    @Test fun searchingNarrowsTheListKeepsTheTicksAndSelectsOnlyWhatIsShown() = runDesktopComposeUiTest(360, 640) {
        val f = buildFixture(withDownloads = false)
        val subs = com.greenaltambe.vela.data.SubscriptionRepository(f.services.database)
        subs.all().forEach { subs.unsubscribe(it.channelId) }
        val names = listOf("Alpha Science", "Beta Cooking", "Gamma Science", "Delta Music") + (1..40).map { "Filler $it" }
        names.forEach { subs.subscribe("id-$it", it, null, Clock.System.now()) }
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.push(Route.Subscriptions); waitForIdle()
        onNodeWithTag("subs.group.new").performClick(); waitForIdle()
        onNodeWithTag("group.name").performTextInput("Mine")
        onNodeWithTag("group.channel.id-Alpha Science").performClick(); waitForIdle()

        onNodeWithTag("group.search.field").performTextInput("cook"); waitForIdle()
        onNodeWithTag("group.channel.id-Beta Cooking").assertIsDisplayed().assertIsOff()
        assertEquals(false, exists("group.channel.id-Alpha Science"))
        // The buttons stay on the screen while searching.
        onNodeWithTag("group.save").assertIsDisplayed()

        onNodeWithTag("group.search.field").performTextReplacement("science"); waitForIdle()
        onNodeWithTag("group.channel.id-Alpha Science").assertIsOn()
        onNodeWithText("Select shown").performClick(); waitForIdle()
        onNodeWithTag("group.channel.id-Gamma Science").assertIsOn()
        onNodeWithText("2 channels in this group").assertExists()
        sheetScreenshot("group-editor-search")

        onNodeWithTag("group.search.field").performTextReplacement("nothing like this"); waitForIdle()
        onNodeWithTag("group.noMatch").assertExists()
        assertEquals(false, exists("group.all"))

        onNodeWithTag("group.search.clear").performClick(); waitForIdle()
        onNodeWithText("Select all").assertExists()
        onNodeWithTag("group.save").assertIsDisplayed().performClick(); waitForIdle()
        assertEquals(setOf("id-Alpha Science", "id-Gamma Science"), f.services.subscriptionGroups.groups().single().channelIds)

        // Editing: the members are listed first.
        onNodeWithTag("subs.group.edit").performClick(); waitForIdle()
        onNodeWithTag("group.channel.id-Gamma Science").assertIsDisplayed()
        onNodeWithTag("group.channel.id-Alpha Science").assertIsDisplayed()

        // Only the selected ones; one unticked there stays until the view is switched off.
        onNodeWithTag("group.selectedOnly").performClick(); waitForIdle()
        assertEquals(false, exists("group.channel.id-Beta Cooking"))
        onNodeWithTag("group.channel.id-Alpha Science").performClick(); waitForIdle()
        onNodeWithTag("group.channel.id-Alpha Science").assertIsOff()
        onNodeWithTag("group.save").assertIsDisplayed()
        sheetScreenshot("group-editor-selected")
        onNodeWithTag("group.selectedOnly").performClick(); waitForIdle()
        onNodeWithTag("group.channel.id-Beta Cooking").assertExists()
        onNodeWithText("1 channel in this group").assertExists()
    }
}
