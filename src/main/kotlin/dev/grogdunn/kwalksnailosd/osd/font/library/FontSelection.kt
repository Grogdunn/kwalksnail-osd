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

/** The library font for this flight controller (falling back to untagged fonts, then any) at the best tile size. */
fun autoSelectFont(library: List<LibraryFont>, fcFirmware: FcFirmware?, frameHeight: Int?): FontPick? {
    val sorted = library.sortedBy { it.name.lowercase() }
    val known = fcFirmware?.takeIf { it != FcFirmware.UNKNOWN }
    val candidates = sorted.filter { known != null && it.fcFirmware == known }
        .ifEmpty { sorted.filter { it.fcFirmware == null } }
        .ifEmpty { sorted }
    val wanted = characterSizeFor(frameHeight)
    return candidates.firstOrNull()?.let { pickVariant(it, wanted) }
}

/** The variant of [font] closest to [wanted]; a larger tile wins a tie because scaling down looks better. */
fun pickVariant(font: LibraryFont, wanted: CharacterSize): FontPick? {
    val best = font.variants.keys.minWithOrNull(
        compareBy<CharacterSize> { abs(it.height - wanted.height) }.thenByDescending { it.height },
    ) ?: return null
    return FontPick(font, best, font.variants.getValue(best))
}
