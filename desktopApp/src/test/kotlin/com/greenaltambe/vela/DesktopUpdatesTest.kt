package com.greenaltambe.vela

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopUpdatesTest {
    private fun kind(launcher: String?, windows: Boolean = false, flatpak: Boolean = false, dpkg: Boolean = false) =
        installKind(launcher, windows, env = { null }, exists = { (flatpak && it == "/.flatpak-info") || (dpkg && it == "/var/lib/dpkg/info/vela.list") })

    @Test fun theInstallationDecidesTheFile() {
        assertEquals(InstallKind.SOURCE, kind(null))
        assertEquals(InstallKind.FLATPAK, kind("/app/vela/bin/vela", flatpak = true))
        assertEquals(InstallKind.DEB, kind("/opt/vela/bin/vela", dpkg = true))
        assertEquals(InstallKind.RPM, kind("/opt/vela/bin/vela"))
        assertEquals(InstallKind.LINUX_ARCHIVE, kind("/home/someone/Vela-1.0.0/bin/vela", dpkg = true))
        assertEquals(InstallKind.MSI, kind("C:\\Users\\someone\\AppData\\Local\\vela\\vela.exe", windows = true))
        assertEquals(InstallKind.MSI, kind("C:\\Program Files\\vela\\vela.exe", windows = true))
        assertEquals(InstallKind.WINDOWS_ARCHIVE, kind("D:\\Vela-1.0.0\\vela.exe", windows = true))
    }

    /** The names the release workflow gives the files. */
    @Test fun theFileNamesAreTheReleases() {
        assertEquals("Vela-1.2.3-beta.4-linux-x86_64.rpm", DesktopUpdates(InstallKind.RPM).fileName("1.2.3-beta.4"))
        assertNull(DesktopUpdates(InstallKind.SOURCE).fileName("1.2.3"))
        assertNull(DesktopUpdates(InstallKind.FLATPAK).fileName("1.2.3"))
        val workflow = File("../.github/workflows/release.yml").readText()
        for (k in listOf(InstallKind.DEB, InstallKind.RPM, InstallKind.MSI)) assertTrue(k.suffix!!.substringBefore('.') in workflow, "$k")
    }

    @Test fun aPackageIsOpenedItselfAnArchiveItsFolder() {
        val dir = Files.createTempDirectory("vela-dl").toFile()
        val file = File(dir, "Vela.rpm").apply { writeText("x") }
        val opened = mutableListOf<File>()
        assertNotNull(DesktopUpdates(InstallKind.RPM, dir, launch = { opened += it }).open(file.path))
        DesktopUpdates(InstallKind.LINUX_ARCHIVE, dir, launch = { opened += it }).open(file.path)
        assertEquals(listOf(file, dir), opened)
        assertNotNull(DesktopUpdates(InstallKind.RPM, dir, launch = { error("no handler") }).open(file.path))
        assertNotNull(DesktopUpdates(InstallKind.RPM, dir, launch = { opened += it }).open(File(dir, "gone").path))
        assertEquals(2, opened.size)
    }
}
