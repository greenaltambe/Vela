package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.components.SecondaryButton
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
            Text("This channel could not be opened here.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(route.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            SecondaryButton("Retry", { attempt++ }, modifier = Modifier.testTag("channel.link.retry"))
            TextButton({ runCatching { uri.openUri(route.url) } }, Modifier.testTag("channel.link.browser")) { Text("Open in browser") }
        }
    }
}
