package dev.grogdunn.kwalksnailosd

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PreviewLayoutTest {
    @Test
    fun shortFolderWindowFitsTimelineAndFontTitleAboveTheExportBar() {
        val viewport = 578.dp
        val listMax = clipListMaxHeight(viewport)
        val source = ClipListSourceChrome + listMax
        val preview = constrainedPreviewHeight(viewport, source, loaded = true)
        val occupied = PreviewColumnTopPadding + source + PreviewSectionGap + preview +
            PreviewFrameControlsReserve + PreviewFontHeaderReserve
        assertTrue(listMax < ClipListMaxCap, "a short window must shrink the clip list, was $listMax")
        assertTrue(preview >= PreviewMinHeight, "preview $preview")
        assertTrue(occupied <= viewport, "occupied $occupied viewport $viewport preview $preview")
    }

    @Test
    fun singleFileKeepsThePreferredPreview() {
        val viewport = 778.dp
        val preview = constrainedPreviewHeight(viewport, 140.dp, loaded = true)
        assertEquals(viewport * PreviewPreferredLoadedFraction, preview)
    }

    @Test
    fun tallSourceShrinksThePreviewInsteadOfCoveringTheFrameRow() {
        val viewport = 778.dp
        val source = 300.dp
        val preview = constrainedPreviewHeight(viewport, source, loaded = true)
        val occupied = PreviewColumnTopPadding + source + PreviewSectionGap + preview +
            PreviewFrameControlsReserve + PreviewFontHeaderReserve
        assertTrue(preview < viewport * PreviewPreferredLoadedFraction, "preview $preview should shrink")
        assertTrue(occupied <= viewport, "occupied $occupied viewport $viewport")
    }

    @Test
    fun emptyWindowKeepsThePlaceholderPreview() {
        val viewport = 700.dp
        assertEquals(viewport * PreviewPreferredEmptyFraction, constrainedPreviewHeight(viewport, 400.dp, loaded = false))
    }
}
