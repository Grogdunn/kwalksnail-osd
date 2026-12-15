package dev.grogdunn.kwalksnailosd.video

import dev.grogdunn.kwalksnailosd.generated.resources.Res
import dev.grogdunn.kwalksnailosd.generated.resources.burn_bad_bitrate
import dev.grogdunn.kwalksnailosd.generated.resources.burn_bad_frame_rate
import dev.grogdunn.kwalksnailosd.generated.resources.burn_bad_resolution
import dev.grogdunn.kwalksnailosd.generated.resources.burn_hardware_unusable
import dev.grogdunn.kwalksnailosd.generated.resources.burn_no_osd_frames
import dev.grogdunn.kwalksnailosd.generated.resources.burn_odd_resolution
import dev.grogdunn.kwalksnailosd.generated.resources.burn_same_file
import dev.grogdunn.kwalksnailosd.osd.Osd
import dev.grogdunn.kwalksnailosd.osd.OsdRenderer
import dev.grogdunn.kwalksnailosd.osd.font.Font
import dev.grogdunn.kwalksnailosd.osd.osdPlaybackSpeedFactor
import dev.grogdunn.kwalksnailosd.srt.SrtFile
import dev.grogdunn.kwalksnailosd.srt.SrtOptions
import dev.grogdunn.kwalksnailosd.uiText
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import java.nio.file.Files
import java.nio.file.Path

