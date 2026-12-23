@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import com.greenaltambe.vela.App
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.look.StartupSplash
import com.greenaltambe.vela.ui.theme.AppTheme
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StartupSplashTest {
    private fun run(block: ComposeUiTest.(ready: androidx.compose.runtime.MutableState<Boolean>, finished: () -> Int) -> Unit) = runDesktopComposeUiTest(360, 800) {
        val f = buildFixture(withDownloads = false)
        val ready = mutableStateOf(false)
        var done = 0
        mainClock.autoAdvance = false
        setContent { AppTheme(f.services.settings) { StartupSplash(isReady = { ready.value }, onFinished = { done++ }) } }
        block(ready) { done }
        f.dir.deleteRecursively()
    }

    @Test fun staysWhileLoadingThenSailsOffAndFinishes() = run { ready, finished ->
        mainClock.advanceTimeBy(600) // still loading: it waits
        assertEquals(0, finished(), "the splash waits for the app")
        onNodeWithTag("startup.splash").assertExists()
        ready.value = true
        mainClock.advanceTimeBy(350)
        assertEquals(1, finished(), "the splash ends once the app is ready")
    }

    @Test fun leavesAfterTheCapEvenIfNothingEverLoads() = run { _, finished ->
        mainClock.advanceTimeBy(1_100)
        assertEquals(1, finished(), "a failed load must not keep the ship at sea")
    }

    @Test fun readyEarlyTakesHalfASecond() = run { ready, finished ->
        ready.value = true
        mainClock.advanceTimeBy(300)
        assertEquals(0, finished(), "the ship is seen for a moment even when the app was already ready")
        mainClock.advanceTimeBy(260)
        assertEquals(1, finished())
    }

    @Test fun aTapSendsItOffAtOnce() = run { _, finished ->
        mainClock.advanceTimeBy(64)
        onNodeWithTag("startup.splash").performTouchInput { down(center); up() }
        mainClock.advanceTimeBy(350)
        assertEquals(1, finished(), "a tap skips the wait")
    }

    /** The whole app with nobody signed in: how long the splash covers it, in ms of the test's clock. */
    private fun coveredFor(before: (Fixture) -> Unit = {}): Int {
        var t = 0
        runDesktopComposeUiTest(360, 800) {
            val f = buildFixture(withDownloads = false)
            before(f)
            mainClock.autoAdvance = false
            var done = false
            setContent { App(f.services, f.navigator, startupAnimation = true, onSplashDone = { done = true }) }
            while (!done && t < 3_000) { mainClock.advanceTimeBy(16); t += 16 }
            f.dir.deleteRecursively()
        }
        return t
    }

    @Test fun signedOutDoesNotWaitForAFeed() = coveredFor().let { assertTrue(it < 700, "covered for $it ms") }

    @Test fun reduceMotionHasNoSplash() = coveredFor { it.settings.set(LookSettings.reduceMotion, true) }.let { assertTrue(it <= 32, "covered for $it ms") }
}
