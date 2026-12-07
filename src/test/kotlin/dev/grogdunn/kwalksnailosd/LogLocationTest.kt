package dev.grogdunn.kwalksnailosd

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LogLocationTest {
    private val home = Path.of("/home", "pilot").toString()
    private val env: (String) -> String? = { null }

    @Test
    fun userLogDirectoryFollowsEachPlatform() {
        assertEquals(Path.of(home, ".kwalksnail-osd", "logs"), userLogDirectory("Linux", env, home))
        assertEquals(Path.of(home, "Library", "Logs", "kwalksnail-osd"), userLogDirectory("Mac OS X", env, home))
        assertEquals(Path.of(home, "AppData", "Roaming", "kwalksnail-osd", "logs"), userLogDirectory("Windows 11", env, home))
        assertEquals(
            Path.of("D:", "Data", "kwalksnail-osd", "logs"),
            userLogDirectory("Windows 10", { if (it == "APPDATA") Path.of("D:", "Data").toString() else null }, home),
        )
    }

    @Test
    fun linuxJpackageUsesInstallRootWhenWritable() {
        val launcher = Path.of("/opt", "kwalksnail-osd", "bin", "kwalksnail-osd")
        val chosen = resolveLogDirectory(
            jpackageAppPath = launcher.toString(),
            codeLocation = Path.of("/opt", "kwalksnail-osd", "app", "kwalksnail-osd.jar"),
            osName = "Linux",
            env = env,
            home = home,
            canWrite = { it == Path.of("/opt", "kwalksnail-osd", "logs") },
        )
        assertEquals(Path.of("/opt", "kwalksnail-osd", "logs"), chosen)
    }

    @Test
    fun unwritableInstallDirFallsBackToTheUserFolder() {
        val install = Path.of("C:", "Program Files", "kwalksnail-osd")
        val appData = Path.of("C:", "Users", "pilot", "AppData", "Roaming")
        val chosen = resolveLogDirectory(
            jpackageAppPath = install.resolve("kwalksnail-osd.exe").toString(),
            codeLocation = install.resolve("app").resolve("app.jar"),
            osName = "Windows 11",
            env = { if (it == "APPDATA") appData.toString() else null },
            home = Path.of("C:", "Users", "pilot").toString(),
            canWrite = { false },
        )
        assertEquals(appData.resolve("kwalksnail-osd").resolve("logs"), chosen)
    }

    @Test
    fun macosDoesNotOfferTheFolderThatContainsTheAppBundle() {
        val app = Path.of("/Applications", "kwalksnail-osd.app")
        val launcher = app.resolve("Contents").resolve("MacOS").resolve("kwalksnail-osd")
        val candidates = installLogCandidates(launcher.toString(), app.resolve("Contents").resolve("app").resolve("app.jar"))
        val roots = candidates.map { it.parent }
        assertTrue(app.resolve("Contents").resolve("MacOS") in roots)
        assertTrue(app.resolve("Contents") in roots)
        assertFalse(Path.of("/Applications") in roots)
        assertFalse(app in roots)

        val chosen = resolveLogDirectory(
            jpackageAppPath = launcher.toString(),
            codeLocation = app.resolve("Contents").resolve("app").resolve("app.jar"),
            osName = "Mac OS X",
            env = env,
            home = home,
            canWrite = { false },
        )
        assertEquals(Path.of(home, "Library", "Logs", "kwalksnail-osd"), chosen)
    }

    @Test
    fun gradleBuildOutputIsNotTreatedAsAnInstallDir() {
        val chosen = resolveLogDirectory(
            jpackageAppPath = null,
            codeLocation = Path.of("/workspace", "kwalksnail-osd", "build", "classes", "kotlin", "main"),
            osName = "Linux",
            env = env,
            home = home,
            canWrite = { true },
        )
        assertEquals(Path.of(home, ".kwalksnail-osd", "logs"), chosen)
    }

    @Test
    fun portableWindowsInstallUsesAWritableFolderNextToTheExe() {
        val install = Path.of("D:", "Tools", "kwalksnail-osd")
        val chosen = resolveLogDirectory(
            jpackageAppPath = install.resolve("kwalksnail-osd.exe").toString(),
            codeLocation = install.resolve("app").resolve("app.jar"),
            osName = "Windows 11",
            env = env,
            home = home,
            canWrite = { it == install.resolve("logs") },
        )
        assertEquals(install.resolve("logs"), chosen)
    }
}
