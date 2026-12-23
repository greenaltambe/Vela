package com.greenaltambe.vela.core

import com.greenaltambe.vela.core.settings.*
import kotlin.test.*

class SettingsPagesTest {
    private val s = SettingsResolver(InMemorySettingsStore())

    @Test fun everySettingIsReachableFromSomePageAndNoneIsOrphaned() {
        assertEquals(emptyList(), SettingsPages.orphans(), "settings no page shows")
        val shown = SettingsPages.all.flatMap { SettingsPages.settingsOf(it) }.map { it.key }
        assertEquals(Settings.all.map { it.key }.sorted(), shown.sorted(), "each setting on exactly one page")
        assertEquals(shown.size, shown.toSet().size, "never on two pages")
    }

    @Test fun pageIdsAreUniqueAndEveryPageEitherOwnsSettingsOrLeadsSomewhere() {
        assertEquals(SettingsPages.all.size, SettingsPages.all.map { it.id }.toSet().size)
        for (p in SettingsPages.all) assertTrue(SettingsPages.settingsOf(p).isNotEmpty() || p.link != SettingsLink.NONE, "${p.id} would be an empty page")
    }

    @Test fun appearanceSettingsLiveUnderCustomizeAndSafetyKeysUnderSafety() {
        for (k in LookSettings.all) assertEquals("customize", SettingsPages.pageOf(k)?.id, k.key)
        for (k in listOf("account.tierOrder", "account.killSwitch", "playback.allowAgeRestricted", "playback.accountFallbackMode")) assertEquals("safety", SettingsPages.pageOf(Settings.all.first { it.key == k })?.id, k)
        assertEquals("playback", SettingsPages.pageOf(Settings.defaultPlaybackSpeed)?.id)
        assertEquals("extras", SettingsPages.pageOf(Settings.deArrowEnabled)?.id)
        assertEquals("playlists", SettingsPages.pageOf(Settings.libraryPlaylistOrder)?.id, "the Library's playlist order lives with the playlist settings")
    }

    @Test fun theSwipeSwitchesSitWithThePlayerGesturesAndStartOn() {
        val playback = SettingsPages.byId("playback")!!
        for (setting in listOf(Settings.swipeBrightness, Settings.swipeVolume)) {
            assertEquals("playback", SettingsPages.pageOf(setting)?.id, setting.key)
            assertEquals("Playing", SettingsPages.sectionOf(playback, setting), setting.key)
            assertTrue(s.resolve(setting), "${setting.key} is on by default, as before the setting existed")
        }
        val playing = SettingsPages.sectionsOf(playback).first { it.title == "Playing" }.settings.map { it.key }
        assertEquals(playing.indexOf("playback.holdSpeed") + 1, playing.indexOf("playback.swipeBrightness"), "right after the other gestures: $playing")
        assertEquals(playing.indexOf("playback.swipeBrightness") + 1, playing.indexOf("playback.swipeVolume"))
    }

    @Test fun aSettingOnlyTheOtherAppReadsIsLeftOutOfThePagesAndTheSearch() {
        val phone = listOf("playback.maxQualityCellular", "playback.swipeBrightness", "playback.swipeVolume", "playback.volumeBoost", "downloads.wifiOnly", "notify.background", "notify.system", "look.nav.phoneLayout", "look.nav.exploreInSearch")
        val android = Settings.shownOn(SettingPlatform.ANDROID).map { it.key }; val desktop = Settings.shownOn(SettingPlatform.DESKTOP).map { it.key }
        assertEquals(phone.toSet(), android.toSet() - desktop.toSet()); assertEquals(setOf("ytdlp.path", "look.nav.desktopLayout"), desktop.toSet() - android.toSet())
        val here = Settings.shownOn(SettingPlatform.DESKTOP)
        assertEquals(listOf("notify.downloads"), SettingsPages.sectionsOf(SettingsPages.byId("notifications")!!, here).flatMap { it.settings }.map { it.key })
        assertTrue(Settings.search("mobile data", here).isEmpty())
        for (p in SettingsPages.all.filter { it.link == SettingsLink.NONE }) for (on in SettingPlatform.entries) assertTrue(SettingsPages.sectionsOf(p, Settings.shownOn(on)).isNotEmpty(), "${p.id} is not empty on $on")
        assertEquals("Download results on", SettingsSummaries.of(SettingsPages.byId("notifications")!!, s, SettingPlatform.DESKTOP))
    }

