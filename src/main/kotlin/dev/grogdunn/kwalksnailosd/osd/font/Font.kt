package dev.grogdunn.kwalksnailosd.osd.font

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

data class Font(
    val filePath: Path,
    val characterCount: Int,
    val characterSize: CharacterSize,
    val fontType: FontType,
    val characters: List<BufferedImage>
) {
    // Body property, not a constructor one: stays out of equals/hashCode/copy. Burn and preview can read it concurrently.
    private val resizedCharacters = ConcurrentHashMap<CharacterSize, List<BufferedImage>>()

    fun getCharacter(index: Int, targetSize: CharacterSize = characterSize): BufferedImage? {
        if (index !in characters.indices) return null
        if (targetSize.width == characterSize.width && targetSize.height == characterSize.height) {
            return characters[index]
        }
        return resizedCharacters.computeIfAbsent(targetSize) { size ->
            characters.map { resizeImage(it, size.width, size.height) }
        }[index]
    }

    private fun resizeImage(original: BufferedImage, targetWidth: Int, targetHeight: Int): BufferedImage {
        val resized = BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB)
        val g2d = resized.createGraphics()
        try {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g2d.drawImage(original, 0, 0, targetWidth, targetHeight, null)
        } finally {
            g2d.dispose()
        }
        return resized
    }
}
