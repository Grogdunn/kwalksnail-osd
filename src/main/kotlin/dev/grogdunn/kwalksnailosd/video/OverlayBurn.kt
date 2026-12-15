package dev.grogdunn.kwalksnailosd.video

import dev.grogdunn.kwalksnailosd.clip.formatEta
import dev.grogdunn.kwalksnailosd.clip.remainingSeconds
import dev.grogdunn.kwalksnailosd.generated.resources.Res
import dev.grogdunn.kwalksnailosd.generated.resources.burn_decoder_failed
import dev.grogdunn.kwalksnailosd.generated.resources.burn_encoder_stopped
import dev.grogdunn.kwalksnailosd.generated.resources.burn_ffmpeg_no_frames
import dev.grogdunn.kwalksnailosd.generated.resources.burn_ffmpeg_short_frame
import dev.grogdunn.kwalksnailosd.generated.resources.burn_ffmpeg_start
import dev.grogdunn.kwalksnailosd.generated.resources.burn_ffmpeg_timeout
import dev.grogdunn.kwalksnailosd.generated.resources.burn_frame_buffer
import dev.grogdunn.kwalksnailosd.generated.resources.burn_no_ffmpeg_detail
import dev.grogdunn.kwalksnailosd.generated.resources.burn_no_osd_frames
import dev.grogdunn.kwalksnailosd.generated.resources.burn_progress
import dev.grogdunn.kwalksnailosd.generated.resources.burn_saved_progress
import dev.grogdunn.kwalksnailosd.osd.Osd
import dev.grogdunn.kwalksnailosd.osd.OsdRenderer
import dev.grogdunn.kwalksnailosd.osd.font.Font
import dev.grogdunn.kwalksnailosd.srt.SrtFile
import dev.grogdunn.kwalksnailosd.srt.SrtOptions
import dev.grogdunn.kwalksnailosd.uiText
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * The CUDA filter chain exited before it encoded a frame. The same encoder is retried
 * with the CPU overlay.
 */
class OverlayStartupException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

enum class OverlayDevice {
    Cpu,
    Cuda,
}

/**
 * `overlay_cuda` blends alpha only for a yuv420p main picture and a yuva420p overlay.
 * Hardware decode yields nv12, which that filter refuses, so the GPU graph converts with
 * `scale_cuda` first. Without `scale_cuda` the burn stays on the CPU overlay and still uses NVENC.
 */
fun selectOverlayDevice(encoder: EncoderRecipe, filters: Set<String>): Pair<OverlayDevice, String?> {
    if (encoder.kind != HardwareKind.Nvenc) return OverlayDevice.Cpu to null
    if ("overlay_cuda" !in filters || "hwupload_cuda" !in filters) {
        return OverlayDevice.Cpu to "overlay_cuda is not in this ffmpeg build"
    }
    if ("scale_cuda" !in filters) {
        return OverlayDevice.Cpu to "overlay_cuda needs scale_cuda to blend an alpha OSD"
    }
    return OverlayDevice.Cuda to null
}

fun overlayFilterGraph(
    device: OverlayDevice,
    frameRate: Double,
    outputWidth: Int,
    outputHeight: Int,
    scale: Boolean,
    afterOverlay: String?,
): String {
    val rate = String.format(Locale.US, "%.8f", frameRate)
    return when (device) {
        OverlayDevice.Cpu -> cpuOverlayGraph(rate, outputWidth, outputHeight, scale, afterOverlay)
        OverlayDevice.Cuda -> cudaOverlayGraph(outputWidth, outputHeight, scale)
    }
}

