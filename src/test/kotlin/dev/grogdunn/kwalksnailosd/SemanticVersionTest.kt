package dev.grogdunn.kwalksnailosd

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SemanticVersionTest {
    @Test
    fun leadingVAndMissingPartsParseAsTheSameCoreVersion() {
        assertEquals(parseSemanticVersion("1.4.0"), parseSemanticVersion("v1.4.0"))
        assertEquals(parseSemanticVersion("1.4.0"), parseSemanticVersion("V1.4"))
        assertEquals(SemanticVersion(1, 4, 0), parseSemanticVersion("1.4.0"))
    }

    @Test
    fun multiDigitMinorVersionsCompareNumerically() {
        assertTrue(isNewerVersion("1.10.0", "1.4.0"))
        assertTrue(isNewerVersion("v1.10.0", "v1.4.0"))
        assertFalse(isNewerVersion("1.4.0", "1.10.0"))
        assertTrue(parseSemanticVersion("1.10.0")!! > parseSemanticVersion("1.4.0")!!)
    }

    @Test
    fun equalVersionsAreNotNewer() {
        assertFalse(isNewerVersion("1.4.0", "1.4.0"))
        assertFalse(isNewerVersion("v1.4.0", "1.4.0"))
        assertFalse(isNewerVersion("1.4", "1.4.0"))
    }

    @Test
    fun patchAndMajorBumpsAreDetected() {
        assertTrue(isNewerVersion("1.4.1", "1.4.0"))
        assertTrue(isNewerVersion("2.0.0", "1.99.99"))
        assertFalse(isNewerVersion("1.3.9", "1.4.0"))
    }

    @Test
    fun preReleaseSuffixesSortBeforeTheFinalRelease() {
        assertTrue(isNewerVersion("1.4.0", "1.4.0-rc.1"))
        assertFalse(isNewerVersion("1.4.0-rc.1", "1.4.0"))
        assertTrue(isNewerVersion("1.4.0-rc.2", "1.4.0-rc.1"))
        assertTrue(isNewerVersion("1.4.0-beta", "1.4.0-alpha"))
        assertTrue(isNewerVersion("1.4.1-alpha", "1.4.0"))
        assertTrue(parseSemanticVersion("1.4.0-1")!! < parseSemanticVersion("1.4.0-alpha")!!)
    }

    @Test
    fun buildMetadataIsIgnored() {
        assertEquals(parseSemanticVersion("1.4.0"), parseSemanticVersion("1.4.0+build.7"))
        assertFalse(isNewerVersion("1.4.0+exp.sha", "1.4.0"))
    }

    @Test
    fun unreadableVersionsNeverCountAsNewer() {
        assertNull(parseSemanticVersion(""))
        assertNull(parseSemanticVersion("latest"))
        assertNull(parseSemanticVersion("1.4.0.1"))
        assertNull(parseSemanticVersion("1..0"))
        assertFalse(isNewerVersion("not-a-version", "1.4.0"))
        assertFalse(isNewerVersion("1.5.0", "dev"))
    }

    @Test
    fun displayVersionStripsALeadingV() {
        assertEquals("1.4.0", displayVersion("v1.4.0"))
        assertEquals("1.4.0", displayVersion("1.4.0"))
    }
}
