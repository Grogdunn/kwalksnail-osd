package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FontPackImporterTest {
    private val root = createTempDirectory("font-pack")
    private val library = root.resolve("library")

    @AfterTest
    fun cleanUp() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun gogglesUserfontFolderIsReadThroughFontUpdateIni() {
        val userfont = Files.createDirectories(root.resolve("sd/userfont"))
        fontPng(userfont.resolve("WS_BFx4_Nexus_Moonlight_24.png"), CharacterSize.SMALL)
        fontPng(userfont.resolve("WS_BFx4_Nexus_Moonlight_36.png"), CharacterSize.LARGE)
        fontPng(userfont.resolve("WS_INAV_Conthrax_36.png"), CharacterSize.LARGE)
        userfont.resolve("font_update.ini").writeText(
            """
            [config]
            count=2
            1=Moonlight
            2=Conthrax INAV

            [Moonlight]
            imgname_720=WS_BFx4_Nexus_Moonlight_24.png
            imgname_1080=WS_BFx4_Nexus_Moonlight_36.png

            [Conthrax INAV]
            imgname_1080=WS_INAV_Conthrax_36.png
            """.trimIndent()
        )

        val imported = FontPackImporter().import(root.resolve("sd"), library, emptyList())

        assertEquals(listOf("Conthrax INAV", "Moonlight"), imported.map { it.name })
        val moonlight = imported.single { it.name == "Moonlight" }
        assertEquals(setOf(CharacterSize.SMALL, CharacterSize.LARGE), moonlight.variants.keys)
        assertEquals(FcFirmware.BETAFLIGHT, moonlight.fcFirmware)
        assertEquals(FcFirmware.INAV, imported.single { it.name == "Conthrax INAV" }.fcFirmware)
        moonlight.variants.values.forEach { assertTrue(it.startsWith(library) && Files.isRegularFile(it)) }
    }

    @Test
    fun loosePngsAreGroupedBySizeSuffix() {
        val pack = Files.createDirectories(root.resolve("Betaflight fonts"))
        fontPng(pack.resolve("Bold_24.png"), CharacterSize.SMALL)
        fontPng(pack.resolve("Bold_36.png"), CharacterSize.LARGE)
        fontPng(pack.resolve("Bold_1440p.png"), CharacterSize.XLARGE)
        fontPng(pack.resolve("Thin.png"), CharacterSize.ULTRA)
        ImageIO.write(BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB), "png", pack.resolve("preview.png").toFile())

        val entries = FontPackImporter().scan(pack)

        assertEquals(listOf("Bold", "Thin"), entries.map { it.name })
        assertEquals(setOf(CharacterSize.SMALL, CharacterSize.LARGE, CharacterSize.XLARGE), entries[0].variants.keys)
        assertTrue(entries.all { it.fcFirmware == FcFirmware.BETAFLIGHT })
    }

    @Test
    fun zipPacksAreImportedAndIdsStayUnique() {
        val zip = root.resolve("pack.zip")
        val png = root.resolve("source.png")
        fontPng(png, CharacterSize.LARGE)
        ZipOutputStream(Files.newOutputStream(zip)).use { out ->
            out.putNextEntry(ZipEntry("ArduPilot/Clean_36.png"))
            Files.copy(png, out)
            out.closeEntry()
            out.putNextEntry(ZipEntry("../evil.png"))
            Files.copy(png, out)
            out.closeEntry()
            out.putNextEntry(ZipEntry("readme.txt"))
            out.write("hello".toByteArray())
            out.closeEntry()
        }
        val existing = listOf(LibraryFont("clean", "Clean", null, mapOf(CharacterSize.LARGE to png)))

        val imported = FontPackImporter().import(zip, library, existing)

        assertEquals(1, imported.size)
        assertEquals("clean-2", imported.single().id)
        assertEquals(FcFirmware.ARDUPILOT, imported.single().fcFirmware)
        assertTrue(Files.notExists(root.resolve("evil.png")))
    }

    @Test
    fun oversizedZipEntryIsRejected() {
        val zip = root.resolve("bomb.zip")
        ZipOutputStream(Files.newOutputStream(zip)).use { out ->
            out.putNextEntry(ZipEntry("Huge_36.png"))
            val zeros = ByteArray(1024 * 1024)
            repeat(65) { out.write(zeros) } // one MiB over the 64 MiB per-entry cap; deflates to a few KiB
            out.closeEntry()
        }

        assertFailsWith<FontPackException> { FontPackImporter().import(zip, library, emptyList()) }
    }

    @Test
    fun packsWithoutFontsAreRejected() {
        val empty = Files.createDirectories(root.resolve("empty"))
        empty.resolve("notes.txt").writeText("nothing")
        assertFailsWith<FontPackException> { FontPackImporter().import(empty, library, emptyList()) }
        val notZip = root.resolve("broken.zip")
        notZip.writeText("not a zip")
        assertFailsWith<FontPackException> { FontPackImporter().import(notZip, library, emptyList()) }
    }

    @Test
    fun firmwareIsDetectedFromNamesAndFolders() {
        assertEquals(FcFirmware.BETAFLIGHT, detectFcFirmware("WS_BTFL_Sneaky", null))
        assertEquals(FcFirmware.INAV, detectFcFirmware("Clean", Path.of("/fonts/INAV")))
        assertEquals(FcFirmware.KISSULTRA, detectFcFirmware("KISS_ULTRA_font", null))
        assertEquals(FcFirmware.KISS, detectFcFirmware("kiss-classic", null))
        assertEquals(FcFirmware.ARDUPILOT, detectFcFirmware("Ardu_Clean", null))
        assertNull(detectFcFirmware("Bold", Path.of("/home/someone/fonts")))
    }

    @Test
    fun iniWithoutConfigListsEverySection() {
        val fonts = parseFontUpdateIni("[A]\nimgname_1080=a.png\n[B]\n; nothing\n")
        assertEquals(listOf(IniFont("A", listOf("a.png"))), fonts)
    }

    private fun fontPng(path: Path, size: CharacterSize) {
        ImageIO.write(BufferedImage(size.width, size.height * 256, BufferedImage.TYPE_INT_ARGB), "png", path.toFile())
    }
}
