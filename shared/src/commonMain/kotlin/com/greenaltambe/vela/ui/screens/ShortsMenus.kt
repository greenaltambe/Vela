package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntRect
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.CaptionStyle
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.player.PlaybackSession
import com.greenaltambe.vela.ui.LocalIncognitoActions
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaVideoSubject
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.player.CaptionStyleContent
import com.greenaltambe.vela.ui.player.SpeedMenuContent
import com.greenaltambe.vela.ui.player.formatSpeed
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.IconSlot

/**
 * The three-dot menu of the Short on screen, which holding the picture opens too: the form of every other video's menu, with the captions and the speed in it, since a Short
 * has no player buttons of its own. It stays in the page while it is closed, for the questions a choice in it may lead to.
 */
@Composable
internal fun ShortsMenus(
    services: AppServices, navigator: Navigator, session: PlaybackSession, video: VideoSummary, open: Boolean, /** Beside what it opens with a mouse. */ anchor: IntRect?, speed: Float, onDismiss: () -> Unit,
    captionStyle: CaptionStyle, onCaptionStyle: (CaptionStyle) -> Unit, onCaptionsOn: (Boolean) -> Unit, onNote: (String) -> Unit,
) {
    var saving by remember(video.id) { mutableStateOf(false) }
    val download = rememberDownloadAction(services, video)
    if (saving) SaveSheet(services, video, onMessage = { note, error -> (note ?: error)?.let(onNote) }, onChanged = {}, onDismiss = { saving = false })
    if (!open) return
    val toasts = LocalUndoToasts.current
    val scope = rememberCoroutineScope()
    val tracks by session.captions.collectAsState()
    val active by session.activeCaption.collectAsState()
    val revision = playlistRevision(services)
    val later = remember(revision, video.id) { services.playlists.all().firstOrNull { it.isWatchLater && !it.isReadOnly }?.let { it to services.playlists.contains(it.id, video.id) } }
    val incognito = LocalIncognitoActions.current

    val quick = listOfNotNull(
        later?.let { (list, has) ->
            VelaAction(if (has) "In Watch later" else "Save to Watch later", AppIcons.of(IconSlot.WATCH_LATER, has), short = "Watch later", selected = has, tag = "shorts.watchLater") { toggleInPlaylist(scope, services, toasts, list, video, has) {} }
        },
        VelaAction("Save to playlist", AppIcons.save, short = "Save", tag = "shorts.save") { saving = true },
        download,
        VelaAction("Open as a video", AppIcons.fullscreen, short = "As a video", tag = "shorts.open") { session.stop(); navigator.push(Route.Video(video, null, asVideoPage = true)) },
    )
    val captions = VelaActionPage("Captions", listOf(
        listOf(VelaAction("Caption style", AppIcons.captions, value = captionStyle.size.label, page = VelaActionPage("Caption style") { CaptionStyleContent(captionStyle, onCaptionStyle) }, tag = "shorts.captionStyle")),
        listOf(VelaAction("Off", selected = active == null) { session.selectCaption(null); onCaptionsOn(false) }) + tracks.map { t -> VelaAction(t.label, selected = active == t) { session.selectCaption(t); onCaptionsOn(true) } },
    ))
    val playing = listOf(
        if (tracks.isEmpty()) VelaAction("Captions", AppIcons.captions, value = "None", enabled = false, tag = "shorts.captionsMenu") else VelaAction("Captions", AppIcons.captions, value = active?.label ?: "Off", page = captions, tag = "shorts.captionsMenu"),
        VelaAction("Speed", AppIcons.speed, value = formatSpeed(speed), page = VelaActionPage("Speed", value = formatSpeed(speed)) { SpeedMenuContent(speed) { session.setSpeed(it) } }, tag = "shorts.speed"),
    )
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val go = listOfNotNull(
        VelaAction("Copy link", AppIcons.link, tag = "shorts.copyLink") { clipboard.setText(androidx.compose.ui.text.AnnotatedString("https://youtube.com/shorts/${video.id}")); onNote("Link copied") },
        VelaAction("Go to channel", AppIcons.account, pictures = listOfNotNull(video.channelAvatarUrl), tag = "shorts.goToChannel") { navigator.push(Route.Channel(video.channelId, video.channelName, if (video.channelId.isBlank()) video.id else "")) },
        if (incognito != null && !services.isPrivate) VelaAction(incognito.openLabel, AppIcons.incognito, tag = "shorts.incognito") { session.stop(); incognito.openInIncognito(video.copy(isShort = true)) } else null,
    )
    val name = video.channelName.ifBlank { "Channel" }
    val block = VelaAction("Block channel", AppIcons.shield, "Left out of lists and search too", destructive = true, tag = "shorts.block") {
        if (services.blocklist.blockChannel(video.channelId, video.channelName)) toasts.show("$name is blocked") { services.blocklist.unblockChannel(video.channelId) }
    }
    // Hiding is a lasting note about the viewer: not taken while incognito.
    val less = when {
        video.channelId.isBlank() -> emptyList()
        services.isPrivate -> listOf(block)
        else -> listOf(VelaAction("Hide or block channel", AppIcons.shield, tag = "shorts.less", page = VelaActionPage(name, listOf(listOf(
            VelaAction("Hide from Home", AppIcons.home, "Still in search and Subscriptions", tag = "shorts.hideChannel") {
                services.homePrefs.hideChannel(video.channelId); toasts.show("$name is hidden from Home") { services.homePrefs.restoreChannel(video.channelId) }
            },
            block,
        )))))
    }
    VelaItemMenu(onDismiss, quick, listOf(playing, go, less), Modifier.testTag("shorts.options"), anchor.takeIf { LocalVelaPlatform.current.pointer }, "Options for ${video.title.ifBlank { "this Short" }}") { VelaVideoSubject(video) }
}
