package com.greenaltambe.vela.ui.platform

import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import com.greenaltambe.vela.data.XdgPaths
import okio.Path.Companion.toOkioPath
import java.io.File

/** Room for some thousands of thumbnails; the ones not looked at for longest go first. */
private const val MAX_BYTES = 250L * 1024 * 1024

/**
 * The desktop's image loader, kept from writing to disk while anything is incognito. Call before the first picture is asked for. The pictures are kept in
 * the user's cache folder: Coil's own choice is the folder for temporary files, which on many systems is held in memory and emptied at every restart.
 */
fun configureDesktopImageLoader(folder: File = File(XdgPaths.cacheDir(), "images"), incognito: () -> Boolean) {
    SingletonImageLoader.setSafe { context ->
        coil3.ImageLoader.Builder(context)
            .diskCache { DiskCache.Builder().directory(folder.toOkioPath()).maxSizeBytes(MAX_BYTES).build() }
            .respectIncognito(incognito).build()
    }
}
