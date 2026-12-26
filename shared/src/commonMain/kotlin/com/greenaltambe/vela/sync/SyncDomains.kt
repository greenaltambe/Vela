package com.greenaltambe.vela.sync

import com.greenaltambe.vela.auth.AccountHistoryService
import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.SettingScope
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.data.*
import com.greenaltambe.vela.data.db.VelaDatabase
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.Blocklist
import com.greenaltambe.vela.feed.LocalFeed
import com.greenaltambe.vela.feed.LocalFeeds
import com.greenaltambe.vela.feed.SubscriptionGroups
import kotlin.time.Instant

/** What the viewer can switch on or off in Sync. Only data of the LOCAL account is ever synced; account data comes from YouTube itself. */
enum class SyncKind(val title: String, val detail: String) {
    SUBSCRIPTIONS("Subscriptions and groups", "Channels you follow, their notification level, your groups and your own Home feeds."),
    PLAYLISTS("Playlists and Watch later", "Your own playlists and their videos."),
    HISTORY("Watch and search history", "What you watched and where you stopped, and your recent searches."),
    BLOCKLIST("Blocklist", "Blocked channels and words."),
    SETTINGS("Settings and look", "Playback, feed and appearance settings (not paths, downloads or sign-in)."),
    ACCOUNTS("Google sign-in (off by default)", "Signs your other devices in to the same Google accounts, and keeps each account's own subscriptions, groups, playlists and history in step. The sign-in is encrypted with your sync code; only use this on devices you own."),
}

/** Keys with `/` in names would clash with the key structure, so names are escaped. */
internal fun esc(s: String) = s.replace("%", "%25").replace("/", "%2F").replace("\t", "%09").replace("\n", "%0A")
internal fun unesc(s: String) = s.replace("%0A", "\n").replace("%09", "\t").replace("%2F", "/").replace("%25", "%")
/** Local-profile keys keep their short prefix; a Google account's data lives under `a/<id>/` so each account's data stays its own. */
internal fun scopePrefix(accountId: String) = if (accountId == LOCAL_ACCOUNT) "" else "a/${esc(accountId)}/"

internal fun fields(v: String) = v.split('\t').map(::unesc)
internal fun join(vararg f: Any?) = f.joinToString("\t") { esc(it?.toString().orEmpty()) }

class SubscriptionsDomain(private val db: VelaDatabase, private val now: () -> Instant, private val accountId: String = LOCAL_ACCOUNT) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "sub/"
    private val repo get() = SubscriptionRepository(db, accountId)

    override fun read(): Map<String, String> {
        val levels = repo.notifyLevels()
        return repo.all().associate { "$prefix${esc(it.channelId)}" to join(it.name, it.avatarUrl, it.subscribedAt.toEpochMilliseconds(), (levels[it.channelId] ?: NotifyLevel.PERSONALIZED).name) }
    }

    override fun apply(changes: Map<String, String?>) {
        for ((k, v) in changes) {
            val id = unesc(k.removePrefix(prefix))
            if (v == null) { repo.unsubscribe(id); continue }
            val f = fields(v)
            repo.subscribe(id, f[0], f.getOrNull(1)?.ifBlank { null }, Instant.fromEpochMilliseconds(f.getOrNull(2)?.toLongOrNull() ?: now().toEpochMilliseconds()))
            NotifyLevel.entries.firstOrNull { it.name == f.getOrNull(3) }?.let { repo.setNotifyLevel(id, it) }
        }
    }
}

/** Groups are matched by name (ids are per device), members one key each so two devices adding different channels both survive. */
class GroupsDomain(accountId: String = LOCAL_ACCOUNT, private val groups: () -> SubscriptionGroups) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "grp/"
    private fun norm(name: String) = esc(name.trim().lowercase())

    override fun read(): Map<String, String> = buildMap {
        for (g in groups().groups()) {
            put("$prefix${norm(g.name)}", g.name)
            for (c in g.channelIds) put("$prefix${norm(g.name)}/m/${esc(c)}", "1")
        }
    }

    override fun apply(changes: Map<String, String?>) {
        val g = groups()
        for ((k, v) in changes.entries.sortedBy { it.key }) {
            val parts = k.removePrefix(prefix).split("/m/")
            val groupKey = parts[0]
            var group = g.groups().firstOrNull { norm(it.name) == groupKey }
            if (parts.size == 1) {
                if (v == null) group?.let { g.delete(it.id) } else if (group == null) g.create(v)
            } else {
                if (group == null && v != null) group = g.create(unesc(groupKey))
                val ch = unesc(parts[1])
                if (group != null) g.setMembers(group.id, if (v == null) group.channelIds - ch else group.channelIds + ch)
            }
        }
    }
}

