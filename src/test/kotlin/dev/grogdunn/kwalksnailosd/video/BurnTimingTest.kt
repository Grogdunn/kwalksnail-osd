package dev.grogdunn.kwalksnailosd.video

import kotlin.test.Test
import kotlin.test.assertEquals

class BurnTimingTest {
    @Test
    fun finishedLineShowsFramesSecondsAndFps() {
        assertEquals(
            "Burn finished: flight_with_osd.mp4 — 4822 frames in 15.3 s (315 fps), path: cuda overlay + hevc_nvenc",
            finishedLine("Burn", "flight_with_osd.mp4", 4822, 15_300_000_000L, "cuda overlay + hevc_nvenc"),
        )
    }

    @Test
    fun stoppedLinesNameTheOutcome() {
        assertEquals("Burn cancelled: a.mp4 after 2.0 s", stoppedLine("Burn", "cancelled", "a.mp4", 2_000_000_000L))
        assertEquals("OSD export failed: a.mov after 0.4 s", stoppedLine("OSD export", "failed", "a.mov", 400_000_000L))
    }

    @Test
    fun zeroElapsedTimeDoesNotDivideByZero() {
        assertEquals(
            "Burn finished: a.mp4 — 3 frames in 0.0 s (0 fps), path: cpu overlay + libopenh264",
            finishedLine("Burn", "a.mp4", 3, 0L, "cpu overlay + libopenh264"),
        )
    }
}
