package com.greenaltambe.vela.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.greenaltambe.vela.ui.platform.PlatformBackHandler

/** What Escape closes on the page that is showing before it leaves the page: an open side panel registers itself here (desktop). */
class CloseHandle { var action: (() -> Unit)? = null }

val LocalCloseHandle = staticCompositionLocalOf<CloseHandle?> { null }

/** While this is on screen the way back (Escape on a desktop, Back on Android) does [onClose] instead of leaving the page. */
@Composable
fun ClosesFirst(onClose: () -> Unit) {
    val handle = LocalCloseHandle.current
    val latest by rememberUpdatedState(onClose)
    DisposableEffect(handle) {
        val mine: () -> Unit = { latest() }
        handle?.action = mine
        onDispose { if (handle?.action === mine) handle.action = null }
    }
    PlatformBackHandler(true) { latest() }
}
