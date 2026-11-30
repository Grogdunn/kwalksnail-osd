package dev.grogdunn.kwalksnailosd

import dev.grogdunn.kwalksnailosd.settings.AppSettings
import dev.grogdunn.kwalksnailosd.settings.FontChoice
import dev.grogdunn.kwalksnailosd.settings.SettingsStore
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

/**
 * The window parses the font in `LaunchedEffect(state.fontLoadKey)`, which only runs again when the key changes.
 * [FontEffect] does the same, so these tests fail whenever an action clears the font without asking for a new read.
 */
class FontReloadTest {
    private val directory = createTempDirectory("font-reload")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun pickingTheRememberedPngAgainLoadsIt() = runBlocking {
        val store = SettingsStore(directory.resolve("config"))
        val png = copyFont("OG_bf_36.png")
        store.save(AppSettings(fontChoice = FontChoice.File(png)))

        AppStateHolder(settingsStore = store).use { holder ->
            val effect = FontEffect(holder)
            effect.settle()
            assertNotNull(holder.state.font, "font restored from settings")

            holder.onFontFilePickerClosed(png)
            effect.settle()

            assertEquals(png, holder.state.selectedFont)
            assertNotNull(holder.state.font, "the same PNG picked again must be read again")
            assertNull(holder.state.fontError)
        }
    }

    @Test
    fun pickingTheSamePngTwiceInOneSessionKeepsAFont() = runBlocking {
        val png = copyFont("OG_bf_36.png")
        AppStateHolder().use { holder ->
            val effect = FontEffect(holder)
            repeat(3) {
                holder.onFontFilePickerClosed(png)
                effect.settle()
                assertNotNull(holder.state.font, "pick #${it + 1}")
            }
        }
    }

    @Test
    fun loadingTheOsdAfterThePngKeepsTheFont() = runBlocking {
        val png = copyFont("OG_bf_36.png")
        val osd = directory.resolve("Avatar0002.osd").also(::writeOsd)
        AppStateHolder().use { holder ->
            val effect = FontEffect(holder)
            holder.onFontFilePickerClosed(png)
            effect.settle()
            holder.onFilePickerClosed(osd)
            holder.parseSelectedOsd()
            effect.settle()

            assertNotNull(holder.state.osd)
            assertNotNull(holder.state.font)
            assertEquals(FontChoice.File(png), holder.state.fontChoice)
        }
    }

    @Test
    fun aStaleParseDoesNotOverwriteANewerChoice() = runBlocking {
        val first = copyFont("OG_bf_36.png")
        val second = copyFont("font_24x9216.png")
        AppStateHolder().use { holder ->
            holder.onFontFilePickerClosed(first)
            holder.onFontFilePickerClosed(second)
            holder.parseSelectedFont()
            assertEquals(second, holder.state.font?.filePath)
        }
    }

    private class FontEffect(private val holder: AppStateHolder) {
        private var lastKey: Any? = null

        suspend fun settle() {
            val key = holder.state.fontLoadKey
            if (key == lastKey) return
            lastKey = key
            if (key != null) holder.parseSelectedFont()
        }
    }

    private fun copyFont(name: String): Path {
        val source = when (name) {
            "OG_bf_36.png" -> "font_36x13878.png"
            else -> name
        }
        val resource = requireNotNull(javaClass.getResource("/fonts/$source")) { "Missing test font $source" }
        return Files.copy(Path.of(resource.toURI()), directory.resolve(name))
    }

    private fun writeOsd(path: Path) {
        val gridWidth = 53
        val gridHeight = 20
        val bytes = ByteArray(40 + 4 + gridWidth * gridHeight * 2)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("BTFL".toByteArray(Charsets.US_ASCII))
        buffer.position(40)
        buffer.putInt(0)
        repeat(gridWidth * gridHeight) { buffer.putShort(0) }
        path.writeBytes(bytes)
    }
}