fun overlayCommand(
    ffmpeg: Path,
    input: Path,
    concat: Path,
    graph: Path,
    output: Path,
    videoInfo: VideoInfo,
    encoder: EncoderRecipe,
    frameCount: Int,
    device: OverlayDevice,
    scale: Boolean,
    copyAudio: Boolean,
    bitrateMbps: Int,
): List<String> {
    val args = mutableListOf(
        ffmpeg.toString(),
        "-y",
        "-nostdin",
        "-hide_banner",
        "-loglevel", "error",
        "-nostats",
        "-stats_period", "0.1",
        "-progress", "pipe:1",
    )
    args += encoder.globalArgs
    if (device == OverlayDevice.Cuda) {
        args += listOf("-hwaccel", "cuda", "-hwaccel_output_format", "cuda")
    }
    args += listOf("-i", input.toString())
    args += listOf("-f", "concat", "-safe", "0", "-i", concat.toString())
    if (device == OverlayDevice.Cuda && scale) {
        val seconds = frameCount / videoInfo.frameRate + 2.0
        val rate = String.format(Locale.US, "%.8f", videoInfo.frameRate)
        val duration = String.format(Locale.US, "%.3f", seconds)
        args += listOf(
            "-f", "lavfi",
            "-i", "color=c=black:s=${videoInfo.width}x${videoInfo.height}:r=$rate:d=$duration",
        )
    }
    args += listOf("-filter_complex_script", graph.toString(), "-map", "[outv]")
    if (copyAudio) args += listOf("-map", "0:a:0", "-c:a", "copy")
    // -pix_fmt after CUDA frames makes ffmpeg insert a software scale the CUDA graph cannot feed.
    // scale_cuda=format=nv12 already sets the encoder input. Profile and container tags stay.
    val outputEncoder = if (device == OverlayDevice.Cuda) {
        encoder.copy(videoFilter = null, pixelFormat = null)
    } else {
        encoder.copy(videoFilter = null)
    }
    args += encoderOutputArgs(outputEncoder, bitrateMbps, includeFileArgs = true)
    args += listOf("-frames:v", frameCount.toString(), output.toString())
    return args
}

