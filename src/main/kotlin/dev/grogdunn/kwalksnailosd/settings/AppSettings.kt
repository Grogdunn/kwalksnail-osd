package dev.grogdunn.kwalksnailosd.settings

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.video.BurnEncoderPreference
import dev.grogdunn.kwalksnailosd.video.HardwareKind
import dev.grogdunn.kwalksnailosd.video.OutputResolution
import dev.grogdunn.kwalksnailosd.video.VideoCodec
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.util.Properties

sealed interface FontChoice {
    data object Auto : FontChoice
    data class Library(val id: String) : FontChoice
    data class File(val path: Path) : FontChoice
}

data class LibraryFont(
    val id: String,
    val name: String,
    val fcFirmware: FcFirmware?,
    val variants: Map<CharacterSize, Path>,
    val bundled: Boolean = false,
)

data class AppSettings(
    val language: String? = null,
    val codec: VideoCodec = VideoCodec.H264,
    val encoder: BurnEncoderPreference = BurnEncoderPreference.Auto,
    val bitrateMbps: Int = 40,
    val bitrateAuto: Boolean = true,
    val outputResolution: OutputResolution = OutputResolution.Original,
    val advancedMode: Boolean = false,
    val fontChoice: FontChoice = FontChoice.Auto,
    val fontLibrary: List<LibraryFont> = emptyList(),
    val lastFolder: Path? = null,
    val adjustOsdPlaybackSpeed: Boolean = true,
    val osdOffsetX: Int = 0,
    val osdOffsetY: Int = 0,
    val adaptResolution: Boolean = true,
)

internal fun AppSettings.toProperties(): Properties = Properties().apply {
    language?.let { setProperty("language", it) }
    setProperty("codec", codec.name)
    setProperty("encoder", encoder.key())
    setProperty("bitrateMbps", bitrateMbps.toString())
    setProperty("bitrateAuto", bitrateAuto.toString())
    setProperty("outputResolution", outputResolution.name)
    setProperty("advancedMode", advancedMode.toString())
    setProperty("fontChoice", fontChoice.key())
    lastFolder?.let { setProperty("lastFolder", it.toString()) }
    setProperty("adjustOsdPlaybackSpeed", adjustOsdPlaybackSpeed.toString())
    setProperty("osdOffsetX", osdOffsetX.toString())
    setProperty("osdOffsetY", osdOffsetY.toString())
    setProperty("adaptResolution", adaptResolution.toString())
    val persistedFonts = fontLibrary.filterNot { it.bundled }
    setProperty("fontLibrary.count", persistedFonts.size.toString())
    persistedFonts.forEachIndexed { index, font ->
        val prefix = "fontLibrary.$index."
        setProperty(prefix + "id", font.id)
        setProperty(prefix + "name", font.name)
        font.fcFirmware?.let { setProperty(prefix + "fc", it.name) }
        font.variants.forEach { (size, path) -> setProperty(prefix + "variant." + size.name, path.toString()) }
    }
}

internal fun appSettingsFrom(properties: Properties): AppSettings {
    val defaults = AppSettings()
    fun string(key: String) = properties.getProperty(key)?.takeIf { it.isNotBlank() }
    fun bool(key: String, default: Boolean) = string(key)?.toBooleanStrictOrNull() ?: default
    fun int(key: String, default: Int) = string(key)?.toIntOrNull() ?: default
    return AppSettings(
        language = string("language"),
        codec = enumOrNull<VideoCodec>(string("codec")) ?: defaults.codec,
        encoder = encoderFromKey(string("encoder")) ?: defaults.encoder,
        bitrateMbps = int("bitrateMbps", defaults.bitrateMbps).coerceIn(1, 80),
        bitrateAuto = bool("bitrateAuto", defaults.bitrateAuto),
        outputResolution = enumOrNull<OutputResolution>(string("outputResolution")) ?: defaults.outputResolution,
        advancedMode = bool("advancedMode", defaults.advancedMode),
        fontChoice = fontChoiceFromKey(string("fontChoice")) ?: defaults.fontChoice,
        fontLibrary = libraryFrom(properties),
        lastFolder = string("lastFolder")?.let(::pathOrNull),
        adjustOsdPlaybackSpeed = bool("adjustOsdPlaybackSpeed", defaults.adjustOsdPlaybackSpeed),
        osdOffsetX = int("osdOffsetX", defaults.osdOffsetX),
        osdOffsetY = int("osdOffsetY", defaults.osdOffsetY),
        adaptResolution = bool("adaptResolution", defaults.adaptResolution),
    )
}

private fun libraryFrom(properties: Properties): List<LibraryFont> {
    val count = properties.getProperty("fontLibrary.count")?.toIntOrNull()?.coerceIn(0, 1000) ?: return emptyList()
    return (0 until count).mapNotNull { index ->
        val prefix = "fontLibrary.$index."
        val id = properties.getProperty(prefix + "id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val variants = CharacterSize.entries.mapNotNull { size ->
            properties.getProperty(prefix + "variant." + size.name)?.let(::pathOrNull)?.let { size to it }
        }.toMap()
        if (variants.isEmpty()) return@mapNotNull null
        LibraryFont(
            id = id,
            name = properties.getProperty(prefix + "name")?.takeIf { it.isNotBlank() } ?: id,
            fcFirmware = enumOrNull<FcFirmware>(properties.getProperty(prefix + "fc")),
            variants = variants,
        )
    }
}

private fun BurnEncoderPreference.key(): String = when (this) {
    BurnEncoderPreference.Auto -> "auto"
    BurnEncoderPreference.Software -> "software"
    is BurnEncoderPreference.Hardware -> "hardware:${kind.name}"
}

private fun encoderFromKey(key: String?): BurnEncoderPreference? = when {
    key == "auto" -> BurnEncoderPreference.Auto
    key == "software" -> BurnEncoderPreference.Software
    key != null && key.startsWith("hardware:") ->
        enumOrNull<HardwareKind>(key.removePrefix("hardware:"))?.let { BurnEncoderPreference.Hardware(it) }
    else -> null
}

private fun FontChoice.key(): String = when (this) {
    FontChoice.Auto -> "auto"
    is FontChoice.Library -> "library:$id"
    is FontChoice.File -> "file:$path"
}

private fun fontChoiceFromKey(key: String?): FontChoice? = when {
    key == "auto" -> FontChoice.Auto
    key != null && key.startsWith("library:") -> FontChoice.Library(key.removePrefix("library:"))
    key != null && key.startsWith("file:") -> pathOrNull(key.removePrefix("file:"))?.let { FontChoice.File(it) }
    else -> null
}

private fun pathOrNull(value: String): Path? =
    try {
        Path.of(value)
    } catch (_: InvalidPathException) {
        null
    }

private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
    enumValues<T>().firstOrNull { it.name == name }
