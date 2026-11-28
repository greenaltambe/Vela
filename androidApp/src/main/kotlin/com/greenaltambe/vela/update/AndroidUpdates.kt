package com.greenaltambe.vela.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.greenaltambe.vela.net.UpdateFiles
import java.io.File

/**
 * Downloads the release APK into the app's cache and hands it to the system installer, which always asks the viewer. Android accepts it as an update
 * only when it is signed with the same key as the installed app.
 */
class AndroidUpdates(context: Context) : UpdatePlatform {
    private val app = context.applicationContext
    /** The folder `res/xml/update_files.xml` shares with the installer. */
    private val files = UpdateFiles({ File(app.cacheDir, "updates") })

    override fun fileName(version: String): String = "Vela-$version-android-arm64.apk"

    override val caveat: String? get() = if (app.packageName.endsWith(".debug")) "This is a development build: the release installs as a second app beside it." else null

    override suspend fun fetch(url: String, name: String, onProgress: (Long, Long?) -> Unit): String = files.fetch(url, name, onProgress)
    override fun keep(name: String): String = files.keep(name).path
    override fun discard(name: String) = files.discard(name)

    override fun open(path: String): String? {
        val file = File(path)
        if (!file.isFile) return "The file is no longer there. Check for updates and download it again."
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
                app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Allow Vela to install apps, come back and press \"Open the file\"."
            } else {
                val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", file)
                app.startActivity(
                    Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
                )
                null
            }
        }.getOrElse { "The installer could not be opened. Get the new version from the release page." }
    }
}