class OverlayBurn(
    private val ffmpeg: Path,
    private val osdRenderer: OsdRenderer = OsdRenderer(),
) {
    private val logger = KotlinLogging.logger {}

    fun run(
        input: Path,
        output: Path,
        videoInfo: VideoInfo,
        osd: Osd,
        font: Font,
        settings: BurnSettings,
        encoder: EncoderRecipe,
        speedFactor: Double,
        usedSoftwareFallback: Boolean,
        onProgress: (BurnProgress) -> Unit,
        isCancelled: () -> Boolean,
        srt: SrtFile?,
        srtOptions: SrtOptions,
        onPreviewFrame: PreviewFrameCallback?,
        copyAudio: Boolean,
        scale: Boolean,
        bitrateMbps: Int,
    ): BurnResult {
        throwIfCancelled(isCancelled)
        val frameCount = expectedVideoFrames(videoInfo)
        val spans = osdLayerSpans(frameCount, videoInfo.frameRate, osd.frames, speedFactor, srt?.cues)
        if (spans.isEmpty()) throw VideoBurnException(uiText(Res.string.burn_no_osd_frames))
        logger.info { "OSD layer spans: ${spans.size} for $frameCount video frames" }
        val (device, unavailable) = selectOverlayDevice(encoder, FfmpegFilters.names(ffmpeg))
        val temp = Files.createTempDirectory("kwalksnail-osd-burn")
        try {
            val renderStarted = System.nanoTime()
            val layers = writeLayers(temp, spans, videoInfo, font, settings, srtOptions, isCancelled)
            val renderMillis = (System.nanoTime() - renderStarted) / 1_000_000
            logger.info { "OSD layer rendered ${spans.size} frames in $renderMillis ms" }
            val concat = temp.resolve("osd.ffconcat")
            writeOsdConcat(concat, layers, spans, videoInfo.frameRate, frameCount)
            val session = Session(
                input, output, videoInfo, font, settings, encoder, usedSoftwareFallback,
                onProgress, isCancelled, srtOptions, onPreviewFrame, copyAudio, scale, bitrateMbps,
                frameCount, spans, concat,
            )
            return try {
                session.execute(device, unavailable)
            } catch (cancelled: CancellationException) {
                deleteQuietly(output)
                throw cancelled
            } catch (startup: OverlayStartupException) {
                deleteQuietly(output)
                session.execute(OverlayDevice.Cpu, "cuda overlay failed at startup: ${startup.message}")
            }
        } finally {
            deleteTree(temp)
        }
    }

    private fun writeLayers(
        temp: Path,
        spans: List<OsdLayerSpan>,
        videoInfo: VideoInfo,
        font: Font,
        settings: BurnSettings,
        srtOptions: SrtOptions,
        isCancelled: () -> Boolean,
    ): List<Path> {
        val paths = arrayOfNulls<Path>(spans.size)
        val workers = Runtime.getRuntime().availableProcessors().coerceIn(1, spans.size.coerceAtLeast(1))
        val pool = Executors.newFixedThreadPool(workers)
        try {
            val tasks = spans.mapIndexed { index, span ->
                Callable {
                    throwIfCancelled(isCancelled)
                    val image = renderOsdLayer(
                        renderer = osdRenderer,
                        width = videoInfo.width,
                        height = videoInfo.height,
                        osdFrame = span.osdFrame,
                        font = font,
                        offsetX = settings.offsetX,
                        offsetY = settings.offsetY,
                        nearestNeighbor = false,
                        srtData = span.srtData,
                        srtOptions = srtOptions,
                        srtAntialias = true,
                        background = null,
                    )
                    val layer = temp.resolve("osd-${index.toString().padStart(5, '0')}.qoi")
                    writeRgbaQoi(image, layer)
                    paths[index] = layer
                }
            }
            val futures = pool.invokeAll(tasks)
            for (future in futures) {
                try {
                    future.get()
                } catch (wrapped: ExecutionException) {
                    throw wrapped.cause ?: wrapped
                }
            }
        } finally {
            pool.shutdownNow()
        }
        return List(spans.size) { index -> paths[index] ?: error("missing OSD layer $index") }
    }

    private inner class Session(
        val input: Path,
        val output: Path,
        val videoInfo: VideoInfo,
        val font: Font,
        val settings: BurnSettings,
        val encoder: EncoderRecipe,
        val usedSoftwareFallback: Boolean,
        val onProgress: (BurnProgress) -> Unit,
        val isCancelled: () -> Boolean,
        val srtOptions: SrtOptions,
        val onPreviewFrame: PreviewFrameCallback?,
        val copyAudio: Boolean,
        val scale: Boolean,
        val bitrateMbps: Int,
        val frameCount: Int,
        val spans: List<OsdLayerSpan>,
        val concat: Path,
    ) {
        fun execute(device: OverlayDevice, reason: String?): BurnResult {
            val kind = if (device == OverlayDevice.Cuda) "cuda" else "cpu"
            val suffix = reason?.let { " ($it)" }.orEmpty()
            logger.info { "Burn composite path: $kind overlay + ${encoder.name}$suffix" }
            val graphText = overlayFilterGraph(
                device, videoInfo.frameRate, videoInfo.width, videoInfo.height, scale, encoder.videoFilter,
            )
            val graph = concat.parent.resolve(if (device == OverlayDevice.Cuda) "graph-cuda.txt" else "graph-cpu.txt")
            Files.writeString(graph, graphText)
            output.parent?.let { Files.createDirectories(it) }
            val command = overlayCommand(
                ffmpeg, input, concat, graph, output, videoInfo, encoder, frameCount,
                device, scale, copyAudio, bitrateMbps,
            )
            val result = runCommand(device, command)
            return result.copy(renderPath = "$kind overlay + ${result.encoderName}")
        }

        private fun runCommand(device: OverlayDevice, command: List<String>): BurnResult {
            throwIfCancelled(isCancelled)
            val process = startProcess(device, command)
            val errors = collectStderr(process)
            val grabber = onPreviewFrame?.let { callback ->
                PreviewGrabber(ffmpeg, input, videoInfo, scale, isCancelled).also { it.start() }
            }
            val sampler = onPreviewFrame?.let { PreviewSampler(it) }
            var maxFrame = 0
            var nextPreview = 0
            val started = System.nanoTime()
            val watcher = thread(isDaemon = true, name = "burn-cancel") {
                while (process.isAlive) {
                    if (isCancelled()) {
                        destroyQuietly(process)
                        return@thread
                    }
                    Thread.sleep(30)
                }
            }
            try {
                BufferedReader(process.inputStream.reader()).use { reader ->
                    val block = HashMap<String, String>()
                    while (true) {
                        val line = try {
                            reader.readLine()
                        } catch (failure: IOException) {
                            if (isCancelled()) throw CancellationException("Burn cancelled", failure)
                            break
                        } ?: break
                        val split = line.indexOf('=')
                        if (split <= 0) continue
                        block[line.substring(0, split).trim()] = line.substring(split + 1).trim()
                        if (line.substring(0, split).trim() != "progress") continue
                        val frame = block["frame"]?.toIntOrNull() ?: 0
                        if (frame > maxFrame) maxFrame = frame
                        if (frame > 0) {
                            report(frame, started)
                            nextPreview = deliverPreviews(sampler, grabber, frame, nextPreview)
                        }
                        block.clear()
                        if (isCancelled()) {
                            destroyQuietly(process)
                            throw CancellationException("Burn cancelled")
                        }
                    }
                }
                if (isCancelled()) throw CancellationException("Burn cancelled")
                if (!process.waitFor(30, TimeUnit.MINUTES)) {
                    destroyQuietly(process)
                    throw VideoBurnException(uiText(Res.string.burn_ffmpeg_timeout, tail(errors)))
                }
                if (process.exitValue() != 0) {
                    val message = failureMessage(maxFrame, errors)
                    if (device == OverlayDevice.Cuda && maxFrame == 0) throw OverlayStartupException(message)
                    throw VideoBurnException(message)
                }
                if (maxFrame == 0) {
                    throw VideoBurnException(uiText(Res.string.burn_ffmpeg_no_frames, tail(errors)))
                }
                deliverPreviews(sampler, grabber, maxFrame, nextPreview)
                onProgress(BurnProgress(1f, uiText(Res.string.burn_saved_progress, output.fileName, encoder.name)))
                return BurnResult(output, encoder.name, encoder.hardware, maxFrame, usedSoftwareFallback)
            } catch (cancelled: CancellationException) {
                destroyQuietly(process)
                throw cancelled
            } catch (startup: OverlayStartupException) {
                destroyQuietly(process)
                throw startup
            } catch (burn: VideoBurnException) {
                destroyQuietly(process)
                throw burn
            } catch (failure: Exception) {
                destroyQuietly(process)
                if (isCancelled()) throw CancellationException("Burn cancelled", failure)
                val message = failureMessage(maxFrame, errors, failure.message)
                if (device == OverlayDevice.Cuda && maxFrame == 0) throw OverlayStartupException(message, failure)
                throw VideoBurnException(message, failure)
            } finally {
                grabber?.close()
                watcher.join(500)
            }
        }

        private fun report(frame: Int, started: Long) {
            val fraction = if (frameCount > 0) frame.toFloat() / frameCount else 0f
            val shown = fraction.coerceAtMost(0.999f)
            val eta = if (shown > 0f) formatEta(remainingSeconds(shown, started)) else "--:--"
            onProgress(
                BurnProgress(
                    fraction.coerceIn(0f, 1f),
                    uiText(Res.string.burn_progress, frame, frameCount, encoder.name, eta),
                ),
            )
        }

        private fun deliverPreviews(
            sampler: PreviewSampler?,
            grabber: PreviewGrabber?,
            upToFrame: Int,
            alreadyShown: Int,
        ): Int {
            if (sampler == null || grabber == null) return alreadyShown
            var frame = alreadyShown
            while (frame < upToFrame) {
                throwIfCancelled(isCancelled)
                val base = grabber.take()
                val span = spanCovering(spans, frame)
                val layer = renderOsdLayer(
                    renderer = osdRenderer,
                    width = base.width,
                    height = base.height,
                    osdFrame = span.osdFrame,
                    font = font,
                    offsetX = settings.offsetX,
                    offsetY = settings.offsetY,
                    nearestNeighbor = false,
                    srtData = span.srtData,
                    srtOptions = srtOptions,
                    srtAntialias = true,
                    background = null,
                )
                val graphics = base.createGraphics()
                try {
                    graphics.drawImage(layer, 0, 0, null)
                } finally {
                    graphics.dispose()
                }
                sampler.offer(frame, base)
                frame += PREVIEW_EVERY_FRAMES
            }
            return frame
        }

        private fun failureMessage(frames: Int, errors: StringBuilder, extra: String? = null): String {
            val detail = tail(errors).ifBlank { extra ?: uiText(Res.string.burn_no_ffmpeg_detail) }
            return when {
                frames in 1 until frameCount -> uiText(Res.string.burn_decoder_failed, frames, frameCount, detail)
                frames == 0 -> uiText(Res.string.burn_ffmpeg_no_frames, detail)
                else -> uiText(Res.string.burn_encoder_stopped, encoder.name, detail)
            }
        }
    }

    private fun startProcess(device: OverlayDevice, command: List<String>): Process = try {
        ProcessBuilder(command).forBundledFfmpeg(ffmpeg).start()
    } catch (failure: Exception) {
        val message = uiText(
            Res.string.burn_ffmpeg_start,
            ffmpeg,
            failure.message ?: uiText(Res.string.burn_no_ffmpeg_detail),
        )
        if (device == OverlayDevice.Cuda) throw OverlayStartupException(message, failure)
        throw VideoBurnException(message, failure)
    }
}

