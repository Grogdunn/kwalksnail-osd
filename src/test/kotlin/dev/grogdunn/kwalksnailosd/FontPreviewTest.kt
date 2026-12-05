package dev.grogdunn.kwalksnailosd

import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.osd.font.FontParser
import dev.grogdunn.kwalksnailosd.osd.font.library.BundledFonts
import dev.grogdunn.kwalksnailosd.settings.FontChoice
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeBytes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FontPreviewTest {
    @Test
    fun previewVariantPrefersThe720pTileThenTheSmallest() {
        val small = Path.of("720.png")
        val race = Path.of("540.png")
        val large = Path.of("1080.png")
        val font = LibraryFont(
            id = "id",
            name = "name",
            fcFirmware = null,
            variants = mapOf(CharacterSize.LARGE to large, CharacterSize.RACE to race, CharacterSize.SMALL to small),
        )
        assertEquals(small, previewVariant(font))
        assertEquals(race, previewVariant(font.copy(variants = mapOf(CharacterSize.LARGE to large, CharacterSize.RACE to race))))
        assertNull(previewVariant(font.copy(variants = emptyMap())))
    }

    @Test
    fun everyBundledFontYieldsAPreviewWithVisibleGlyphs() {
        val directory = createTempDirectory("font-preview")
        try {
            val fonts = BundledFonts.load(directory)
            assertTrue(fonts.isNotEmpty())
            val parser = FontParser()
            fonts.forEach { font ->
                val path = previewVariant(font)
                assertNotNull(path, font.name)
                assertEquals(CharacterSize.SMALL, font.variants.entries.single { it.value == path }.key)
                val image = loadFontPreview(path, parser)
                assertNotNull(image, font.name)
                val parsed = parser.parse(path)
                assertEquals(parsed.characterSize.width * FONT_MENU_PREVIEW_TEXT.length, image.width, font.name)
                assertEquals(parsed.characterSize.height, image.height, font.name)
                assertTrue(hasVisiblePixel(image), font.name)
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun invalidPngYieldsNoPreview() {
        val directory = createTempDirectory("font-preview-bad")
        try {
            val png = directory.resolve("not-a-font.png")
            png.writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3))
            assertNull(loadFontPreview(png, FontParser()))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun creditFollowsTheFontActuallyInUse() {
        val bundled = LibraryFont("sneaky", "Europa", null, mapOf(CharacterSize.SMALL to Path.of("a.png")), bundled = true)
        val user = LibraryFont("mine", "Mine", null, mapOf(CharacterSize.SMALL to Path.of("b.png")))
        assertTrue(bundledFontInUse(FontChoice.Auto, listOf(bundled), bundled))
        assertTrue(!bundledFontInUse(FontChoice.Auto, listOf(bundled), user))
        assertTrue(bundledFontInUse(FontChoice.Library("sneaky"), listOf(bundled), user))
        assertTrue(!bundledFontInUse(FontChoice.Library("mine"), listOf(bundled), bundled))
        assertTrue(!bundledFontInUse(FontChoice.File(Path.of("c.png")), listOf(bundled), bundled))
        assertTrue(!bundledFontInUse(FontChoice.Auto, emptyList(), null))
    }

    private fun hasVisiblePixel(image: java.awt.image.BufferedImage): Boolean {
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                if (image.getRGB(x, y) ushr 24 != 0) return true
            }
        }
        return false
    }
}
