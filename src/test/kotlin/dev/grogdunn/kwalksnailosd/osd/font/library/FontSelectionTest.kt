package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FontSelectionTest {
    private val betaflight = font("bf", "Betaflight", FcFirmware.BETAFLIGHT, CharacterSize.SMALL, CharacterSize.LARGE)
    private val inav = font("inav", "INAV", FcFirmware.INAV, CharacterSize.LARGE)
    private val generic = font("generic", "Generic", null, CharacterSize.ULTRA)

    @Test
    fun firmwareMatchWinsAndTileFollowsTheOutputHeight() {
        val library = listOf(generic, inav, betaflight)
        assertEquals(FontPick(betaflight, CharacterSize.SMALL, path("bf", CharacterSize.SMALL)), autoSelectFont(library, FcFirmware.BETAFLIGHT, 720))
        assertEquals(CharacterSize.LARGE, autoSelectFont(library, FcFirmware.BETAFLIGHT, 1080)?.size)
        assertEquals(inav, autoSelectFont(library, FcFirmware.INAV, 1080)?.font)
    }

    @Test
    fun unknownFirmwareFallsBackToUntaggedThenAnyFont() {
        assertEquals(generic, autoSelectFont(listOf(betaflight, generic), FcFirmware.KISS, 1080)?.font)
        assertEquals(generic, autoSelectFont(listOf(betaflight, generic), FcFirmware.UNKNOWN, null)?.font)
        assertEquals(betaflight, autoSelectFont(listOf(inav, betaflight), FcFirmware.ARDUPILOT, 1080)?.font)
        assertNull(autoSelectFont(emptyList(), FcFirmware.BETAFLIGHT, 1080))
    }

    @Test
    fun bundledFontsFillGapsTheUserLibraryDoesNotCover() {
        val europa = font("sneaky-fpv-btfl-europa", "Europa (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT, CharacterSize.SMALL, CharacterSize.LARGE)
        val ascent = font("sneaky-fpv-btfl-ascent", "Ascent (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT, CharacterSize.SMALL, CharacterSize.LARGE)
        val nexus = font("sneaky-fpv-bfx1-nexus", "Nexus (SNEAKY_FPV)", FcFirmware.BETAFLIGHT, CharacterSize.SMALL, CharacterSize.LARGE)
        val inavPack = font("sneaky-fpv-inav9-europa", "Europa (INAV 9, SNEAKY_FPV)", FcFirmware.INAV, CharacterSize.SMALL, CharacterSize.LARGE)
        val bundled = listOf(nexus, inavPack, ascent, europa)

        assertEquals(
            FontPick(europa, CharacterSize.SMALL, path("sneaky-fpv-btfl-europa", CharacterSize.SMALL)),
            autoSelectFont(emptyList(), FcFirmware.BETAFLIGHT, 720, bundled),
        )
        assertEquals(betaflight, autoSelectFont(listOf(betaflight), FcFirmware.BETAFLIGHT, 720, bundled)?.font)
        assertEquals(inavPack, autoSelectFont(emptyList(), FcFirmware.INAV, 1080, bundled)?.font)
        assertEquals(europa, autoSelectFont(emptyList(), FcFirmware.KISS, 720, bundled)?.font)
        assertEquals(europa, autoSelectFont(listOf(generic), FcFirmware.BETAFLIGHT, 720, bundled)?.font)
        assertEquals(inav, autoSelectFont(listOf(inav), FcFirmware.KISS, 1080, bundled)?.font)
    }

    @Test
    fun closestVariantPrefersTheLargerTileOnATie() {
        val pick = pickVariant(font("x", "X", null, CharacterSize.SMALL, CharacterSize.XLARGE), CharacterSize.LARGE)
        assertEquals(CharacterSize.XLARGE, pick?.size)
        assertEquals(CharacterSize.ULTRA, characterSizeFor(2160))
        assertEquals(CharacterSize.LARGE, characterSizeFor(1000))
        assertEquals(CharacterSize.LARGE, characterSizeFor(null))
    }

    private fun font(id: String, name: String, fc: FcFirmware?, vararg sizes: CharacterSize) =
        LibraryFont(id, name, fc, sizes.associateWith { path(id, it) })

    private fun path(id: String, size: CharacterSize) = Path.of("/fonts", id, "${size.name}.png")
}