/** The viewer's own Home feeds, one record each, matched by name (ids are per device). Their order stays each device's own. */
class LocalFeedsDomain(accountId: String = LOCAL_ACCOUNT, private val feeds: () -> LocalFeeds) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "lfd/"
    private fun norm(name: String) = esc(name.trim().lowercase())

    override fun read(): Map<String, String> = feeds().all().associate { f ->
        // Sets are written in order, so the same feed reads the same on every device.
        val same = f.copy(id = "", include = f.include.sorted().toCollection(LinkedHashSet()), exclude = f.exclude.sorted().toCollection(LinkedHashSet()))
        "$prefix${norm(f.name)}" to LocalFeeds.json.encodeToString(LocalFeed.serializer(), same)
    }

    override fun apply(changes: Map<String, String?>) {
        val store = feeds()
        for ((k, v) in changes) {
            val name = k.removePrefix(prefix)
            val here = store.all().firstOrNull { norm(it.name) == name }
            if (v == null) { here?.let { store.delete(it.id) }; continue }
            val incoming = runCatching { LocalFeeds.json.decodeFromString(LocalFeed.serializer(), v) }.getOrNull() ?: continue
            store.save(incoming.copy(id = here?.id.orEmpty()))
        }
    }
}

class BlocklistDomain(private val blocklist: Blocklist) : SyncDomain {
    override val prefix = "blk/"
    override fun read(): Map<String, String> = buildMap {
        blocklist.channels().forEach { put("blk/c/${esc(it.id)}", it.name) }
        blocklist.keywords().forEach { put("blk/w/${esc(it.lowercase())}", it) }
    }

    override fun apply(changes: Map<String, String?>) {
        for ((k, v) in changes) {
            val rest = k.removePrefix(prefix)
            val id = unesc(rest.drop(2))
            if (rest.startsWith("c/")) { if (v == null) blocklist.unblockChannel(id) else blocklist.blockChannel(id, v) }
            else if (rest.startsWith("w/")) { if (v == null) blocklist.removeKeyword(id) else blocklist.addKeyword(v) }
        }
    }
}

/** Playlists are matched by name, items by video id. Item order is not synced (each device appends), so the value never depends on position. */
class PlaylistsDomain(private val db: VelaDatabase, private val now: () -> Instant, private val accountId: String = LOCAL_ACCOUNT) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "pl/"
    private val repo get() = PlaylistRepository(db, accountId)
    private fun listKey(p: PlaylistSummary) = if (p.isWatchLater) WL else esc(p.name.trim().lowercase())

    override fun read(): Map<String, String> = buildMap {
        val r = repo
        for (p in r.all().filter { it.isLocal }) {
            val lk = listKey(p)
            put("$prefix$lk", p.name)
            for (v in r.items(p.id)) put("$prefix$lk/i/${esc(v.videoId)}", join(v.title, v.channelId, v.channelName, v.thumbnailUrl, v.durationSeconds))
        }
    }

    override fun apply(changes: Map<String, String?>) {
        val r = repo
        for ((k, v) in changes.entries.sortedBy { it.key }) {
            val parts = k.removePrefix(prefix).split("/i/")
            var list = r.all().firstOrNull { it.isLocal && listKey(it) == parts[0] }
            // A Watch later that is synced with the account comes from the account, not from another device (and "@watchlater" is never a list's name).
            if (list == null && parts[0] == WL) continue
            if (parts.size == 1) {
                if (v == null) { if (list != null && !list.isWatchLater) r.delete(list.id) }
                else if (list == null) r.create(v, now())
            } else {
                if (list == null && v != null) list = r.create(unesc(parts[0]), now()).let { id -> r.all().first { it.id == id } }
                if (list == null) continue
                val vid = unesc(parts[1])
                if (v == null) r.remove(list.id, vid)
                else {
                    val f = fields(v)
                    r.add(list.id, listOf(VideoSummary(vid, f[0], f[1], f[2], f.getOrNull(3)?.ifBlank { null }, f.getOrNull(4)?.toLongOrNull())), now())
                }
            }
        }
    }

    private companion object { const val WL = "@watchlater" }
}

