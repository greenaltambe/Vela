package com.greenaltambe.vela.ui.platform

import coil3.ImageLoader
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ImageResult

/** While [incognito] says so, thumbnails are read from the disk cache but not written to it (the memory cache goes with the process). */
fun ImageLoader.Builder.respectIncognito(incognito: () -> Boolean): ImageLoader.Builder = components {
    add(object : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult =
            if (incognito()) chain.withRequest(chain.request.newBuilder().diskCachePolicy(CachePolicy.READ_ONLY).build()).proceed() else chain.proceed()
    })
}
