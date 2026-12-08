package dev.grogdunn.kwalksnailosd

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.settings.AppSettings
import dev.grogdunn.kwalksnailosd.settings.FontChoice
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import dev.grogdunn.kwalksnailosd.settings.SettingsStore
import dev.grogdunn.kwalksnailosd.video.BurnEncoderPreference
import dev.grogdunn.kwalksnailosd.video.OutputResolution
import dev.grogdunn.kwalksnailosd.video.VideoCodec
import dev.grogdunn.kwalksnailosd.video.VideoInfo
import dev.grogdunn.kwalksnailosd.video.VideoSize
import java.awt.image.BufferedImage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppSettingsStateTest {
    private val directory = createTempDirectory("settings-state")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun settingsChangedInOneRunAreThereInTheNext() {
        val store = SettingsStore(directory.resolve("config"))
        AppStateHolder(settingsStore = store).use { holder ->
            holder.setLanguage("it")
            holder.setBurnCodec(VideoCodec.H265)
            holder.setBurnEncoder(BurnEncoderPreference.Software)
            holder.setBurnBitrateAuto(false)
            holder.setBurnBitrateMbps(22)
            holder.setOutputResolution(OutputResolution.P1440)
            holder.setAdvancedMode(true)
            holder.setOsdOffset(5, -3)
            holder.setAdjustOsdPlaybackSpeed(false)
            holder.onFolderPicked(directory)
            holder.awaitScan()
            holder.saveSettings()
        }

        AppStateHolder(settingsStore = store).use { holder ->
            val state = holder.state
            assertEquals("it", state.language)
            assertEquals(VideoCodec.H265, state.burnCodec)
            assertEquals(BurnEncoderPreference.Software, state.burnEncoder)
            assertEquals(false, state.burnBitrateAuto)
            assertEquals(22, state.burnBitrateMbps)
            assertEquals(OutputResolution.P1440, state.outputResolution)
            assertEquals(true, state.advancedMode)
            assertEquals(5 to -3, state.osdOffsetX to state.osdOffsetY)
            assertEquals(false, state.adjustOsdPlaybackSpeed)
            assertEquals(directory, state.lastFolder)
        }
    }

    @Test
    fun corruptSettingsFileStartsWithDefaults() {
        val store = SettingsStore(directory)
        Files.write(store.file, byteArrayOf(0, 1, 2, '\\'.code.toByte(), 'u'.code.toByte()))
        AppStateHolder(settingsStore = store).use { holder ->
            assertEquals(AppSettings(), holder.currentSettings())
        }
    }

    @Test
    fun automaticFontFollowsTheOsdFirmwareAndOutputResolution() {
        val betaflight = libraryFont("bf", FcFirmware.BETAFLIGHT, CharacterSize.SMALL, CharacterSize.LARGE)
        val inav = libraryFont("inav", FcFirmware.INAV, CharacterSize.LARGE)
        writeOsd(directory.resolve("Avatar0001.osd"))
        Files.createFile(directory.resolve("Avatar0001.mp4"))
        val video = VideoInfo(720, 1280, "h264", Duration.ofSeconds(1), 60.0, 60, false, 20_000_000)
        AppStateHolder(probeVideo = { video }).use { holder ->
            holder.applySettings(AppSettings(fontLibrary = listOf(inav, betaflight)))
            holder.onFolderPicked(directory)
            holder.awaitScan()

            assertEquals(betaflight.variants[CharacterSize.SMALL], holder.state.selectedFont)
            assertEquals(20, holder.effectiveBitrateMbps())

            holder.setOutputResolution(OutputResolution.P1080)
            assertEquals(betaflight.variants[CharacterSize.LARGE], holder.state.selectedFont)
            assertEquals(VideoSize(1920, 1080), holder.outputSize())
            assertEquals(45, holder.effectiveBitrateMbps())

            holder.selectFontChoice(FontChoice.Library("inav"))
            assertEquals(inav.variants[CharacterSize.LARGE], holder.state.selectedFont)

            val manual = directory.resolve("manual.png")
            holder.onFontFilePickerClosed(manual)
            assertEquals(FontChoice.File(manual), holder.state.fontChoice)
            holder.setOutputResolution(OutputResolution.P720)
            assertEquals(manual, holder.state.selectedFont)
        }
    }

    @Test
    fun fontPackImportGoesIntoTheConfigFolderAndIsRemembered() {
        val store = SettingsStore(directory.resolve("config"))
        val pack = Files.createDirectories(directory.resolve("pack/INAV"))
        ImageIO.write(BufferedImage(36, 54 * 256, BufferedImage.TYPE_INT_ARGB), "png", pack.resolve("Clean_36.png").toFile())
        AppStateHolder(settingsStore = store).use { holder ->
            holder.importFontPack(directory.resolve("pack"))
            val imported = holder.state.fontLibrary.single()
            assertEquals(FcFirmware.INAV, imported.fcFirmware)
            assertEquals(FontChoice.Library(imported.id), holder.state.fontChoice)
            assertEquals(true, imported.variants.values.single().startsWith(store.fontsDirectory))
            holder.saveSettings()
        }
        AppStateHolder(settingsStore = store).use { holder ->
            val font = holder.state.fontLibrary.single()
            assertEquals(font.variants.values.single(), holder.state.selectedFont)
            holder.removeLibraryFont(font.id)
            assertEquals(FontChoice.Auto, holder.state.fontChoice)
            assertEquals(emptyList(), holder.state.fontLibrary)
            assertEquals(false, Files.exists(font.variants.values.single()))
        }
    }

    @Test
    fun libraryFontsWhoseFilesWentMissingAreDropped() {
        val gone = libraryFont("gone", null, CharacterSize.LARGE)
        AppStateHolder().use { holder ->
            holder.applySettings(AppSettings(fontLibrary = listOf(gone), fontChoice = FontChoice.Library("gone")))
            assertEquals(emptyList(), holder.state.fontLibrary)
            assertNull(holder.state.selectedFont)
        }
    }

    private fun libraryFont(id: String, fc: FcFirmware?, vararg sizes: CharacterSize): LibraryFont {
        val folder = Files.createDirectories(directory.resolve("fonts/$id"))
        return LibraryFont(id, id.uppercase(), fc, sizes.associateWith { size ->
            folder.resolve("${size.name}.png").also {
                if (!id.startsWith("gone")) Files.writeString(it, "png")
            }
        })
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
