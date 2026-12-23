package com.greenaltambe.vela.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import com.greenaltambe.vela.core.settings.ColorPalette
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform

/** The app's theme: Material 3 Expressive with the [Appearance] the [source] gives for the current settings. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTheme(settings: SettingsResolver, source: AppearanceSource = DefaultAppearanceSource, content: @Composable () -> Unit) {
    val revision by settings.revision.collectAsState()
    val appearance = remember(revision, source) { source.resolve(settings) }
    // A platform that has its own way to ask the desktop (Linux, where Compose reports light whatever the system says) provides it.
    val platformDark = LocalSystemDark.current
    AppTheme(appearance, platformDark ?: isSystemInDarkTheme(), content)
}

/** Whether what is on screen is dark: read from the colours, so it is right for the Theme setting, a system that follows the sun and pure black alike. */
@Composable
@androidx.compose.runtime.ReadOnlyComposable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The system's dark/light answer when the platform knows better than Compose's own check; null means "ask Compose". Provided by the desktop app. */
val LocalSystemDark = androidx.compose.runtime.staticCompositionLocalOf<Boolean?> { null }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTheme(appearance: Appearance, systemDark: Boolean, content: @Composable () -> Unit) {
    val dark = when (appearance.themeMode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> systemDark }
    val dynamic = LocalDynamicColors.current
    val colors = remember(appearance, dynamic, dark) { appearance.withDynamic(dynamic).colors(dark) }
    // Without wallpaper colours Material You is Open water, its red accents included.
    val palette = if (appearance.palette == ColorPalette.MATERIAL_YOU && dynamic == null) ColorPalette.OPEN_WATER else appearance.palette
    val platform = LocalVelaPlatform.current
    val systemReduced = LocalSystemReducedMotion.current
    val motion = remember(appearance.motion, systemReduced) { if (systemReduced) appearance.motion.copy(reduced = true) else appearance.motion }
    val fonts = velaFonts(appearance.font)
    val typography = remember(appearance.typography, fonts) { appearance.typography.withFonts(fonts) }
    // Compose Desktop does not enforce Material's 48 dp minimum for touch (Android does): it is the rule on both.
    CompositionLocalProvider(
        LocalAccentLook provides remember(appearance, dark) { appearance.accents(dark) }, LocalDarkAccents provides remember(appearance) { appearance.accents(true) },
        LocalExtraColors provides remember(appearance.extras, palette) { Palettes.extras(palette, appearance.extras) }, LocalMediaAccent provides Palettes.mediaAccent(palette), LocalProgressStyle provides appearance.progress, LocalSeekColor provides Palettes.seek(palette), LocalSeekBlend provides Palettes.seekBlend(palette), LocalLinkTint provides Palettes.link(palette), LocalSeeThrough provides Palettes.seeThrough(palette), LocalMotion provides motion, LocalIconSet provides appearance.icons,
        LocalMinimumInteractiveComponentSize provides Spacing.minTouch, LocalSpacing provides appearance.spacing,
        LocalVelaStyles provides remember(platform, appearance.shapes, appearance.density, appearance.largeVideos) { VelaStyles.of(platform, appearance.shapes, appearance.density, appearance.largeVideos) }, LocalVelaSurfaces provides remember(colors, palette) { VelaSurfaces.of(colors, Palettes.seeThrough(palette)) },
    ) {
        CompositionLocalProvider(LocalDarkColors provides remember(appearance, dynamic) { lazy(LazyThreadSafetyMode.NONE) { appearance.withDynamic(dynamic).colors(true) } }) { MaterialExpressiveTheme(colorScheme = colors, motionScheme = if (motion.reduced) MotionScheme.standard() else MotionScheme.expressive(), shapes = appearance.shapes, typography = typography) {
            // Text with no colour of its own takes the content colour, which is black unless a Surface says otherwise.
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, content = content)
        } }
    }
}

/** The dark colours of the palette in use, worked out when something first asks for them. */
private val LocalDarkColors = androidx.compose.runtime.staticCompositionLocalOf<Lazy<androidx.compose.material3.ColorScheme>?> { null }

private val LocalSeeThrough = androidx.compose.runtime.staticCompositionLocalOf { false }

private val LocalDarkAccents = androidx.compose.runtime.staticCompositionLocalOf<AccentLook?> { null }

/** The app's dark colours whatever the theme is: for what stands beside a picture that fills the screen, where a white panel would be tiring. */
@Composable
fun DarkTheme(content: @Composable () -> Unit) {
    val colors = LocalDarkColors.current?.value ?: MaterialTheme.colorScheme
    val seeThrough = LocalSeeThrough.current
    MaterialTheme(colorScheme = colors, shapes = MaterialTheme.shapes, typography = MaterialTheme.typography) {
        CompositionLocalProvider(
            LocalAccentLook provides LocalDarkAccents.current, LocalVelaSurfaces provides remember(colors, seeThrough) { VelaSurfaces.of(colors, seeThrough) }, androidx.compose.material3.LocalContentColor provides colors.onSurface, content = content,
        )
    }
}
