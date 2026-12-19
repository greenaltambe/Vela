package com.greenaltambe.vela.ui.components

import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform

/** What Ctrl+R does on the page that is showing: the page registers its refresh here (desktop). */
class RefreshHandle { var action: (() -> Unit)? = null }

val LocalRefreshHandle = staticCompositionLocalOf<RefreshHandle?> { null }

/**
 * Pull to refresh on touch screens. On desktop there is no pulling, so the page gets a refresh button in its corner and answers Ctrl+R instead; with [button] false it has one of its own.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RefreshBox(isRefreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, button: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    if (!LocalVelaPlatform.current.pointer) {
        val state = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
        // Material's expressive pull-to-refresh: the loading indicator morphs as you pull and keeps going while it refreshes.
        PullToRefreshBox(
            isRefreshing = isRefreshing, onRefresh = onRefresh, modifier = modifier, state = state,
            indicator = { androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.LoadingIndicator(state = state, isRefreshing = isRefreshing, modifier = Modifier.align(Alignment.TopCenter).padding(top = com.greenaltambe.vela.ui.nav.LocalTopBarInset.current)) },
            content = content,
        )
        return
    }
    val handle = LocalRefreshHandle.current
    val latest by rememberUpdatedState(onRefresh)
    DisposableEffect(handle) {
        val mine: () -> Unit = { latest() }
        handle?.action = mine
        onDispose { if (handle?.action === mine) handle.action = null }
    }
    Box(modifier) {
        content()
        if (button) IconButton(
            onClick = onRefresh, enabled = !isRefreshing,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                // Above a see-through bottom bar, where the page runs under it.
                .padding(end = Spacing.md, bottom = Spacing.md + com.greenaltambe.vela.ui.nav.LocalBarInset.current)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .testTag("page.refresh"),
        ) {
            if (isRefreshing) LoadingSpinner(Modifier.size(20.dp))
            else Icon(AppIcons.refresh, "Refresh (Ctrl+R)")
        }
    }
}
