package com.greenaltambe.vela.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.google.common.util.concurrent.SettableFuture
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SystemControlsPlayerTest {
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    @Test fun nextIsOfferedForOneVideoAndHandedOver() {
        val exo = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
        val asked = mutableListOf<SettableFuture<Unit>>()
        val player = SystemControlsPlayer(exo) { SettableFuture.create<Unit>().also { asked += it } }
        exo.setMediaItem(MediaItem.fromUri("https://v/one")); idle()
        assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT))
        assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM))
        // Both are used: the framework's "skip to next" and a headset or notification button.
        player.seekToNext(); idle()
        assertEquals(1, asked.size)
        // While the next video loads, the app empties the player: the controls keep the old one, so the notification stays.
        exo.clearMediaItems(); idle()
        assertEquals(1, player.mediaItemCount)
        asked.single().set(Unit); idle()
        assertEquals(0, player.mediaItemCount)
        exo.setMediaItem(MediaItem.fromUri("https://v/two")); idle()
        player.seekToNextMediaItem(); idle()
        assertEquals(2, asked.size)
        asked.last().set(Unit); idle()
        player.release()
    }
}
