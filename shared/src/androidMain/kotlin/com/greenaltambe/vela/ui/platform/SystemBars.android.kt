package com.greenaltambe.vela.ui.platform

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat

@Composable
actual fun SystemBarIcons(lightStatusIcons: Boolean, lightNavigationIcons: Boolean) {
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = !lightStatusIcons
        bars.isAppearanceLightNavigationBars = !lightNavigationIcons
    }
}
