@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue

/** The share sheet's "Start at" is off until switched on (owner's choice, report 242). */
class ShareSheetUiTest {
    @Test fun startAtIsOffByDefault() = runDesktopComposeUiTest(1280, 900) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        f.controller.seekTo(95_000); waitForIdle()
        onNodeWithTag("video.share").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("video.share.atTime").assertIsOff()
        val link = { onNodeWithTag("video.share.link").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text } }
        assertTrue("?t=" !in link(), link())
        onNodeWithTag("video.share.atTime").performClick(); waitForIdle()
        assertTrue(link().endsWith("?t=95"), link())
    }
}
