package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.ErrorState
import com.greenaltambe.vela.ui.designsystem.VelaAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.Spacing

/** A link named a channel ("youtube.com/@someone"): finds which one it is and puts its page in this one's place. */
@Composable
fun ChannelLinkScreen(services: AppServices, navigator: Navigator, route: Route.ChannelLink, modifier: Modifier = Modifier) {
    var failed by remember(route) { mutableStateOf(false) }
    var attempt by remember(route) { mutableStateOf(0) }
    val uri = LocalUriHandler.current
    LaunchedEffect(route, attempt) {
        failed = false
        val page = (services.extractor.channel(route.path) as? ExtractorResult.Success)?.value
        // Only a real channel id goes on: it is what subscribing and the channel's tabs are keyed by.
        if (page != null && page.id.startsWith("UC")) navigator.replace(Route.Channel(page.id, page.name)) else failed = true
    }
    Column(modifier.fillMaxSize().padding(Spacing.lg).testTag("channel.link"), verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!failed) LoadingSpinner()
        else {
            ErrorState(route.url, { attempt++ }, title = "This channel could not be opened here", other = VelaAction("Open in browser", tag = "channel.link.browser") { runCatching { uri.openUri(route.url) } })
        }
    }
}
