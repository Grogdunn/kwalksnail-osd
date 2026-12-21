package dev.grogdunn.kwalksnailosd.video

import dev.grogdunn.kwalksnailosd.generated.resources.Res
import dev.grogdunn.kwalksnailosd.generated.resources.burn_decoder_failed
import dev.grogdunn.kwalksnailosd.osd.OsdParser
import dev.grogdunn.kwalksnailosd.srt.SrtOptions
import dev.grogdunn.kwalksnailosd.srt.SrtParser
import dev.grogdunn.kwalksnailosd.osd.OsdRenderer
import dev.grogdunn.kwalksnailosd.osd.Position
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.osd.font.Font
import dev.grogdunn.kwalksnailosd.osd.font.FontType
import dev.grogdunn.kwalksnailosd.uiText
import kotlinx.coroutines.CancellationException
import java.awt.Color
import java.awt.image.BufferedImage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoBurnTest {
    @Test
    fun locatorFindsARunnableFfmpeg() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        assertTrue(Files.isExecutable(ffmpeg), ffmpeg.toString())
    }

    @Test
    fun missingFfmpegNamesThePackagedBinaryAndThePath() {
        val locator = FfmpegLocator(bundled = { null }, onPath = { null })
        val error = assertFailsWith<FfmpegNotFoundException> { locator.locateFor(VideoCodec.H265) }
        val message = error.message.orEmpty()
        assertTrue(message.contains("JavaCV"), message)
        assertTrue(message.contains("PATH"), message)
    }

    @Test
    fun h265WithoutLibx265ExplainsThePackagedBuild() {
        org.junit.jupiter.api.Assumptions.assumeFalse(
            System.getProperty("os.name").orEmpty().lowercase().contains("win"),
            "the stub is a shell script",
        )
        val directory = createTempDirectory("fake-ffmpeg")
        val fake = directory.resolve("ffmpeg")
        Files.writeString(
            fake,
            """
            #!/bin/sh
            case " ${'$'}* " in
              *" -version "*) echo ffmpeg version test; exit 0 ;;
              *" -encoders "*) printf '%s\n' ' V..... libopenh264'; exit 0 ;;
              *) exit 1 ;;
            esac
            """.trimIndent(),
        )
        fake.toFile().setExecutable(true)
        val locator = FfmpegLocator(bundled = { fake }, onPath = { null })
        val error = assertFailsWith<FfmpegNotFoundException> { locator.locateFor(VideoCodec.H265) }
        val message = error.message.orEmpty()
        assertTrue(message.contains("libx265"), message)
        assertTrue(message.contains("libopenh264"), message)
        assertEquals(fake, locator.locateFor(VideoCodec.H264))
    }

    @Test
    fun av1WithoutSoftwareEncoderExplainsLibsvtav1AndLibaom() {
        org.junit.jupiter.api.Assumptions.assumeFalse(
            System.getProperty("os.name").orEmpty().lowercase().contains("win"),
            "the stub is a shell script",
        )
        val directory = createTempDirectory("fake-ffmpeg-av1")
        val fake = directory.resolve("ffmpeg")
        Files.writeString(
            fake,
            """
            #!/bin/sh
            case " ${'$'}* " in
              *" -version "*) echo ffmpeg version test; exit 0 ;;
              *" -encoders "*) printf '%s\n' ' V..... libopenh264' ' V..... av1_nvenc'; exit 0 ;;
              *) exit 1 ;;
            esac
            """.trimIndent(),
        )
        fake.toFile().setExecutable(true)
        val locator = FfmpegLocator(bundled = { fake }, onPath = { null })
        val error = assertFailsWith<FfmpegNotFoundException> { locator.locateFor(VideoCodec.AV1) }
        val message = error.message.orEmpty()
        assertTrue(message.contains("libsvtav1"), message)
        assertTrue(message.contains("libaom-av1"), message)
    }

    @Test
    fun av1LocatorPrefersLibsvtav1OverLibaom() {
        org.junit.jupiter.api.Assumptions.assumeFalse(
            System.getProperty("os.name").orEmpty().lowercase().contains("win"),
            "the stub is a shell script",
        )
        val directory = createTempDirectory("fake-ffmpeg-av1-prefer")
        val bundled = fakeEncoders(directory.resolve("bundled"), "libaom-av1")
        val onPath = fakeEncoders(directory.resolve("path"), "libsvtav1")
        val locator = FfmpegLocator(bundled = { bundled }, onPath = { onPath })
        assertEquals(onPath, locator.locateFor(VideoCodec.AV1))
        val aomOnly = FfmpegLocator(bundled = { bundled }, onPath = { null })
        assertEquals(bundled, aomOnly.locateFor(VideoCodec.AV1))
    }

    @Test
    fun packagedJavaCvFfmpegBurnsH264() {
        val bundled = FfmpegLocator.bundledExecutable()
        check(bundled != null) { "manca il binario ffmpeg delle librerie JavaCV (${FfmpegLocator.lastLoadError})" }
        val openH264 = FfmpegEncoders.supports(bundled, "libopenh264")
        assertTrue(openH264, FfmpegEncoders.lastFailure ?: "libopenh264 assente")
        val directory = createTempDirectory("burn-openh264")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(bundled, input, width = 160, height = 90, fps = 10, seconds = 1, withAudio = false)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val output = directory.resolve("clip_with_osd.mp4")
        val result = VideoBurner(bundled).burn(
            input,
            output,
            videoInfo,
            OsdParser().parse(writeOsd(directory.resolve("clip.osd"))),
            magentaFont(),
            BurnSettings(VideoCodec.H264, bitrateMbps = 4, encoder = BurnEncoderPreference.Software, offsetX = 0, offsetY = 0, adjustPlaybackSpeed = false),
        )
        assertEquals("libopenh264", result.encoderName)
        assertTrue(output.exists())
        VideoParser().use { parser ->
            val burned = parser.getVideoInfo(output)
            assertTrue(burned.codec.lowercase().contains("264"), burned.codec)
        }
    }

    @Test
    fun previewFollowsTheBurnEveryHundredFrames() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-preview")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(ffmpeg, input, width = 160, height = 90, fps = 25, seconds = 10, withAudio = false)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val previews = mutableListOf<BufferedImage>()
        val previewFrames = mutableListOf<Int>()
        val settings = BurnSettings(VideoCodec.H264, 2, BurnEncoderPreference.Software, 0, 0, adjustPlaybackSpeed = false)

        val result = VideoBurner(ffmpeg).burn(
            input, directory.resolve("out.mp4"), videoInfo,
            OsdParser().parse(writeOsd(directory.resolve("clip.osd"))), magentaFont(), settings,
            onPreviewFrame = { frameIndex, image ->
                previewFrames += frameIndex
                previews += image
            },
        )

        assertEquals((result.framesWritten + 99) / 100, previews.size, "frames ${result.framesWritten}")
        assertTrue(previews.size >= 3)
        assertEquals(previews.indices.map { it * 100 }, previewFrames, "each preview carries the frame it shows")
        val first = previews.first().getRGB(0, 0, 160, 90, null, 0, 160)
        val last = previews.last().getRGB(0, 0, 160, 90, null, 0, 160)
        assertFalse(first.contentEquals(last), "the preview must advance with the burn")
    }

    @Test
    fun outputResolutionScalesTheVideoAndAutoBitrateFollowsTheSource() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-resolution")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(ffmpeg, input, width = 1280, height = 720, fps = 10, seconds = 1, withAudio = false)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val output = directory.resolve("clip_1080.mp4")
        val settings = BurnSettings(
            codec = VideoCodec.H264,
            bitrateMbps = 1,
            encoder = BurnEncoderPreference.Software,
            offsetX = 0,
            offsetY = 0,
            adjustPlaybackSpeed = false,
            outputResolution = OutputResolution.P1080,
            bitrateAuto = true,
        )

        VideoBurner(ffmpeg).burn(input, output, videoInfo, OsdParser().parse(writeOsd(directory.resolve("clip.osd"))), magentaFont(), settings)

        VideoParser().use { parser ->
            val burned = parser.getVideoInfo(output)
            assertEquals(1920 to 1080, burned.width to burned.height)
        }
    }

    @Test
    fun burnKeepsDurationAudioAndDrawsTheOsdAtTheOffset() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-h264")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(ffmpeg, input, width = 320, height = 180, fps = 10, seconds = 2, withAudio = true)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        assertTrue(videoInfo.frameNumber > 18, "frame nel video di test: ${videoInfo.frameNumber}")
        val osd = OsdParser().parse(writeOsd(directory.resolve("clip.osd")))
        val font = magentaFont()
        val output = directory.resolve("clip_with_osd.mp4")
        val settings = BurnSettings(
            codec = VideoCodec.H264,
            bitrateMbps = 8,
            encoder = BurnEncoderPreference.Software,
            offsetX = 20,
            offsetY = 8,
            adjustPlaybackSpeed = true,
        )

        val result = VideoBurner(ffmpeg).burn(input, output, videoInfo, osd, font, settings)

        assertTrue(output.exists())
        assertTrue(result.framesWritten > 0)
        VideoParser().use { parser ->
            val burned = parser.getVideoInfo(output)
            assertTrue(burned.hasAudio, "l'audio del video di origine deve restare nel file esportato")
            assertTrue(
                abs(burned.duration.toMillis() - videoInfo.duration.toMillis()) < 250,
                "durata attesa ${videoInfo.duration.toMillis()} ms, ottenuta ${burned.duration.toMillis()} ms",
            )
        }

        val early = extractFrame(ffmpeg, output, frameIndex = 2, png = directory.resolve("early.png"))
        val late = extractFrame(ffmpeg, output, frameIndex = 18, png = directory.resolve("late.png"))
        val reports = Files.createDirectories(Path.of("build", "reports"))
        ImageIO.write(early, "png", reports.resolve("burn-frame-early.png").toFile())
        ImageIO.write(late, "png", reports.resolve("burn-frame-late.png").toFile())

        val tile = OsdRenderer().characterSizeForFrameHeight(early.height)
        assertEquals(CharacterSize.LARGE, tile)
        val earlyGlyph = tileOrigin(gridX = 1, gridY = 1, tile = tile, offsetX = 20, offsetY = 8)
        val lateGlyph = tileOrigin(gridX = 6, gridY = 1, tile = tile, offsetX = 20, offsetY = 8)
        assertMagentaTile(early, earlyGlyph, tile)
        assertNotMagenta(early, lateGlyph, tile)
        assertMagentaTile(late, lateGlyph, tile)
        assertNotMagenta(late, earlyGlyph, tile)
    }

    @Test
    fun h265BurnProducesAnHevcFileOfTheSameDuration() {
        val hevc = try {
            FfmpegLocator().locateFor(VideoCodec.H265)
        } catch (missing: FfmpegNotFoundException) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, missing.message)
            throw missing
        }
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-h265")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(ffmpeg, input, width = 320, height = 180, fps = 10, seconds = 1, withAudio = false)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val osd = OsdParser().parse(writeOsd(directory.resolve("clip.osd")))
        val output = directory.resolve("clip_with_osd.mp4")

        val result = VideoBurner(hevc).burn(
            input,
            output,
            videoInfo,
            osd,
            magentaFont(),
            BurnSettings(VideoCodec.H265, bitrateMbps = 4, encoder = BurnEncoderPreference.Software, offsetX = 0, offsetY = 0, adjustPlaybackSpeed = false),
        )
        assertEquals("libx265", result.encoderName)

        assertTrue(output.exists())
        VideoParser().use { parser ->
            val burned = parser.getVideoInfo(output)
            assertFalse(burned.hasAudio)
            val codec = burned.codec.lowercase()
            assertTrue(codec.contains("265") || codec.contains("hevc"), codec)
            assertTrue(
                abs(burned.duration.toMillis() - videoInfo.duration.toMillis()) < 250,
                "durata attesa ${videoInfo.duration.toMillis()} ms, ottenuta ${burned.duration.toMillis()} ms",
            )
        }
    }

    @Test
    fun av1BurnProducesAnAv1FileOfTheSameDuration() {
        val av1 = try {
            FfmpegLocator().locateFor(VideoCodec.AV1)
        } catch (missing: FfmpegNotFoundException) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, missing.message)
            throw missing
        }
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-av1")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(ffmpeg, input, width = 320, height = 180, fps = 10, seconds = 1, withAudio = false)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val osd = OsdParser().parse(writeOsd(directory.resolve("clip.osd")))
        val output = directory.resolve("clip_with_osd.mp4")

        val result = VideoBurner(av1).burn(
            input,
            output,
            videoInfo,
            osd,
            magentaFont(),
            BurnSettings(VideoCodec.AV1, bitrateMbps = 4, encoder = BurnEncoderPreference.Software, offsetX = 0, offsetY = 0, adjustPlaybackSpeed = false),
        )
        assertTrue(result.encoderName == "libsvtav1" || result.encoderName == "libaom-av1", result.encoderName)

        assertTrue(output.exists())
        VideoParser().use { parser ->
            val burned = parser.getVideoInfo(output)
            assertFalse(burned.hasAudio)
            val codec = burned.codec.lowercase()
            assertTrue(codec.contains("av1"), codec)
            assertTrue(
                abs(burned.duration.toMillis() - videoInfo.duration.toMillis()) < 250,
                "durata attesa ${videoInfo.duration.toMillis()} ms, ottenuta ${burned.duration.toMillis()} ms",
            )
        }
    }

    @Test
    fun cancelDeletesThePartialOutput() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-cancel")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(ffmpeg, input, width = 320, height = 180, fps = 10, seconds = 2, withAudio = false)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val output = directory.resolve("clip_with_osd.mp4")
        var framesReported = 0

        assertFailsWith<CancellationException> {
            VideoBurner(ffmpeg).burn(
                input,
                output,
                videoInfo,
                OsdParser().parse(writeOsd(directory.resolve("clip.osd"))),
                magentaFont(),
                BurnSettings(VideoCodec.H264, 4, BurnEncoderPreference.Software, 0, 0, adjustPlaybackSpeed = false),
                onProgress = { framesReported += 1 },
                isCancelled = { framesReported > 0 },
            )
        }
        assertFalse(output.exists())
    }

    @Test
    fun decoderDyingMidFileFailsTheBurnAndDeletesTheOutput() {
        org.junit.jupiter.api.Assumptions.assumeFalse(
            System.getProperty("os.name").orEmpty().lowercase().contains("win"),
            "the stub is a shell script",
        )
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-decoder-dies")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(ffmpeg, input, width = 320, height = 180, fps = 10, seconds = 2, withAudio = false)
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val output = directory.resolve("clip_with_osd.mp4")
        // A source that dies mid-burn: ffmpeg reports 5 frames and then exits with an error.
        val wrapper = directory.resolve("ffmpeg")
        Files.writeString(
            wrapper,
            """
            #!/bin/sh
            export LD_LIBRARY_PATH='${ffmpeg.toAbsolutePath().parent}'
            case " ${'$'}* " in
              *filter_complex*)
                printf 'frame=5\nprogress=continue\n'
                echo 'Error while decoding stream' >&2
                exit 1
                ;;
            esac
            exec '${ffmpeg.toAbsolutePath()}' "${'$'}@"
            """.trimIndent(),
        )
        wrapper.toFile().setExecutable(true)

        val error = assertFailsWith<VideoBurnException> {
            VideoBurner(wrapper).burn(
                input,
                output,
                videoInfo,
                OsdParser().parse(writeOsd(directory.resolve("clip.osd"))),
                magentaFont(),
                BurnSettings(VideoCodec.H264, 4, BurnEncoderPreference.Software, 0, 0, adjustPlaybackSpeed = false),
            )
        }
        val expectedFrames = videoInfo.frameNumber.takeIf { it > 0 } ?: 20
        val prefix = uiText(Res.string.burn_decoder_failed, 5, expectedFrames, "").trim()
        assertTrue(error.message.orEmpty().startsWith(prefix), error.message)
        assertFalse(output.exists())
    }

    @Test
    fun burnDrawsTheSrtTextInTheConfiguredBand() {
        val ffmpeg = FfmpegLocator().locateFor(VideoCodec.H264)
        val directory = createTempDirectory("burn-srt")
        val input = directory.resolve("clip.mp4")
        renderTestSrc(
            ffmpeg,
            input,
            width = 320,
            height = 180,
            fps = 10,
            seconds = 1,
            withAudio = false,
            lavfi = "color=c=black:size=320x180:rate=10",
        )
        val srtPath = directory.resolve("clip.srt")
        Files.writeString(
            srtPath,
            """
            1
            00:00:00,000 --> 00:00:01,000
            Signal:4 CH:8 FlightTime:65 SBat:16.7V GBat:12.5V Delay:25ms Bitrate:25.0Mbps Distance:1m

            """.trimIndent(),
        )
        val videoInfo = VideoParser().use { it.getVideoInfo(input) }
        val output = directory.resolve("clip_with_osd.mp4")
        VideoBurner(ffmpeg).burn(
            input,
            output,
            videoInfo,
            OsdParser().parse(writeOsd(directory.resolve("clip.osd"))),
            magentaFont(),
            BurnSettings(VideoCodec.H264, bitrateMbps = 8, encoder = BurnEncoderPreference.Software, offsetX = 0, offsetY = 0, adjustPlaybackSpeed = false),
            srt = SrtParser().parse(srtPath),
            srtOptions = SrtOptions(
                xPercent = 4f,
                yPercent = 20f,
                scale = 200f,
                showTime = true,
                showSkyBattery = false,
                showGroundBattery = false,
                showSignal = false,
                showLatency = false,
                showBitrate = false,
                showDistance = false,
            ),
        )
        val frame = extractFrame(ffmpeg, output, frameIndex = 3, directory.resolve("srt-frame.png"))
        val reports = Path.of("build", "reports")
        Files.createDirectories(reports)
        ImageIO.write(frame, "png", reports.resolve("srt-burn-frame.png").toFile())

        var inBand = 0
        var below = 0
        for (y in 0 until frame.height) {
            for (x in 0 until frame.width) {
                if (!isLight(frame.getRGB(x, y))) continue
                if (y in 28..95 && x in 8..220) inBand += 1 else if (y > 120) below += 1
            }
        }
        assertTrue(inBand > 20, "pixel chiari nella fascia del testo: $inBand")
        assertEquals(0, below, "il testo non deve finire nella metà bassa")
    }
}

