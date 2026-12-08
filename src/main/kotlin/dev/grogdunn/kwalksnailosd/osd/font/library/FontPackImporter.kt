package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.osd.font.FontParser
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream
import javax.imageio.ImageIO
import kotlin.io.path.extension
import kotlin.io.path.isDirectory
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

class FontPackException(message: String) : IOException(message)

/** A font found in a pack: its display name, the flight controller it targets, and one PNG per tile size. */
data class FontPackEntry(val name: String, val fcFirmware: FcFirmware?, val variants: Map<CharacterSize, Path>)

class FontPackImporter(private val fontParser: FontParser = FontParser()) {

    fun import(source: Path, libraryDirectory: Path, existing: List<LibraryFont>): List<LibraryFont> {
        val copy = { folder: Path -> copyIntoLibrary(scan(folder), libraryDirectory, existing) }
        val imported = if (source.isDirectory()) copy(source) else withExtractedZip(source, copy)
        if (imported.isEmpty()) throw FontPackException(source.toString())
        return imported
    }

    private fun copyIntoLibrary(entries: List<FontPackEntry>, libraryDirectory: Path, existing: List<LibraryFont>): List<LibraryFont> {
        val usedIds = existing.map { it.id }.toMutableSet()
        return entries.map { entry ->
            val id = uniqueId(slug(entry.name), usedIds)
            usedIds += id
            val folder = Files.createDirectories(libraryDirectory.resolve(id))
            val copied = entry.variants.mapValues { (size, png) ->
                folder.resolve("${size.name.lowercase()}.png").also {
                    Files.copy(png, it, StandardCopyOption.REPLACE_EXISTING)
                }
            }
            LibraryFont(id = id, name = entry.name, fcFirmware = entry.fcFirmware, variants = copied)
        }
    }

    fun scan(folder: Path): List<FontPackEntry> {
        val files = Files.walk(folder, MAX_DEPTH).use { stream -> stream.filter { Files.isRegularFile(it) }.toList() }
        val pngs = files.filter { it.extension.equals("png", ignoreCase = true) }
        val sizes = pngs.mapNotNull { png -> sizeOf(png)?.let { png to it } }.toMap()
        val claimed = mutableSetOf<Path>()
        val fromIni = files.filter { it.name.equals(INI_NAME, ignoreCase = true) }.flatMap { ini ->
            parseFontUpdateIni(Files.readString(ini)).mapNotNull { font ->
                val variants = font.images.mapNotNull { image ->
                    val png = ini.resolveSibling(image).normalize()
                    sizes[png]?.let { size -> size to png }
                }.toMap()
                if (variants.isEmpty()) return@mapNotNull null
                claimed += variants.values
                FontPackEntry(font.name, detectFcFirmware(listOf(font.name) + font.images, ini.parent), variants)
            }
        }
        val loose = sizes.keys.filter { it !in claimed }
            .groupBy { it.parent to baseName(it.nameWithoutExtension) }
            .map { (key, group) ->
                val (parent, base) = key
                val name = base.ifEmpty { parent?.name.orEmpty() }.ifEmpty { "font" }
                val variants = group.sortedBy { it.name }.associateBy { sizes.getValue(it) }
                FontPackEntry(name, detectFcFirmware(name, parent), variants)
            }
        return (fromIni + loose).sortedBy { it.name.lowercase() }
    }

    private fun sizeOf(png: Path): CharacterSize? = pngCharacterSize(png, fontParser)

    private fun <T> withExtractedZip(zip: Path, block: (Path) -> T): T {
        val temporary = Files.createTempDirectory("font-pack")
        try {
            ZipInputStream(Files.newInputStream(zip)).use { input ->
                var entry = input.nextEntry
                var extracted = 0
                var extractedBytes = 0L
                while (entry != null) {
                    val target = temporary.resolve(entry.name).normalize()
                    val wanted = !entry.isDirectory && target.startsWith(temporary) &&
                        (target.extension.equals("png", true) || target.name.equals(INI_NAME, true))
                    if (wanted) {
                        if (++extracted > MAX_ZIP_FILES) throw FontPackException(zip.toString())
                        Files.createDirectories(target.parent)
                        extractedBytes += copyBounded(input, target, zip)
                        if (extractedBytes > MAX_ZIP_TOTAL_BYTES) throw FontPackException(zip.toString())
                    }
                    entry = input.nextEntry
                }
            }
            return block(temporary)
        } catch (exception: java.util.zip.ZipException) {
            throw FontPackException(zip.toString())
        } finally {
            temporary.toFile().deleteRecursively()
        }
    }

