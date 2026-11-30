package dev.grogdunn.kwalksnailosd

import androidx.compose.ui.graphics.ImageBitmap
import dev.grogdunn.kwalksnailosd.video.FfmpegLocator
import dev.grogdunn.kwalksnailosd.video.VideoCodec
import kotlinx.coroutines.runBlocking
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import javax.swing.SwingUtilities
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.writeBytes
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BurnPreviewTest {
    @Test
    fun singleFileBurnUpdatesThePreviewWhileItRuns() {
        val directory = createTempDirectory("burn-preview-ui")
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val mp4 = directory.resolve("Avatar0001.mp4")
        run(
            ffmpeg.toString(), "-nostdin", "-loglevel", "error", "-y", "-f", "lavfi",
            "-i", "testsrc2=size=320x180:rate=25", "-t", "12", "-pix_fmt", "yuv420p", "-c:v", "libx264", mp4.toString(),
        )
        writeOsd(directory.resolve("Avatar0001.osd"))
        AppStateHolder().use { holder ->
            runBlocking {
                holder.onFilePickerClosed(mp4)
                holder.parseSelectedMp4()
                holder.parseSelectedOsd()
                holder.onFontFilePickerClosed(fontResource("font_24x9216.png"))
                holder.parseSelectedFont()
            }
            holder.setBurnBitrateAuto(false)
            assertNull(holder.state.bitmap)

            val seen = mutableListOf<ImageBitmap>()
            val output = directory.resolve("out.mp4")
            SwingUtilities.invokeAndWait { holder.startBurn(output) }
            val deadline = System.nanoTime() + 60_000_000_000L
            var burning = true
            while (burning && System.nanoTime() < deadline) {
                SwingUtilities.invokeAndWait {
                    burning = holder.state.isBurning
                    holder.state.bitmap?.let { if (seen.none { known -> known === it }) seen += it }
                }
                Thread.sleep(5)
            }

            assertTrue(output.exists(), holder.state.burnError ?: "no output")
            assertTrue(seen.isNotEmpty(), "the preview never changed during the burn")
            assertTrue(seen.all { it.width <= 960 }, "previews are downscaled")
        }
        directory.toFile().deleteRecursively()
    }

    private fun run(vararg command: String) {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val log = process.inputStream.bufferedReader().readText()
        check(process.waitFor() == 0) { log }
    }

    private fun writeOsd(path: Path) {
        val gridWidth = 53
        val gridHeight = 20
        val bytes = ByteArray(40 + 4 + gridWidth * gridHeight * 2)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("BTFL".toByteArray(Charsets.US_ASCII))
        buffer.position(40)
        buffer.putInt(0)
        repeat(gridWidth * gridHeight) { buffer.putShort(0) }
        path.writeBytes(bytes)
    }

    private fun fontResource(name: String): Path =
        Path.of(requireNotNull(javaClass.getResource("/fonts/$name")).toURI())
}
