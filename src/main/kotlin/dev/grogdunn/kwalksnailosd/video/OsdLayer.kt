package dev.grogdunn.kwalksnailosd.video

import dev.grogdunn.kwalksnailosd.osd.Frame
import dev.grogdunn.kwalksnailosd.osd.OsdRenderer
import dev.grogdunn.kwalksnailosd.osd.font.Font
import dev.grogdunn.kwalksnailosd.osd.osdFrameAt
import dev.grogdunn.kwalksnailosd.srt.SrtCue
import dev.grogdunn.kwalksnailosd.srt.SrtData
import dev.grogdunn.kwalksnailosd.srt.SrtOptions
import dev.grogdunn.kwalksnailosd.srt.SrtOverlay
import dev.grogdunn.kwalksnailosd.srt.srtCueAt
import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.math.roundToInt

/**
 * One stretch of video frames whose OSD glyphs and SRT text are identical.
 * [endFrame] is exclusive. Video frame `n` uses the span with `firstFrame <= n < endFrame`.
 */
data class OsdLayerSpan(
    val firstFrame: Int,
    val endFrame: Int,
    val osdFrame: Frame,
    val srtData: SrtData?,
)

fun expectedVideoFrames(videoInfo: VideoInfo): Int {
    if (videoInfo.frameNumber > 0) return videoInfo.frameNumber
    return (videoInfo.duration.toMillis() / 1000.0 * videoInfo.frameRate).roundToInt().coerceAtLeast(1)
}

/** Same clock the frame burn uses: frame `n` is `n / frameRate` seconds. */
fun videoTimeMillis(frame: Int, frameRate: Double): Double = frame / frameRate * 1000.0

/**
 * Spans that change exactly when [osdFrameAt] or [srtCueAt] would. Cuts are the OSD
 * timestamps and the SRT cue edges, then neighbours with the same pixels are merged.
 */
fun osdLayerSpans(
    frameCount: Int,
    frameRate: Double,
    osdFrames: List<Frame>,
    speedFactor: Double,
    cues: List<SrtCue>?,
): List<OsdLayerSpan> {
    if (frameCount <= 0 || osdFrames.isEmpty() || frameRate <= 0.0) return emptyList()
    val factor = if (speedFactor <= 0.0) 1.0 else speedFactor
    val cuts = sortedSetOf(0, frameCount)
    for (osdFrame in osdFrames) {
        cuts += firstFrame(frameCount) { frame ->
            videoTimeMillis(frame, frameRate) / factor > osdFrame.timestampMillis
        }
    }
    for (cue in cues.orEmpty()) {
        cuts += firstFrame(frameCount) { frame -> videoTimeMillis(frame, frameRate) >= cue.startMillis }
        cuts += firstFrame(frameCount) { frame -> videoTimeMillis(frame, frameRate) > cue.endMillis }
    }
    val bounds = cuts.filter { it in 0..frameCount }.distinct()
    val spans = ArrayList<OsdLayerSpan>()
    for (index in 0 until bounds.lastIndex) {
        val start = bounds[index]
        val end = bounds[index + 1]
        if (start >= end || start >= frameCount) continue
        val time = videoTimeMillis(start, frameRate)
        val osdFrame = osdFrameAt(osdFrames, time, speedFactor) ?: continue
        val srtData = cues?.let { srtCueAt(it, time)?.data }
        val previous = spans.lastOrNull()
        if (previous != null && previous.osdFrame == osdFrame && previous.srtData == srtData && previous.endFrame == start) {
            spans[spans.lastIndex] = previous.copy(endFrame = end)
        } else {
            spans += OsdLayerSpan(start, end, osdFrame, srtData)
        }
    }
    return spans
}

/**
 * Overlay timestamps sit half a frame before the video frame they belong to.
 * `overlay` keeps the sample with the greatest PTS that is still <= the video PTS, and a
 * sample that starts exactly on the video PTS can miss that frame after the concat timebase
 * rounds. The half-frame lead stays inside the previous gap, so frame `n` still sees this span.
 * The last span runs to the end of the video.
 */
fun osdSpanBoundsSeconds(firstFrame: Int, endFrame: Int, frameCount: Int, frameRate: Double): Pair<Double, Double> {
    val start = if (firstFrame <= 0) 0.0 else (firstFrame - 0.5) / frameRate
    val end = if (endFrame >= frameCount) frameCount / frameRate else (endFrame - 0.5) / frameRate
    return start to end.coerceAtLeast(start)
}

fun renderOsdLayer(
    renderer: OsdRenderer,
    width: Int,
    height: Int,
    osdFrame: Frame?,
    font: Font,
    offsetX: Int,
    offsetY: Int,
    nearestNeighbor: Boolean,
    srtData: SrtData?,
    srtOptions: SrtOptions,
    srtAntialias: Boolean,
    background: Color?,
): BufferedImage {
    val image = if (background == null) {
        BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    } else {
        BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR).also { filled ->
            val graphics = filled.createGraphics()
            try {
                graphics.color = background
                graphics.fillRect(0, 0, filled.width, filled.height)
            } finally {
                graphics.dispose()
            }
        }
    }
    if (osdFrame != null) {
        renderer.renderInPlace(image, osdFrame, font, offsetX, offsetY, nearestNeighbor)
    }
    if (srtData != null) SrtOverlay.draw(image, srtData, srtOptions, antialias = srtAntialias)
    return image
}

private fun firstFrame(frameCount: Int, predicate: (Int) -> Boolean): Int {
    var low = 0
    var high = frameCount
    while (low < high) {
        val mid = (low + high) ushr 1
        if (predicate(mid)) high = mid else low = mid + 1
    }
    return low
}
