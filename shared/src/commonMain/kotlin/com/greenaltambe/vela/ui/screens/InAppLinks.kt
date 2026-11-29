package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import com.greenaltambe.vela.ui.nav.LocalNavigator

/** What the surrounding [InAppLinks] close when a link opens in Vela, so one set deeper (a comment) still closes the sheet it is in. */
private val LocalAfterLink = compositionLocalOf<() -> Unit> { {} }

/**
 * For text that comes from YouTube: inside [content] a link to a video, playlist or channel opens in Vela and any other goes to the system.
 * [onOpened] closes what the link was tapped in. Not for "Open in browser" buttons, which must stay with the system.
 */
@Composable
fun InAppLinks(onOpened: () -> Unit = {}, content: @Composable () -> Unit) {
    val navigator = LocalNavigator.current
    val outside = LocalUriHandler.current
    val around = LocalAfterLink.current
    if (navigator == null) { content(); return }
    val after = { onOpened(); around() }
    val inside = object : UriHandler {
        override fun openUri(uri: String) { if (navigator.openYoutubeLink(uri)) after() else runCatching { outside.openUri(uri) } }
    }
    CompositionLocalProvider(LocalUriHandler provides inside, LocalAfterLink provides after, content = content)
}
