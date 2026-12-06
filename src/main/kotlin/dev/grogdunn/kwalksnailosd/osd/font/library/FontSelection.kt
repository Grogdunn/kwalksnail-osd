package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import java.nio.file.Path
import kotlin.math.abs

data class FontPick(val font: LibraryFont, val size: CharacterSize, val path: Path)

private const val OSD_GRID_ROWS = 20

/** Tile size the renderer uses for a frame of this height; 1080p when the height is not a known grid. */
fun characterSizeFor(frameHeight: Int?): CharacterSize =
    CharacterSize.entries.firstOrNull { frameHeight != null && it.height * OSD_GRID_ROWS == frameHeight }
        ?: CharacterSize.LARGE

/** Font for this flight controller at the best tile size: user match, bundled match, then broader fallbacks. */
fun autoSelectFont(
    library: List<LibraryFont>,
    fcFirmware: FcFirmware?,
    frameHeight: Int?,
    bundled: List<LibraryFont> = emptyList(),
): FontPick? {
    val user = library.sortedBy { it.name.lowercase() }
    val packs = bundled.sortedWith(bundledAutoOrder)
    val known = fcFirmware?.takeIf { it != FcFirmware.UNKNOWN }
    val candidates = user.filter { known != null && it.fcFirmware == known }
        .ifEmpty { packs.filter { known != null && it.fcFirmware == known } }
        .ifEmpty { user.filter { it.fcFirmware == null } }
        .ifEmpty { user }
        .ifEmpty { packs.filter { it.fcFirmware == FcFirmware.BETAFLIGHT } }
        .ifEmpty { packs }
    val wanted = characterSizeFor(frameHeight)
    return candidates.firstOrNull()?.let { pickVariant(it, wanted) }
}

/** Prefer a standard Europa pack, then the pack with more tile sizes, then the name. */
private val bundledAutoOrder = compareBy<LibraryFont> { autoRank(it) }
    .thenByDescending { it.variants.size }
    .thenBy { it.name.lowercase() }

private fun autoRank(font: LibraryFont): Int {
    val name = font.name.lowercase()
    return if (name.startsWith("europa (") && "night" !in name) 0 else 1
}

/** The variant of [font] closest to [wanted]; a larger tile wins a tie because scaling down looks better. */
fun pickVariant(font: LibraryFont, wanted: CharacterSize): FontPick? {
    val best = font.variants.keys.minWithOrNull(
        compareBy<CharacterSize> { abs(it.height - wanted.height) }.thenByDescending { it.height },
    ) ?: return null
    return FontPick(font, best, font.variants.getValue(best))
}
