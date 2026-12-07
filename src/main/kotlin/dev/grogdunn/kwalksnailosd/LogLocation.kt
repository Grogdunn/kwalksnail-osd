package dev.grogdunn.kwalksnailosd

import java.nio.file.Files
import java.nio.file.Path

/**
 * Directory for the rolling application log file.
 *
 * Packaged (jpackage) builds try a `logs` folder next to the launcher or in the
 * install root; if that location is not writable (Program Files, /Applications, /opt)
 * the log goes to a per-user folder.
 */
object LogLocation {
    const val FILE_NAME = "kwalksnail-osd.log"
    const val DIRECTORY_PROPERTY = "kwalksnail.log.dir"

    @Volatile
    private var installed: Path? = null

    fun directory(): Path = installed ?: resolveLogDirectory().also { installed = it }

    fun file(): Path = directory().resolve(FILE_NAME)

    /** Resolves the directory, creates it, and publishes it for logback before any logger starts. */
    @Synchronized
    fun install(
        jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
        codeLocation: Path? = codeSourceLocation(),
        osName: String = System.getProperty("os.name").orEmpty(),
        env: (String) -> String? = System::getenv,
        home: String = System.getProperty("user.home").orEmpty(),
        canWrite: (Path) -> Boolean = ::directoryIsWritable,
    ): Path {
        installed?.let { return it }
        val directory = resolveLogDirectory(jpackageAppPath, codeLocation, osName, env, home, canWrite)
        Files.createDirectories(directory)
        System.setProperty(DIRECTORY_PROPERTY, directory.toAbsolutePath().toString())
        installed = directory
        return directory
    }
}

internal fun resolveLogDirectory(
    jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
    codeLocation: Path? = codeSourceLocation(),
    osName: String = System.getProperty("os.name").orEmpty(),
    env: (String) -> String? = System::getenv,
    home: String = System.getProperty("user.home").orEmpty(),
    canWrite: (Path) -> Boolean = ::directoryIsWritable,
): Path {
    for (candidate in installLogCandidates(jpackageAppPath, codeLocation)) {
        if (canWrite(candidate)) return candidate
    }
    return userLogDirectory(osName, env, home)
}

internal fun installLogCandidates(jpackageAppPath: String?, codeLocation: Path?): List<Path> {
    val roots = linkedSetOf<Path>()
    jpackageAppPath?.takeIf { it.isNotBlank() }?.let { addJpackageRoots(Path.of(it), roots) }
    codeLocation?.let { addCodeLocationRoots(it, roots) }
    return roots.map { it.resolve("logs") }
}

internal fun userLogDirectory(
    osName: String,
    env: (String) -> String? = System::getenv,
    home: String = System.getProperty("user.home").orEmpty(),
): Path {
    val os = osName.lowercase()
    return when {
        os.contains("win") -> Path.of(env("APPDATA")?.takeIf { it.isNotBlank() } ?: Path.of(home, "AppData", "Roaming").toString(), "kwalksnail-osd", "logs")
        os.contains("mac") -> Path.of(home, "Library", "Logs", "kwalksnail-osd")
        else -> Path.of(home, ".kwalksnail-osd", "logs")
    }
}

internal fun directoryIsWritable(directory: Path): Boolean = try {
    Files.createDirectories(directory)
    val probe = Files.createTempFile(directory, ".write-test", ".tmp")
    Files.deleteIfExists(probe)
    true
} catch (_: Exception) {
    false
}

internal fun codeSourceLocation(): Path? = try {
    val url = LogLocation::class.java.protectionDomain.codeSource?.location ?: return null
    locationDirectory(Path.of(url.toURI()))
} catch (_: Exception) {
    null
}

/** Parent folder of a jar or class file; otherwise [path] itself. Works even if the file is not on disk. */
internal fun locationDirectory(path: Path): Path {
    val name = path.fileName?.toString().orEmpty()
    val looksLikeFile = name.endsWith(".jar", ignoreCase = true) || name.endsWith(".class", ignoreCase = true) || Files.isRegularFile(path)
    return if (looksLikeFile) path.parent ?: path else path
}

private fun addJpackageRoots(launcher: Path, roots: MutableSet<Path>) {
    val exeDir = launcher.parent ?: return
    roots.add(exeDir)
    val name = exeDir.fileName?.toString().orEmpty()
    if (name.equals("bin", ignoreCase = true)) {
        exeDir.parent?.let { roots.add(it) }
    }
    if (name.equals("MacOS", ignoreCase = true)) {
        val contents = exeDir.parent
        if (contents?.fileName?.toString() == "Contents") {
            roots.add(contents)
        }
    }
}

private fun addCodeLocationRoots(codeLocation: Path, roots: MutableSet<Path>) {
    val dir = locationDirectory(codeLocation)
    if (!dir.fileName.toString().equals("app", ignoreCase = true)) return
    roots.add(dir)
    val parent = dir.parent ?: return
    if (parent.fileName?.toString() == "Contents") {
        roots.add(parent)
        val macOs = parent.resolve("MacOS")
        if (Files.isDirectory(macOs)) roots.add(macOs)
    } else {
        roots.add(parent)
        val bin = parent.resolve("bin")
        if (Files.isDirectory(bin)) roots.add(bin)
    }
}
