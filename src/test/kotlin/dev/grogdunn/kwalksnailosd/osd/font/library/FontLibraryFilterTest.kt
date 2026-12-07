package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FontLibraryFilterTest {
    private val europaBf = font("sneaky-fpv-btfl-europa", "Europa (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT, bundled = true)
    private val europaInav = font("sneaky-fpv-inav9-europa", "Europa (INAV 9, SNEAKY_FPV)", FcFirmware.INAV, bundled = true)
    private val ardu = font("sneaky-fpv-ardu-impact", "Impact (ArduPilot, SNEAKY_FPV)", FcFirmware.ARDUPILOT, bundled = true)
    private val quick = font("sneaky-fpv-qs-aurora", "Aurora (Quicksilver, SNEAKY_FPV)", null, bundled = true)
    private val customBf = font("mine-bf", "My Betaflight pack", FcFirmware.BETAFLIGHT, bundled = false)
    private val customPlain = font("mine-plain", "Plain custom", null, bundled = false)

    private val all = listOf(europaBf, europaInav, ardu, quick, customBf, customPlain)

    @Test
    fun firmwareFilterSelectsBundledAndCustomPacksForThatController() {
        assertEquals(listOf(europaBf, customBf), filterLibraryFonts(all, "", FontFirmwareFilter.BETAFLIGHT))
        assertEquals(listOf(europaInav), filterLibraryFonts(all, "", FontFirmwareFilter.INAV))
        assertEquals(listOf(ardu), filterLibraryFonts(all, "", FontFirmwareFilter.ARDUPILOT))
        assertEquals(listOf(quick), filterLibraryFonts(all, "", FontFirmwareFilter.QUICKSILVER))
        assertEquals(listOf(customBf, customPlain), filterLibraryFonts(all, "", FontFirmwareFilter.CUSTOM))
        assertEquals(all, filterLibraryFonts(all, "", FontFirmwareFilter.ALL))
    }

    @Test
    fun textSearchIsCaseInsensitiveAndAlsoMatchesFirmwareNames() {
        assertEquals(listOf(europaBf, europaInav), filterLibraryFonts(all, "eUrOpA", FontFirmwareFilter.ALL))
        assertEquals(listOf(europaInav), filterLibraryFonts(all, "inav", FontFirmwareFilter.ALL))
        assertEquals(listOf(quick), filterLibraryFonts(all, "QUICK", FontFirmwareFilter.ALL))
        assertEquals(emptyList(), filterLibraryFonts(all, "europa", FontFirmwareFilter.QUICKSILVER))
        assertEquals(listOf(europaInav), filterLibraryFonts(all, "europa", FontFirmwareFilter.INAV))
        assertTrue(quick.isQuicksilver())
        assertFalse(customPlain.isQuicksilver())
    }

    private fun font(id: String, name: String, fc: FcFirmware?, bundled: Boolean) = LibraryFont(
        id = id,
        name = name,
        fcFirmware = fc,
        variants = mapOf(CharacterSize.LARGE to Path.of("/fonts", id, "large.png")),
        bundled = bundled,
    )
}
