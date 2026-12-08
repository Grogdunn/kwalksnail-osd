package dev.grogdunn.kwalksnailosd

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ByteSizeTest {
    @Test
    fun smallSizesStayInBytesAndLargeOnesGetAUnit() {
        assertEquals("0 B", formatByteSize(0))
        assertEquals("1023 B", formatByteSize(1023))
        assertTrue(formatByteSize(5L * 1024 * 1024).endsWith(" MB"))
        assertTrue(formatByteSize(Long.MAX_VALUE).endsWith(" TB"))
    }
}
