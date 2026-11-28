package com.greenaltambe.vela.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * The files of an app update in [folder]: downloaded into `<name>.part` while the SHA-256 is worked out, and given their name only by [keep]. A redirect
 * that leaves HTTPS is not followed.
 */
class UpdateFiles(
    private val folder: () -> File,
    client: OkHttpClient = OkHttpClient(),
) {
    private val client = client.newBuilder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).followSslRedirects(false).build()

    private fun file(name: String): File {
        require(name.isNotEmpty() && name == File(name).name && !name.startsWith(".")) { "not a file name: $name" }
        return File(folder(), name)
    }

    private fun holding(name: String) = File(file(name).path + ".part")

    suspend fun fetch(url: String, name: String, onProgress: (Long, Long?) -> Unit): String = withContext(Dispatchers.IO) {
        val target = holding(name)
        folder().mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
        client.newCall(Request.Builder().url(url).header("User-Agent", "Vela/1.0 (app updater)").build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val total = response.body.contentLength().takeIf { it > 0 }
            var done = 0L
            var reported = 0L
            response.body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n); digest.update(buffer, 0, n); done += n
                        // Not for every block: the progress bar needs a step now and then.
                        if (done - reported >= 512 * 1024 || done == total) { reported = done; onProgress(done, total) }
                    }
                }
            }
        }
        digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun keep(name: String): File {
        val target = file(name)
        target.delete()
        if (!holding(name).renameTo(target)) throw IOException("could not save ${target.path}")
        return target
    }

    fun discard(name: String) { holding(name).delete() }
}
