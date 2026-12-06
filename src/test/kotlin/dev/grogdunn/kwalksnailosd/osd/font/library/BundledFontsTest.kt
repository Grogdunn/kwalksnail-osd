package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.osd.font.FontParser
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BundledFontsTest {
    @Test
    fun indexMatchesTheShippedFolderAndPackLicencesMatch() {
        val source = fontSources()
        val listed = Files.readString(source.resolve("files.txt"))
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        val actual = Files.walk(source).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .map { source.relativize(it).toString().replace('\\', '/') }
                .filter { it != "files.txt" }
                .sorted()
                .toList()
        }
        assertEquals(actual, listed)

        val licence = Files.readString(source.resolve("LICENCE.txt")).replace("\r", "")
        Files.list(source).use { children ->
            children.filter { Files.isDirectory(it) }.forEach { pack ->
                assertEquals(licence, Files.readString(pack.resolve("LICENSE.txt")).replace("\r", ""))
            }
        }
    }

    @Test
    fun loadCopiesEveryPackAndIsIdempotent() {
        val directory = createTempDirectory("bundled-fonts")
        try {
            val fonts = BundledFonts.load(directory)
            assertEquals(120, fonts.size)
            assertEquals(fonts.size, fonts.map { it.id }.toSet().size)
            assertEquals(34, fonts.count { it.fcFirmware == FcFirmware.BETAFLIGHT })
            assertEquals(52, fonts.count { it.fcFirmware == FcFirmware.INAV })
            assertEquals(30, fonts.count { it.fcFirmware == FcFirmware.ARDUPILOT })
            assertEquals(4, fonts.count { it.fcFirmware == null })
            assertTrue(fonts.all { it.bundled })
            assertTrue(fonts.all { CharacterSize.SMALL in it.variants && CharacterSize.LARGE in it.variants })
            assertEquals("Europa (Betaflight BFx1, SNEAKY_FPV)", fonts.single { it.id == "sneaky-fpv-bfx1-europa" }.name)
            assertEquals("Nexus (INAV 9, SNEAKY_FPV)", fonts.single { it.id == "sneaky-fpv-inav9-nexus" }.name)
            assertEquals("Sphere (ArduPilot, SNEAKY_FPV)", fonts.single { it.id == "sneaky-fpv-ardu-sphere" }.name)
            assertTrue(fonts.all { font -> font.variants.values.all { it.startsWith(directory) } })

            val copiedPngs = filesUnder(directory).filter { it.toString().endsWith(".png") }.map { it.toAbsolutePath().normalize() }.toSet()
            assertEquals(copiedPngs, fonts.flatMap { it.variants.values }.map { it.toAbsolutePath().normalize() }.toSet())

            val parser = FontParser()
            fonts.flatMap { it.variants.values }.forEach { parser.parse(it) }

            assertEquals(BundledFonts.licenceText(), Files.readString(directory.resolve("LICENCE.txt")))
            assertTrue(BundledFonts.licenceText().contains("SNEAKY_FPV"))
            assertTrue(Files.readAllBytes(directory.resolve("README.txt")).contentEquals(resourceBytes("README.txt")))

            val stamp = FileTime.fromMillis(1_000)
            filesUnder(directory).forEach { Files.setLastModifiedTime(it, stamp) }
            assertEquals(fonts, BundledFonts.load(directory))
            filesUnder(directory).forEach { assertEquals(stamp, Files.getLastModifiedTime(it)) }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun distributionCopiesMatchTheShippedLicenceAndReadme() {
        val source = fontSources()
        val packaged = projectRoot().resolve("packaging/resources/common")
        assertTrue(
            Files.readAllBytes(packaged.resolve("SNEAKY_FPV_FONTS_LICENCE.txt"))
                .contentEquals(Files.readAllBytes(source.resolve("LICENCE.txt"))),
        )
        assertTrue(
            Files.readAllBytes(packaged.resolve("SNEAKY_FPV_FONTS_README.txt"))
                .contentEquals(Files.readAllBytes(source.resolve("README.txt"))),
        )
    }

    @Test
    fun loadDoesNotCrashWhenTheDirectoryCannotBeCreated() {
        val directory = createTempDirectory("bundled-blocker")
        try {
            val blocker = directory.resolve("not-a-directory")
            blocker.writeText("x")
            assertEquals(emptyList(), BundledFonts.load(blocker.resolve("child")))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun filesUnder(directory: Path): List<Path> =
        Files.walk(directory).use { stream -> stream.filter { Files.isRegularFile(it) }.toList() }

    private fun resourceBytes(name: String): ByteArray =
        requireNotNull(javaClass.classLoader.getResourceAsStream("${BundledFonts.RESOURCE_ROOT}/$name")).use { it.readBytes() }

    private fun fontSources(): Path = projectRoot().resolve("src/main/resources/${BundledFonts.RESOURCE_ROOT}")

    private fun projectRoot(): Path {
        var dir = Path.of("").toAbsolutePath()
        while (true) {
            if (Files.isRegularFile(dir.resolve("settings.gradle.kts"))) return dir
            dir = dir.parent ?: error("Cannot find bundled font sources")
        }
    }
}
