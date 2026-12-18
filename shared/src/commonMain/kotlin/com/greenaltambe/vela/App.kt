package com.greenaltambe.vela

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.AppShell
import com.greenaltambe.vela.ui.theme.AppTheme

/** The whole app: theme from the settings, then the navigation shell. The platform entry points build [services]. */
@Composable
fun App(services: AppServices, navigator: Navigator = remember { Navigator() }, startupAnimation: Boolean = false, homeFeed: com.greenaltambe.vela.ui.screens.HomeFeedStore = remember { com.greenaltambe.vela.ui.screens.HomeFeedStore() }, onSplashDone: () -> Unit = {}) {
    // The Interface size scales the whole window on desktop (text, targets and pictures together); a phone keeps the system's display size.
    val revision by services.settings.revision.collectAsState()
    val cardSize = remember(revision) { services.settings.resolve(com.greenaltambe.vela.core.settings.LookSettings.cardSize) }
    val scale = remember(revision) { services.settings.resolve(com.greenaltambe.vela.core.settings.LookSettings.uiScale).factor }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val desktop = com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current == com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP
    val scaled = remember(density, scale, desktop) { if (desktop && scale != 1f) androidx.compose.ui.unit.Density(density.density * scale, density.fontScale) else density }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides scaled,
        com.greenaltambe.vela.ui.layout.LocalCardSizing provides remember(cardSize) { com.greenaltambe.vela.ui.layout.CardSizing(cardSize) },
    ) {
        AppTheme(services.settings) {
            val dark = com.greenaltambe.vela.ui.theme.isDarkTheme()
            com.greenaltambe.vela.ui.platform.SystemBarIcons(lightStatusIcons = dark || com.greenaltambe.vela.ui.platform.LocalSystemBars.current.overDark, lightNavigationIcons = dark)
            AppShell(services, navigator, startupAnimation, homeFeed, onSplashDone)
        }
    }
}
