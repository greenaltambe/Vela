package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.CaptionStyle
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoInfo
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.extractor.plainDescription
import com.greenaltambe.vela.player.PlaybackSession
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.components.VelaSheet
import com.greenaltambe.vela.ui.components.formatAge
import com.greenaltambe.vela.ui.components.formatViews
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.player.CaptionStyleContent
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaPagedMenu
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.ui.player.SpeedMenuContent
import com.greenaltambe.vela.ui.player.formatSpeed
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing

/** The menus of the Shorts player: its options, and the playlists to save to. */
enum class ShortsMenu { OPTIONS, SAVE }

/**
 * The options of the Short on screen, opened from the three-dot button or by holding the picture: Description, Captions (with their style), Playback speed,
 * Save to a playlist, Copy link, Open the channel, Open as a normal video. The lists open in place, with a way back.
 */
@Composable
internal fun ShortsMenus(
    services: AppServices, navigator: Navigator, session: PlaybackSession, video: VideoSummary, menu: ShortsMenu, speed: Float,
    onMenu: (ShortsMenu?) -> Unit,
    captionStyle: CaptionStyle, onCaptionStyle: (CaptionStyle) -> Unit,
    onCaptionsOn: (Boolean) -> Unit,
    onNote: (String) -> Unit,
    /** Opens the video page's own description panel under the picture (the same one the long videos use). */
    onDescription: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val toasts = LocalUndoToasts.current
    val tracks by session.captions.collectAsState()
    val active by session.activeCaption.collectAsState()
    val close = { onMenu(null) }
    if (menu == ShortsMenu.SAVE) { SaveSheet(services, video, onMessage = { note, error -> (note ?: error)?.let(onNote) }, onChanged = {}, onDismiss = close); return }
    val style = VelaAction("Caption style", AppIcons.tune, value = captionStyle.size.label, page = VelaActionPage("Caption style") { CaptionStyleContent(captionStyle, onCaptionStyle) })
    val captions = VelaActionPage("Captions", listOf(
        listOf(VelaAction("Off", selected = active == null) { session.selectCaption(null); onCaptionsOn(false) }) + tracks.map { t -> VelaAction(t.label, selected = active == t) { session.selectCaption(t); onCaptionsOn(true) } },
        listOf(style),
    ))
    val incognito = com.greenaltambe.vela.ui.LocalIncognitoActions.current
    VelaPagedMenu(
        close,
        listOf(
            listOf(
                VelaAction("Description", AppIcons.info, onClick = onDescription),
                if (tracks.isEmpty()) VelaAction("Captions", AppIcons.captions, value = "None", enabled = false) else VelaAction("Captions", AppIcons.captions, value = active?.label ?: "Off", page = captions),
                VelaAction("Speed", AppIcons.speed, value = formatSpeed(speed), page = VelaActionPage("Speed", value = formatSpeed(speed)) { SpeedMenuContent(speed) { session.setSpeed(it) } }),
            ),
            listOfNotNull(
                VelaAction("Save to playlist", AppIcons.save) { onMenu(ShortsMenu.SAVE) },
                VelaAction("Copy link", AppIcons.link) { clipboard.setText(AnnotatedString("https://youtube.com/shorts/${video.id}")); toasts.show("Link copied") },
                if (video.channelId.isNotBlank()) VelaAction("Go to ${video.channelName.ifBlank { "channel" }}", AppIcons.account) { navigator.push(Route.Channel(video.channelId, video.channelName)) } else null,
                VelaAction("Open as a normal video", AppIcons.fullscreen) { session.stop(); navigator.push(Route.Video(video, null, asVideoPage = true)) },
                if (incognito != null && !services.isPrivate) VelaAction(incognito.openLabel, AppIcons.incognito) { session.stop(); incognito.openInIncognito(video.copy(isShort = true)) } else null,
            ),
        ),
        Modifier.testTag("shorts.options"), title = "Short",
    )
}
