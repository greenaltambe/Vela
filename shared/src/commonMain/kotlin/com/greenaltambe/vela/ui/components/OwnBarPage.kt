package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.nav.LocalTopBarInset
import com.greenaltambe.vela.ui.nav.LocalTranslucentBars
import com.greenaltambe.vela.ui.nav.frostedArea
import com.greenaltambe.vela.ui.nav.holdsClicks
import com.greenaltambe.vela.ui.nav.recordsBackdrop
import com.greenaltambe.vela.ui.nav.rememberBarBackdrop

/**
 * A page with a header of its own ([bar]: a top bar, a search field). With solid bars [content] sits under it. With translucent bars [content] runs beneath
 * it and shows through, blurred, and finds the header's height in [LocalTopBarInset], so that its lists start below (see
 * [com.greenaltambe.vela.ui.nav.barPadding]). [content] gets the modifier that places it. A header that collapses is followed within the same frame.
 */
@Composable
fun OwnBarPage(modifier: Modifier, bar: @Composable ColumnScope.(translucent: Boolean) -> Unit, content: @Composable (Modifier) -> Unit) {
    if (!LocalTranslucentBars.current) {
        Column(modifier) {
            bar(false)
            content(Modifier.weight(1f).fillMaxWidth())
        }
        return
    }
    val blurOk = remember { com.greenaltambe.vela.ui.platform.backdropBlurSupported() }
    val backdrop = rememberBarBackdrop()
    val cs = MaterialTheme.colorScheme
    Scaffold(
        modifier,
        topBar = {
            Column(Modifier.fillMaxWidth().frostedArea(if (blurOk) backdrop else null, cs.surface, edge = com.greenaltambe.vela.ui.theme.VelaTheme.surfaces.line, edgeAtBottom = true).testTag("page.top").holdsClicks()) { bar(true) }
        },
        containerColor = Color.Transparent,
        // The window's own edges are already taken care of by the headers and the shell.
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
    ) { padding ->
        CompositionLocalProvider(LocalTopBarInset provides padding.calculateTopPadding()) {
            content(Modifier.fillMaxSize().then(if (blurOk) Modifier.recordsBackdrop(backdrop) else Modifier))
        }
    }
}

/**
 * A heading between the rows of a list (a day in History). With solid bars it stays at the top while its rows scroll by. Under a translucent bar a heading
 * stuck to the top would be behind the bar, so there it scrolls with the rows and the page shows the current one below the bar instead.
 */
@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.listHeading(key: String, underBar: Boolean, content: @Composable () -> Unit) {
    if (underBar) item(key = key, contentType = HEADING) { content() }
    else stickyHeader(key = key, contentType = HEADING) { content() }
}

internal const val HEADING = "day"
