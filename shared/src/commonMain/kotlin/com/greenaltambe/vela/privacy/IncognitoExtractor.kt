package com.greenaltambe.vela.privacy

import com.greenaltambe.vela.extractor.*
import kotlinx.coroutines.withContext

/** Runs every call as a [PrivateRequest] while [isPrivate] says so: the one place a screen's or a player's requests become incognito ones. */
class IncognitoExtractor(private val inner: Extractor, private val isPrivate: () -> Boolean) : Extractor {
    override val capabilities get() = inner.capabilities

    private suspend fun <T> scoped(call: suspend () -> T): T = if (isPrivate()) withContext(PrivateRequest) { call() } else call()

    override suspend fun search(query: String, continuation: String?) = scoped { inner.search(query, continuation) }
    override suspend fun videoInfo(videoId: String) = scoped { inner.videoInfo(videoId) }
    override suspend fun duration(videoId: String) = scoped { inner.duration(videoId) }
    override suspend fun streams(videoId: String) = scoped { inner.streams(videoId) }
    override suspend fun streamsPreferringOther(videoId: String) = scoped { inner.streamsPreferringOther(videoId) }
    override suspend fun channel(channelId: String) = scoped { inner.channel(channelId) }
    override suspend fun channelVideos(channelId: String, continuation: String?) = scoped { inner.channelVideos(channelId, continuation) }
    override suspend fun channelVideosSorted(channelId: String, sort: ChannelVideoSort, continuation: String?) = scoped { inner.channelVideosSorted(channelId, sort, continuation) }
    override suspend fun comments(videoId: String, sort: CommentSort, continuation: String?) = scoped { inner.comments(videoId, sort, continuation) }
    override suspend fun replies(videoId: String, commentId: String, continuation: String?) = scoped { inner.replies(videoId, commentId, continuation) }
    override suspend fun trending(continuation: String?) = scoped { inner.trending(continuation) }
    override suspend fun kiosk(kioskId: String, continuation: String?) = scoped { inner.kiosk(kioskId, continuation) }
    override suspend fun videoChannels(videoId: String) = scoped { inner.videoChannels(videoId) }
    override suspend fun related(videoId: String) = scoped { inner.related(videoId) }
    override suspend fun channelShorts(channelId: String, continuation: String?) = scoped { inner.channelShorts(channelId, continuation) }
    override suspend fun shortsFeed(seed: String?, continuation: String?) = scoped { inner.shortsFeed(seed, continuation) }
    override suspend fun searchChannels(query: String, continuation: String?) = scoped { inner.searchChannels(query, continuation) }
    override suspend fun searchPlaylists(query: String, continuation: String?) = scoped { inner.searchPlaylists(query, continuation) }
    override suspend fun channelLive(channelId: String, continuation: String?) = scoped { inner.channelLive(channelId, continuation) }
    override suspend fun channelPlaylists(channelId: String, continuation: String?) = scoped { inner.channelPlaylists(channelId, continuation) }
    override suspend fun playlistVideos(playlistId: String, continuation: String?) = scoped { inner.playlistVideos(playlistId, continuation) }
    override suspend fun playlistPage(playlistId: String, continuation: String?) = scoped { inner.playlistPage(playlistId, continuation) }
    override suspend fun suggestions(query: String) = scoped { inner.suggestions(query) }
    override suspend fun recentUploads(channelId: String) = scoped { inner.recentUploads(channelId) }
    override suspend fun channelLanding(channelId: String) = scoped { inner.channelLanding(channelId) }
    override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?) = scoped { inner.channelTab(channelId, tab, filterOption, continuation) }
    override suspend fun channelTabByContinuation(token: String) = scoped { inner.channelTabByContinuation(token) }
    override suspend fun channelAbout(channelId: String, token: String?) = scoped { inner.channelAbout(channelId, token) }
    override suspend fun channelSearch(channelId: String, query: String, continuation: String?) = scoped { inner.channelSearch(channelId, query, continuation) }
    override suspend fun postDetail(browseParams: String) = scoped { inner.postDetail(browseParams) }
}
