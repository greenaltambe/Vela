import java.io.File
import java.util.Properties

/**
 * The one version of the app: `VERSION_NAME` in `version.properties` at the repository root, three plain numbers such as `0.7.0`. Everything below 1.0.0
 * is a beta; 1.0.0 is the first official release. A release with new things raises the middle number, one with only fixes the last, so no two releases
 * share a number. The Android versionName and the desktop packages carry the string as it is, the Android versionCode is derived from it
 * ([versionCode]). A release build of a tag `v0.7.0` must carry exactly this version (CI checks it).
 */
object VelaVersion {
    class Parsed(val major: Int, val minor: Int, val patch: Int)

    private val pattern = Regex("""^(\d{1,3})\.(\d{1,2})\.(\d{1,2})$""")

    fun parse(name: String): Parsed {
        val m = pattern.matchEntire(name.trim()) ?: throw IllegalArgumentException("Not a version like 0.7.0 (three numbers, the last two at most 99): '$name'")
        val (major, minor, patch) = m.destructured
        return Parsed(major.toInt(), minor.toInt(), patch.toInt())
    }

    /**
     * major*1_000_000 + minor*10_000 + patch*100: a higher version has a higher code, and 0.7.0 (70000) is above every code released before the numbers
     * were simplified (the highest was 0.6.1-beta.9, 60129). Android refuses an update whose code is lower.
     */
    fun versionCode(name: String): Int {
        val v = parse(name)
        return v.major * 1_000_000 + v.minor * 10_000 + v.patch * 100
    }

    /** The version the desktop packages carry. */
    fun packageVersion(name: String): String = parse(name).let { "${it.major}.${it.minor}.${it.patch}" }

    /** Reads `VERSION_NAME` from [file]. */
    fun read(file: File): String {
        val p = Properties().also { f -> file.inputStream().use { f.load(it) } }
        return p.getProperty("VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() } ?: throw IllegalStateException("VERSION_NAME missing in $file")
    }
}
