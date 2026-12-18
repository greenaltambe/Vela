package com.greenaltambe.vela.core

import com.greenaltambe.vela.core.settings.*
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

/** Rules every entry of the registry has to keep: its default, its check and what it depends on. */
class SettingRegistryTest {
    private val settings = SettingsResolver(InMemorySettingsStore())

    @Test fun everyDefaultIsAValueItsOwnSettingAccepts() {
        for (s in Settings.all) {
            assertNull(s.problemWith(settings.rawValue(s)), s.key)
            assertFalse(settings.isOverridden(s), s.key)
            assertTrue(settings.setRaw(s, settings.rawValue(s)), "${s.key} survives being written and read back")
        }
    }

    @Suppress("SENSELESS_COMPARISON")
    @Test fun whatASettingDependsOnIsRegisteredAndSaysWhy() {
        val dependent = Settings.all.filter { it.dependsOn != null }
        assertTrue(LookSettings.amoled in dependent && Settings.bedtimeFrom in dependent)
        for (s in dependent) {
            // Null here means the setting it names is declared further down, which Kotlin does not warn about.
            assertTrue(s.dependsOn!!.on != null && s.dependsOn!!.on in Settings.all, s.key)
            assertTrue(s.dependsOn!!.reason.isNotBlank(), s.key)
            val seen = mutableSetOf<Setting<*>>(); var at: Setting<*>? = s
            while (at != null) { assertTrue(seen.add(at), "${s.key} depends on itself"); at = at.dependsOn?.on }
        }
    }

    @Test fun aSettingWhoseDependencyIsNotMetSaysSoAndKeepsItsValue() {
        settings.set(LookSettings.amoled, true)
        assertNull(settings.unavailableReason(LookSettings.amoled), "the system may be dark")
        settings.set(LookSettings.theme, ThemeMode.LIGHT)
        assertEquals("Only in the dark theme.", settings.unavailableReason(LookSettings.amoled))
        assertTrue(settings.resolve(LookSettings.amoled))
        settings.set(LookSettings.theme, ThemeMode.DARK)
        assertNull(settings.unavailableReason(LookSettings.amoled))
        assertNull(settings.unavailableReason(LookSettings.theme))
    }

    @Test fun aDependencyCanDependOnSomethingItself() {
        settings.set(Settings.shortsDailyLimit, ShortsLimit.entries.last())
        assertNull(settings.unavailableReason(Settings.shortsStrictness))
        settings.set(Settings.shortsMode, ShortsMode.HIDE)
        assertEquals("Only while Shorts are shown.", settings.unavailableReason(Settings.shortsStrictness))
    }

    @Test fun addressesAndSourceNamesAreChecked() {
        for (bad in listOf("", "sponsor.example.org", "ftp://example.org", "https://", "https://exa mple.org")) assertNotNull(Settings.sponsorBlockServer.problemWith(bad), bad)
        for (good in listOf("https://sponsor.example.org", "http://192.168.1.4:8080/api/")) assertNull(Settings.sponsorBlockServer.problemWith(good), good)
        assertFalse(settings.setRaw(Settings.rydServer, "nowhere")); assertFalse(settings.isOverridden(Settings.rydServer))
        assertNull(Settings.remoteConfigUrl.problemWith("")); assertNotNull(Settings.remoteConfigUrl.problemWith("http://example.org/config"))
        assertNull(Settings.accountTierOrder.problemWith("yt_dlp, ANONYMOUS")); assertTrue("TELEPATHY" in Settings.accountTierOrder.problemWith("ANONYMOUS,TELEPATHY")!!)
    }

    @Test fun aFlowGivesTheValueAndThenOnlyItsOwnChanges() = runTest {
        val seen = mutableListOf<TextSize>()
        val job = launch { settings.flow(LookSettings.textSize).take(2).toList(seen) }
        runCurrent(); assertEquals(listOf(TextSize.NORMAL), seen)
        settings.set(LookSettings.theme, ThemeMode.DARK); runCurrent(); assertEquals(1, seen.size, "another setting changed")
        settings.set(LookSettings.textSize, TextSize.LARGE); runCurrent()
        assertEquals(listOf(TextSize.NORMAL, TextSize.LARGE), seen); assertTrue(job.isCompleted)
    }
}
