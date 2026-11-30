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