    @Test fun thePrivacyPageHasWhatItsSummaryTells() {
        assertEquals(setOf("account.reportActivity", "history.accountSync"), SettingsPages.settingsOf(SettingsPages.byId("privacy")!!).map { it.key }.toSet())
    }

    @Test fun summariesAreGeneratedFromTheCurrentValues() {
        val feed = SettingsPages.byId("feed")!!
        assertEquals("show watched", SettingsSummaries.of(feed, s))
        s.set(Settings.hideWatched, true); s.set(Settings.minLengthSeconds, 300f); s.set(Settings.blockKeywords, "asmr")
        assertEquals("hide watched · min 5 min · keyword rules", SettingsSummaries.of(feed, s))
        val extras = SettingsPages.byId("extras")!!
        assertEquals("SponsorBlock on · RYD on · DeArrow off", SettingsSummaries.of(extras, s))
        s.set(Settings.deArrowEnabled, true); assertEquals("SponsorBlock on · RYD on · DeArrow on", SettingsSummaries.of(extras, s))
        val customize = SettingsPages.byId("customize")!!
        assertEquals("System · Material icons · Straight progress bar", SettingsSummaries.of(customize, s))
        s.set(LookSettings.theme, ThemeMode.DARK); s.set(LookSettings.progressStyle, ProgressStyle.SOUND_WAVE)
        assertEquals("Dark · Material icons · Sound wave progress bar", SettingsSummaries.of(customize, s))
        assertTrue(SettingsSummaries.of(SettingsPages.byId("playback")!!, s).contains("x"))
        for (p in SettingsPages.all) assertTrue(SettingsSummaries.of(p, s).isNotBlank(), "${p.id} has a summary")
    }

    @Test fun theWellbeingPageOwnsItsSwitchesAndAlsoShowsTheRelatedOnesWhichStayOnTheirOwnPages() {
        val page = SettingsPages.byId("wellbeing")!!
        assertEquals(Settings.all.map { it.key }.filter { it.startsWith("wellbeing.") }.sorted(), SettingsPages.settingsOf(page).map { it.key }.sorted())
        assertEquals(18, SettingsPages.settingsOf(page).size, "the first set and Focus mode, Bedtime, Calm Home and the strictness levels")
        val shown = SettingsPages.sectionsOf(page).flatMap { it.settings }.map { it.key }
        for (k in listOf("playback.autoplayNext", "playback.breakReminder", "feed.shortsMode", "feed.shortsDailyLimit", "look.nav.phoneLayout", "look.nav.desktopLayout", "modules.dearrow.enabled")) {
            assertTrue(k in shown, "$k is shown on the wellbeing page")
            assertNotEquals("wellbeing", SettingsPages.pageOf(Settings.all.first { it.key == k })?.id, "$k still belongs to its own page")
        }
        assertEquals(listOf("Stopping points", "Less pull", "Focus mode", "Bedtime", "Feeds", "Shorts"), SettingsPages.sectionsOf(page).map { it.title })
        val sections = SettingsPages.sectionsOf(page).associate { it.title to it.settings.map { s -> s.key } }
        assertEquals(listOf("wellbeing.stopAfter", "playback.autoplayNext", "playback.breakReminder", "wellbeing.breakStrictness"), sections["Stopping points"])
        assertEquals(listOf("feed.shortsMode", "feed.shortsDailyLimit", "wellbeing.shortsStrictness"), sections["Shorts"])
        assertTrue(sections["Bedtime"]!!.first() == "wellbeing.bedtime" && sections["Focus mode"]!!.first() == "wellbeing.focus")
        assertTrue("wellbeing.calmHome" in sections["Less pull"]!!)
        assertEquals(SettingsLink.WATCH_STATS, page.link)
        assertEquals("autoplay off", SettingsSummaries.of(page, s))
        s.set(Settings.stopAfter, StopAfter.TWO); s.set(Settings.hideRelated, true); s.set(Settings.hideComments, true)
        assertEquals("stop after 2 videos · no related · no comments · autoplay off", SettingsSummaries.of(page, s))
        s.set(Settings.calmHome, true); s.set(Settings.focusMode, FocusMode.SCHEDULED); s.set(Settings.bedtime, true)
        assertEquals("stop after 2 videos · no related · no comments · calm Home · focus 09:00 to 17:00 · bedtime 23:00 · autoplay off", SettingsSummaries.of(page, s))
    }
}
