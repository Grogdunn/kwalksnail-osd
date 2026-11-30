package dev.grogdunn.kwalksnailosd.settings

import java.nio.file.Path

object AppDirs {
    private const val APP = "kwalksnail-osd"

    fun configDir(
        osName: String = System.getProperty("os.name").orEmpty(),
        env: (String) -> String? = System::getenv,
        home: String = System.getProperty("user.home").orEmpty(),
    ): Path {
        val os = osName.lowercase()
        return when {
            os.contains("win") -> Path.of(env("APPDATA")?.takeIf { it.isNotBlank() } ?: "$home/AppData/Roaming", APP)
            os.contains("mac") -> Path.of(home, "Library", "Application Support", APP)
            else -> Path.of(env("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() } ?: "$home/.config", APP)
        }
    }
}
