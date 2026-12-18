package com.greenaltambe.vela.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** How many things on screen draw something dark behind the status bar whatever the theme is (Shorts, the incognito bar). */
@Stable
class SystemBarsState {
    private var dark by mutableIntStateOf(0)
    val overDark: Boolean get() = dark > 0
    internal fun add() { dark++ }
    internal fun remove() { dark-- }
}

val LocalSystemBars = staticCompositionLocalOf { SystemBarsState() }

/** Put this next to whatever draws a dark top edge in every theme: the clock and the signal icons are light while it is on screen. */
@Composable
fun DarkBehindStatusBar() {
    val bars = LocalSystemBars.current
    DisposableEffect(bars) { bars.add(); onDispose { bars.remove() } }
}

/** Colours the system's own icons to suit what Vela draws behind them: Vela's theme can differ from the phone's. Does nothing on desktop. */
@Composable
expect fun SystemBarIcons(lightStatusIcons: Boolean, lightNavigationIcons: Boolean)
