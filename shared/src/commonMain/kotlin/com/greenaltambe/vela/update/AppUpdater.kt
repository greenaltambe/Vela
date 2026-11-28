package com.greenaltambe.vela.update

import com.greenaltambe.vela.core.http.ApiClient
import com.greenaltambe.vela.core.http.ApiResult
import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What this installation can do with a release's files. */
interface UpdatePlatform {
    /** The release file this copy is updated from; null when it is not updated from a file (run from source, a Flatpak): only the release page is offered. */
    fun fileName(version: String): String?
    /** Said with an offered update when installing it has a catch. */
    val caveat: String? get() = null
    /** Downloads [url] into a holding file for [name] and returns its SHA-256 as hex. [onProgress] gets the bytes so far and the total, if known. */
    suspend fun fetch(url: String, name: String, onProgress: (Long, Long?) -> Unit): String
    /** The holding file of [name] passed the check: gives it its name and returns the path. */
    fun keep(name: String): String
    /** Removes the holding file of [name]. */
    fun discard(name: String)
    /** Hands a kept file to the system. Returns what the viewer should know or do next, if anything. */
    fun open(path: String): String?
}

data class UpdateState(
    /** A release newer than this build; null when none is known. */
    val release: AppRelease? = null,
    val checking: Boolean = false,
    /** The last check that got an answer. */
    val checkedAt: Instant? = null,
    val downloading: Boolean = false,
    /** 0..1 while [downloading]; null when the size is not known. */
    val progress: Float? = null,
    /** The downloaded and checked file. */
    val file: String? = null,
    val problem: String? = null,
    val note: String? = null,
    /** The automatic check found a release the viewer has not been told about: show it once. */
    val announce: Boolean = false,
)

/**
 * Vela's own updates from its GitHub releases: looks for a newer version (at most once a day by itself, and when asked), downloads the file for this
 * installation, checks it against the release's [CHECKSUMS_FILE] and hands it to the system. It never installs anything itself. Anonymous: GitHub sees
 * the request, no account or history goes with it.
 */
