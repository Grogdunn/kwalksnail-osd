package dev.grogdunn.kwalksnailosd.video

import io.github.oshai.kotlinlogging.KLogger
import kotlinx.coroutines.CancellationException
import java.nio.file.Path
import java.util.Locale
import kotlin.time.Duration.Companion.nanoseconds

/** Runs [block] and logs at INFO how long it took, on success and on cancel or failure. */
internal fun <T> KLogger.logRenderTime(
    output: Path,
    label: String = "Burn",
    name: String? = null,
    path: (T) -> String,
    frames: (T) -> Int,
    block: () -> T,
): T {
    val started = System.nanoTime()
    val name = name ?: output.fileName?.toString() ?: output.toString()
    try {
        val result = block()
        this.info { finishedLine(label, name, frames(result), System.nanoTime() - started, path(result)) }
        return result
    } catch (cancelled: CancellationException) {
        this.info { stoppedLine(label, "cancelled", name, System.nanoTime() - started) }
        throw cancelled
    } catch (failure: Exception) {
        this.info { stoppedLine(label, "failed", name, System.nanoTime() - started) }
        throw failure
    }
}

internal fun finishedLine(label: String, name: String, frames: Int, elapsedNanos: Long, path: String): String {
    val seconds = elapsedNanos.coerceAtLeast(0L).nanoseconds.inWholeMilliseconds / 1000.0
    val fps = if (seconds > 0.0) Math.round(frames / seconds) else 0L
    return "$label finished: $name — $frames frames in ${secondsText(seconds)} s ($fps fps), path: $path"
}

internal fun stoppedLine(label: String, outcome: String, name: String, elapsedNanos: Long): String {
    val seconds = elapsedNanos.coerceAtLeast(0L).nanoseconds.inWholeMilliseconds / 1000.0
    return "$label $outcome: $name after ${secondsText(seconds)} s"
}

private fun secondsText(seconds: Double): String = String.format(Locale.US, "%.1f", seconds)
