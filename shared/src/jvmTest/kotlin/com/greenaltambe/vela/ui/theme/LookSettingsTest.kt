package com.greenaltambe.vela.ui.theme

import androidx.compose.ui.text.font.FontFamily
import com.greenaltambe.vela.core.settings.*
import kotlin.test.*

class LookSettingsTest {
    @Test fun everyAppearanceSettingHasALabelAKeywordAndALookKey() {
        for (s in LookSettings.all) { assertTrue(s.label.isNotBlank() && s.keywords.isNotEmpty(), s.key); assertTrue(LookKeys.isLookKey(s.key), "${s.key} must start with look.") }
        assertTrue(LookSettings.all.all { it in Settings.all }, "registered in the schema (settings UI, search and backup read it)")
        assertFalse(LookKeys.isLookKey("account.tierOrder")); assertFalse(LookKeys.isLookKey("downloads.folder"))
    }

    @Test fun onlyTheThemeTheProgressBarAndHomeAreLeftToCustomize() {
        assertEquals(setOf("look.textSize", "look.spacing", "look.videoLists", "look.motion.reduced", "look.cardSize", "look.uiScale", "look.theme", "look.colorScheme", "look.twoColorAccents", "look.amoled", "look.iconTheme", "look.phosphorWeight", "look.typeface", "look.progressStyle", "look.home.shelves", "look.home.density", "look.home.chips", "look.home.hideChipsOnScroll", "look.nav.hideBarOnScroll", "look.nav.hideChannelTabsOnScroll", "look.nav.phoneLayout", "look.nav.desktopLayout", "look.nav.exploreInSearch", "look.nav.showLabels", "look.nav.translucent", "look.nav.animateIcons", "look.nav.railCollapsed", "look.nav.bottomBar", "look.nav.lastApart", "look.nav.sideLibrary"), LookSettings.all.map { it.key }.toSet())
    }

    @Test fun theRemovedSettingsAreKnownAsLegacySoOldBackupsRestoreQuietly() {
        for (k in listOf("look.palette", "look.font", "look.iconStyle", "look.corners", "look.glass", "look.nav.barStyle", "look.nav.tabs", "look.mini.look", "look.mini.gap", "appearance.look", "appearance.performanceMode", "home.source", "look.nav.barOpacity", "look.nav.showHome", "look.nav.showExplore", "look.nav.detachedButton"))
            assertTrue(LegacySettingKeys.isLegacy(k), k)
        for (k in LookSettings.all.map { it.key }) assertFalse(LegacySettingKeys.isLegacy(k), "$k is still a live setting")
    }

    @Test fun theDefaultAppearanceFollowsTheThemeAndProgressSettings() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertEquals(ThemeMode.SYSTEM, DefaultAppearanceSource.resolve(s).themeMode)
        s.set(LookSettings.theme, ThemeMode.DARK); s.set(LookSettings.progressStyle, ProgressStyle.COMET)
        val a = DefaultAppearanceSource.resolve(s)
        assertEquals(ThemeMode.DARK, a.themeMode); assertEquals(ProgressStyle.COMET, a.progress)
        assertEquals(OpenWaterColorSchemes.Dark, a.colors(dark = true)); assertEquals(OpenWaterColorSchemes.Light, a.colors(dark = false))
    }

    @Test fun theRemovedClassicWaveBecomesMaterialsWaveWhereverItIsStillStored() {
        val store = InMemorySettingsStore()
        store.put("look.progressStyle", SettingLayer.Global, "WAVE")
        assertEquals(ProgressStyle.EXPRESSIVE, SettingsResolver(store).resolve(LookSettings.progressStyle))
        assertTrue(LookSettings.progressStyle.choices.none { it.raw == "WAVE" })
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

    @Test fun theFontReachesTheThemeAndItsTitlesCanHaveTheirOwn() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertEquals(AppFont.FIGTREE, DefaultAppearanceSource.resolve(s).font)
        s.set(LookSettings.font, AppFont.YOUTUBE)
        assertEquals(AppFont.YOUTUBE, DefaultAppearanceSource.resolve(s).font)
        val t = DefaultTypography.withFonts(VelaFonts(titles = FontFamily.Serif, text = FontFamily.Monospace))
        for (style in listOf(t.displayLarge, t.headlineSmall, t.titleSmall, t.titleLargeEmphasized)) assertEquals(FontFamily.Serif, style.fontFamily)
        for (style in listOf(t.bodyLarge, t.labelSmall, t.bodySmallEmphasized, t.labelLargeEmphasized)) assertEquals(FontFamily.Monospace, style.fontFamily)
        assertEquals(DefaultTypography.titleSmall.fontSize, t.titleSmall.fontSize)
    }

    @Test fun largeVideoListsReachTheStylesAndSmallIsTheDefault() {
        val s = SettingsResolver(InMemorySettingsStore())
        assertFalse(DefaultAppearanceSource.resolve(s).largeVideos)
        s.set(LookSettings.videoLists, VideoListSize.LARGE)
        assertTrue(DefaultAppearanceSource.resolve(s).largeVideos)
        assertTrue(VelaStyles.of(com.greenaltambe.vela.ui.platform.VelaPlatform.ANDROID, largeVideos = true).video.large)
    }

    /** Keys of removed settings had other values; one left in an old database must not turn into a text size or a density. */
    @Test fun valuesOfTheRemovedTextScaleAndDensityAreNotPickedUp() {
        val store = InMemorySettingsStore()
        for (k in listOf("look.textScale", "look.textScale.title", "look.density")) { store.put(k, SettingLayer.Global, "COMPACT"); assertTrue(LegacySettingKeys.isLegacy(k)) }
        val s = SettingsResolver(store)
        assertEquals(TextSize.NORMAL, s.resolve(LookSettings.textSize)); assertEquals(LayoutDensity.COMFORTABLE, s.resolve(LookSettings.layoutDensity))
    }
}
