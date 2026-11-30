package dev.grogdunn.kwalksnailosd.video

import kotlin.math.ceil
import kotlin.math.roundToInt

enum class OutputResolution(val height: Int?, val label: String) {
    Original(null, ""),
    P720(720, "720p"),
    P1080(1080, "1080p"),
    P1440(1440, "1440p"),
    P2160(2160, "4K"),
    ;

    fun targetSize(width: Int, height: Int): VideoSize? {
        val target = this.height ?: return null
        if (width <= 0 || height <= 0 || target == height) return null
        val scaledWidth = (width.toDouble() * target / height).roundToInt()
        return VideoSize(even(scaledWidth), target)
    }

    private fun even(value: Int): Int = if (value % 2 == 0) value else value + 1
}

const val DEFAULT_BITRATE_MBPS = 40

fun autoBitrateMbps(sourceBitsPerSecond: Long?, source: VideoSize, output: VideoSize): Int {
    if (sourceBitsPerSecond == null || sourceBitsPerSecond <= 0) return DEFAULT_BITRATE_MBPS
    val pixelRatio = (output.width.toDouble() * output.height) / (source.width.toDouble() * source.height)
    return ceil(sourceBitsPerSecond / 1_000_000.0 * pixelRatio).toInt().coerceIn(1, 80)
}