class VideoBurnException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class VideoBurner(
    private val ffmpeg: Path,
    private val osdRenderer: OsdRenderer = OsdRenderer(),
) {
    private val logger = KotlinLogging.logger {}
    private val catalog = HardwareEncoderCatalog(ffmpeg)

    fun burn(
        input: Path,
        output: Path,
        videoInfo: VideoInfo,
        osd: Osd,
        font: Font,
        settings: BurnSettings,
        onProgress: (BurnProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false },
        srt: SrtFile? = null,
        srtOptions: SrtOptions = SrtOptions(),
        onPreviewFrame: PreviewFrameCallback? = null,
        copyAudio: Boolean? = null,
        scaleTo: VideoSize? = null,
        /** Name shown in the timing log when [output] is an intermediate file, e.g. a clip of a joined burn. */
        logName: String? = null,
    ): BurnResult = logger.logRenderTime(
        output = output,
        name = logName,
        path = { it.renderPath ?: it.encoderName },
        frames = { it.framesWritten },
    ) {
        burnTimed(
            input, output, videoInfo, osd, font, settings, onProgress, isCancelled,
            srt, srtOptions, onPreviewFrame, copyAudio, scaleTo,
        )
    }

    private fun burnTimed(
        input: Path,
        output: Path,
        videoInfo: VideoInfo,
        osd: Osd,
        font: Font,
        settings: BurnSettings,
        onProgress: (BurnProgress) -> Unit,
        isCancelled: () -> Boolean,
        srt: SrtFile?,
        srtOptions: SrtOptions,
        onPreviewFrame: PreviewFrameCallback?,
        copyAudio: Boolean?,
        scaleTo: VideoSize?,
    ): BurnResult {
        val requestedSize = scaleTo ?: settings.outputResolution.targetSize(videoInfo.width, videoInfo.height)
        return burnScaled(
            input, output, videoInfo, osd, font, effectiveBitrate(settings, videoInfo, requestedSize),
            onProgress, isCancelled, srt, srtOptions, onPreviewFrame, copyAudio, requestedSize,
        )
    }

    private fun effectiveBitrate(settings: BurnSettings, videoInfo: VideoInfo, scaleTo: VideoSize?): BurnSettings {
        if (!settings.bitrateAuto) return settings
        val source = VideoSize(videoInfo.width, videoInfo.height)
        return settings.copy(bitrateMbps = autoBitrateMbps(videoInfo.bitrateBitsPerSecond, source, scaleTo ?: source))
    }

    private fun burnScaled(
        input: Path,
        output: Path,
        videoInfo: VideoInfo,
        osd: Osd,
        font: Font,
        settings: BurnSettings,
        onProgress: (BurnProgress) -> Unit,
        isCancelled: () -> Boolean,
        srt: SrtFile?,
        srtOptions: SrtOptions,
        onPreviewFrame: PreviewFrameCallback?,
        copyAudio: Boolean?,
        scaleTo: VideoSize?,
    ): BurnResult {
        val effective = if (
            scaleTo != null && (scaleTo.width != videoInfo.width || scaleTo.height != videoInfo.height)
        ) {
            videoInfo.copy(width = scaleTo.width, height = scaleTo.height)
        } else {
            videoInfo
        }
        validate(input, output, effective, osd, settings)
        val speedFactor = osdPlaybackSpeedFactor(videoInfo.duration, osd.duration, settings.adjustPlaybackSpeed)
        val selection = catalog.resolve(settings.codec, settings.encoder)
        val initialNote = selection.fallbackNote
        var fallbackDetail = initialNote
        if (initialNote != null) {
            logger.info { initialNote }
            onProgress(BurnProgress(0f, initialNote))
        }
        logger.info {
            "Burn with ${selection.chosen.name} (hardware=${selection.chosen.hardware}), OSD factor $speedFactor, ffmpeg=$ffmpeg"
        }
        return try {
            val result = encodeWithFallback(
                primary = selection.chosen,
                fallback = selection.softwareFallback,
                encode = { recipe ->
                    encode(
                        input, output, effective, osd, font, settings, recipe, speedFactor,
                        usedSoftwareFallback = fallbackDetail != null,
                        onProgress, isCancelled, srt, srtOptions,
                        onPreviewFrame, copyAudio ?: videoInfo.hasAudio,
                        scaleTo = if (effective === videoInfo) null else scaleTo,
                    )
                },
                onFallback = { failed, next, error ->
                    deleteQuietly(output)
                    val message = uiText(Res.string.burn_hardware_unusable, failed.name, next.name)
                    fallbackDetail = message
                    logger.warn(error) { message }
                    onProgress(BurnProgress(0f, message))
                },
            )
            result.copy(usedSoftwareFallback = fallbackDetail != null, fallbackDetail = fallbackDetail)
        } catch (cancelled: CancellationException) {
            deleteQuietly(output)
            throw cancelled
        } catch (failure: Exception) {
            deleteQuietly(output)
            throw failure
        }
    }

    private fun encode(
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
        scaleTo: VideoSize? = null,
    ): BurnResult = OverlayBurn(ffmpeg, osdRenderer).run(
        input = input,
        output = output,
        videoInfo = videoInfo,
        osd = osd,
        font = font,
        settings = settings,
        encoder = encoder,
        speedFactor = speedFactor,
        usedSoftwareFallback = usedSoftwareFallback,
        onProgress = onProgress,
        isCancelled = isCancelled,
        srt = srt,
        srtOptions = srtOptions,
        onPreviewFrame = onPreviewFrame,
        copyAudio = copyAudio,
        scale = scaleTo != null,
        bitrateMbps = settings.bitrateMbps,
    )

    private fun validate(input: Path, output: Path, videoInfo: VideoInfo, osd: Osd, settings: BurnSettings) {
        if (input.toAbsolutePath().normalize() == output.toAbsolutePath().normalize()) {
            throw VideoBurnException(uiText(Res.string.burn_same_file))
        }
        if (videoInfo.width <= 0 || videoInfo.height <= 0) {
            throw VideoBurnException(uiText(Res.string.burn_bad_resolution))
        }
        if (videoInfo.width % 2 != 0 || videoInfo.height % 2 != 0) {
            throw VideoBurnException(uiText(Res.string.burn_odd_resolution, videoInfo.width, videoInfo.height))
        }
        if (videoInfo.frameRate <= 0.0) {
            throw VideoBurnException(uiText(Res.string.burn_bad_frame_rate))
        }
        if (settings.bitrateMbps <= 0) {
            throw VideoBurnException(uiText(Res.string.burn_bad_bitrate))
        }
        if (osd.frames.isEmpty()) {
            throw VideoBurnException(uiText(Res.string.burn_no_osd_frames))
        }
    }

    private fun deleteQuietly(output: Path) {
        try {
            Files.deleteIfExists(output)
        } catch (failure: Exception) {
            logger.warn(failure) { "Could not delete $output" }
        }
    }

}
