import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class VelaVersionTest {
    private val ordered = listOf("0.7.0", "0.7.1", "0.7.99", "0.8.0", "0.10.0", "0.99.99", "1.0.0", "1.0.1", "1.1.0", "2.0.0")

    @Test fun codesAreStrictlyIncreasingInReleaseOrder() {
        val codes = ordered.map { VelaVersion.versionCode(it) }
        for (i in 1 until codes.size) assertTrue(codes[i] > codes[i - 1], "${ordered[i]} (${codes[i]}) must be above ${ordered[i - 1]} (${codes[i - 1]})")
    }

    @Test fun theNewNumbersAreAboveEveryOldRelease() {
        assertEquals(70_000, VelaVersion.versionCode("0.7.0"))
        // 0.6.1-beta.9, the last release with the old numbers.
        assertTrue(VelaVersion.versionCode("0.7.0") > 60_129)
    }

    @Test fun packagesCarryTheVersionItself() {
        assertEquals("0.7.0", VelaVersion.packageVersion("0.7.0"))
        assertEquals("1.2.3", VelaVersion.packageVersion(" 1.2.3 "))
    }

    /** A suffix would give several releases one package version again. */
    @Test fun onlyThreeNumbersAreAVersion() {
        for (bad in listOf("1.0", "v1.0.0", "0.7.0-beta.1", "1.0.0-rc.1", "1.0.0.1", "1.100.0", "0.1.100")) assertFailsWith<IllegalArgumentException>(bad) { VelaVersion.versionCode(bad) }
    }
}
