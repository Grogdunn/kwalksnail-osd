package dev.grogdunn.kwalksnailosd.video

import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame

class PreviewSamplerTest {
    @Test
    fun firstFrameAndEveryHundredthReachThePreview() {
        val seen = mutableListOf<Int>()
        val sampler = PreviewSampler({ frameIndex, _ -> seen += frameIndex })
        for (index in 0 until 250) {
            sampler.offer(index, BufferedImage(16, 9, BufferedImage.TYPE_3BYTE_BGR))
        }
        assertEquals(listOf(0, 100, 200), seen)
    }

    @Test
    fun previewIsADownscaledCopy() {
        val received = mutableListOf<BufferedImage>()
        val source = BufferedImage(3840, 2160, BufferedImage.TYPE_3BYTE_BGR)
        PreviewSampler({ _, image -> received += image }).offer(0, source)
        assertEquals(960 to 540, received.single().width to received.single().height)

        val small = BufferedImage(320, 180, BufferedImage.TYPE_3BYTE_BGR)
        PreviewSampler({ _, image -> received += image }, everyFrames = 5).offer(5, small)
        assertEquals(320 to 180, received.last().width to received.last().height)
        assertNotSame(small, received.last())
    }

    @Test
    fun intervalMustBePositive() {
        assertFailsWith<IllegalArgumentException> { PreviewSampler({ _, _ -> }, everyFrames = 0) }
    }
}
