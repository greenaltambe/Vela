@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalSystemBars
import com.greenaltambe.vela.ui.platform.SystemBarsState
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What draws a dark top edge in a light theme asks for light status bar icons, and gives them back when it leaves. */
class SystemBarsUiTest {
    @Test fun incognitoTurnsTheIconsLightOnlyWhileItsBarShows() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        val bars = SystemBarsState()
        setContent { CompositionLocalProvider(LocalSystemBars provides bars) { AppUnderTest(f) } }; waitForIdle()
        assertFalse(bars.overDark, "Home")
        runOnIdle { f.services.incognito.set(true) }; waitForIdle()
        assertTrue(bars.overDark, "the incognito bar")
        runOnIdle { f.services.incognito.set(false) }; waitForIdle()
        assertFalse(bars.overDark, "incognito off")
        f.dir.deleteRecursively()
    }

    @Test fun shortsTurnTheIconsLight() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        val bars = SystemBarsState()
        setContent { CompositionLocalProvider(LocalSystemBars provides bars) { AppUnderTest(f) } }; waitForIdle()
        runOnIdle { f.navigator.push(Route.ShortsPlayer(FakeData.videos[3])) }
        waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
        assertTrue(bars.overDark, "the Shorts player")
        runOnIdle { f.navigator.back() }
        waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
        assertFalse(bars.overDark, "back on Home")
        f.dir.deleteRecursively()
    }
}
