@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.ui.designsystem.PreviewsScreen
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionSheet
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import com.greenaltambe.vela.ui.designsystem.VelaMenu
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import com.greenaltambe.vela.ui.theme.AppTheme
import com.greenaltambe.vela.ui.theme.Appearance
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The shared components (`ui/designsystem`): every one drawn at the extremes of theme, text size and platform, and the ones that open over the window. */
class DesignSystemUiTest {
    @Composable
    private fun Themed(platform: VelaPlatform, dark: Boolean = false, amoled: Boolean = false, font: Float = 1f, content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalVelaPlatform provides platform, LocalDensity provides Density(1f, font)) {
            AppTheme(Appearance(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT, amoled = amoled), systemDark = dark) { content() }
        }

    /** Screenshots at a window's normal height, one per screenful, for looking at. */
    private fun shots(name: String, platform: VelaPlatform, dark: Boolean, amoled: Boolean, font: Float) = runDesktopComposeUiTest(if (platform == VelaPlatform.DESKTOP) 900 else 360, PAGE) {
        setContent { Themed(platform, dark, amoled, font) { PreviewsScreen() } }; waitForIdle(); mainClock.advanceTimeBy(600); waitForIdle()
        val pages = (onNodeWithTag("gallery").fetchSemanticsNode().size.height + PAGE - 1) / PAGE
        repeat(pages) { i ->
            screenshot("design-system/$name-${i + 1}")
            onNodeWithTag("gallery.scroll").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, PAGE.toFloat()) }; waitForIdle(); mainClock.advanceTimeBy(1500); waitForIdle()
        }
    }

    private fun gallery(name: String, platform: VelaPlatform, dark: Boolean = false, amoled: Boolean = false, font: Float = 1f) {
        shots(name, platform, dark, amoled, font)
        // Tall enough for everything at once: what is scrolled away has no size to check.
        runDesktopComposeUiTest(if (platform == VelaPlatform.DESKTOP) 900 else 360, 15000) {
            setContent { Themed(platform, dark, amoled, font) { PreviewsScreen() } }
            waitForIdle(); mainClock.advanceTimeBy(600); waitForIdle()
            check(name, platform)
        }
    }

    private companion object { const val PAGE = 1100 }

    /** Nothing to press is smaller than the platform allows, and no text is cut off or under 12 sp. */
    private fun DesktopComposeUiTest.check(name: String, platform: VelaPlatform) {
        val least = if (platform == VelaPlatform.DESKTOP) 32f else 48f
        // A card further along a shelf, or a part of a switch that does not fit, is outside the window until it is scrolled.
        fun inShelf(n: androidx.compose.ui.semantics.SemanticsNode) = generateSequence(n) { it.parent }.any { it.config.getOrNull(SemanticsProperties.TestTag)?.let { t -> t.startsWith("sample.") || t.startsWith("panel.") } == true }
        val pressable = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes().filterNot { inShelf(it) && it.boundsInRoot.let { b -> b.width < it.size.width || b.height < it.size.height } }
        assertTrue(pressable.size > 25, "$name: ${pressable.size} things to press")
        val small = pressable.filter { it.config.getOrNull(SemanticsProperties.EditableText) == null }.map { it to it.touchBoundsInRoot }
            .filter { (_, b) -> b.width < least - 0.5f || b.height < least - 0.5f }.map { (n, b) -> "${n.config.getOrNull(SemanticsProperties.Text) ?: n.config.getOrNull(SemanticsProperties.ContentDescription)} ${b.width}x${b.height}" }
        assertTrue(small.isEmpty(), "$name: too small to press: $small")
        // What is typed in a field scrolls sideways, a placeholder is only an example and the top bar has one line: none of them has to fit.
        val bad = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { n ->
            // A video's title and channel are cut after their lines: the title is whole in the tooltip and in the video's menu.
            if (n.config.getOrNull(SemanticsProperties.TestTag) in setOf("card.title", "card.channel", "mini.title", "mini.channel") || inShelf(n)) return@mapNotNull null
            if (generateSequence(n) { it.parent }.any { it.config.getOrNull(SemanticsProperties.EditableText) != null || it.config.getOrNull(SemanticsProperties.TestTag) == "topbar" }) return@mapNotNull null
            val out = mutableListOf<TextLayoutResult>()
            n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
            val r = out.firstOrNull() ?: return@mapNotNull null
            val text = r.layoutInput.text.text
            val cut = (0 until r.lineCount).any { r.isLineEllipsized(it) } || r.didOverflowHeight
            if (cut || r.layoutInput.style.fontSize.value < 12f) "\"$text\" (cut off: $cut, ${r.layoutInput.style.fontSize})" else null
        }
        assertTrue(bad.isEmpty(), "$name: $bad")
    }

    @Test fun phoneLight() = gallery("phone-light", VelaPlatform.ANDROID)
    @Test fun phoneDark() = gallery("phone-dark", VelaPlatform.ANDROID, dark = true)
    @Test fun phoneBlack() = gallery("phone-black", VelaPlatform.ANDROID, dark = true, amoled = true)
    @Test fun phoneLargeText() = gallery("phone-large-text", VelaPlatform.ANDROID, font = 2f)
    @Test fun desktopLight() = gallery("desktop-light", VelaPlatform.DESKTOP)
    @Test fun desktopDark() = gallery("desktop-dark", VelaPlatform.DESKTOP, dark = true)
    @Test fun desktopLargeText() = gallery("desktop-large-text", VelaPlatform.DESKTOP, font = 2f)

    private fun open(name: String, platform: VelaPlatform, width: Int, height: Int, font: Float = 1f, content: @Composable () -> Unit, then: DesktopComposeUiTest.() -> Unit = {}) =
        runDesktopComposeUiTest(width, height) {
            setContent { Themed(platform, font = font) { PreviewsScreen(); Box { content() } } }
            waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
            then()
        }

    private val actions = (1..20).map { VelaAction("Choice $it") { } }

    /** Every sheet and panel draws the same pull bar, with the sheets' 12 dp above it and below it. */
    @Test fun everySheetHasTheSameRoomAroundItsPullBar() {
        for (font in listOf(1f, 2f)) open("pull-bar", VelaPlatform.ANDROID, 360, 800, font, {
            com.greenaltambe.vela.ui.components.VelaSheet({}) { Box(Modifier.testTag("content").size(200.dp)) }
        }) {
            fun box(tag: String) = onAllNodes(androidx.compose.ui.test.hasTestTag(tag) and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog().or(androidx.compose.ui.test.isPopup())), useUnmergedTree = true)[0].fetchSemanticsNode().boundsInWindow
            val bar = box("sheet.handle")
            assertEquals(12f, box("content").top - bar.bottom, 1f, "below"); assertEquals(180f, bar.center.x, 1f, "in the middle")
        }
        // A sheet reports its own place before it has slid up, so the room above is measured on the bar alone.
        runDesktopComposeUiTest(360, 800) {
            setContent { Themed(VelaPlatform.ANDROID) { androidx.compose.foundation.layout.Column { com.greenaltambe.vela.ui.components.SheetHandle() } } }
            assertEquals(12f, onNodeWithTag("sheet.handle", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top, 1f, "above")
        }
    }

    @Test fun aChoiceClosesTheActionSheetAndRuns() {
        val log = mutableListOf<String>()
        open("action-sheet", VelaPlatform.ANDROID, 360, 800, content = {
            VelaActionSheet(listOf(VelaAction("Play next") { log += "run" }) + actions, { log += "close" }, title = "Harbour")
        }) { onAllNodes(androidx.compose.ui.test.hasText("Play next") and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog().or(androidx.compose.ui.test.isPopup())))[0].performClick(); waitForIdle() }
        assertEquals(listOf("close", "run"), log)
    }

    /** On a phone held sideways with large text, a long text scrolls and the buttons are still on the screen. */
    @Test fun dialogAndInfoSheetKeepTheirButtonsOnTheScreen() {
        val long = "A long explanation that goes on for a while. ".repeat(40)
        open("dialog", VelaPlatform.ANDROID, 640, 360, 1.5f, { VelaDialog("Title", {}, VelaAction("Confirm it") {}, text = long) }) {
            val b = onNodeWithText("Confirm it").fetchSemanticsNode().boundsInWindow
            assertTrue(b.bottom <= 360f && b.height >= 40f, "dialog button at $b")
        }
        open("info-sheet", VelaPlatform.ANDROID, 360, 640, 1.5f, { VelaInfoSheet("Title", {}, actions = listOf(VelaAction("Understood") {})) { androidx.compose.material3.Text(long) } }) {
            val b = onNodeWithText("Understood").fetchSemanticsNode().boundsInWindow
            assertTrue(b.bottom <= 640f && b.height >= 40f, "sheet button at $b")
        }
    }

    @Test fun menuRowsAreTallerForAFinger() {
        fun row(platform: VelaPlatform): Float {
            var h = 0f
            open("menu", platform, 500, 800, content = { VelaMenu(true, {}, listOf(VelaAction("Only here") {})) }) { h = onNodeWithText("Only here").fetchSemanticsNode().size.height.toFloat() }
            return h
        }
        assertEquals(48f, row(VelaPlatform.ANDROID)); assertEquals(36f, row(VelaPlatform.DESKTOP))
    }

    @Test fun buttonsAreDenserWithAMouse() {
        fun button(platform: VelaPlatform): Float {
            var h = 0f
            runDesktopComposeUiTest(300, 200) { setContent { Themed(platform) { Box { VelaButton("Go", {}) } } }; h = onNodeWithText("Go").fetchSemanticsNode().size.height.toFloat() }
            return h
        }
        assertEquals(48f, button(VelaPlatform.ANDROID)); assertEquals(40f, button(VelaPlatform.DESKTOP))
    }

    @Test fun anIconButtonSaysItsNameUnderTheMouse() = runDesktopComposeUiTest(300, 200) {
        setContent { Themed(VelaPlatform.DESKTOP) { Box { VelaIconButton(com.greenaltambe.vela.ui.theme.AppIcons.search, "Find", {}) } } }; waitForIdle()
        onNodeWithText("Find").assertDoesNotExist()
        onNodeWithContentDescription("Find").performMouseInput { moveTo(Offset(10f, 10f)) }
        waitForIdle(); mainClock.advanceTimeBy(1500); waitForIdle()
        onNodeWithText("Find").assertExists()
    }
}
