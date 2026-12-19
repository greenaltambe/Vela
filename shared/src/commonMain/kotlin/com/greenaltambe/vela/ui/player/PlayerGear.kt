package com.greenaltambe.vela.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import com.greenaltambe.vela.cast.CastManager
import com.greenaltambe.vela.core.settings.CaptionStyle
import com.greenaltambe.vela.core.settings.VolumeBoost
import com.greenaltambe.vela.library.SleepTimerMode
import com.greenaltambe.vela.library.SleepTimerPresets
import com.greenaltambe.vela.player.PlaybackSession
import com.greenaltambe.vela.player.PlayerHost
import com.greenaltambe.vela.player.SessionState
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionGroup
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaChoiceTiles
import com.greenaltambe.vela.ui.designsystem.VelaPagedMenu
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/** The lists of the player's settings, by their titles: what a button opens straight away. */
object PlayerPages {
    const val QUALITY = "Quality"
    const val SPEED = "Speed"
    const val CAPTIONS = "Captions"
    const val SLEEP = "Sleep timer"
    const val MORE = "More"
}

/** The settings the page owns, each null where the platform or the caller has none. */
class PlayerOptions(
    val autoplay: Boolean? = null, val onAutoplay: ((Boolean) -> Unit)? = null, val repeat: Boolean? = null, val onRepeat: ((Boolean) -> Unit)? = null,
    val captionStyle: CaptionStyle = CaptionStyle(), val onCaptionStyle: ((CaptionStyle) -> Unit)? = null, val boost: VolumeBoost? = null, val onBoost: ((VolumeBoost) -> Unit)? = null,
)

/**
 * What the gear opens: the same list in every mode, each row with what is chosen now, and under More what is rarely changed. [start] opens one of its lists straight away.
 * Over a full screen ([beside]) it is a card at the right, and the film goes on next to it.
 */
@Composable
internal fun PlayerSettings(host: PlayerHost, options: PlayerOptions, start: List<String>, corner: IntOffset, beside: Boolean, margins: PaddingValues, onStats: () -> Unit, onDismiss: () -> Unit) {
    val session = host.session
    val ready = session.state.collectAsState().value as? SessionState.Ready
    val speed = host.controllerState.collectAsState().value.speed
    val playing = host.stats.collectAsState().value.videoResolution?.substringAfter('x', "")?.takeWhile { it.isDigit() }?.toIntOrNull()
    val captions by session.captions.collectAsState()
    val caption by session.activeCaption.collectAsState()
    val tracks by session.audioTracks.collectAsState()
    val track by session.audioTrack.collectAsState()
    val sleep by session.sleepTimer.collectAsState()
    val cast = host.cast
    val connected = cast?.connected?.collectAsState()?.value

    val max = ready?.maxHeight
    val quality = VelaActionPage(PlayerPages.QUALITY, listOf((listOf<Int?>(null) + ready?.heights.orEmpty()).map { h ->
        VelaAction(if (h == null) "Auto" else "${h}p", selected = h == max, tag = "player.quality.${h ?: "auto"}") { session.selectQuality(h) }
    }))
    val speeds = VelaActionPage(PlayerPages.SPEED, value = formatSpeed(speed)) { SpeedMenuContent(speed) { session.setSpeed(it) } }
    val style = options.onCaptionStyle?.let { change ->
        VelaAction("Caption style", AppIcons.captions, value = options.captionStyle.size.label, page = VelaActionPage("Caption style") { CaptionStyleContent(options.captionStyle, change) }, tag = "player.settings.captionStyle")
    }
    // The style first: a video can have so many languages that it would be out of sight below them.
    val subtitles = VelaActionPage(PlayerPages.CAPTIONS, listOfNotNull(
        style?.let { listOf(it) },
        listOf(VelaAction("Off", selected = caption == null, tag = "player.captions.off") { session.selectCaption(null) }) +
            captions.map { c -> VelaAction(c.label, selected = c == caption, tag = "player.captions.track") { session.selectCaption(c) } },
    ))
    val timer = VelaActionPage(PlayerPages.SLEEP, listOf(
        listOf(VelaAction("Off", selected = sleep == null, tag = "player.sleep.off") { session.setSleepTimer(null) }) +
            SleepTimerPresets.map { p -> VelaAction(describeTimer(p), selected = sleep?.mode == p, tag = "player.sleep.${describeTimer(p)}") { session.setSleepTimer(p) } },
    ))
    val inUse = track ?: tracks.firstOrNull { it.original }?.key ?: tracks.firstOrNull()?.key
    val more = VelaActionPage(PlayerPages.MORE, listOf(
        listOfNotNull(
            if (options.repeat != null && options.onRepeat != null) VelaAction("Repeat", AppIcons.refresh, checked = options.repeat, tag = "player.settings.repeat") { options.onRepeat.invoke(!options.repeat) } else null,
            if (tracks.isEmpty()) null else VelaAction(
                "Audio track", AppIcons.audioTrack, value = tracks.firstOrNull { it.key == inUse }?.label, tag = "player.settings.audio",
                page = VelaActionPage("Audio track", listOf(tracks.map { t -> VelaAction(t.label, selected = t.key == inUse) { session.selectAudioTrack(if (t.original) null else t.key) } })),
            ),
            options.onBoost?.let { change -> options.boost?.let { b -> VelaAction("Volume boost", AppIcons.volume, value = b.label, page = VelaActionPage("Volume boost") { BoostContent(b, change) }, tag = "player.settings.boost") } },
            style,
            cast?.let { c -> VelaAction("Cast to TV", AppIcons.cast, value = connected?.name, page = VelaActionPage("Cast to TV") { CastContent(c, session, onDismiss) }, tag = "player.settings.cast") },
        ),
        listOf(VelaAction("Stats for nerds", AppIcons.info, tag = "player.settings.stats", onClick = onStats)),
    ))
    VelaPagedMenu(
        onDismiss,
        listOf(
            listOf(
                VelaAction("Quality", AppIcons.quality, value = max?.let { "${it}p" } ?: playing?.let { "Auto, ${it}p" } ?: "Auto", page = quality, tag = "player.settings.quality"),
                VelaAction("Speed", AppIcons.speed, value = formatSpeed(speed), page = speeds, tag = "player.settings.speed"),
                // Without any the row stays, greyed and with the reason, so that the list is the same for every video.
                if (captions.isEmpty()) VelaAction("Captions", AppIcons.captions, value = "None", enabled = false, tag = "player.settings.captions")
                else VelaAction("Captions", AppIcons.captions, value = caption?.label ?: "Off", page = subtitles, tag = "player.settings.captions"),
                VelaAction("Sleep timer", AppIcons.timer, value = sleep?.let { describeTimer(it.mode) } ?: "Off", page = timer, tag = "player.settings.sleep"),
            ),
            listOfNotNull(
                if (options.autoplay != null && options.onAutoplay != null) VelaAction("Autoplay", AppIcons.skipNext, checked = options.autoplay, tag = "player.settings.autoplay") { options.onAutoplay.invoke(!options.autoplay) } else null,
                VelaAction("More", AppIcons.tune, page = more, tag = "player.settings.more"),
            ),
        ),
        Modifier.testTag("player.menu"), "Player settings", start, corner, beside, margins,
    )
}