/** Saved playlists (somebody else's): which ones they are. Their videos are not carried; each device reads them from the original. */
class SavedPlaylistsDomain(private val db: VelaDatabase, private val now: () -> Instant, private val accountId: String = LOCAL_ACCOUNT) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "saved/"
    private val repo get() = PlaylistRepository(db, accountId)

    override fun read(): Map<String, String> = repo.all().mapNotNull { p -> p.sourceId?.let { "$prefix${esc(it)}" to join(p.name, p.ownerName, p.ownerChannelId, if (p.onAccount) "1" else "0") } }.toMap()

    override fun apply(changes: Map<String, String?>) {
        val r = repo
        for ((k, v) in changes) {
            val source = unesc(k.removePrefix(prefix))
            val here = r.bySource(source)
            if (v == null) { if (here != null) r.delete(here.id); continue }
            val f = fields(v)
            val about = SavedSource(source, f[0], f.getOrNull(1)?.ifBlank { null }, f.getOrNull(2)?.ifBlank { null })
            // Also added where the same list is synced as the viewer's own: leaving it out would read as removed here, and remove it everywhere.
            val id = here?.id?.also { r.updateSaved(it, about, now()) } ?: r.createSaved(about, now())
            // The local profile has no YouTube library to be in.
            if (accountId != LOCAL_ACCOUNT) r.setOnAccount(id, f.getOrNull(3) == "1")
        }
    }
}

/** One record per video, all of them (one left out would count as deleted, here and then on every device): the latest watch. Its time is when the video was watched, so an old edit found late cannot beat a newer watch elsewhere. */
class HistoryDomain(private val db: VelaDatabase, private val now: () -> Instant, private val accountId: String = LOCAL_ACCOUNT) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "hist/"
    private val lib get() = HistoryLibrary(db, accountId)

    override fun read(): Map<String, String> = lib.latestPerVideo().associate { r ->
        "$prefix${esc(r.videoId)}" to join(r.watchedAt.toEpochMilliseconds(), r.positionMs, r.durationMs, r.watchedMs, r.channelId, r.title)
    }

    override fun happenedAt(value: String) = value.substringBefore('\t').toLongOrNull()

    override fun apply(changes: Map<String, String?>) {
        val lib = lib
        for ((k, v) in changes) {
            val id = unesc(k.removePrefix(prefix))
            // The account's own list, read from YouTube, would show it again: the device that removed it tells YouTube.
            if (v == null) { lib.deleteVideo(id); AccountWatchedRepository(db, accountId).removedElsewhere(id, now()); continue }
            val f = fields(v)
            val at = Instant.fromEpochMilliseconds(f[0].toLongOrNull() ?: continue)
            lib.received(id, f.getOrElse(4) { "" }, f.getOrElse(5) { "" }, at, f[1].toLongOrNull() ?: 0, f[2].toLongOrNull() ?: 0, f[3].toLongOrNull() ?: 0)
        }
    }
}

/** When an account's YouTube history was cleared from the list ("Clear all"). The list itself is not synced: each device reads its own from YouTube. */
class HistoryClearedDomain(private val db: VelaDatabase, private val accountId: String) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "histclr/"
    private val store = SqlDelightSettingsStore(db)

    override fun read(): Map<String, String> = AccountHistoryService.clearedAt(store, accountId)?.let { mapOf(prefix + "at" to it.toEpochMilliseconds().toString()) }.orEmpty()

    override fun happenedAt(value: String) = value.toLongOrNull()

    override fun apply(changes: Map<String, String?>) {
        val at = changes[prefix + "at"]?.toLongOrNull() ?: return
        if ((AccountHistoryService.clearedAt(store, accountId)?.toEpochMilliseconds() ?: 0L) >= at) return
        db.transaction {
            store.put(AccountHistoryService.clearedKey(accountId), SettingLayer.Global, at.toString())
            store.remove(AccountHistoryService.olderKey(accountId), SettingLayer.Global)
            AccountWatchedRepository(db, accountId).hideUntil(Instant.fromEpochMilliseconds(at))
        }
    }
}

/** Videos removed from an account's YouTube history, with when: the other devices take them out of the list they read from YouTube, and need not ask YouTube. */
class HistoryRemovedDomain(private val db: VelaDatabase, private val accountId: String) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "histrm/"
    private val repo get() = AccountWatchedRepository(db, accountId)

    override fun read(): Map<String, String> = repo.removed().entries.associate { (id, at) -> "$prefix${esc(id)}" to at.toEpochMilliseconds().toString() }

    override fun happenedAt(value: String) = value.toLongOrNull()

    override fun apply(changes: Map<String, String?>) = db.transaction {
        for ((k, v) in changes) {
            val id = unesc(k.removePrefix(prefix))
            if (v == null) repo.dropRemoved(id) else v.toLongOrNull()?.let { repo.noteRemoved(id, Instant.fromEpochMilliseconds(it)) }
        }
    }
}

