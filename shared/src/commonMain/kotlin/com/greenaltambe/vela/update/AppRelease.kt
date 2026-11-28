package com.greenaltambe.vela.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** The repository Vela's releases are published in (a fork changes this one line). */
const val UPDATE_REPO = "greenaltambe/Vela"

/** The release file that lists the SHA-256 of every other file (made by `.github/workflows/release.yml`). */
const val CHECKSUMS_FILE = "SHA256SUMS"

/** A version as `version.properties` and the release tags write it: `1.2.3` or `1.2.3-beta.4`, with or without a leading `v`. */
data class AppVersion(val major: Int, val minor: Int, val patch: Int, val stage: String? = null, val ordinal: Int = 0) : Comparable<AppVersion> {
    val isPrerelease: Boolean get() = stage != null

    /** alpha < beta < rc < the final release of the same x.y.z (the order of the Android version code). */
    override fun compareTo(other: AppVersion): Int =
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch }, { STAGES.indexOf(it.stage).let { i -> if (i < 0) STAGES.size else i } }, { it.ordinal })

    companion object {
        private val STAGES = listOf("alpha", "beta", "rc")
        private val PATTERN = Regex("""^v?(\d{1,4})\.(\d{1,4})\.(\d{1,4})(?:-(alpha|beta|rc)\.(\d{1,4}))?$""")

        /** Null for anything else: a tag that is not a version is not offered. */
        fun parse(text: String): AppVersion? {
            val m = PATTERN.matchEntire(text.trim()) ?: return null
            val (major, minor, patch, stage, ordinal) = m.destructured
            return AppVersion(major.toInt(), minor.toInt(), patch.toInt(), stage.ifEmpty { null }, ordinal.toIntOrNull() ?: 0)
        }
    }
}

/** A published release: its version without the `v`, its page, and its files (name to download address). */
@Serializable
data class AppRelease(val version: String, val pageUrl: String, val files: Map<String, String> = emptyMap())

/**
 * The newest release in GitHub's answer to `/repos/{repo}/releases` that is newer than [current]; drafts never count, pre-releases only with
 * [includeBeta]. Only addresses inside [repo] on github.com are kept. Throws [IllegalArgumentException] when [body] is not that list.
 */
fun newerRelease(body: String, current: AppVersion, includeBeta: Boolean, repo: String = UPDATE_REPO): AppRelease? {
    val list = Json.parseToJsonElement(body) as? JsonArray ?: throw IllegalArgumentException("not a list of releases")
    fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull
    val site = "https://github.com/$repo/"
    return list.filterIsInstance<JsonObject>().mapNotNull { r ->
        if (r.text("draft") == "true") return@mapNotNull null
        val tag = r.text("tag_name") ?: return@mapNotNull null
        val version = AppVersion.parse(tag) ?: return@mapNotNull null
        if (version <= current || (!includeBeta && (version.isPrerelease || r.text("prerelease") == "true"))) return@mapNotNull null
        val files = (r["assets"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull { a ->
            val name = a.text("name") ?: return@mapNotNull null
            val url = a.text("browser_download_url")?.takeIf { it.startsWith("${site}releases/download/", ignoreCase = true) } ?: return@mapNotNull null
            name to url
        }.toMap()
        val page = r.text("html_url")?.takeIf { it.startsWith(site, ignoreCase = true) } ?: "${site}releases"
        version to AppRelease(tag.trim().removePrefix("v"), page, files)
    }.maxByOrNull { it.first }?.second
}

/** The SHA-256 that a `sha256sum` listing gives for [name], in lower case; null when it lists none. */
fun checksumFor(sums: String, name: String): String? = sums.lineSequence().firstNotNullOfOrNull { line ->
    val hash = line.trim().substringBefore(' ')
    val file = line.trim().substringAfter(' ', "").trim().removePrefix("*")
    hash.lowercase().takeIf { file == name && it.length == 64 && it.all { c -> c in "0123456789abcdef" } }
}
