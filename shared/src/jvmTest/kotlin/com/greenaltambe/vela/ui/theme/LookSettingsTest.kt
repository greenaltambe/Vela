package com.greenaltambe.vela.ui.theme

import com.greenaltambe.vela.core.settings.*
import kotlin.test.*

class LookSettingsTest {
    @Test fun everyAppearanceSettingHasALabelAKeywordAndALookKey() {
        for (s in LookSettings.all) { assertTrue(s.label.isNotBlank() && s.keywords.isNotEmpty(), s.key); assertTrue(LookKeys.isLookKey(s.key), "${s.key} must start with look.") }
        assertTrue(LookSettings.all.all { it in Settings.all }, "registered in the schema (settings UI, search and backup read it)")
        assertFalse(LookKeys.isLookKey("account.tierOrder")); assertFalse(LookKeys.isLookKey("downloads.folder"))
    }

    @Test fun onlyTheThemeTheProgressBarAndHomeAreLeftToCustomize() {
        assertEquals(setOf("look.textSize", "look.spacing", "look.motion.reduced", "look.cardSize", "look.uiScale", "look.theme", "look.colorScheme", "look.amoled", "look.iconTheme", "look.phosphorWeight", "look.progressStyle", "look.home.shelves", "look.home.density", "look.home.chips", "look.home.hideChipsOnScroll", "look.nav.hideBarOnScroll", "look.nav.hideChannelTabsOnScroll", "look.nav.showHome", "look.nav.showExplore", "look.nav.showLabels", "look.nav.translucent", "look.nav.animateIcons", "look.nav.railCollapsed", "look.nav.bottomBar", "look.nav.detachedButton", "look.nav.sideLibrary"), LookSettings.all.map { it.key }.toSet())
    }

    @Test fun theRemovedSettingsAreKnownAsLegacySoOldBackupsRestoreQuietly() {
        for (k in listOf("look.palette", "look.font", "look.iconStyle", "look.corners", "look.glass", "look.nav.barStyle", "look.nav.tabs", "look.mini.look", "look.mini.gap", "appearance.look", "appearance.performanceMode", "home.source", "look.nav.barOpacity"))
            assertTrue(LegacySettingKeys.isLegacy(k), k)
        for (k in LookSettings.all.map { it.key }) assertFalse(LegacySettingKeys.isLegacy(k), "$k is still a live setting")
    }

    @Test fun theDefaultAppearanceFollowsTheThemeAndProgressSettings() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertEquals(ThemeMode.SYSTEM, DefaultAppearanceSource.resolve(s).themeMode)
        s.set(LookSettings.theme, ThemeMode.DARK); s.set(LookSettings.progressStyle, ProgressStyle.WAVE)
        val a = DefaultAppearanceSource.resolve(s)
        assertEquals(ThemeMode.DARK, a.themeMode); assertEquals(ProgressStyle.WAVE, a.progress)
        assertEquals(OpenWaterColorSchemes.Dark, a.colors(dark = true)); assertEquals(OpenWaterColorSchemes.Light, a.colors(dark = false))
    }

    @Test fun textSizeAndDensityReachTheTheme() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertEquals(DefaultTypography, DefaultAppearanceSource.resolve(s).typography); assertEquals(SpacingTokens(), DefaultAppearanceSource.resolve(s).spacing)
        s.set(LookSettings.textSize, TextSize.LARGER); s.set(LookSettings.layoutDensity, LayoutDensity.COMPACT)
        val a = DefaultAppearanceSource.resolve(s)
        assertEquals(DefaultTypography.bodyLarge.fontSize.value * 1.3f, a.typography.bodyLarge.fontSize.value, 0.01f)
        assertTrue(a.typography.titleLargeEmphasized.fontSize > DefaultTypography.titleLargeEmphasized.fontSize, "the emphasized styles too")
        assertEquals(LayoutDensity.COMPACT, a.density); assertTrue(a.spacing.gutterCompactDp < SpacingTokens().gutterCompactDp)
    }

    /** Keys of removed settings had other values; one left in an old database must not turn into a text size or a density. */
    @Test fun valuesOfTheRemovedTextScaleAndDensityAreNotPickedUp() {
        val store = InMemorySettingsStore()
        for (k in listOf("look.textScale", "look.textScale.title", "look.density")) { store.put(k, SettingLayer.Global, "COMPACT"); assertTrue(LegacySettingKeys.isLegacy(k)) }
        val s = SettingsResolver(store)
        assertEquals(TextSize.NORMAL, s.resolve(LookSettings.textSize)); assertEquals(LayoutDensity.COMFORTABLE, s.resolve(LookSettings.layoutDensity))
    }
}
