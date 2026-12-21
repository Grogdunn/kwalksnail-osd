package dev.grogdunn.kwalksnailosd.video

import java.nio.file.Path
import kotlin.io.path.nameWithoutExtension

enum class VideoCodec(val label: String) {
    H264("H.264"),
    H265("H.265"),
    AV1("AV1"),
}

data class OsdOffset(val x: Int, val y: Int)

data class VideoSize(val width: Int, val height: Int)

data class BurnSettings(
    val codec: VideoCodec,
    val bitrateMbps: Int,
    val encoder: BurnEncoderPreference,
    val offsetX: Int,
    val offsetY: Int,
    val adjustPlaybackSpeed: Boolean,
    val outputResolution: OutputResolution = OutputResolution.Original,
    val bitrateAuto: Boolean = false,
)

fun BurnSettings.withOffset(offset: OsdOffset?): BurnSettings =
    if (offset == null) this else copy(offsetX = offset.x, offsetY = offset.y)

data class BurnProgress(val fraction: Float, val message: String)

data class BurnResult(
    val output: Path,
    val encoderName: String,
    val hardware: Boolean,
    val framesWritten: Int,
    val usedSoftwareFallback: Boolean,
    val fallbackDetail: String? = null,
    /** Composite path and encoder, e.g. "cuda overlay + hevc_nvenc". Null when not applicable. */
    val renderPath: String? = null,
)

fun outputNameFor(input: Path): String = "${input.nameWithoutExtension}_with_osd.mp4"
