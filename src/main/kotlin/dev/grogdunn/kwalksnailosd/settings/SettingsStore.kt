package dev.grogdunn.kwalksnailosd.settings

import io.github.oshai.kotlinlogging.KotlinLogging
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

class SettingsStore(val directory: Path = AppDirs.configDir()) {
    private val logger = KotlinLogging.logger {}
    val file: Path = directory.resolve("settings.properties")
    val fontsDirectory: Path = directory.resolve("fonts")

    fun load(): AppSettings {
        if (!Files.isRegularFile(file)) return AppSettings()
        return try {
            val properties = Properties()
            Files.newBufferedReader(file, Charsets.UTF_8).use { properties.load(it) }
            appSettingsFrom(properties)
        } catch (exception: Exception) {
            logger.warn(exception) { "Settings file $file is unreadable, using defaults" }
            AppSettings()
        }
    }

    @Synchronized
    fun save(settings: AppSettings) {
        try {
            Files.createDirectories(directory)
            val temporary = Files.createTempFile(directory, "settings", ".tmp")
            try {
                Files.newBufferedWriter(temporary, Charsets.UTF_8).use { settings.toProperties().store(it, "kwalksnail-osd settings") }
                try {
                    Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
                }
            } finally {
                Files.deleteIfExists(temporary)
            }
        } catch (exception: Exception) {
            logger.warn(exception) { "Could not save settings to $file" }
        }
    }
}
