package dev.grogdunn.kwalksnailosd.video

import java.awt.image.BufferedImage
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Timeout

class VideoParserTest {
    @Test
    @Timeout(value = 20, unit = TimeUnit.SECONDS)
    fun previewOfAClipWithAudioIsAVideoFrame() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val input = createTempDirectory("parser-audio").resolve("clip.mp4")
        renderClipWithAudio(ffmpeg, input)

        VideoParser().use { parser ->
            val info = parser.getVideoInfo(input)
            assertTrue(info.hasAudio, "the fixture must contain an audio track")
            assertTrue(info.frameNumber >= 4, "frames: ${info.frameNumber}")
            val indexes = listOf(0, 2, info.frameNumber - 1, info.frameNumber + 20)
            for (index in indexes) {
                val image = parser.getVideoFrame(index)
                assertNotNull(image, "frame $index")
                assertEquals(info.width, image.width, "frame $index width")
                assertEquals(info.height, image.height, "frame $index height")
                assertTrue(hasMoreThanOneColor(image), "frame $index is blank")
            }
        }
    }
}

private fun renderClipWithAudio(ffmpeg: Path, output: Path) {
    val encoder = FfmpegEncoders.firstSoftware(ffmpeg, VideoCodec.H264)
        ?: error("no H.264 encoder in $ffmpeg")
    // Audio is the first stream, which is the order that makes grab() return an audio packet.
    val command = listOf(
        ffmpeg.toString(),
        "-y",
        "-nostdin",
        "-hide_banner",
        "-loglevel",
        "error",
        "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100",
        "-f", "lavfi", "-i", "testsrc=size=64x48:rate=10",
        "-t", "0.5",
        "-shortest",
        "-map", "0:a:0",
        "-map", "1:v:0",
        "-c:v", encoder,
        "-pix_fmt", "yuv420p",
        "-c:a", "aac",
        output.toString(),
    )
    val process = ProcessBuilder(command).forBundledFfmpeg(ffmpeg).redirectErrorStream(true).start()
    val log = process.inputStream.readBytes().decodeToString()
    val code = process.waitFor()
    if (code != 0) error("ffmpeg exit $code\n$log")
}

private fun hasMoreThanOneColor(image: BufferedImage): Boolean {
    val first = image.getRGB(0, 0)
    var y = 0
    while (y < image.height) {
        var x = 0
        while (x < image.width) {
            if (image.getRGB(x, y) != first) return true
            x += 3
        }
        y += 3
    }
    return false
}