private fun cpuOverlayGraph(
    rate: String,
    outputWidth: Int,
    outputHeight: Int,
    scale: Boolean,
    afterOverlay: String?,
): String {
    val head = buildString {
        append("[0:v]")
        if (scale) {
            append("scale=$outputWidth:$outputHeight:force_original_aspect_ratio=decrease,")
            append("pad=$outputWidth:$outputHeight:(ow-iw)/2:(oh-ih)/2:color=black,setsar=1,")
        }
        append("fps=$rate,setpts=N/($rate*TB)[base];")
    }
    val overlay = "[1:v]format=rgba,setpts=PTS-STARTPTS[osd];" +
        "[base][osd]overlay=format=rgb:eof_action=repeat:repeatlast=1:shortest=0"
    return if (afterOverlay.isNullOrBlank()) {
        head + overlay + "[outv]"
    } else {
        head + overlay + "[composed];[composed]$afterOverlay[outv]"
    }
}

private fun cudaOverlayGraph(outputWidth: Int, outputHeight: Int, scale: Boolean): String {
    val base = if (scale) {
        "[0:v]scale_cuda=w=$outputWidth:h=$outputHeight:force_original_aspect_ratio=decrease:format=yuv420p[scaled];" +
            "[2:v]format=yuv420p,hwupload_cuda[bg];" +
            "[bg][scaled]overlay_cuda=x=(main_w-overlay_w)/2:y=(main_h-overlay_h)/2:" +
            "eof_action=repeat:repeatlast=1:shortest=0[base];"
    } else {
        "[0:v]scale_cuda=format=yuv420p[base];"
    }
    return base +
        "[1:v]format=yuva420p,hwupload_cuda[osd];" +
        "[base][osd]overlay_cuda=eof_action=repeat:repeatlast=1:shortest=0[blended];" +
        "[blended]scale_cuda=format=nv12[outv]"
}

