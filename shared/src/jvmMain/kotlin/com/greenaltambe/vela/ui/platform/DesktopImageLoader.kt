package com.greenaltambe.vela.ui.platform

import coil3.SingletonImageLoader

/** The desktop's image loader: Coil's own, kept from writing to disk while anything is incognito. Call before the first picture is asked for. */
fun configureDesktopImageLoader(incognito: () -> Boolean) {
    SingletonImageLoader.setSafe { context -> coil3.ImageLoader.Builder(context).respectIncognito(incognito).build() }
}