/**
 * Videos removed from Continue watching: one record per video, holding the time of the watch it was removed at, so a newer watch brings it back on every
 * device alike. Taking the removal back (Undo, or deleting the video from the history) removes the record everywhere.
 */
class ContinueRemovalsDomain(private val db: VelaDatabase, private val accountId: String = LOCAL_ACCOUNT) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "cwd/"
    private val q get() = db.continueDismissedQueries

    override fun read(): Map<String, String> = q.selectForAccount(accountId).executeAsList().associate { "$prefix${esc(it.videoId)}" to it.dismissedAt.toString() }

    override fun apply(changes: Map<String, String?>) {
        for ((k, v) in changes) {
            val id = unesc(k.removePrefix(prefix))
            val at = v?.toLongOrNull()
            if (v == null) q.deleteForVideo(accountId, id) else if (at != null) q.upsert(accountId, id, at)
        }
    }
}

/** Recent searches: one record per query, timestamped by when it was searched, so a later search wins over an older delete and a delete wins over an older search. */
class SearchHistoryDomain(private val db: VelaDatabase, private val now: () -> Instant, private val accountId: String = LOCAL_ACCOUNT) : SyncDomain {
    override val prefix = scopePrefix(accountId) + "srch/"
    private val repo get() = SearchHistoryRepository(db, accountId)

    /** All of them: one left out would count as deleted, and then be deleted on every other device. */
    private fun all() = repo.recentWithTime(Long.MAX_VALUE)
    private fun key(query: String) = "$prefix${esc(query.lowercase())}"

    // Newest last, so of one search kept in two spellings the newest is the one that counts.
    override fun read(): Map<String, String> = all().asReversed().associate { (q, at) -> key(q) to join(q, at) }

    override fun happenedAt(value: String) = fields(value).getOrNull(1)?.toLongOrNull()

    override fun apply(changes: Map<String, String?>) {
        val r = repo
        val have = all().map { it.first }.groupBy(::key)
        for ((k, v) in changes) {
            if (v == null) { have[k]?.forEach(r::remove); continue }
            val f = fields(v)
            val at = f.getOrNull(1)?.toLongOrNull() ?: continue
            // the same query in another case is the same search: keep one row
            have[k]?.forEach { if (it != f[0]) r.remove(it) }
            r.add(f[0], Instant.fromEpochMilliseconds(at))
        }
    }
}

/** Settings rows that mean the same on any device. Layout (density, text size, bars), paths, downloads, sign-in and state rows are left alone. */
class SettingsDomain(private val db: VelaDatabase, private val onApplied: () -> Unit = {}) : SyncDomain {
    override val prefix = "set/"
    private val store get() = SqlDelightSettingsStore(db)

    override fun read(): Map<String, String> = store.entries().filter { syncable(it.key) }.associate { "set/${it.scope}/${esc(it.id)}/${it.key}" to it.value }

    override fun apply(changes: Map<String, String?>) {
        val s = store
        var applied = false
        for ((k, v) in changes) {
            val p = k.removePrefix(prefix).split('/', limit = 3)
            if (p.size < 3 || !syncable(p[2])) continue
            val layer = runCatching { if (p[0] == SettingScope.GLOBAL.name) SettingLayer.Global else SettingLayer(SettingScope.valueOf(p[0]), unesc(p[1])) }.getOrNull() ?: continue
            if (v == null) s.remove(p[2], layer) else s.put(p[2], layer, v)
            applied = true
        }
        // These rows were written past the app's settings object: what shows them has to read again.
        if (applied) onApplied()
    }

    companion object {
        private val never = listOf("account.", "downloads.", "ytdlp.", "debug.", "remoteConfig.", "session.", "health.", "release.", "battery.", "captcha.", "governor.", "profile.",
            "sync.", "device.", "sponsorblock.userId", "blocklist.", "subscriptions.groups.", "subscriptions.seen.", "feeds.local.", "notify.", "history.accountSync", "library.accountSync", "library.newPlaylistSyncDefault", "content.region",
            "look.textSize", "look.spacing", "look.videoLists", "look.motion.", "look.nav.railCollapsed")
        private val appearance = setOf("look.theme", "look.colorMode", "look.colorScheme", "look.palette", "look.amoled", "look.customColor", "look.font", "look.typeface", "look.corners", "look.glass",
            "look.iconStyle", "look.iconWeight", "look.iconRounded", "look.titleWeight", "look.progressStyle", "look.reduceMotion")
        private val schema: Set<String> by lazy { Settings.all.map { it.key }.toSet() }
        fun syncable(key: String) = never.none { key.startsWith(it) } && (key in schema || key in appearance)
    }
}
