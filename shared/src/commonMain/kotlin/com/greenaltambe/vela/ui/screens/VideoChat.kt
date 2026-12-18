package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.greenaltambe.vela.extractor.ChatChannel
import com.greenaltambe.vela.extractor.ChatMessage
import com.greenaltambe.vela.extractor.LiveChatSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** What has been read of a video's chat. [status] says why there is nothing new, or null while a live chat runs. */
@Stable
class LiveChatState(val replay: Boolean) {
    var lines by mutableStateOf<List<ChatMessage>>(emptyList())
    var status by mutableStateOf<String?>(null)
}

/**
 * The read-only chat of a live video: asked for anonymously every few seconds only while it is [shown], stopped when it closes or the page is left, at most the last
 * 100 lines kept. If the video has no chat (or it cannot be reached) it says so and stays quiet. The replay of an ended stream follows the video's [position].
 */
@Composable
fun rememberLiveChat(source: LiveChatSource?, videoId: String, shown: Boolean, replay: Boolean, position: Long, preopened: ChatChannel? = null): LiveChatState {
    val chat = remember(videoId, replay) { LiveChatState(replay) }
    val playhead = rememberUpdatedState(position)
    LaunchedEffect(videoId, shown, replay) {
        if (!shown || source == null) return@LaunchedEffect
        chat.status = "Connecting to chat…"
        val channel = preopened ?: source.open(videoId)
        if (channel == null) { chat.status = if (replay) "Chat replay unavailable for this video." else "This video has no live chat."; return@LaunchedEffect }
        chat.status = if (channel.isReplay) "Chat replay, synchronised with the video" else null
        var failures = 0
        if (channel.isReplay) {
            // Replay: messages carry the video time they appeared at. Fetch ahead of the playhead (at most one request a second, only when less than
            // 20 s are buffered), show what is at or before the playhead, and start again from the new position after a seek either way.
            var buffer = emptyList<ChatMessage>(); var fetchedUntil = -1L; var lastPos = playhead.value; var exhausted = false
            if (lastPos > 3_000) { channel.seek(lastPos); fetchedUntil = -1 }
            while (true) {
                val p = playhead.value
                if (p < lastPos - 2_000 || (fetchedUntil >= 0 && p > fetchedUntil + 15_000)) { channel.seek(p); buffer = emptyList(); fetchedUntil = -1; exhausted = false }
                lastPos = p
                if (!exhausted && fetchedUntil < p + 20_000) {
                    try {
                        val batch = channel.poll().also { failures = 0 }
                        buffer = (buffer + batch.messages.filter { it.offsetMs != null }).sortedBy { it.offsetMs }.takeLast(600)
                        fetchedUntil = maxOf(fetchedUntil, batch.messages.mapNotNull { it.offsetMs }.maxOrNull() ?: (p + 5_000))
                        if (batch.ended) exhausted = true
                    } catch (e: CancellationException) { throw e } catch (e: Exception) {
                        if (++failures >= 3) { chat.status = "Chat replay stopped: ${e.message?.take(80) ?: "unreachable"}"; return@LaunchedEffect }
                        delay(4_000L * failures)
                    }
                }
                chat.lines = buffer.filter { (it.offsetMs ?: Long.MAX_VALUE) <= p }.takeLast(100)
                delay(1_000)
            }
        }
        while (true) {
            val batch = try { channel.poll().also { failures = 0 } } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (++failures >= 3) { chat.status = "Chat stopped: ${e.message?.take(80) ?: "unreachable"}"; return@LaunchedEffect }
                delay(5_000L * failures); continue
            }
            if (batch.messages.isNotEmpty()) chat.lines = (chat.lines + batch.messages).distinctBy { it.id }.takeLast(100)
            if (batch.ended) { chat.status = "Chat ended."; return@LaunchedEffect }
            delay(batch.nextPollMs)
        }
    }
    return chat
}
