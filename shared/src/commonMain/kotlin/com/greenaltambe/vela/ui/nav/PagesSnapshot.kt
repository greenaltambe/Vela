package com.greenaltambe.vela.ui.nav

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * The page stack as text, so that Android can put the viewer back where they were after it ended the app: an array of pages, each an array of its name
 * and what it was opened with. Nothing that plays is in it: the video comes back by itself, paused, in the mini player ([NowPlayingSnapshot]), and the
 * Shorts player would start a Short with nobody asking. A page this version does not know, or cannot read, is left out.
 */
object PagesSnapshot {
    private const val MAX_PAGES = 20

    fun encode(stack: List<Route>): String {
        val kept = if (stack.size > MAX_PAGES) stack.take(1) + stack.takeLast(MAX_PAGES - 1) else stack
        val pages = kept.mapNotNull { page(it) }
        // Without the page at the bottom, Back would leave the app from a page in the middle.
        val whole = if (kept.isEmpty() || page(kept.first()) != null) pages else listOf(listOf("home")) + pages
        return JsonArray(whole.map { p -> JsonArray(p.map(::JsonPrimitive)) }).toString()
    }

    fun decode(raw: String): List<Route> = runCatching {
        Json.parseToJsonElement(raw).jsonArray.mapNotNull { p -> runCatching { route(p.jsonArray.map { it.jsonPrimitive.contentOrNull.orEmpty() }) }.getOrNull() }
    }.getOrDefault(emptyList())

    /** Lists every [Route], so a new one does not compile until somebody decided how it is kept. */
    private fun page(r: Route): List<String>? = when (r) {
        is Route.Video, is Route.ShortsPlayer, Route.Shorts -> null
        Route.Home -> listOf("home")
        Route.Subscriptions -> listOf("subscriptions")
        Route.Library -> listOf("library")
        Route.Explore -> listOf("explore")
        Route.Settings -> listOf("settings")
        Route.History -> listOf("history")
        Route.Notifications -> listOf("notifications")
        Route.ManageSubscriptions -> listOf("manageSubscriptions")
        Route.Diagnostics -> listOf("diagnostics")
        Route.Accounts -> listOf("accounts")
        Route.AccountActivity -> listOf("accountActivity")
        Route.Health -> listOf("health")
        Route.Backup -> listOf("backup")
        Route.Sync -> listOf("sync")
        Route.DownloadRules -> listOf("downloadRules")
        Route.Blocklist -> listOf("blocklist")
        Route.WatchStats -> listOf("watchStats")
        Route.Downloads -> listOf("downloads")
        Route.Customize -> listOf("customize")
        is Route.Search -> listOf("search", r.query, r.edit.toString())
        is Route.ChannelPlaylist -> listOf("channelPlaylist", r.id, r.title)
        is Route.Channel -> listOf("channel", r.id, r.name, r.viaVideoId)
        is Route.ChannelLink -> listOf("channelLink", r.path, r.url)
        is Route.Playlist -> listOf("playlist", r.id.toString())
        is Route.HomeShelf -> listOf("homeShelf", r.shelfId)
        // Without the row a search jumped to: it would scroll there and light up again.
        is Route.SettingsPage -> listOf("settingsPage", r.pageId)
        is Route.CustomizePage -> listOf("customizePage", r.page)
    }

    private val plain: Map<String, Route> = listOf(
        Route.Home, Route.Subscriptions, Route.Library, Route.Explore, Route.Settings, Route.History, Route.Notifications, Route.ManageSubscriptions, Route.Diagnostics,
        Route.Accounts, Route.AccountActivity, Route.Health, Route.Backup, Route.Sync, Route.DownloadRules, Route.Blocklist, Route.WatchStats, Route.Downloads, Route.Customize,
    ).associateBy { page(it)!!.single() }

    private fun route(p: List<String>): Route? = when (p[0]) {
        "search" -> Route.Search(p[1], p[2].toBoolean())
        "channelPlaylist" -> Route.ChannelPlaylist(p[1], p[2])
        "channel" -> Route.Channel(p[1], p[2], p[3])
        "channelLink" -> Route.ChannelLink(p[1], p[2])
        "playlist" -> Route.Playlist(p[1].toLong())
        "homeShelf" -> Route.HomeShelf(p[1])
        "settingsPage" -> Route.SettingsPage(p[1])
        "customizePage" -> Route.CustomizePage(p[1])
        else -> plain[p[0]]
    }
}
