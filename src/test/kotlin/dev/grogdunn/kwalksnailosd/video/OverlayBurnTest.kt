package dev.grogdunn.kwalksnailosd.video

import dev.grogdunn.kwalksnailosd.osd.Frame
import dev.grogdunn.kwalksnailosd.osd.Glyph
import dev.grogdunn.kwalksnailosd.osd.OsdParser
import dev.grogdunn.kwalksnailosd.osd.OsdRenderer
import dev.grogdunn.kwalksnailosd.osd.Position
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.osd.font.Font
import dev.grogdunn.kwalksnailosd.osd.font.FontType
import dev.grogdunn.kwalksnailosd.osd.osdFrameAt
import dev.grogdunn.kwalksnailosd.srt.SrtCue
import dev.grogdunn.kwalksnailosd.srt.SrtData
import dev.grogdunn.kwalksnailosd.srt.SrtFile
import dev.grogdunn.kwalksnailosd.srt.SrtOptions
import dev.grogdunn.kwalksnailosd.srt.SrtOverlay
import dev.grogdunn.kwalksnailosd.srt.SrtParser
import dev.grogdunn.kwalksnailosd.srt.srtCueAt
import java.awt.Color
import java.awt.image.BufferedImage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.io.path.createTempDirectory
import kotlin.math.abs
import kotlin.math.log10
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OverlayBurnTest {
    @Test
    fun spansFollowThePerFrameOsdAndSrtChoice() {
        val osdFrames = listOf(
            Frame(0, listOf(Glyph(7, Position(1, 1)))),
            Frame(500, listOf(Glyph(7, Position(4, 1)))),
            Frame(1500, listOf(Glyph(7, Position(1, 1)))),
        )
        val cues = listOf(
            SrtCue(0, 400, srtData(signal = 1)),
            SrtCue(800, 1200, srtData(signal = 9)),
        )
        for (speed in listOf(1.0, 0.5, 2.0)) {
            for (frameCount in listOf(1, 20, 50)) {
                val actual = osdLayerSpans(frameCount, frameRate = 10.0, osdFrames, speed, cues)
                assertEquals(bruteSpans(frameCount, 10.0, osdFrames, speed, cues), actual, "speed=$speed frames=$frameCount")
            }
        }
    }

    @Test
    fun spanTimestampLeadsTheVideoFrameByHalfAFrame() {
        val (start, end) = osdSpanBoundsSeconds(firstFrame = 0, endFrame = 5, frameCount = 10, frameRate = 10.0)
        assertEquals(0.0, start)
        assertEquals(0.45, end)
        val next = osdSpanBoundsSeconds(firstFrame = 5, endFrame = 10, frameCount = 10, frameRate = 10.0)
        assertEquals(0.45, next.first)
        assertEquals(1.0, next.second)
    }

    @Test
    fun transparentLayerCompositesToTheSamePixelsAsDrawingOnTheFrame() {
        val width = 320
        val height = 180
        val font = magentaFont()
        val osdFrame = Frame(0, listOf(Glyph(7, Position(1, 1))))
        val srt = srtData(signal = 4)
        val options = SrtOptions(xPercent = 4f, yPercent = 20f, scale = 200f, showSignal = true, showLatency = false, showBitrate = false, showDistance = false)
        val background = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
        val paint = background.createGraphics()
        paint.color = Color(20, 40, 180)
        paint.fillRect(0, 0, width, height)
        paint.dispose()

        val direct = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
        direct.createGraphics().apply {
            drawImage(background, 0, 0, null)
            dispose()
        }
        OsdRenderer().renderInPlace(direct, osdFrame, font, offsetX = 20, offsetY = 8)
        SrtOverlay.draw(direct, srt, options)

        val layer = renderOsdLayer(
            OsdRenderer(), width, height, osdFrame, font, 20, 8,
            nearestNeighbor = false, srtData = srt, srtOptions = options, srtAntialias = true, background = null,
        )
        val via = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
        via.createGraphics().apply {
            drawImage(background, 0, 0, null)
            drawImage(layer, 0, 0, null)
            dispose()
        }
        assertTrue(maxChannelDelta(direct, via) <= 2, "layer composite drifted from drawing on the frame")
    }

    @Test
    fun qoiRoundTripKeepsStraightAlpha() {
        val image = BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(1, 0, Color(255, 0, 255, 255).rgb)
        image.setRGB(2, 1, Color(10, 20, 30, 128).rgb)
        val file = createTempDirectory("rgba-qoi").resolve("layer.qoi")
        writeRgbaQoi(image, file)
        val read = decodeQoi(Files.readAllBytes(file))
        assertEquals(image.getRGB(1, 0), read.getRGB(1, 0))
        assertEquals(image.getRGB(2, 1), read.getRGB(2, 1))
        assertEquals(0, read.getRGB(0, 0))
    }

    @Test
    fun cudaPathIsSelectedOnlyWhenTheAlphaFiltersExist() {
        val nvenc = EncoderRecipe("h264_nvenc", hardware = true, kind = HardwareKind.Nvenc, pixelFormat = "nv12", rateControl = RateControl.NvencVbr)
        val software = softwareRecipe("libx264")
        assertEquals(OverlayDevice.Cpu, selectOverlayDevice(software, setOf("overlay_cuda", "hwupload_cuda", "scale_cuda")).first)
        val missing = selectOverlayDevice(nvenc, setOf("overlay", "scale"))
        assertEquals(OverlayDevice.Cpu, missing.first)
        assertTrue(missing.second.orEmpty().contains("overlay_cuda"))
        val noScale = selectOverlayDevice(nvenc, setOf("overlay_cuda", "hwupload_cuda"))
        assertEquals(OverlayDevice.Cpu, noScale.first)
        assertEquals(
            OverlayDevice.Cuda,
            selectOverlayDevice(nvenc, setOf("overlay_cuda", "hwupload_cuda", "scale_cuda")).first,
        )
    }

    @Test
    fun overlayCommandKeepsAudioCopyAndProgressOnStdout() {
        val ffmpeg = Path.of("ffmpeg")
        val info = VideoInfo(180, 320, "h264", Duration.ofSeconds(1), 10.0, 10, hasAudio = true)
        val recipe = softwareRecipe("libx264")
        val cpu = overlayCommand(
            ffmpeg, Path.of("in.mp4"), Path.of("osd.ffconcat"), Path.of("graph.txt"), Path.of("out.mp4"),
            info, recipe, frameCount = 10, device = OverlayDevice.Cpu, scale = false, copyAudio = true, bitrateMbps = 8,
        )
        assertTrue(cpu.contains("pipe:1"))
        assertTrue(cpu.contains("-progress"))
        assertEquals(listOf("-map", "0:a:0", "-c:a", "copy").joinToString(" "), cpu.windowed(4).first { it[0] == "-map" && it.getOrNull(1) == "0:a:0" }.joinToString(" "))
        assertFalse(cpu.contains("-hwaccel"))
        assertTrue(cpu.contains("-pix_fmt"))
        val graph = overlayFilterGraph(OverlayDevice.Cpu, 10.0, 320, 180, scale = true, afterOverlay = "format=nv12,hwupload=extra_hw_frames=64")
        assertTrue(graph.contains("overlay=format=rgb"), graph)
        assertTrue(graph.contains("pad=320:180"), graph)
        assertTrue(graph.contains("hwupload=extra_hw_frames=64"), graph)

        val nvenc = EncoderRecipe(
            name = "h264_nvenc",
            hardware = true,
            kind = HardwareKind.Nvenc,
            pixelFormat = "nv12",
            rateControl = RateControl.NvencVbr,
            extraArgs = listOf("-profile:v", "high"),
            fileArgs = listOf("-tag:v", "hvc1"),
        )
        for (name in listOf("h264_nvenc", "hevc_nvenc")) {
            val cuda = overlayCommand(
                ffmpeg, Path.of("in.mp4"), Path.of("osd.ffconcat"), Path.of("graph.txt"), Path.of("out.mp4"),
                info, nvenc.copy(name = name),
                frameCount = 10, device = OverlayDevice.Cuda, scale = false, copyAudio = false, bitrateMbps = 8,
            )
            assertTrue(cuda.contains("-hwaccel"), name)
            assertTrue(cuda.contains("cuda"), name)
            assertFalse(cuda.contains("-pix_fmt"), cuda.joinToString(" "))
            assertFalse(cuda.contains("-vf"), name)
            assertTrue(cuda.contains("-profile:v"), name)
            assertTrue(cuda.contains("-tag:v"), name)
            assertFalse(cuda.contains("0:a:0"), name)
        }
        val av1Nvenc = hardwareCandidates(
            HardwareKind.Nvenc,
            VideoCodec.AV1,
            compiled = setOf("av1_nvenc"),
            renderNodes = emptyList(),
        ).single()
        assertEquals(
            OverlayDevice.Cuda,
            selectOverlayDevice(av1Nvenc, setOf("overlay_cuda", "hwupload_cuda", "scale_cuda")).first,
        )
        val av1Cuda = overlayCommand(
            ffmpeg, Path.of("in.mp4"), Path.of("osd.ffconcat"), Path.of("graph.txt"), Path.of("out.mp4"),
            info, av1Nvenc,
            frameCount = 10, device = OverlayDevice.Cuda, scale = false, copyAudio = false, bitrateMbps = 8,
        )
        val av1CudaText = av1Cuda.joinToString(" ")
        assertTrue(av1Cuda.contains("-hwaccel"), av1CudaText)
        assertTrue(av1Cuda.contains("av1_nvenc"), av1CudaText)
        assertFalse(av1Cuda.contains("-pix_fmt"), av1CudaText)
        assertFalse(av1Cuda.contains("-vf"), av1CudaText)
        assertFalse(av1Cuda.contains("-profile:v"), av1CudaText)
        assertFalse(av1Cuda.contains("hvc1"), av1CudaText)
        assertFalse(av1Cuda.contains("-tag:v"), av1CudaText)
        assertTrue(av1Cuda.contains("-preset"), av1CudaText)
        assertTrue(av1Cuda.contains("p4"), av1CudaText)
        val cudaGraph = overlayFilterGraph(OverlayDevice.Cuda, 60.0, 1920, 1080, scale = false, afterOverlay = null)
        assertTrue(cudaGraph.contains("hwupload_cuda"), cudaGraph)
        assertTrue(cudaGraph.contains("overlay_cuda"), cudaGraph)
        assertTrue(cudaGraph.contains("yuva420p"), cudaGraph)
        assertTrue(cudaGraph.contains("scale_cuda=format=yuv420p"), cudaGraph)
    }

    @Test
    fun filterListingReadsTheNameColumn() {
        val names = filterNamesFromListing(
            """
             .. overlay           VV->V      Overlay a video source on top of the input.
             ... overlay_cuda      VV->V      Overlay one video on top of another using CUDA
            """.trimIndent(),
        )
        assertEquals(setOf("overlay", "overlay_cuda"), names)
    }

    @Test
    fun burnedFramesStayCloseToDrawingTheOsdOnTheSource() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("overlay-parity")
        val input = directory.resolve("clip.mp4")
        renderSource(ffmpeg, input)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val osd = OsdParser().parse(writeOsd(directory.resolve("clip.osd")))
        val font = magentaFont()
        val srt = srtFile(directory)
        val options = SrtOptions(
            xPercent = 4f, yPercent = 20f, scale = 180f,
            showTime = true, showSignal = false, showLatency = false, showBitrate = false, showDistance = false,
        )
        val settings = BurnSettings(VideoCodec.H264, 12, BurnEncoderPreference.Software, 12, 4, adjustPlaybackSpeed = true)
        val output = directory.resolve("out.mp4")
        VideoBurner(ffmpeg).burn(input, output, videoInfo, osd, font, settings, srt = srt, srtOptions = options)

        val speed = dev.grogdunn.kwalksnailosd.osd.osdPlaybackSpeedFactor(videoInfo.duration, osd.duration, true)
        val source = decodeFrames(ffmpeg, input, videoInfo.width, videoInfo.height)
        val burned = decodeFrames(ffmpeg, output, videoInfo.width, videoInfo.height)
        assertEquals(source.size, burned.size)
        val samples = listOf(0, 2, source.size / 2, source.lastIndex)
        for (index in samples) {
            val reference = BufferedImage(videoInfo.width, videoInfo.height, BufferedImage.TYPE_3BYTE_BGR)
            reference.createGraphics().apply {
                drawImage(source[index], 0, 0, null)
                dispose()
            }
            val time = videoTimeMillis(index, videoInfo.frameRate)
            val osdFrame = osdFrameAt(osd.frames, time, speed)
            if (osdFrame != null) OsdRenderer().renderInPlace(reference, osdFrame, font, 12, 4)
            srtCueAt(srt.cues, time)?.data?.let { SrtOverlay.draw(reference, it, options) }
            val score = psnr(reference, burned[index])
            assertTrue(score >= 28.0, "frame $index PSNR $score")
        }
    }
}

