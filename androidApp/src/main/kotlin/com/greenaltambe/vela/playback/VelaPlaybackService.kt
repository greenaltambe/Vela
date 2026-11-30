package com.greenaltambe.vela.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.ListenableFuture
import com.greenaltambe.vela.MainActivity

/**
 * Keeps audio playing with the app in the background and shows the media notification / lock screen controls. The
 * player itself belongs to [PlaybackRuntime]; this service only wraps it in a [MediaSession], so destroying the
 * service never destroys the player.
 *
 * Media3 promotes the service to the foreground (type `mediaPlayback`, see the manifest) when playback starts and
 * demotes it when playback stops.
 */
class VelaPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val runtime = PlaybackRuntime.get(this)
        session = MediaSession.Builder(this, SystemControlsPlayer(runtime.player, runtime::systemNext)).setSessionActivity(open).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiping the app away stops playback, like any video app; the session service pauses and stops itself. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        pauseAllPlayersAndStopSelf()
    }

    override fun onDestroy() {
        session?.release() // not the player: it is shared and owned by PlaybackRuntime
        session = null
        super.onDestroy()
    }
}

/**
 * The player as the notification, lock screen and other apps' media controls see it. ExoPlayer holds one video at a time and so has no "next" of its
 * own: it is offered here and handed to [next], which picks the video as the app's own button does. Until [next]'s future completes the controls keep
 * the old video's state, so the notification stays up while the new one loads. "Previous" stays ExoPlayer's: it starts the video over.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class SystemControlsPlayer(player: Player, private val next: () -> ListenableFuture<*>) : ForwardingSimpleBasePlayer(player) {
    override fun getState(): State {
        val state = super.getState()
        val commands = state.availableCommands.buildUpon().addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM).build()
        return state.buildUpon().setAvailableCommands(commands).build()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> =
        if (seekCommand == Player.COMMAND_SEEK_TO_NEXT || seekCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) next()
        else super.handleSeek(mediaItemIndex, positionMs, seekCommand)
}
