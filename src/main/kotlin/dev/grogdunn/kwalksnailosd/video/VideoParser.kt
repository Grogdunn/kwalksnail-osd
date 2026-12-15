package dev.grogdunn.kwalksnailosd.video

import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.Frame
import org.bytedeco.javacv.FrameGrabber
import org.bytedeco.javacv.Java2DFrameConverter
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

private const val MAX_VIDEO_FRAME_GRABS = 32

class VideoParser : AutoCloseable {

    private val converter = Java2DFrameConverter()
    private var grabber: FrameGrabber? = null
    private var currentPath: Path? = null
    private var currentBitrate: Long? = null

    @Synchronized
    fun open(mp4: Path): VideoInfo {
        if (currentPath == mp4 && grabber != null) {
            val g = grabber!!
            return videoInfo(g)
        }

        closeGrabber()

        val newGrabber = FrameGrabber.createDefault(mp4.toFile())
        newGrabber.start()
        grabber = newGrabber
        currentPath = mp4
        currentBitrate = sourceBitrate(newGrabber, mp4)

        return videoInfo(newGrabber)
    }

    private fun videoInfo(grabber: FrameGrabber): VideoInfo = VideoInfo(
        height = grabber.imageHeight,
        width = grabber.imageWidth,
        codec = grabber.videoCodecName ?: "unknown",
        duration = Duration.ofMillis(grabber.lengthInTime / 1000),
        frameRate = grabber.frameRate,
        frameNumber = grabber.lengthInFrames,
        hasAudio = grabber.audioChannels > 0,
        bitrateBitsPerSecond = currentBitrate,
    )

    private fun sourceBitrate(grabber: FrameGrabber, mp4: Path): Long? {
        grabber.videoBitrate.toLong().takeIf { it > 0 }?.let { return it }
        val seconds = grabber.lengthInTime / 1_000_000.0
        val bytes = try {
            Files.size(mp4)
        } catch (_: Exception) {
            return null
        }
        return if (seconds > 0) (bytes * 8 / seconds).toLong() else null
    }

    @Synchronized
    fun getVideoInfo(mp4: Path): VideoInfo {
        return open(mp4)
    }

    @Synchronized
    fun getVideoFrame(frameNumber: Int): BufferedImage? {
        val g = grabber ?: return null
        val safeFrame = frameNumber.coerceIn(0, (g.lengthInFrames - 1).coerceAtLeast(0))
        g.frameNumber = safeFrame
        // grab() is the next packet. On a file with audio that packet is often audio,
        // and the converter turns it into a null image, so the preview stays blank.
        repeat(MAX_VIDEO_FRAME_GRABS) {
            val frame = grabVideo(g) ?: return null
            if (frame.hasImage()) {
                converter.convert(frame)?.let { return it }
            }
        }
        return null
    }

    private fun grabVideo(grabber: FrameGrabber): Frame? =
        if (grabber is FFmpegFrameGrabber) grabber.grabImage() else grabber.grab()

    @Synchronized
    fun getVideoFrame(mp4: Path, frameNumber: Int): BufferedImage? {
        if (currentPath != mp4 || grabber == null) {
            open(mp4)
        }
        return getVideoFrame(frameNumber)
    }

    @Synchronized
    private fun closeGrabber() {
        val g = grabber
        grabber = null
        currentPath = null
        if (g != null) {
            try {
                g.stop()
            } catch (_: Exception) {}
            try {
                g.release()
            } catch (_: Exception) {}
            try {
                g.close()
            } catch (_: Exception) {}
        }
    }

    @Synchronized
    override fun close() {
        closeGrabber()
        try {
            converter.close()
        } catch (_: Exception) {}
    }
}

private fun Frame.hasImage(): Boolean {
    val buffers = image ?: return false
    return buffers.isNotEmpty() && buffers[0] != null
}