private fun decodeQoi(bytes: ByteArray): BufferedImage {
    val width = ((bytes[4].toInt() and 0xFF) shl 24) or ((bytes[5].toInt() and 0xFF) shl 16) or
        ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
    val height = ((bytes[8].toInt() and 0xFF) shl 24) or ((bytes[9].toInt() and 0xFF) shl 16) or
        ((bytes[10].toInt() and 0xFF) shl 8) or (bytes[11].toInt() and 0xFF)
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val pixels = (image.raster.dataBuffer as java.awt.image.DataBufferInt).data
    var at = 14
    var pixel = 0
    var previous = 0xFF000000.toInt()
    while (pixel < pixels.size) {
        val op = bytes[at++].toInt() and 0xFF
        if (op == 0xFF) {
            val red = bytes[at++].toInt() and 0xFF
            val green = bytes[at++].toInt() and 0xFF
            val blue = bytes[at++].toInt() and 0xFF
            val alpha = bytes[at++].toInt() and 0xFF
            previous = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
            pixels[pixel++] = previous
        } else if (op and 0b11000000 == 0b11000000) {
            val run = (op and 0b00111111) + 1
            repeat(run) { pixels[pixel++] = previous }
        } else {
            error("unexpected qoi opcode $op")
        }
    }
    return image
}

