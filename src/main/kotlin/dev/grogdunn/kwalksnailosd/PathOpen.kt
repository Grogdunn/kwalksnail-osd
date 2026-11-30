package dev.grogdunn.kwalksnailosd

import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.io.File
import java.net.URI
import java.nio.file.InvalidPathException
import java.nio.file.Path
import kotlin.io.path.extension

data class DroppedPath(val path: Path, val directory: Boolean)

sealed interface PathOpenAction {
    data class SingleFile(val path: Path) : PathOpenAction
    data class Batch(val paths: List<Path>) : PathOpenAction
    data class Folder(val path: Path) : PathOpenAction
    data class Font(val path: Path) : PathOpenAction
    data class Unsupported(val paths: List<Path>) : PathOpenAction
}

fun routeDroppedPaths(items: List<DroppedPath>): List<PathOpenAction> {
    val directories = items.filter { it.directory }.map { it.path }
    val files = items.filterNot { it.directory }.map { it.path }
    val mp4s = files.withExtension("mp4")
    val companions = files.withExtension("osd") + files.withExtension("srt")
    val pngs = files.withExtension("png")
    val unsupported = files.filter { it !in mp4s && it !in companions && it !in pngs }.toMutableList()

    val actions = mutableListOf<PathOpenAction>()
    pngs.firstOrNull()?.let { actions += PathOpenAction.Font(it) }
    unsupported += pngs.drop(1)
    when {
        mp4s.size > 1 -> {
            actions += PathOpenAction.Batch(mp4s)
            unsupported += directories
        }
        mp4s.size == 1 -> {
            actions += PathOpenAction.SingleFile(mp4s.single())
            companions.forEach { actions += PathOpenAction.SingleFile(it) }
            unsupported += directories
        }
        directories.isNotEmpty() -> {
            actions += PathOpenAction.Folder(directories.first())
            unsupported += directories.drop(1)
            unsupported += companions
        }
        else -> companions.forEach { actions += PathOpenAction.SingleFile(it) }
    }
    if (unsupported.isNotEmpty()) actions += PathOpenAction.Unsupported(unsupported)
    return actions
}

fun parsePastedPaths(text: String): List<Path> =
    text.lineSequence()
        .map { stripSurroundingQuotes(it.trim()) }
        .filter { it.isNotEmpty() }
        .mapNotNull { token ->
            try {
                Path.of(decodePathToken(token))
            } catch (_: InvalidPathException) {
                null
            }
        }
        .toList()

fun pathsFromTransferable(transferable: Transferable): List<Path> {
    val files = readFlavor(transferable, DataFlavor.javaFileListFlavor) as? List<*>
    val paths = files?.mapNotNull { (it as? File)?.toPath() }.orEmpty()
    if (paths.isNotEmpty()) return paths
    val text = readFlavor(transferable, DataFlavor.stringFlavor) as? String ?: return emptyList()
    return parsePastedPaths(text)
}

private fun readFlavor(transferable: Transferable, flavor: DataFlavor): Any? =
    try {
        if (transferable.isDataFlavorSupported(flavor)) transferable.getTransferData(flavor) else null
    } catch (_: Exception) {
        null
    }

internal fun stripSurroundingQuotes(value: String): String {
    if (value.length < 2) return value
    val quoted = (value.first() == '"' && value.last() == '"') || (value.first() == '\'' && value.last() == '\'')
    return if (quoted) value.substring(1, value.length - 1).trim() else value
}

internal fun decodePathToken(token: String): String {
    if (!token.startsWith("file:", ignoreCase = true)) return token
    val path = try {
        URI(token.replace('\\', '/').replace(" ", "%20")).path
    } catch (_: Exception) {
        null
    } ?: return token
    return WINDOWS_DRIVE_PATH.matchEntire(path)?.groupValues?.get(1) ?: path.ifEmpty { token }
}

private fun List<Path>.withExtension(extension: String): List<Path> =
    filter { it.extension.equals(extension, ignoreCase = true) }

private val WINDOWS_DRIVE_PATH = Regex("^/([A-Za-z]:/.*)$")
