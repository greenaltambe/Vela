package com.greenaltambe.vela.extractor.ytdlp

import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Answers `<program> --version` from what the same file said last time, so that starting the app does not start Python first (0.2 s a run, and it ran
 * twice for each yt-dlp found; measured 2026-12-26). A program that was updated is another file (its size or date changed) and is asked again. Everything
 * else goes to [inner]. [recheck] asks the programs again once the app is up, for an update that left the file itself as it was.
 */
class RememberedVersions(
    private val inner: ProcessRunner,
    private val load: () -> String?,
    private val save: (String) -> Unit,
) : ProcessRunner {
    private val known = LinkedHashMap<String, Pair<String, String>>()
    private val asked = LinkedHashSet<String>()

    init {
        load().orEmpty().lines().map { it.split('\t') }.filter { it.size == 3 }.forEach { (path, stamp, version) -> known[path] = stamp to version }
    }

    private fun stampOf(path: String): String? = File(path).takeIf { it.isAbsolute && it.isFile }?.canonicalFile?.let { "${it.path}|${it.length()}|${it.lastModified()}" }

    override suspend fun run(command: List<String>, timeout: Duration, maxStdoutBytes: Int): ProcessOutput {
        val path = command.firstOrNull()?.takeIf { command.size == 2 && command[1] == "--version" }
        val stamp = path?.let(::stampOf) ?: return inner.run(command, timeout, maxStdoutBytes)
        synchronized(known) { asked += path; known[path]?.takeIf { it.first == stamp }?.let { return ProcessOutput(0, it.second, "") } }
        return ask(path, stamp, timeout, maxStdoutBytes)
    }

    private suspend fun ask(path: String, stamp: String, timeout: Duration, limit: Int): ProcessOutput {
        val out = inner.run(listOf(path, "--version"), timeout, limit)
        val version = out.stdout.trim().takeIf { out.exitCode == 0 && it.isNotEmpty() && it.none { c -> c == '\n' || c == '\t' } }
        val text = synchronized(known) {
            val before = known[path]
            if (version == null) known.remove(path) else known[path] = stamp to version
            if (known[path] == before) return out
            known.entries.joinToString("\n") { (p, v) -> "$p\t${v.first}\t${v.second}" }
        }
        save(text)
        return out
    }

    /** Asks every program used so far again; a different answer is used from the next start on. */
    suspend fun recheck() {
        for (path in synchronized(known) { asked.toList() }) {
            val stamp = stampOf(path) ?: continue
            try { ask(path, stamp, 15.seconds, 4096) } catch (e: java.io.IOException) { synchronized(known) { known.remove(path) } }
        }
    }
}