private fun bruteSpans(
    frameCount: Int,
    frameRate: Double,
    osdFrames: List<Frame>,
    speedFactor: Double,
    cues: List<SrtCue>,
): List<OsdLayerSpan> {
    val spans = mutableListOf<OsdLayerSpan>()
    var start = 0
    var osd = osdFrameAt(osdFrames, videoTimeMillis(0, frameRate), speedFactor)!!
    var srt = srtCueAt(cues, videoTimeMillis(0, frameRate))?.data
    for (frame in 1 until frameCount) {
        val time = videoTimeMillis(frame, frameRate)
        val nextOsd = osdFrameAt(osdFrames, time, speedFactor)!!
        val nextSrt = srtCueAt(cues, time)?.data
        if (nextOsd != osd || nextSrt != srt) {
            spans += OsdLayerSpan(start, frame, osd, srt)
            start = frame
            osd = nextOsd
            srt = nextSrt
        }
    }
    spans += OsdLayerSpan(start, frameCount, osd, srt)
    return spans
}

private fun srtData(signal: Int) = SrtData(
    signal = signal,
    channel = 8,
    flightTimeSeconds = 65,
    skyBatteryVolts = 16.7,
    groundBatteryVolts = null,
    latencyMillis = 25,
    bitrateMbps = null,
    distanceMeters = null,
)