class AppUpdater(
    val currentVersion: String,
    private val client: ApiClient,
    private val store: SettingsStore,
    private val settings: SettingsResolver,
    private val platform: UpdatePlatform,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.System,
    private val repo: String = UPDATE_REPO,
) {
    @Serializable
    private data class Remembered(val checkedAt: String, val release: AppRelease? = null)

    private val current = AppVersion.parse(currentVersion) ?: AppVersion(0, 0, 0)
    private val _state = MutableStateFlow(remembered())
    val state: StateFlow<UpdateState> = _state

    val caveat: String? get() = platform.caveat
    /** Whether [release] can be downloaded and opened here (otherwise: its page). */
    fun canDownload(release: AppRelease): Boolean = platform.fileName(release.version)?.let { it in release.files && CHECKSUMS_FILE in release.files } == true

    /** What the last run found, if it is still newer than this build (after an update it no longer is). */
    private fun remembered(): UpdateState {
        val saved = store.get(KEY, SettingLayer.Global)?.let { runCatching { Json.decodeFromString<Remembered>(it) }.getOrNull() } ?: return UpdateState()
        val release = saved.release?.takeIf { r -> AppVersion.parse(r.version)?.let { it > current && (includeBeta() || !it.isPrerelease) } == true }
        return UpdateState(release = release, checkedAt = runCatching { Instant.parse(saved.checkedAt) }.getOrNull())
    }

    private fun includeBeta() = settings.resolve(Settings.updatesIncludeBeta)

    /** The start-of-app check: only when the setting is on; asks GitHub only if the last answer is a day old. */
    fun checkOnStart() {
        if (!settings.resolve(Settings.updatesCheck) || _state.value.checking) return
        val last = _state.value.checkedAt
        val due = last == null || (clock.now() - last).let { it >= INTERVAL || it.isNegative() }
        if (due) startCheck(announce = true) else announce()
    }

    /** The "Check for updates" button. */
    fun checkNow() { if (!_state.value.checking) startCheck(announce = false) }

    private fun startCheck(announce: Boolean) {
        _state.update { it.copy(checking = true, problem = null) }
        scope.launch {
            try {
                val result = client.get("https://api.github.com/repos/$repo/releases?per_page=30", ttl = Duration.ZERO, headers = mapOf("Accept" to "application/vnd.github+json"))
                val problem = when {
                    result is ApiResult.Failed -> result.message
                    result is ApiResult.Ok && result.stale -> "offline"
                    else -> null
                }
                if (problem != null) { _state.update { it.copy(problem = "Could not check for updates ($problem).") }; return@launch }
                val release = newerRelease((result as ApiResult.Ok).body, current, includeBeta(), repo)
                val now = clock.now()
                store.put(KEY, SettingLayer.Global, Json.encodeToString(Remembered(now.toString(), release)))
                // A downloaded file belongs to the release it came from.
                _state.update { it.copy(release = release, checkedAt = now, file = it.file.takeIf { _ -> release?.version == it.release?.version }, note = null) }
                if (announce) announce()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(problem = "Could not check for updates (unexpected answer).") }
            } finally {
                _state.update { it.copy(checking = false) }
            }
        }
    }

    private fun announce() {
        val release = _state.value.release ?: return
        if (store.get(DISMISSED, SettingLayer.Global) != release.version) _state.update { it.copy(announce = true) }
    }

    /** "Later": this version is not announced again (it stays in About). */
    fun dismiss() {
        _state.value.release?.let { store.put(DISMISSED, SettingLayer.Global, it.version) }
        _state.update { it.copy(announce = false) }
    }

    /** Downloads the file of the known release, checks it and opens it. Nothing that fails the check is kept. */
    fun download() {
        val release = _state.value.release ?: return
        if (_state.value.downloading) return
        val name = platform.fileName(release.version)
        val url = name?.let { release.files[it] }
        val sumsUrl = release.files[CHECKSUMS_FILE]
        if (name == null || url == null || sumsUrl == null) {
            _state.update { it.copy(problem = "This release cannot be downloaded here. Use its release page.") }
            return
        }
        _state.update { it.copy(downloading = true, progress = null, file = null, problem = null, note = null) }
        scope.launch {
            var held = false
            try {
                val sums = client.get(sumsUrl, ttl = Duration.ZERO)
                val expected = (sums as? ApiResult.Ok)?.takeUnless { it.stale }?.let { checksumFor(it.body, name) }
                    ?: return@launch fail(if (sums is ApiResult.Failed) "The download failed (${sums.message})." else "$CHECKSUMS_FILE does not list $name, so it was not downloaded.")
                held = true
                val actual = platform.fetch(url, name) { done, total -> _state.update { it.copy(progress = total?.takeIf { t -> t > 0 }?.let { t -> (done.toFloat() / t).coerceIn(0f, 1f) }) } }
                if (!actual.equals(expected, ignoreCase = true)) return@launch fail("The downloaded file does not match its checksum and was removed.")
                val path = platform.keep(name)
                held = false
                _state.update { it.copy(file = path) }
                _state.update { it.copy(note = platform.open(path)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail("The download failed (${e.message ?: e::class.simpleName}).")
            } finally {
                if (held) runCatching { platform.discard(name) }
                _state.update { it.copy(downloading = false, progress = null) }
            }
        }
    }

    private fun fail(problem: String) = _state.update { it.copy(problem = problem) }

    /** Opens the downloaded file again (the installer was cancelled, or a permission had to be given first). */
    fun openDownloaded() {
        val path = _state.value.file ?: return
        _state.update { it.copy(note = platform.open(path), problem = null) }
    }

    private companion object {
        /** Under `release.`, which backups and device sync leave out. */
        const val KEY = "release.app.last"
        const val DISMISSED = "release.app.dismissed"
        val INTERVAL = 24.hours
    }
}
