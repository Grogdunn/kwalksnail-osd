package dev.grogdunn.kwalksnailosd

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PathDisplayTest {
    @Test
    fun rootPathUsesItsOwnStringWhenFileNameIsNull() {
        val root = Path.of("/")
        assertNull(root.fileName)
        assertEquals("/", root.displayName())
        assertEquals(root.toString(), root.displayName())
    }

    @Test
    fun namedPathUsesTheFileName() {
        assertEquals("Avatar0001.mp4", Path.of("/DVR/Avatar0001.mp4").displayName())
    }
}
