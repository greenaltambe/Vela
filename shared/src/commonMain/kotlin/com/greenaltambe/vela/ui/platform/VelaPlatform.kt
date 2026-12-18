package com.greenaltambe.vela.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What kind of device the app runs on, for the few things that differ by device and not by window size: menus next to the pointer, hover, the
 * denser controls of a mouse. Layouts still branch on `LocalWindowSize`: a tablet is wide but it is a touch device.
 */
enum class VelaPlatform {
    /** Phones and tablets: fingers, the system's own volume keys and Back gesture. */
    ANDROID,
    /** Linux and Windows: a mouse and a keyboard, the app's own volume control, resizable windows. */
    DESKTOP;

    /** Pointed at with a mouse: controls may be smaller than a fingertip. */
    val pointer: Boolean get() = this == DESKTOP
}

/** The desktop app provides [VelaPlatform.DESKTOP] for its windows. Everything else (Android, and tests that stand for a phone) is touch. */
val LocalVelaPlatform = staticCompositionLocalOf { VelaPlatform.ANDROID }
