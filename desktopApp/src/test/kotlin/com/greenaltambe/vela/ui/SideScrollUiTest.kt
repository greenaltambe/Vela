@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.components.HScrollRow
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** On desktop a sideways swipe scrolls a row; a vertical wheel or swipe never does, so it can still scroll the page (the owner's request). */
class SideScrollUiTest {
    private fun ComposeUiTest.row(): () -> Int {
        var first = { 0 }
        setContent {
            CompositionLocalProvider(LocalVelaPlatform provides com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP) {
                HScrollRow(Modifier.fillMaxWidth().testTag("row")) {
                    items(30) { Box(Modifier.width(200.dp).height(80.dp).testTag("cell$it")) }
                }
            }
        }
        waitForIdle()
        return { 0 }
    }

    private fun ComposeUiTest.offset(): Float = onNodeWithTag("cell1").getUnclippedBoundsInRoot().left.value

    @Test fun sidewaysSwipeScrollsTheRow() = runDesktopComposeUiTest(800, 400) {
        row(); val before = offset()
        onNodeWithTag("row").performMouseInput { moveTo(center); scroll(5f, ScrollWheel.Horizontal) }
        waitForIdle(); mainClock.advanceTimeBy(500); waitForIdle()
        assertTrue(offset() < before - 100f, "row moved sideways: $before -> ${offset()}")
    }

    @Test fun verticalWheelLeavesTheRowAlone() = runDesktopComposeUiTest(800, 400) {
        row(); val before = offset()
        onNodeWithTag("row").performMouseInput { moveTo(center); scroll(5f, ScrollWheel.Vertical) }
        waitForIdle()
        assertEquals(before, offset())
    }
}
