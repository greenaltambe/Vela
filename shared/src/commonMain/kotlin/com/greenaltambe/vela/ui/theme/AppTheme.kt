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
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.ThemeMode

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
    val colors = appearance.colors(dark)
    // Compose Desktop does not enforce Material's 48 dp minimum for touch (Android does): it is the rule on both.
    CompositionLocalProvider(
        LocalExtraColors provides appearance.extras, LocalMediaAccent provides (if (appearance.palette == com.greenaltambe.vela.core.settings.ColorPalette.CLASSIC) ClassicColorSchemes.MediaRed else null), LocalProgressStyle provides appearance.progress, LocalSeekColor provides (if (appearance.palette == com.greenaltambe.vela.core.settings.ColorPalette.CLASSIC) ClassicColorSchemes.SeekRed else null), LocalProgressColor provides Palettes.progress(appearance.palette), LocalMotion provides appearance.motion, LocalIconSet provides appearance.icons,
        LocalMinimumInteractiveComponentSize provides Spacing.minTouch,
    ) {
        MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), shapes = appearance.shapes, typography = appearance.typography) {
            // Text with no colour of its own takes the content colour, which is black unless a Surface says otherwise.
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, content = content)
        }
    }
}