internal fun describeTimer(mode: SleepTimerMode) = when (mode) {
    is SleepTimerMode.After -> "${mode.duration.inWholeMinutes} min"
    SleepTimerMode.EndOfVideo -> "End of video"
}

@Composable
private fun BoostContent(boost: VolumeBoost, onChange: (VolumeBoost) -> Unit) {
    val space = VelaTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(VelaTheme.styles.sheet.gap)) {
        VelaChoiceTiles(VolumeBoost.entries.map { b -> VelaAction(b.label, selected = b == boost, tag = "boost.${b.name.lowercase()}") { onChange(b) } }, columns = 4)
        Text("Makes quiet videos louder than your phone's maximum.", Modifier.padding(horizontal = space.xs), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Only where it matters: at +6 dB and above, in the container colour Material uses for caution.
        androidx.compose.animation.AnimatedVisibility(boost.db >= 6) {
            Row(
                Modifier.fillMaxWidth().clip(VelaTheme.styles.sheet.groupShape).background(MaterialTheme.colorScheme.errorContainer).padding(space.md).testTag("boost.warning"),
                horizontalArrangement = Arrangement.spacedBy(space.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.info, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text("Loud videos can distort at this level. If the sound turns harsh, choose a lower step.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

/** The devices on the network this video can be sent to; searching runs while the list is open. */
@Composable
private fun CastContent(cast: CastManager, session: PlaybackSession, onDismiss: () -> Unit) {
    val space = VelaTheme.spacing
    val targets by cast.targets.collectAsState()
    val connected by cast.connected.collectAsState()
    val error by cast.error.collectAsState()
    DisposableEffect(cast) { cast.startDiscovery(); onDispose { cast.stopDiscovery() } }
    Column(verticalArrangement = Arrangement.spacedBy(space.sm)) {
        val rows = listOfNotNull(if (connected == null) null else VelaAction("Stop casting", AppIcons.close, "Play on this device again") { cast.disconnect(session); onDismiss() }) +
            targets.map { t -> VelaAction(t.name, AppIcons.cast, selected = t.id == connected?.id) { cast.connect(t, session); onDismiss() } }
        if (rows.isNotEmpty()) VelaActionGroup(rows)
        if (targets.isEmpty()) Text(
            "Looking for TVs and speakers on this Wi-Fi network (DLNA / UPnP). The device must be on the same network and have DLNA or \"media renderer\" turned on.",
            Modifier.padding(space.sm).testTag("cast.empty"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        error?.let { Text(it, Modifier.padding(space.sm).testTag("cast.error"), color = MaterialTheme.colorScheme.error) }
    }
}
