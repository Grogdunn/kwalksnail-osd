package dev.grogdunn.kwalksnailosd

import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenPathsTest {
    @Test
    fun droppedFolderOpensAsClipList() {
        val folder = createTempDirectory("drop-folder")
        AppStateHolder().use { holder ->
            holder.openPaths(listOf(folder))
            holder.awaitScan()
            assertEquals(folder, holder.state.clipList?.folder)
            assertNull(holder.state.uiError)
        }
    }

    @Test
    fun droppedFontAndCompanionsAreSelected() {
        val folder = createTempDirectory("drop-files")
        val font = folder.resolve("font.png").also { it.writeText("x") }
        val osd = folder.resolve("Avatar0001.osd").also { it.writeText("x") }
        AppStateHolder().use { holder ->
            holder.openPaths(listOf(font, osd))
            assertEquals(font, holder.state.selectedFont)
            assertEquals(osd, holder.state.selectedOsd)
        }
    }

    @Test
    fun missingAndUnsupportedPathsAreReportedInTheStatusBar() {
        val folder = createTempDirectory("drop-bad")
        val notes = folder.resolve("notes.txt").also { it.writeText("x") }
        val missing = folder.resolve("gone.mp4")
        AppStateHolder().use { holder ->
            holder.openPaths(listOf(notes, missing))
            val error = assertNotNull(holder.state.uiError)
            assertTrue("notes.txt" in error, error)
            assertTrue(missing.toString() in error, error)
            assertNull(holder.state.selectedMp4)
        }
    }

    @Test
    fun typedPathIsParsedAndBlankInputIsReported() {
        val folder = createTempDirectory("typed")
        AppStateHolder().use { holder ->
            holder.openTypedPath("   ")
            assertNotNull(holder.state.uiError)

            holder.openTypedPath("\"$folder\"")
            holder.awaitScan()
            assertEquals(folder, holder.state.clipList?.folder)
            assertNull(holder.state.uiError)
        }
    }

    @Test
    fun uiExceptionResetsToACleanStateShowsTheErrorAndCanBeDismissed() {
        val folder = createTempDirectory("crash")
        AppStateHolder().use { holder ->
            holder.openPaths(listOf(folder))
            holder.awaitScan()
            holder.onUiException(IllegalStateException("boom"))
            assertNull(holder.state.clipList)
            assertTrue(holder.state.uiError?.contains("boom") == true)
            holder.dismissUiError()
            assertNull(holder.state.uiError)
        }
    }

    @Test
    fun folderChooserListsOnlyMp4Files() {
        val folder = createTempDirectory("chooser")
        folder.resolve("b.MP4").writeText("x")
        folder.resolve("a.mp4").writeText("x")
        folder.resolve("a.osd").writeText("x")
        folder.resolve("sub.mp4").toFile().mkdir()
        assertEquals(listOf("a.mp4", "b.MP4"), videosIn(folder))
    }
}