internal fun writeOsdConcat(
    script: Path,
    layers: List<Path>,
    spans: List<OsdLayerSpan>,
    frameRate: Double,
    frameCount: Int,
) {
    val text = buildString {
        appendLine("ffconcat version 1.0")
        spans.forEachIndexed { index, span ->
            append("file ").append(ffconcatQuote(layers[index])).appendLine()
            appendLine("option framerate 1000000")
            val (start, end) = osdSpanBoundsSeconds(span.firstFrame, span.endFrame, frameCount, frameRate)
            append("duration ")
            append(String.format(Locale.US, "%.9f", (end - start).coerceAtLeast(1e-6)))
            appendLine()
        }
        append("file ").append(ffconcatQuote(layers.last())).appendLine()
        appendLine("option framerate 1000000")
    }
    Files.writeString(script, text)
}

internal fun ffconcatQuote(path: Path): String {
    val text = path.toAbsolutePath().toString().replace('\\', '/').replace("'", "'\\''")
    return "'$text'"
}

internal fun spanCovering(spans: List<OsdLayerSpan>, frame: Int): OsdLayerSpan {
    var low = 0
    var high = spans.size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (spans[mid].firstFrame <= frame) low = mid + 1 else high = mid
    }
    return spans[(low - 1).coerceAtLeast(0)]
}

