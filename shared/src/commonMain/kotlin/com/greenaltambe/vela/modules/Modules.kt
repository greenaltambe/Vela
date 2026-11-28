package com.greenaltambe.vela.modules

import com.greenaltambe.vela.core.http.ApiClient
import com.greenaltambe.vela.core.http.HttpTransport
import com.greenaltambe.vela.core.http.InMemoryApiCache
import com.greenaltambe.vela.core.http.LayeredApiCache
import com.greenaltambe.vela.core.http.ModuleLog
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.db.VelaDatabase
import com.greenaltambe.vela.modules.dearrow.DeArrow
import com.greenaltambe.vela.modules.ryd.ReturnYouTubeDislike
import com.greenaltambe.vela.modules.sponsorblock.SegmentRepository
import com.greenaltambe.vela.modules.sponsorblock.SponsorBlockAddon
import com.greenaltambe.vela.modules.sponsorblock.SponsorBlockApi
import kotlin.time.Clock

/** The three feature modules and what they share: one HTTP client, one cache, one log. Built once per process by the platform entry point. */
class Modules(
    val log: ModuleLog,
    val sponsorBlock: SponsorBlockAddon,
    val segments: SegmentRepository,
    val ryd: ReturnYouTubeDislike,
    val dearrow: DeArrow,
    /** The shared HTTP client (cached GETs), for other readers of small public files such as subtitle tracks. */
    val client: ApiClient,
    /** Another SponsorBlock addon over the same segment cache, with its own state: one per desktop tab, since the addon follows one playback session. */
    val newSponsorBlock: () -> SponsorBlockAddon = { sponsorBlock },
    /** The same modules for a desktop incognito tab: they read the stored copies and write nothing, log nothing and submit nothing. */
    val forIncognitoTab: () -> Modules,
) {
    val all: List<FeatureModule> get() = listOf(sponsorBlock, ryd, dearrow)
}

/** [isPrivate]: incognito right now (the app-wide switch; always, for an incognito tab's set). */
fun createModules(
    transport: HttpTransport, database: VelaDatabase, settings: SettingsResolver, clock: Clock = Clock.System,
    accountId: () -> String = { com.greenaltambe.vela.data.LOCAL_ACCOUNT }, isPrivate: () -> Boolean = { false },
): Modules {
    val log = ModuleLog(quiet = isPrivate)
    val writable = { !isPrivate() }
    val client = ApiClient(transport, LayeredApiCache(InMemoryApiCache(), database, writable), clock)
    val api = SponsorBlockApi(client, server = { settings.resolve(Settings.sponsorBlockServer) })
    val segments = SegmentRepository(api, database, clock, writable = writable)
    fun addon() = SponsorBlockAddon(segments, api, settings, log, clock, accountId, isPrivate)
    return Modules(
        log = log,
        sponsorBlock = addon(),
        newSponsorBlock = ::addon,
        segments = segments,
        ryd = ReturnYouTubeDislike(client, settings, log, clock),
        dearrow = DeArrow(client, settings, log, clock, isPrivate),
        client = client,
        forIncognitoTab = { createModules(transport, database, settings, clock, accountId, isPrivate = { true }) },
    )
}