private fun renderTestSrc(
    ffmpeg: Path,
    output: Path,
    width: Int,
    height: Int,
    fps: Int,
    seconds: Int,
    withAudio: Boolean,
    lavfi: String = "testsrc=size=${width}x${height}:rate=$fps",
) {
    val command = mutableListOf(
        ffmpeg.toString(),
        "-y",
        "-nostdin",
        "-hide_banner",
        "-loglevel",
        "error",
        "-f",
        "lavfi",
        "-i",
        lavfi,
    )
    if (withAudio) {
        command += listOf("-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100")
    }
    command += listOf("-t", seconds.toString())
    if (withAudio) command += "-shortest"
    val encoder = FfmpegEncoders.firstSoftware(ffmpeg, VideoCodec.H264)
        ?: error("nessun encoder H.264 in $ffmpeg")
    command += listOf("-c:v", encoder, "-pix_fmt", "yuv420p")
    if (withAudio) command += listOf("-c:a", "aac")
    command += output.toString()
    runFfmpeg(command)
}

private fun extractFrame(ffmpeg: Path, video: Path, frameIndex: Int, png: Path): BufferedImage {
    runFfmpeg(
        listOf(
            ffmpeg.toString(),
            "-y",
            "-nostdin",
            "-hide_banner",
            "-loglevel",
            "error",
            "-i",
            video.toString(),
            "-vf",
            "select=eq(n\\,$frameIndex)",
            "-fps_mode",
            "vfr",
            "-vframes",
            "1",
            png.toString(),
        )
    )
    return ImageIO.read(png.toFile())
}

