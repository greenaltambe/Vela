package com.greenaltambe.vela.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.privacy.IncognitoSwitch
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.screens.HomeFeedStore
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing

/** What a video can be asked to do about incognito. [openLabel] names the menu line ("a tab" on the desktop). */
class IncognitoActions(val openLabel: String, val openInIncognito: (VideoSummary) -> Unit, val openNormally: (VideoSummary) -> Unit)

/**
 * Provided by a host that handles incognito itself and shows it its own way (the desktop: tabs). Where nothing is provided there is one page stack and one
 * player, and the shell does it: the app-wide switch, a bar with Exit, and the question on coming back.
 */
val LocalIncognitoHost = staticCompositionLocalOf<IncognitoActions?> { null }

/** The actions in force for what is below (the host's, or the shell's own); null outside the app shell. */
val LocalIncognitoActions = staticCompositionLocalOf<IncognitoActions?> { null }

/** True under the incognito bar, which has taken the status bar's room: code that reads the top inset as a number must read none. */
val LocalStatusBarTaken = staticCompositionLocalOf { false }

/** Keeps one page stack in step with the app-wide switch: what was loaded as the account goes when it turns on, what was visited when it turns off. */
fun incognitoPages(navigator: Navigator, homeFeed: HomeFeedStore): IncognitoSwitch.Listener = object : IncognitoSwitch.Listener {
    override fun beforeOn() {
        if (navigator.nowPlaying != null) navigator.touchedIncognito = true
        homeFeed.clear(); navigator.forgetPages()
    }
    override fun beforeOff() {
        if (!navigator.touchedIncognito) return
        homeFeed.clear(); navigator.leaveIncognito()
    }
}

/** A link shared into the app to be opened in incognito: as "Open in incognito" does from a video's menu. False when [text] holds no YouTube address. */
fun Navigator.openSharedInIncognito(switch: IncognitoSwitch, text: String): Boolean {
    switch.choose()
    clearQueue()
    return openYoutubeLink(text)
}

/** The strip over every screen while incognito: what is on, and the way out. */
@Composable
fun IncognitoBar(onExit: () -> Unit, modifier: Modifier = Modifier) {
    com.greenaltambe.vela.ui.platform.DarkBehindStatusBar()
    Row(
        modifier.fillMaxWidth().background(ExtraColors.incognito).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(min = 40.dp).padding(horizontal = Spacing.md).testTag("incognito.bar"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(AppIcons.incognito, null, Modifier.size(18.dp), tint = ExtraColors.onIncognito)
        Text("Incognito", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = ExtraColors.onIncognito, maxLines = 1, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = onExit, modifier = Modifier.testTag("incognito.exit")) { Text("Exit", color = ExtraColors.incognitoAccent, maxLines = 1) }
    }
}

@Composable
fun StillIncognitoDialog(onStay: () -> Unit, onExit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onStay,
        icon = { Icon(AppIcons.incognito, null) },
        title = { Text("Still incognito") },
        text = { Text("You were away for a while and incognito is still on: nothing you watch or search is being recorded.") },
        confirmButton = { TextButton(onClick = onStay, modifier = Modifier.testTag("incognito.stay")) { Text("Stay") } },
        dismissButton = { TextButton(onClick = onExit, modifier = Modifier.testTag("incognito.leave")) { Text("Exit") } },
    )
}

/** "Open in incognito" for the small drop-down menus of rows (cards use the video sheet). Nothing when already incognito. */
@Composable
fun IncognitoMenuItem(services: AppServices, video: VideoSummary, onDone: () -> Unit) {
    val actions = LocalIncognitoActions.current ?: return
    if (services.isPrivate) return
    DropdownMenuItem(
        text = { Text(actions.openLabel) }, leadingIcon = { Icon(AppIcons.incognito, null) },
        onClick = { onDone(); actions.openInIncognito(video) }, modifier = Modifier.testTag("video.menu.incognito"),
    )
}
