package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import com.greenaltambe.vela.core.settings.AppFont
import com.greenaltambe.vela.core.settings.ProgressStyle
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.LayoutDensity
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.ThemeMode

/**
 * Everything the app looks like, as one value. [AppTheme] puts it into Material; components read only Material's own roles
 * ([androidx.compose.material3.MaterialTheme]), [ExtraColors], [Spacing] and the progress style, never this class directly.
 * That is the seam for customization later: a different [AppearanceSource] (reading new typed settings) yields a different [Appearance]
 * and no component changes.
 */
data class Appearance(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Pure black backgrounds while dark (OLED screens). */
    val amoled: Boolean = false,
    val lightColors: ColorScheme = OpenWaterColorSchemes.Light,
    val darkColors: ColorScheme = OpenWaterColorSchemes.Dark,
    val palette: com.greenaltambe.vela.core.settings.ColorPalette = com.greenaltambe.vela.core.settings.ColorPalette.OPEN_WATER,
    /** Whether a scheme that has them shows its blended accents ([Palettes.blended]). */
    val twoColorAccents: Boolean = true,
    /** The type scale: sizes and weights. The letters are [font]'s. */
    val typography: Typography = DefaultTypography,
    val font: AppFont = AppFont.FIGTREE,
    val shapes: Shapes = VelaShapes,
    val spacing: SpacingTokens = SpacingTokens(),
    /** How tightly the shared components are laid out; [spacing] is the matching scale. */
    val density: LayoutDensity = LayoutDensity.COMFORTABLE,
    /** Lists show each video with a large picture above its title. */
    val largeVideos: Boolean = false,
    val extras: ExtraColorTokens = ExtraColorTokens.Default,
    val progress: ProgressStyle = ProgressStyle.LINE,
    val motion: MotionTokens = MotionTokens(),
    val icons: AppIconSet = IconSets.Material,
) {
    /** The same look in the system's wallpaper colours, when Material You is chosen and the system has them. */
    fun withDynamic(system: DynamicColors?): Appearance =
        if (system == null || palette != com.greenaltambe.vela.core.settings.ColorPalette.MATERIAL_YOU) this else copy(lightColors = system.light, darkColors = system.dark)

    fun colors(dark: Boolean): ColorScheme = if (dark) (if (amoled) darkColors.asAmoled() else darkColors) else lightColors

    fun accents(dark: Boolean): AccentLook? = Palettes.accents(palette, dark, twoColorAccents)

    companion object {
        val Default = Appearance()
    }
}

/** Where the [Appearance] comes from. Today: the Open water look with the settings of Customize. */
fun interface AppearanceSource {
    fun resolve(settings: SettingsResolver): Appearance
}

object DefaultAppearanceSource : AppearanceSource {
    override fun resolve(settings: SettingsResolver) = Appearance(
        themeMode = settings.resolve(LookSettings.theme),
        amoled = settings.resolve(LookSettings.amoled),
        palette = settings.resolve(LookSettings.colorScheme),
        twoColorAccents = settings.resolve(LookSettings.twoColorAccents),
        lightColors = Palettes.light(settings.resolve(LookSettings.colorScheme)),
        darkColors = Palettes.dark(settings.resolve(LookSettings.colorScheme)),
        typography = DefaultTypography.scaled(settings.resolve(LookSettings.textSize).factor),
        font = settings.resolve(LookSettings.font),
        spacing = SpacingTokens.of(settings.resolve(LookSettings.layoutDensity)),
        density = settings.resolve(LookSettings.layoutDensity),
        largeVideos = settings.resolve(LookSettings.videoLists) == com.greenaltambe.vela.core.settings.VideoListSize.LARGE,
        progress = settings.resolve(LookSettings.progressStyle),
        motion = MotionTokens(reduced = settings.resolve(LookSettings.reduceMotion)),
        icons = IconSets.of(settings.resolve(LookSettings.iconTheme), settings.resolve(LookSettings.phosphorWeight)),
    )
}

/** How the seek bar is drawn (the one visual choice kept): provided by [AppTheme]. */
val LocalProgressStyle = staticCompositionLocalOf { ProgressStyle.LINE }

/** Every animation takes its numbers from here: four durations, three spring feels. */
data class MotionTokens(
    val durationsMs: List<Int> = listOf(90, 160, 240, 360),
    /** (damping ratio, stiffness) for snappy, standard and bouncy. */
    val snappy: List<Float> = listOf(0.9f, 900f),
    val standard: List<Float> = listOf(0.8f, 400f),
    val bouncy: List<Float> = listOf(0.55f, 380f),
    val reduced: Boolean = false,
    val reducedFactor: Float = 0.4f,
    val staggerMs: Int = 28,
)

val LocalMotion = staticCompositionLocalOf { MotionTokens() }

/** The system asks apps for less motion (Android's "Remove animations"); provided by the platform, and followed whatever the app's own setting says. */
val LocalSystemReducedMotion = staticCompositionLocalOf { false }

/**
 * The dark scheme on true black: the page and the plain surfaces are black; the tonal containers stay a few steps lighter (darker than the normal
 * dark theme) so cards, chips and sheets keep an edge against the page. Text and accent colours are untouched.
 */
fun ColorScheme.asAmoled(): ColorScheme {
    val black = androidx.compose.ui.graphics.Color.Black
    // The containers are the scheme's own (so the tint of the chosen palette stays) pulled most of the way to black.
    fun deep(c: androidx.compose.ui.graphics.Color, keep: Float) = androidx.compose.ui.graphics.lerp(black, c, keep)
    return copy(
        background = black, surface = black, surfaceDim = black, surfaceContainerLowest = black,
        surfaceContainerLow = deep(surfaceContainerLow, 0.5f), surfaceContainer = deep(surfaceContainer, 0.62f),
        surfaceContainerHigh = deep(surfaceContainerHigh, 0.78f), surfaceContainerHighest = deep(surfaceContainerHighest, 0.9f),
    )
}
