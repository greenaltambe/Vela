package com.greenaltambe.vela.ui.theme

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class ThemeSourceScanTest {
    /** Lint-style guard: styling comes from the theme. Raw colours, corner radii and font sizes outside the theme package fail the build. */
    @Test fun noScreenSpellsARawColourRadiusOrFontSize() {
        val root = File("src/commonMain/kotlin/com/greenaltambe/vela/ui")
        assertTrue(root.isDirectory, "run from the :shared module (${File(".").absolutePath})")
        // The theme itself, the debug overlay, and ui/look (the icon vectors, motion helpers and the logo, which the next phases shrink).
        val allowed = setOf("theme", "look", "debug")
        val banned = listOf(Regex("""Color\(0x"""), Regex("""RoundedCornerShape\(\s*\d"""), Regex("""fontSize\s*=\s*\d"""), Regex("""\d\.sp\b"""), Regex("""Color\.(White|Black|Red|Green|Blue|Gray|Yellow)\b"""))
        val offenders = root.walkTopDown().filter { it.extension == "kt" && it.relativeTo(root).invariantSeparatorsPath.substringBefore('/') !in allowed }
            .flatMap { f -> f.readLines().withIndex().filter { (_, line) -> banned.any { it.containsMatchIn(line) } }.map { "${f.relativeTo(root)}:${it.index + 1}: ${it.value.trim().take(90)}" } }.toList()
        assertTrue(offenders.isEmpty(), "raw styling outside the theme:\n" + offenders.joinToString("\n"))
    }

    /** A gap or margin that is a step of the scale is written as that step, so it follows the Density setting. Fine tuning in between (2 dp, 6 dp) stays a number. */
    @Test fun gapsOfTheScaleFollowTheDensitySetting() {
        val root = File("src/commonMain/kotlin/com/greenaltambe/vela/ui")
        val allowed = setOf("theme", "look", "debug")
        val raw = Regex("""(padding|spacedBy|PaddingValues)\([^()]*(?<![\d.])(4|8|12|16|24|32)\.dp""")
        val offenders = root.walkTopDown().filter { it.extension == "kt" && it.relativeTo(root).invariantSeparatorsPath.substringBefore('/') !in allowed }
            .flatMap { f -> f.readLines().withIndex().filter { (_, line) -> raw.containsMatchIn(line) }.map { "${f.relativeTo(root)}:${it.index + 1}: ${it.value.trim().take(120)}" } }.toList()
        assertTrue(offenders.isEmpty(), "use Spacing (xs 4, sm 8, smd 12, md 16, lg 24, xl 32) or VelaTheme.spacing:\n" + offenders.joinToString("\n"))
    }
}