private class PreviewGrabber(
    private val ffmpeg: Path,
    private val input: Path,
    private val videoInfo: VideoInfo,
    private val scale: Boolean,
    private val isCancelled: () -> Boolean,
) {
    private val queue = ArrayDeque<BufferedImage>()
    private val lock = Object()
    private var process: Process? = null
    private var failed: Exception? = null
    private var done = false
    private var worker: Thread? = null

    fun start() {
        worker = thread(isDaemon = true, name = "burn-preview") {
            val proc = try {
                startPreview()
            } catch (failure: Exception) {
                synchronized(lock) {
                    failed = failure
                    done = true
                    lock.notifyAll()
                }
                return@thread
            }
            process = proc
            drainStderr(proc)
            try {
                val width = videoInfo.width
                val height = videoInfo.height
                val frameBytes = width * height * 3
                proc.inputStream.use { stream ->
                    while (!isCancelled()) {
                        val image = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
                        val raw = (image.raster.dataBuffer as DataBufferByte).data
                        if (raw.size != frameBytes) {
                            fail(VideoBurnException(uiText(Res.string.burn_frame_buffer, raw.size, frameBytes)))
                            return@thread
                        }
                        if (!readFully(stream, raw)) break
                        synchronized(lock) {
                            while (queue.size >= 2 && !isCancelled() && failed == null) lock.wait(200)
                            queue.addLast(image)
                            lock.notifyAll()
                        }
                    }
                }
            } catch (failure: Exception) {
                synchronized(lock) { if (failed == null) failed = failure }
            } finally {
                destroyQuietly(proc)
                synchronized(lock) {
                    done = true
                    lock.notifyAll()
                }
            }
        }
    }

    fun take(): BufferedImage {
        val deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(2)
        synchronized(lock) {
            while (queue.isEmpty() && !done && failed == null) {
                if (isCancelled()) throw CancellationException("Burn cancelled")
                if (System.nanoTime() >= deadline) break
                lock.wait(200)
            }
            if (queue.isNotEmpty()) return queue.removeFirst().also { lock.notifyAll() }
            failed?.let { throw VideoBurnException(it.message ?: "preview failed", it) }
            throw VideoBurnException(uiText(Res.string.burn_ffmpeg_no_frames, "preview"))
        }
    }

    fun close() {
        process?.let { destroyQuietly(it) }
        synchronized(lock) { lock.notifyAll() }
        worker?.join(1_000)
    }

    private fun fail(failure: Exception) {
        synchronized(lock) {
            failed = failure
            done = true
            lock.notifyAll()
        }
    }

    private fun startPreview(): Process {
        val filter = buildString {
            append("select=not(mod(n\\,")
            append(PREVIEW_EVERY_FRAMES)
            append("))")
            if (scale) {
                append(",scale=")
                append(videoInfo.width)
                append(':')
                append(videoInfo.height)
                append(":force_original_aspect_ratio=decrease,pad=")
                append(videoInfo.width)
                append(':')
                append(videoInfo.height)
                append(":(ow-iw)/2:(oh-ih)/2:color=black,setsar=1")
            }
        }
        val command = listOf(
            ffmpeg.toString(),
            "-nostdin", "-hide_banner", "-loglevel", "error",
            "-i", input.toString(),
            "-an",
            "-vf", filter,
            "-fps_mode", "vfr",
            "-f", "rawvideo", "-pix_fmt", "bgr24", "-",
        )
        return ProcessBuilder(command).forBundledFfmpeg(ffmpeg).start()
    }
}

private fun drainStderr(process: Process) {
    thread(isDaemon = true, name = "preview-stderr") {
        try {
            process.errorStream.transferTo(java.io.OutputStream.nullOutputStream())
        } catch (_: Exception) {
        }
    }
}

private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
    var offset = 0
    while (offset < buffer.size) {
        val read = input.read(buffer, offset, buffer.size - offset)
        if (read < 0) {
            if (offset == 0) return false
            throw VideoBurnException(uiText(Res.string.burn_ffmpeg_short_frame, offset, buffer.size))
        }
        offset += read
    }
    return true
}

private fun throwIfCancelled(isCancelled: () -> Boolean) {
    if (isCancelled()) throw CancellationException("Burn cancelled")
}

private fun collectStderr(process: Process): StringBuilder {
    val text = StringBuilder()
    thread(isDaemon = true, name = "ffmpeg-stderr") {
        try {
            process.errorStream.bufferedReader().use { reader ->
                val buffer = CharArray(1024)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    synchronized(text) {
                        text.append(buffer, 0, read)
                        if (text.length > 8_000) text.delete(0, text.length - 4_000)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
    return text
}

private fun tail(text: StringBuilder): String {
    val value = synchronized(text) { text.toString() }.trim()
    return if (value.length <= 500) value else value.takeLast(500)
}

private fun destroyQuietly(process: Process) {
    try {
        if (!process.isAlive) return
        process.destroy()
        if (!process.waitFor(2, TimeUnit.SECONDS)) process.destroyForcibly()
    } catch (_: Exception) {
        process.destroyForcibly()
    }
}

private fun deleteQuietly(path: Path) {
    try {
        Files.deleteIfExists(path)
    } catch (_: Exception) {
    }
}

private fun deleteTree(path: Path) {
    if (!Files.exists(path)) return
    try {
        Files.walk(path).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { deleteQuietly(it) }
        }
    } catch (_: Exception) {
    }
}
