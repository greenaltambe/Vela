package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The rule for every list row: the picture begins as far from the left edge of the window as the last thing in the row (the three dots or the round button) ends
 * from the right edge. A row that adds room on one side only shows at once as a lopsided page. The end of a row goes through `VelaRowEnd`, which is what keeps this true.
 */
@OptIn(ExperimentalTestApi::class)
class RowEdgesUiTest {
    private val tolerance = 1.5f
    /** The room between the end of a three dots button's touch area and the dots themselves (a 48 dp area around dots of 20 dp). The picture's gap is the area's gap plus this. */
    private val dotsInset = 14f

    private fun check(name: String, width: Int, font: Float, route: (Fixture) -> Route, start: androidx.compose.ui.test.SemanticsNodeInteractionCollection.() -> SemanticsNodeInteraction, end: androidx.compose.ui.test.SemanticsNodeInteractionCollection.() -> SemanticsNodeInteraction, startOf: (androidx.compose.ui.geometry.Rect) -> Float = { it.left }, endOf: (androidx.compose.ui.geometry.Rect) -> Float = { it.right }, tag: String, endTag: String? = null, endLabel: String? = null) =
        runDesktopComposeUiTest(width, 900) {
            val f = buildFixture(withDownloads = true)
            f.navigator.selectTab(Route.Library)
            val r = route(f)
            if (r != Route.Library) f.navigator.push(r)
            setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID, LocalDensity provides Density(1f, font)) { AppUnderTest(f) } }
            waitForIdle(); repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() }
            val first = onAllNodesWithTag(tag).onFirst().fetchSemanticsNode().let { n -> androidx.compose.ui.geometry.Rect(n.positionInRoot, androidx.compose.ui.geometry.Size(n.size.width.toFloat(), n.size.height.toFloat())) }
            val last = (if (endTag != null) onAllNodesWithTag(endTag) else onAllNodesWithContentDescription(endLabel!!)).onFirst().fetchSemanticsNode().let { n -> androidx.compose.ui.geometry.Rect(n.positionInRoot, androidx.compose.ui.geometry.Size(n.size.width.toFloat(), n.size.height.toFloat())) }
            val left = startOf(first)
            val right = width - endOf(last) + dotsInset
            // The press highlight of the dots must be whole: nothing above it in the tree may cut it (boundsInRoot is cut by every clip over a node).
            val node = (if (endTag != null) onAllNodesWithTag(endTag) else onAllNodesWithContentDescription(endLabel!!)).onFirst().fetchSemanticsNode()
            val cut = node.size.width - node.boundsInRoot.width
            assertTrue(cut <= 0.5f, "$name: the three dots' highlight is cut by ${cut}px")
            println("EDGES $name left=$left right=$right")
            assertTrue(abs(left - right) <= tolerance, "$name: the row starts $left from the left and ends $right from the right")
        }

    /** A [com.greenaltambe.vela.ui.components.MediaRow] is one node for the whole row, with its picture one Spacing.xs inside it. */
    private val inset: (androidx.compose.ui.geometry.Rect) -> Float = { it.left + 4f }

    private val noop: androidx.compose.ui.test.SemanticsNodeInteractionCollection.() -> SemanticsNodeInteraction = { onFirst() }

    @Test fun history() = check("history", 360, 1f, { Route.History }, noop, noop, startOf = inset, tag = "history.row", endTag = "history.rowMenu")
    @Test fun historyLargeText() = check("history-200", 360, 2f, { Route.History }, noop, noop, startOf = inset, tag = "history.row", endTag = "history.rowMenu")
    @Test fun playlist() = check("playlist", 360, 1f, { f -> Route.Playlist(f.services.playlists.all().first { !it.isWatchLater }.id) }, noop, noop, startOf = inset, tag = "playlist.row", endTag = "playlist.itemMenu")
    @Test fun watchLater() = check("watch-later", 360, 1f, { f -> Route.Playlist(f.services.playlists.watchLaterId()) }, noop, noop, startOf = inset, tag = "playlist.row", endTag = "playlist.itemMenu")
    @Test fun downloads() = check("downloads", 360, 1f, { Route.Downloads }, noop, noop, startOf = inset, tag = "downloads.row", endTag = "downloads.rowMenu")
    @Test fun library() = check("library", 360, 1f, { Route.Library }, noop, noop, tag = com.greenaltambe.vela.ui.look.ComponentIds.PLAYLIST_ROW, endLabel = "Playlist options")
}
