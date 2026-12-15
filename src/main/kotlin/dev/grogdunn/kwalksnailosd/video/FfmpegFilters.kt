package dev.grogdunn.kwalksnailosd.video

import java.nio.file.Path
import java.util.concurrent.TimeUnit

object FfmpegFilters {
    private val cache = mutableMapOf<String, Set<String>>()

    fun names(ffmpeg: Path): Set<String> {
        val key = ffmpeg.toString()
        synchronized(cache) {
            cache[key]?.let { return it }
        }
        val names = readNames(ffmpeg)
        synchronized(cache) { cache[key] = names }
        return names
    }

    fun clear() {
        synchronized(cache) { cache.clear() }
    }

    private fun readNames(ffmpeg: Path): Set<String> = try {
        val process = ProcessBuilder(ffmpeg.toString(), "-nostdin", "-hide_banner", "-filters")
            .forBundledFfmpeg(ffmpeg)
            .redirectErrorStream(true)
            .start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        val finished = process.waitFor(8, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            emptySet()
        } else if (process.exitValue() == 0) {
            filterNamesFromListing(text)
        } else {
            emptySet()
        }
    } catch (_: Exception) {
        emptySet()
    }
}

fun filterNamesFromListing(text: String): Set<String> =
    text.lineSequence().mapNotNull { line ->
        val parts = line.trim().split(Regex("\\s+"))
        val name = parts.getOrNull(1) ?: return@mapNotNull null
        val direction = parts.getOrNull(2) ?: return@mapNotNull null
        if (direction.contains("->") && name.all { it.isLetterOrDigit() || it == '_' }) name else null
    }.toSet()