private fun srtFile(directory: Path): SrtFile {
    val path = directory.resolve("clip.srt")
    Files.writeString(
        path,
        """
        1
        00:00:00,000 --> 00:00:00,700
        Signal:4 Latency:25ms

        2
        00:00:01,200 --> 00:00:02,000
        Signal:9 Latency:40ms

        """.trimIndent(),
    )
    return SrtParser().parse(path)
}

private fun renderSource(ffmpeg: Path, output: Path) {
    val encoder = FfmpegEncoders.firstSoftware(ffmpeg, VideoCodec.H264) ?: error("no H.264 encoder")
    val command = listOf(
        ffmpeg.toString(), "-y", "-nostdin", "-hide_banner", "-loglevel", "error",
        "-f", "lavfi", "-i", "testsrc=size=320x180:rate=10",
        "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100",
        "-t", "2", "-shortest",
        "-c:v", encoder, "-pix_fmt", "yuv420p",
        "-c:a", "aac",
        output.toString(),
    )
    val process = ProcessBuilder(command).forBundledFfmpeg(ffmpeg).redirectErrorStream(true).start()
    val log = process.inputStream.readBytes().decodeToString()
    val code = process.waitFor()
    if (code != 0) error("ffmpeg exit $code\n$log")
}

private fun decodeFrames(ffmpeg: Path, video: Path, width: Int, height: Int): List<BufferedImage> {
    val command = listOf(
        ffmpeg.toString(), "-nostdin", "-hide_banner", "-loglevel", "error",
        "-i", video.toString(), "-an", "-f", "rawvideo", "-pix_fmt", "bgr24", "-",
    )
    val process = ProcessBuilder(command).forBundledFfmpeg(ffmpeg).start()
    val errors = StringBuilder()
    val stderr = kotlin.concurrent.thread {
        process.errorStream.bufferedReader().use { errors.append(it.readText()) }
    }
    val frameBytes = width * height * 3
    val frames = mutableListOf<BufferedImage>()
    process.inputStream.use { input ->
        while (true) {
            val image = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
            val raw = (image.raster.dataBuffer as java.awt.image.DataBufferByte).data
            var offset = 0
            while (offset < raw.size) {
                val read = input.read(raw, offset, raw.size - offset)
                if (read < 0) {
                    if (offset == 0) {
                        process.waitFor()
                        stderr.join(1000)
                        return frames
                    }
                    error("short frame $offset ${errors}")
                }
                offset += read
            }
            check(raw.size == frameBytes)
            frames += image
        }
    }
}

