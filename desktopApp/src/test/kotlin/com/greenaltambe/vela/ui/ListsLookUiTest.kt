package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.test.Test

/** History, Downloads, Watch later and a playlist: how they look on a phone, dark, at large text and on a desktop, with a row's menu and the selection bar. Pictures. */
@OptIn(ExperimentalTestApi::class)
class ListsLookUiTest {
    private fun DesktopComposeUiTest.settle() { repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }

    private fun page(name: String, platform: VelaPlatform, width: Int, height: Int, dark: Boolean = false, font: Float = 1f, route: (Fixture) -> Route, after: DesktopComposeUiTest.(Fixture) -> Unit = {}) =
        runDesktopComposeUiTest(width, height) {
            val f = buildFixture(withDownloads = true)
            f.settings.set(LookSettings.theme, if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
            f.navigator.selectTab(Route.Library)
            f.navigator.push(route(f))
            setContent { CompositionLocalProvider(LocalVelaPlatform provides platform, LocalDensity provides Density(1f, font)) { AppUnderTest(f) } }
            waitForIdle(); settle()
            screenshot("lists/$name")
            after(f)
        }

    private fun mine(f: Fixture) = Route.Playlist(f.services.playlists.all().first { !it.isWatchLater }.id)
    private fun later(f: Fixture) = Route.Playlist(f.services.playlists.watchLaterId())

    @Test fun historyPhone() = page("history-phone", VelaPlatform.ANDROID, 360, 800, route = { Route.History })
    @Test fun historyDark() = page("history-dark", VelaPlatform.ANDROID, 360, 800, dark = true, route = { Route.History })
    @Test fun historyDesktop() = page("history-desktop", VelaPlatform.DESKTOP, 1200, 800, route = { Route.History })
    @Test fun downloadsPhone() = page("downloads-phone", VelaPlatform.ANDROID, 360, 800, route = { Route.Downloads })
    @Test fun downloadsDark() = page("downloads-dark", VelaPlatform.ANDROID, 360, 800, dark = true, route = { Route.Downloads })
    @Test fun downloadsLargeText() = page("downloads-200", VelaPlatform.ANDROID, 360, 900, font = 2f, route = { Route.Downloads })
    @Test fun downloadsDesktop() = page("downloads-desktop", VelaPlatform.DESKTOP, 1200, 800, route = { Route.Downloads })
    @Test fun playlistPhone() = page("playlist-phone", VelaPlatform.ANDROID, 360, 800, route = ::mine)
    @Test fun playlistDark() = page("playlist-dark", VelaPlatform.ANDROID, 360, 800, dark = true, route = ::mine)
    @Test fun playlistDesktop() = page("playlist-desktop", VelaPlatform.DESKTOP, 1200, 800, route = ::mine)
    @Test fun watchLaterPhone() = page("watchlater-phone", VelaPlatform.ANDROID, 360, 800, route = ::later)

    @Test fun aRowsMenuOpensAsOneSheet() = page("history-before-menu", VelaPlatform.ANDROID, 360, 800, route = { Route.History }) {
        onAllNodesWithTag("history.rowMenu").onFirst().performClick(); settle()
        screenshot("lists/history-menu")
        onNodeWithTag("video.menu.sheet").assertIsDisplayed()
    }

    @Test fun aPlaylistRowMenuHasRemoveLast() = page("playlist-before-menu", VelaPlatform.ANDROID, 360, 800, route = ::mine) {
        onAllNodesWithTag("playlist.itemMenu").onFirst().performClick(); settle()
        screenshot("lists/playlist-menu")
        onNodeWithTag("playlist.remove").assertIsDisplayed()
    }

    @Test fun aDownloadsDotsOpenTheMenuAndDeleteIsThere() = page("downloads-before-menu", VelaPlatform.ANDROID, 360, 800, route = { Route.Downloads }) {
        onAllNodesWithTag("downloads.rowMenu").onFirst().performClick(); settle()
        screenshot("lists/downloads-menu")
        onNodeWithTag("downloads.remove").assertIsDisplayed()
    }

    @Test fun selectingShowsTheBarAtTheFoot() = page("history-before-select", VelaPlatform.ANDROID, 360, 800, route = { Route.History }) {
        onAllNodesWithTag("history.row").onFirst().performTouchInput { longClick() }; settle()
        screenshot("lists/history-selecting")
        onNodeWithTag("selection.bar").assertIsDisplayed()
        onNodeWithTag("history.deleteSelected").assertIsDisplayed()
    }
}
