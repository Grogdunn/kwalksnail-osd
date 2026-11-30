package dev.grogdunn.kwalksnailosd.video

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OutputResolutionTest {
    @Test
    fun targetKeepsTheAspectRatioWithEvenWidth() {
        assertEquals(VideoSize(1280, 720), OutputResolution.P720.targetSize(1920, 1080))
        assertEquals(VideoSize(3840, 2160), OutputResolution.P2160.targetSize(1920, 1080))
        assertEquals(VideoSize(1920, 1440), OutputResolution.P1440.targetSize(1440, 1080))
        assertEquals(VideoSize(962, 720), OutputResolution.P720.targetSize(1281, 959))
    }

    @Test
    fun originalOrSameHeightMeansNoScaling() {
        assertNull(OutputResolution.Original.targetSize(1920, 1080))
        assertNull(OutputResolution.P1080.targetSize(1920, 1080))
        assertNull(OutputResolution.P720.targetSize(0, 0))
    }

    @Test
    fun autoBitrateFollowsTheSourceAndOutputPixels() {
        val hd = VideoSize(1920, 1080)
        assertEquals(30, autoBitrateMbps(30_000_000, hd, hd))
        assertEquals(14, autoBitrateMbps(30_000_000, hd, VideoSize(1280, 720)))
        assertEquals(80, autoBitrateMbps(30_000_000, hd, VideoSize(3840, 2160)))
        assertEquals(DEFAULT_BITRATE_MBPS, autoBitrateMbps(null, hd, hd))
        assertEquals(1, autoBitrateMbps(100, hd, hd))
    }
}