private fun psnr(left: BufferedImage, right: BufferedImage): Double {
    var mse = 0.0
    val pixels = left.width * left.height
    for (y in 0 until left.height) {
        for (x in 0 until left.width) {
            val a = left.getRGB(x, y)
            val b = right.getRGB(x, y)
            for (shift in intArrayOf(16, 8, 0)) {
                val delta = ((a shr shift) and 0xFF) - ((b shr shift) and 0xFF)
                mse += delta * delta
            }
        }
    }
    mse /= pixels * 3.0
    if (mse == 0.0) return 100.0
    return 10.0 * log10(255.0 * 255.0 / mse)
}

private fun maxChannelDelta(left: BufferedImage, right: BufferedImage): Int {
    var max = 0
    for (y in 0 until left.height) {
        for (x in 0 until left.width) {
            val a = left.getRGB(x, y)
            val b = right.getRGB(x, y)
            for (shift in intArrayOf(16, 8, 0)) {
                max = maxOf(max, abs(((a shr shift) and 0xFF) - ((b shr shift) and 0xFF)))
            }
        }
    }
    return max
}

private fun writeOsd(path: Path): Path {
    val gridWidth = 53
    val gridHeight = 20
    val frames = listOf(0L to Position(1, 1), 500L to Position(6, 1))
    val bytes = ByteArray(40 + frames.size * (4 + gridWidth * gridHeight * 2))
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    buffer.put("BTFL".toByteArray(Charsets.US_ASCII))
    buffer.position(40)
    for ((timestamp, glyph) in frames) {
        buffer.putInt(timestamp.toInt())
        val cells = IntArray(gridWidth * gridHeight)
        cells[glyph.y * gridWidth + glyph.x] = 7
        for (cell in cells) buffer.putShort(cell.toShort())
    }
    Files.write(path, bytes)
    return path
}

private fun magentaFont(): Font {
    val size = CharacterSize.LARGE
    val tile = BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB)
    val graphics = tile.createGraphics()
    graphics.color = Color(255, 0, 255, 255)
    graphics.fillRect(0, 0, size.width, size.height)
    graphics.dispose()
    val blank = BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB)
    val characters = MutableList(8) { blank }
    characters[7] = tile
    return Font(Path.of("burn-font.png"), characters.size, size, FontType.STANDARD, characters)
}
