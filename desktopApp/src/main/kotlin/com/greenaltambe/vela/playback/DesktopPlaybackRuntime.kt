package com.greenaltambe.vela.playback

import com.greenaltambe.vela.core.network.FixedNetworkMonitor
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.WatchHistoryRepository
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.player.PlaybackAddon
import com.greenaltambe.vela.player.PlaybackSession
import com.greenaltambe.vela.player.mpv.FreeMemory
import com.greenaltambe.vela.player.mpv.MpvConfig
import com.greenaltambe.vela.player.mpv.MpvLibrary
import com.greenaltambe.vela.player.mpv.MpvPlayerController
import com.greenaltambe.vela.player.mpv.constraintsFromDecoderList
import com.greenaltambe.vela.privacy.IncognitoExtractor
import com.greenaltambe.vela.privacy.Privacy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The libmpv player and the [PlaybackSession] that drives it, as one unit with one [close]. [create] returns null
 * (with the reason) when libmpv cannot be loaded, so the app still starts, without playback.
 */
class DesktopPlaybackRuntime private constructor(
    val controller: MpvPlayerController,
    extractor: Extractor,
    settings: SettingsResolver,
    history: WatchHistoryRepository,
    addons: List<PlaybackAddon>,
    accountId: () -> String,
    privacy: Privacy,
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // What this machine can decode (Fedora's ffmpeg-free has no H.264) decides which streams are asked for.
    private val constraints = constraintsFromDecoderList(controller.property("decoder-list"))

    /** The controller the session drives: mpv, or a DLNA device while casting. */
    val switching = com.greenaltambe.vela.cast.SwitchingController(controller)
    val cast = com.greenaltambe.vela.cast.CastManager(com.greenaltambe.vela.cast.dlna.DlnaCastBackend(scope), switching)

    val session = PlaybackSession(
        IncognitoExtractor(com.greenaltambe.vela.extractor.TimeoutExtractor(extractor)) { privacy.isPrivate }, switching, settings, history, scope,
        network = FixedNetworkMonitor(), constraints = { constraints.copy(castOnly = cast.casting) }, addons = addons, accountId = accountId, privacy = privacy,
    )

    // Memory the video freed goes back to the system (Linux); off the main thread, though a call takes only milliseconds.
    init { scope.launch(Dispatchers.Default) { FreeMemory.keepReleasing(controller.state) } }

    override fun close() {
        session.release() // stops it, and it follows the incognito switch no more
        cast.stopDiscovery()
        scope.cancel()
        controller.release()
    }

    companion object {
        fun create(extractor: Extractor, settings: SettingsResolver, history: WatchHistoryRepository, addons: List<PlaybackAddon> = emptyList(), accountId: () -> String = { com.greenaltambe.vela.data.LOCAL_ACCOUNT }, privacy: Privacy = Privacy()): Result<DesktopPlaybackRuntime> =
            MpvLibrary.load().mapCatching { backend ->
                DesktopPlaybackRuntime(MpvPlayerController(backend, MpvConfig()), extractor, settings, history, addons, accountId, privacy)
            }
    }
}