    /** entry.size can be -1 or lie, so the bytes are counted while copying. */
    private fun copyBounded(input: ZipInputStream, target: Path, zip: Path): Long {
        var total = 0L
        Files.newOutputStream(target).use { output ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_ZIP_ENTRY_BYTES) throw FontPackException(zip.toString())
                output.write(buffer, 0, read)
            }
        }
        return total
    }

    private companion object {
        const val INI_NAME = "font_update.ini"
        const val MAX_DEPTH = 6
        const val MAX_ZIP_FILES = 2000
        const val MAX_ZIP_ENTRY_BYTES = 64L * 1024 * 1024
        const val MAX_ZIP_TOTAL_BYTES = 512L * 1024 * 1024
    }
}

internal data class IniFont(val name: String, val images: List<String>)

/** Reads the Walksnail goggles `font_update.ini`: `[config]` lists the fonts, each `[name]` section names its PNGs. */
internal fun parseFontUpdateIni(text: String): List<IniFont> {
    val sections = linkedMapOf<String, MutableMap<String, String>>()
    var current: MutableMap<String, String>? = null
    for (raw in text.lineSequence()) {
        val line = raw.substringBefore(';').trim().removePrefix("\uFEFF")
        if (line.isEmpty() || line.startsWith("#")) continue
        if (line.startsWith("[") && line.endsWith("]")) {
            current = sections.getOrPut(line.substring(1, line.length - 1).trim()) { linkedMapOf() }
            continue
        }
        val key = line.substringBefore('=', "").trim()
        if (key.isEmpty()) continue
        current?.put(key.lowercase(), line.substringAfter('=').trim())
    }
    val config = sections.entries.firstOrNull { it.key.equals("config", ignoreCase = true) }?.value.orEmpty()
    val count = config["count"]?.toIntOrNull()
    val names = config.filterKeys { it.toIntOrNull() != null }
        .toSortedMap(compareBy { it.toInt() })
        .values
        .let { if (count != null) it.take(count) else it.toList() }
        .ifEmpty { sections.keys.filterNot { it.equals("config", ignoreCase = true) } }
    return names.mapNotNull { name ->
        val section = sections.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value ?: return@mapNotNull null
        val images = section.filterKeys { it.startsWith("imgname") }.values.filter { it.isNotBlank() }
        if (images.isEmpty()) null else IniFont(name, images)
    }
}

private val RESOLUTION_SUFFIX = Regex(
    """[\s_\-]*(?:\d{2,4}x\d{2,4}|hd|sd|540p?|720p?|1080p?|1440p?|2160p?|2\.7k|4k|18|24|36|48|72)$""",
    RegexOption.IGNORE_CASE,
)

internal fun baseName(stem: String): String {
    var name = stem
    while (true) {
        val stripped = name.replace(RESOLUTION_SUFFIX, "")
        if (stripped == name || stripped.isEmpty()) return stripped.trim(' ', '_', '-')
        name = stripped
    }
}

internal fun detectFcFirmware(name: String, folder: Path?): FcFirmware? = detectFcFirmware(listOf(name), folder)

/** Guesses the flight controller from font and file names, then from up to three parent folders. */
internal fun detectFcFirmware(names: List<String>, folder: Path?): FcFirmware? {
    val words = buildList {
        addAll(names)
        var parent = folder
        repeat(3) {
            parent?.name?.let(::add)
            parent = parent?.parent
        }
    }
    val tokens = words.flatMap { it.uppercase().split(Regex("[^A-Z0-9]+")) }.filter { it.isNotEmpty() }.toSet()
    return when {
        tokens.any { it.startsWith("INAV") } -> FcFirmware.INAV
        tokens.any { it.startsWith("ARDU") } -> FcFirmware.ARDUPILOT
        tokens.any { it == "ULTR" || it == "ULTRA" || it == "KISSULTRA" } -> FcFirmware.KISSULTRA
        "KISS" in tokens -> FcFirmware.KISS
        tokens.any { it == "BTFL" || it == "BETAFLIGHT" || BETAFLIGHT_SHORT.matches(it) } -> FcFirmware.BETAFLIGHT
        else -> null
    }
}

private val BETAFLIGHT_SHORT = Regex("^BF(X?\\d.*)?$")

internal fun pngCharacterSize(png: Path, fontParser: FontParser): CharacterSize? =
    try {
        ImageIO.createImageInputStream(png.toFile()).use { input ->
            val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
            try {
                reader.input = input
                fontParser.detectDimensions(reader.getWidth(0), reader.getHeight(0)).size
            } finally {
                reader.dispose()
            }
        }
    } catch (_: Exception) {
        null
    }

internal fun slug(name: String): String =
    name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).ifEmpty { "font" }

private fun uniqueId(base: String, used: Set<String>): String {
    if (base !in used) return base
    var index = 2
    while ("$base-$index" in used) index++
    return "$base-$index"
}
