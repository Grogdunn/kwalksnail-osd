package dev.grogdunn.kwalksnailosd.settings

import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.video.BurnEncoderPreference
import dev.grogdunn.kwalksnailosd.video.HardwareKind
import dev.grogdunn.kwalksnailosd.video.OutputResolution
import dev.grogdunn.kwalksnailosd.video.VideoCodec
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsStoreTest {
    private val directory = createTempDirectory("settings-store")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun everySettingSurvivesASaveAndLoad() {
        val store = SettingsStore(directory.resolve("nested"))
        val settings = AppSettings(
            language = "zh-CN",
            codec = VideoCodec.AV1,
            encoder = BurnEncoderPreference.Hardware(HardwareKind.Nvenc),
            bitrateMbps = 55,
            bitrateAuto = false,
            outputResolution = OutputResolution.P1440,
            advancedMode = true,
            fontChoice = FontChoice.Library("conthrax-btfl"),
            fontLibrary = listOf(
                LibraryFont(
                    id = "conthrax-btfl",
                    name = "Conthrax = BTFL: v2",
                    fcFirmware = FcFirmware.BETAFLIGHT,
                    variants = mapOf(
                        CharacterSize.SMALL to directory.resolve("fonts/conthrax/small.png"),
                        CharacterSize.LARGE to directory.resolve("fonts/conthrax/large.png"),
                    ),
                ),
                LibraryFont("plain", "Plain", null, mapOf(CharacterSize.ULTRA to directory.resolve("ultra.png"))),
            ),
            lastFolder = directory.resolve("DVR folder è"),
            adjustOsdPlaybackSpeed = false,
            osdOffsetX = -12,
            osdOffsetY = 7,
            adaptResolution = false,
        )

        store.save(settings)

        assertEquals(settings, SettingsStore(directory.resolve("nested")).load())
    }

    @Test
    fun bundledFontsAreNotWrittenAndALibraryChoiceRoundTrips() {
        val store = SettingsStore(directory)
        val bundled = LibraryFont(
            id = "sneaky-fpv-bfx1-europa",
            name = "Europa (SNEAKY_FPV)",
            fcFirmware = FcFirmware.BETAFLIGHT,
            variants = mapOf(CharacterSize.SMALL to directory.resolve("europa.png")),
            bundled = true,
        )
        val user = LibraryFont("mine", "Mine", FcFirmware.INAV, mapOf(CharacterSize.LARGE to directory.resolve("mine.png")))
        val settings = AppSettings(
            fontChoice = FontChoice.Library("sneaky-fpv-bfx1-europa"),
            fontLibrary = listOf(bundled, user),
        )

        store.save(settings)

        val loaded = store.load()
        assertEquals(FontChoice.Library("sneaky-fpv-bfx1-europa"), loaded.fontChoice)
        assertEquals(listOf(user), loaded.fontLibrary)
    }

    @Test
    fun manualFontAndAutomaticEncoderRoundTrip() {
        val store = SettingsStore(directory)
        val settings = AppSettings(
            fontChoice = FontChoice.File(directory.resolve("my font.png")),
            encoder = BurnEncoderPreference.Software,
        )
        store.save(settings)
        assertEquals(settings, store.load())
        store.save(AppSettings())
        assertEquals(AppSettings(), store.load())
        store.save(AppSettings(codec = VideoCodec.AV1, encoder = BurnEncoderPreference.Hardware(HardwareKind.Qsv)))
        val av1 = store.load()
        assertEquals(VideoCodec.AV1, av1.codec)
        assertEquals(BurnEncoderPreference.Hardware(HardwareKind.Qsv), av1.encoder)
    }

    @Test
    fun missingFileGivesDefaults() {
        assertEquals(AppSettings(), SettingsStore(directory.resolve("never-written")).load())
    }

    @Test
    fun binaryGarbageGivesDefaults() {
        val store = SettingsStore(directory)
        store.file.writeBytes(byteArrayOf(0x5C, 0x75, 0x5A, 0x5A, 0x00, -1, -2, 0x0A))
        assertEquals(AppSettings(), store.load())
    }

    @Test
    fun badValuesFallBackOneByOne() {
        val store = SettingsStore(directory)
        store.file.writeText(
            """
            codec=VP9
            encoder=hardware:Voodoo
            bitrateMbps=lots
            bitrateAuto=maybe
            outputResolution=P720
            advancedMode=true
            fontChoice=nonsense
            fontLibrary.count=3
            fontLibrary.0.id=no-variants
            fontLibrary.1.name=no id
            fontLibrary.1.variant.LARGE=/x.png
            """.trimIndent()
        )

        val loaded = store.load()

        assertEquals(AppSettings(outputResolution = OutputResolution.P720, advancedMode = true), loaded)
    }

    @Test
    fun outOfRangeBitrateIsClamped() {
        val store = SettingsStore(directory)
        store.file.writeText("bitrateMbps=5000\n")
        assertEquals(80, store.load().bitrateMbps)
    }

    @Test
    fun saveReplacesTheFileAndLeavesNoTemporaryFiles() {
        val store = SettingsStore(directory)
        store.save(AppSettings(bitrateMbps = 10))
        store.save(AppSettings(bitrateMbps = 20))

        assertEquals(20, store.load().bitrateMbps)
        assertEquals(listOf(store.file), directory.listDirectoryEntries())
    }

    @Test
    fun saveIntoAnUnwritablePlaceDoesNotThrow() {
        val blocker = directory.resolve("blocker")
        Files.writeString(blocker, "a file, not a folder")
        SettingsStore(blocker.resolve("child")).save(AppSettings())
        assertTrue(Files.isRegularFile(blocker))
    }

    @Test
    fun configDirFollowsEachPlatform() {
        val env = mapOf("APPDATA" to "C:\\Users\\l\\AppData\\Roaming", "XDG_CONFIG_HOME" to "/xdg")
        assertEquals(
            Path.of("C:\\Users\\l\\AppData\\Roaming", "kwalksnail-osd"),
            AppDirs.configDir("Windows 11", env::get, "C:\\Users\\l"),
        )
        assertEquals(
            Path.of("/Users/l", "Library", "Application Support", "kwalksnail-osd"),
            AppDirs.configDir("Mac OS X", env::get, "/Users/l"),
        )
        assertEquals(Path.of("/xdg", "kwalksnail-osd"), AppDirs.configDir("Linux", env::get, "/home/l"))
        assertEquals(Path.of("/home/l/.config", "kwalksnail-osd"), AppDirs.configDir("Linux", { null }, "/home/l"))
    }
}