private fun runFfmpeg(command: List<String>) {
    val process = ProcessBuilder(command).forBundledFfmpeg(Path.of(command.first())).redirectErrorStream(true).start()
    val log = process.inputStream.readBytes().decodeToString()
    val code = process.waitFor()
    if (code != 0) error("ffmpeg exit $code\n$log")
}

private fun writeOsd(path: Path): Path {
    val gridWidth = 53
    val gridHeight = 20
    val frames = listOf(
        0L to listOf(Position(1, 1)),
        500L to listOf(Position(6, 1)),
    )
    val bytes = ByteArray(40 + frames.size * (4 + gridWidth * gridHeight * 2))
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    buffer.put("BTFL".toByteArray(Charsets.US_ASCII))
    buffer.position(40)
    for ((timestamp, glyphs) in frames) {
        buffer.putInt(timestamp.toInt())
        val cells = IntArray(gridWidth * gridHeight)
        for (glyph in glyphs) cells[glyph.y * gridWidth + glyph.x] = 7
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
    return Font(
        filePath = Path.of("burn-font.png"),
        characterCount = characters.size,
        characterSize = size,
        fontType = FontType.STANDARD,
        characters = characters,
    )
}

private fun tileOrigin(gridX: Int, gridY: Int, tile: CharacterSize, offsetX: Int, offsetY: Int): Position =
    Position(gridX * tile.width + offsetX, gridY * tile.height + offsetY)

private fun assertMagentaTile(image: BufferedImage, origin: Position, tile: CharacterSize) {
    val centerX = origin.x + tile.width / 2
    val centerY = origin.y + tile.height / 2
    val center = image.getRGB(centerX, centerY)
    assertTrue(isMagenta(center), "pixel OSD ($centerX,$centerY) = ${hex(center)}")
    val outside = image.getRGB(origin.x - 4, centerY)
    assertFalse(isMagenta(outside), "pixel fuori dal tile (${origin.x - 4},$centerY) = ${hex(outside)}")
}

private fun assertNotMagenta(image: BufferedImage, origin: Position, tile: CharacterSize) {
    val centerX = origin.x + tile.width / 2
    val centerY = origin.y + tile.height / 2
    val center = image.getRGB(centerX, centerY)
    assertFalse(isMagenta(center), "il glifo non dovrebbe essere qui ($centerX,$centerY) = ${hex(center)}")
}

private fun isLight(rgb: Int): Boolean {
    val red = (rgb shr 16) and 0xFF
    val green = (rgb shr 8) and 0xFF
    val blue = rgb and 0xFF
    return red > 160 && green > 160 && blue > 160
}

private fun isMagenta(rgb: Int): Boolean {
    val red = (rgb shr 16) and 0xFF
    val green = (rgb shr 8) and 0xFF
    val blue = rgb and 0xFF
    return red > 170 && blue > 170 && green < 120
}

private fun hex(rgb: Int): String = "0x${(rgb and 0xFFFFFF).toString(16).padStart(6, '0')}"

private fun fakeEncoders(path: Path, vararg encoders: String): Path {
    Files.createDirectories(path.parent)
    val listing = encoders.joinToString("\n") { " V..... $it" }
    Files.writeString(
        path,
        "#!/bin/sh\n" +
            "case \" \$* \" in\n" +
            "  *\" -version \"*) echo ffmpeg version test; exit 0 ;;\n" +
            "  *\" -encoders \"*) cat <<'EOF'\n" +
            listing + "\n" +
            "EOF\n" +
            "    exit 0 ;;\n" +
            "  *) exit 1 ;;\n" +
            "esac\n",
    )
    path.toFile().setExecutable(true)
    return path
}
