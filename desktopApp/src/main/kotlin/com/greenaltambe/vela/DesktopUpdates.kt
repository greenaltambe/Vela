package com.greenaltambe.vela

import com.greenaltambe.vela.net.UpdateFiles
import com.greenaltambe.vela.update.UpdatePlatform
import java.io.File

/** How this copy of Vela was installed, which decides the release file that updates it. */
enum class InstallKind(val suffix: String?) {
    DEB("linux-amd64.deb"), RPM("linux-x86_64.rpm"), LINUX_ARCHIVE("linux-x64.tar.gz"), MSI("windows-x64.msi"), WINDOWS_ARCHIVE("windows-x64.zip"),
    /** Updated by Flatpak, or not an installation at all (run from source): no file is downloaded. */
    FLATPAK(null), SOURCE(null);

    val isArchive get() = this == LINUX_ARCHIVE || this == WINDOWS_ARCHIVE
}

/** [launcher] is jpackage's own path of the program that was started; absent when run from source. */
fun installKind(
    launcher: String? = System.getProperty("jpackage.app-path"),
    windows: Boolean = com.greenaltambe.vela.data.isWindows,
    env: (String) -> String? = System::getenv,
    exists: (String) -> Boolean = { File(it).exists() },
): InstallKind = when {
    env("FLATPAK_ID") != null || exists("/.flatpak-info") -> InstallKind.FLATPAK
    launcher == null -> InstallKind.SOURCE
    // The .msi installs for the user (%LOCALAPPDATA%\vela) or into Program Files; anywhere else is the unpacked .zip.
    windows -> if (listOf("\\appdata\\local\\vela\\", "\\program files").any { it in launcher.lowercase() }) InstallKind.MSI else InstallKind.WINDOWS_ARCHIVE
    launcher.startsWith("/opt/") || launcher.startsWith("/usr/") -> if (exists("/var/lib/dpkg/info/vela.list")) InstallKind.DEB else InstallKind.RPM
    else -> InstallKind.LINUX_ARCHIVE
}

/** Downloads into the Downloads folder and lets the desktop open the file: the package installer, or the folder for an archive. */
class DesktopUpdates(
    private val kind: InstallKind = installKind(),
    private val folder: File = File(System.getProperty("user.home"), "Downloads"),
    private val files: UpdateFiles = UpdateFiles({ folder }),
    private val launch: (File) -> Unit = ::openWithDesktop,
) : UpdatePlatform {
    override fun fileName(version: String): String? = kind.suffix?.let { "Vela-$version-$it" }

    override val caveat: String? get() = if (kind.isArchive) "The archive is saved to Downloads: unpack it and start Vela from there." else null

    override suspend fun fetch(url: String, name: String, onProgress: (Long, Long?) -> Unit): String = files.fetch(url, name, onProgress)
    override fun keep(name: String): String = files.keep(name).path
    override fun discard(name: String) = files.discard(name)

    override fun open(path: String): String? {
        val file = File(path)
        if (!file.isFile) return "The file is no longer there."
        val target = if (kind.isArchive) file.parentFile else file
        return runCatching { launch(target); if (kind.isArchive) null else "Install it, then start Vela again." }
            .getOrElse { "Could not open it; open ${target.path} yourself." }
    }
}

private fun openWithDesktop(target: File) {
    if (com.greenaltambe.vela.data.isWindows) java.awt.Desktop.getDesktop().open(target)
    else ProcessBuilder("xdg-open", target.path).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
}
