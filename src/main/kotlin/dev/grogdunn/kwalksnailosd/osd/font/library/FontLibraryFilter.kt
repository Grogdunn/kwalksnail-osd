package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.settings.LibraryFont

/** Firmware (or custom-pack) constraint for the font picker, combined with the text search. */
enum class FontFirmwareFilter {
    ALL,
    BETAFLIGHT,
    INAV,
    ARDUPILOT,
    QUICKSILVER,
    CUSTOM,
}

/** True when this pack is a Quicksilver font: the firmware has no [FcFirmware] value. */
internal fun LibraryFont.isQuicksilver(): Boolean {
    if (name.contains("Quicksilver", ignoreCase = true)) return true
    val slug = id.lowercase()
    return slug == "sneaky-fpv-qs" || slug.startsWith("sneaky-fpv-qs-")
}

internal fun LibraryFont.matchesFirmwareFilter(filter: FontFirmwareFilter): Boolean = when (filter) {
    FontFirmwareFilter.ALL -> true
    FontFirmwareFilter.BETAFLIGHT -> fcFirmware == FcFirmware.BETAFLIGHT
    FontFirmwareFilter.INAV -> fcFirmware == FcFirmware.INAV
    FontFirmwareFilter.ARDUPILOT -> fcFirmware == FcFirmware.ARDUPILOT
    FontFirmwareFilter.QUICKSILVER -> isQuicksilver()
    FontFirmwareFilter.CUSTOM -> !bundled
}

internal fun LibraryFont.matchesFontQuery(query: String): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    if (name.contains(needle, ignoreCase = true)) return true
    if (id.contains(needle, ignoreCase = true)) return true
    val firmware = when {
        isQuicksilver() -> "Quicksilver"
        else -> fcFirmware?.name
    }
    return firmware != null && firmware.contains(needle, ignoreCase = true)
}

/** Fonts whose name or firmware matches [query] and that belong to [filter]. */
internal fun filterLibraryFonts(
    fonts: List<LibraryFont>,
    query: String,
    filter: FontFirmwareFilter,
): List<LibraryFont> = fonts.filter { it.matchesFirmwareFilter(filter) && it.matchesFontQuery(query) }
