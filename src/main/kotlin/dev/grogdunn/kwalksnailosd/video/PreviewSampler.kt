package dev.grogdunn.kwalksnailosd.video

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.roundToInt

/** The live preview during a burn or an export shows one frame every this many frames. */
const val PREVIEW_EVERY_FRAMES = 100

/** Longest edge of a live preview frame; the preview pane is never much larger. */
const val PREVIEW_MAX_EDGE = 960

/** Receives a downscaled live preview and the index of the source frame it shows. */
typealias PreviewFrameCallback = (frameIndex: Int, image: BufferedImage) -> Unit

/**
 * Passes frame 0 and then every [everyFrames]-th frame to [callback], downscaled, so the UI
 * follows a burn without converting every frame on the UI thread.
 */
class PreviewSampler(
    private val callback: PreviewFrameCallback,
    private val everyFrames: Int = PREVIEW_EVERY_FRAMES,
    private val maxEdge: Int = PREVIEW_MAX_EDGE,
) {
    init {
        require(everyFrames > 0) { "everyFrames must be positive" }
    }

    fun wants(frameIndex: Int): Boolean = frameIndex % everyFrames == 0

    fun offer(frameIndex: Int, image: BufferedImage) {
        if (wants(frameIndex)) callback(frameIndex, downscalePreview(image, maxEdge))
    }
}

/** A copy no larger than [maxEdge] on its longest side, so the caller may keep reusing [image]. */
fun downscalePreview(image: BufferedImage, maxEdge: Int = PREVIEW_MAX_EDGE): BufferedImage {
    val longest = maxOf(image.width, image.height)
    val scale = if (longest > maxEdge) maxEdge.toDouble() / longest else 1.0
    val width = (image.width * scale).roundToInt().coerceAtLeast(1)
    val height = (image.height * scale).roundToInt().coerceAtLeast(1)
    val scaled = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    val graphics = scaled.createGraphics()
    try {
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        graphics.drawImage(image, 0, 0, width, height, null)
    } finally {
        graphics.dispose()
    }
    return scaled
}
