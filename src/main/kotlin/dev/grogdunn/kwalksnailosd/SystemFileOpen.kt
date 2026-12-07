package dev.grogdunn.kwalksnailosd

import java.awt.Desktop
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

sealed interface OpenFileResult {
    data object Opened : OpenFileResult
    data class Missing(val path: Path) : OpenFileResult
    data class Failed(val path: Path, val reason: String?) : OpenFileResult
}

/**
 * Opens [path] with the desktop editor or viewer, falling back to the platform
 * file-open command (`xdg-open`, `open`, or `cmd /c start`).
 */
fun openInSystemEditor(
    path: Path,
    osName: String = System.getProperty("os.name").orEmpty(),
    desktop: Desktop? = if (Desktop.isDesktopSupported()) Desktop.getDesktop() else null,
    runCommand: (List<String>) -> Boolean = ::runOpenCommand,
): OpenFileResult {
    if (!Files.exists(path)) return OpenFileResult.Missing(path)
    val file = path.toFile()
    val errors = mutableListOf<String>()
    if (desktop != null) {
        tryOpenDesktop(desktop, file)?.let { return OpenFileResult.Opened }
            ?: desktop.let { errors += "Desktop could not open the file" }
    }
    val command = fallbackOpenCommand(osName, path)
    return try {
        if (runCommand(command)) OpenFileResult.Opened
        else OpenFileResult.Failed(path, (errors + "Command failed: ${command.joinToString(" ")}").joinToString("; "))
    } catch (exception: Exception) {
        OpenFileResult.Failed(path, exception.message ?: exception.javaClass.simpleName)
    }
}

internal fun fallbackOpenCommand(osName: String, path: Path): List<String> {
    val absolute = path.toAbsolutePath().normalize().toString()
    val os = osName.lowercase()
    return when {
        os.contains("win") -> listOf("cmd", "/c", "start", "", absolute)
        os.contains("mac") -> listOf("open", absolute)
        else -> listOf("xdg-open", absolute)
    }
}

private fun tryOpenDesktop(desktop: Desktop, file: File): Unit? = try {
    when {
        desktop.isSupported(Desktop.Action.EDIT) -> desktop.edit(file)
        desktop.isSupported(Desktop.Action.OPEN) -> desktop.open(file)
        else -> return null
    }
} catch (_: Exception) {
    try {
        if (desktop.isSupported(Desktop.Action.OPEN)) desktop.open(file) else return null
    } catch (_: Exception) {
        null
    }
}

private fun runOpenCommand(command: List<String>): Boolean = try {
    ProcessBuilder(command)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
        .waitFor() == 0
} catch (_: Exception) {
    false
}
