package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.font.FontParser
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import io.github.oshai.kotlinlogging.KotlinLogging
import java.io.IOException
import java.net.JarURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

object BundledFonts {
    const val RESOURCE_ROOT = "fonts/sneaky-fpv"

    private val logger = KotlinLogging.logger {}

    /** Copies the bundled packs (from files.txt) plus LICENCE.txt and README.txt into [directory] and returns one LibraryFont per pack. */
    fun load(directory: Path, fontParser: FontParser = FontParser()): List<LibraryFont> {
        val entries = try {
            readIndex()
        } catch (exception: Exception) {
            logger.warn(exception) { "Could not read bundled fonts from $RESOURCE_ROOT" }
            return emptyList()
        }
        val root = try {
            directory.toAbsolutePath().normalize()
        } catch (exception: Exception) {
            logger.warn(exception) { "Could not use bundled font directory $directory" }
            return emptyList()
        }
        entries.forEach { relative ->
            try {
                copyIfNeeded(root, relative)
            } catch (exception: Exception) {
                logger.warn(exception) { "Could not copy bundled font file $relative" }
            }
        }
        return entries.filter { '/' in it }
            .map { it.substringBefore('/') }
            .distinct()
            .mapNotNull { folder ->
                try {
                    libraryFont(root, folder, entries, fontParser)
                } catch (exception: Exception) {
                    logger.warn(exception) { "Could not load bundled font pack $folder" }
                    null
                }
            }
    }

    fun licenceText(): String {
        val stream = resource("LICENCE.txt") ?: throw IOException("Missing $RESOURCE_ROOT/LICENCE.txt")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun readIndex(): List<String> {
        val stream = resource("files.txt") ?: throw IOException("Missing $RESOURCE_ROOT/files.txt")
        return stream.bufferedReader(Charsets.UTF_8).use { reader ->
            reader.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    private fun copyIfNeeded(root: Path, relative: String) {
        val target = safeTarget(root, relative) ?: return
        val url = resourceUrl(relative) ?: throw IOException("Missing bundled resource $relative")
        val length = resourceLength(url)
        if (length >= 0 && Files.isRegularFile(target) && Files.size(target) == length) return
        target.parent?.let(Files::createDirectories)
        url.openStream().use { input -> Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING) }
    }

    private fun safeTarget(root: Path, relative: String): Path? {
        val target = try {
            val relativePath = Path.of(relative.replace('\\', '/'))
            if (relativePath.isAbsolute) null else root.resolve(relativePath).normalize()
        } catch (exception: Exception) {
            logger.warn(exception) { "Rejected bundled font path $relative" }
            return null
        }
        if (target == null || !target.startsWith(root)) {
            logger.warn { "Rejected bundled font path $relative" }
            return null
        }
        return target
    }

    private fun libraryFont(
        root: Path,
        folder: String,
        entries: List<String>,
        fontParser: FontParser,
    ): LibraryFont? {
        val pngs = entries.filter { entry ->
            entry.startsWith("$folder/") && entry.substringAfterLast('.').equals("png", ignoreCase = true)
        }
        val variants = pngs.mapNotNull { relative ->
            val path = safeTarget(root, relative) ?: return@mapNotNull null
            if (!Files.isRegularFile(path)) return@mapNotNull null
            pngCharacterSize(path, fontParser)?.let { size -> size to path }
        }.toMap()
        if (variants.isEmpty()) return null
        val rest = folder.removePrefix("SNEAKY_FPV_WS_")
        val token = rest.substringBefore('_')
        val family = rest.substringAfter('_', "").ifEmpty { token }
        return LibraryFont(
            id = "sneaky-fpv-" + slug("$token-$family"),
            name = "$family (SNEAKY_FPV)",
            fcFirmware = detectFcFirmware(folder, null),
            variants = variants,
            bundled = true,
        )
    }

    private fun resource(relative: String) =
        javaClass.classLoader.getResourceAsStream("$RESOURCE_ROOT/$relative")

    private fun resourceUrl(relative: String): URL? =
        javaClass.classLoader.getResource("$RESOURCE_ROOT/$relative")

    private fun resourceLength(url: URL): Long {
        val connection = url.openConnection()
        val reported = connection.contentLengthLong
        if (reported >= 0) return reported
        return (connection as? JarURLConnection)?.jarEntry?.size ?: -1
    }
}
