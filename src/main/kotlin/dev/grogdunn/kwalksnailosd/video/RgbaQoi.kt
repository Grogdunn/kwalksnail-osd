package dev.grogdunn.kwalksnailosd.video

import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import java.nio.file.Files
import java.nio.file.Path

/**
 * QOI, using only the RGBA and run-length opcodes. An OSD layer is almost all transparent
 * pixels, and a run stores 62 of those in one byte. FFmpeg's image demuxer reads `.qoi`
 * the same way it reads PNG, including per-file duration in an ffconcat script.
 */
fun writeRgbaQoi(image: BufferedImage, path: Path) {
    Files.newOutputStream(path).use { output ->
        output.write(encodeRgbaQoi(argbPixels(image), image.width, image.height))
    }
}

internal fun encodeRgbaQoi(pixels: IntArray, width: Int, height: Int): ByteArray {
    val count = width * height
    var buffer = ByteArray(count / 16 + 64)
    buffer[0] = 'q'.code.toByte()
    buffer[1] = 'o'.code.toByte()
    buffer[2] = 'i'.code.toByte()
    buffer[3] = 'f'.code.toByte()
    putInt(buffer, 4, width)
    putInt(buffer, 8, height)
    buffer[12] = 4
    buffer[13] = 0
    var at = 14
    var previous = 0xFF000000.toInt()
    var run = 0
    for (index in 0 until count) {
        val pixel = pixels[index]
        if (pixel == previous) {
            run++
            if (run == 62) {
                buffer = ensure(buffer, at + 1)
                buffer[at++] = (0b11000000 or (run - 1)).toByte()
                run = 0
            }
        } else {
            if (run > 0) {
                buffer = ensure(buffer, at + 1)
                buffer[at++] = (0b11000000 or (run - 1)).toByte()
                run = 0
            }
            buffer = ensure(buffer, at + 5)
            buffer[at++] = 0xFF.toByte()
            buffer[at++] = (pixel ushr 16).toByte()
            buffer[at++] = (pixel ushr 8).toByte()
            buffer[at++] = pixel.toByte()
            buffer[at++] = (pixel ushr 24).toByte()
            previous = pixel
        }
    }
    if (run > 0) {
        buffer = ensure(buffer, at + 1)
        buffer[at++] = (0b11000000 or (run - 1)).toByte()
    }
    buffer = ensure(buffer, at + 8)
    buffer[at + 7] = 1
    return buffer.copyOf(at + 8)
}

private fun argbPixels(image: BufferedImage): IntArray {
    val buffer = image.raster.dataBuffer
    if (image.type == BufferedImage.TYPE_INT_ARGB && buffer is DataBufferInt && buffer.numBanks == 1) {
        val bank = buffer.data
        if (buffer.offset == 0 && bank.size >= image.width * image.height) return bank
    }
    return image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
}

private fun ensure(buffer: ByteArray, needed: Int): ByteArray {
    if (needed <= buffer.size) return buffer
    return buffer.copyOf(maxOf(buffer.size * 2, needed))
}

private fun putInt(buffer: ByteArray, offset: Int, value: Int) {
    buffer[offset] = (value ushr 24).toByte()
    buffer[offset + 1] = (value ushr 16).toByte()
    buffer[offset + 2] = (value ushr 8).toByte()
    buffer[offset + 3] = value.toByte()
}
