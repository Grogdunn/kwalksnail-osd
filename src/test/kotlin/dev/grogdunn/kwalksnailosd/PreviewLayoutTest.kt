package dev.grogdunn.kwalksnailosd

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PreviewLayoutTest {
    @Test
    fun compactWindowStartsWithTheClipListCollapsed() {
        assertTrue(!clipListStartsExpanded(700.dp))
        assertTrue(!clipListStartsExpanded(799.dp))
        assertTrue(clipListStartsExpanded(800.dp))
        assertTrue(clipListStartsExpanded(900.dp))
    }

    @Test
    fun expandedClipListIsAboutTwoAndAHalfRows() {
        val cap = clipListMaxHeight()
        assertEquals(ClipListRowCap, cap)
        assertTrue(cap >= ClipRowHeight * 2f, "cap $cap")
        assertTrue(cap <= ClipRowHeight * 3f, "cap $cap")
    }

    @Test
    fun shortFolderWindowGivesThePreviewTheRemainingSpace() {
        val viewport = 578.dp
        val contentWidth = 820.dp
        val source = 160.dp
        val preview = constrainedPreviewHeight(viewport, source, loaded = true, contentWidth = contentWidth)
        val available = viewport - PreviewColumnTopPadding - source - PreviewSectionGap - PreviewFrameControlsReserve
        assertEquals(available.value, preview.value, 0.5f)
        assertTrue(preview >= PreviewMinHeight, "preview $preview")
        val occupied = PreviewColumnTopPadding + source + PreviewSectionGap + preview + PreviewFrameControlsReserve
        assertTrue(occupied <= viewport + 0.5.dp, "occupied $occupied viewport $viewport")
    }

    @Test
    fun expandedListOnAShortWindowKeepsThePreviewAtLeast200() {
        val viewport = 578.dp
        val source = 160.dp + ClipListRowCap
        val preview = constrainedPreviewHeight(viewport, source, loaded = true, contentWidth = 820.dp)
        assertTrue(preview >= 200.dp, "preview $preview")
        val occupied = PreviewColumnTopPadding + source + PreviewSectionGap + preview + PreviewFrameControlsReserve
        assertTrue(occupied <= viewport + 0.5.dp, "occupied $occupied")
    }

    @Test
    fun wideWindowCapsThePreviewAtSixteenByNine() {
        val contentWidth = 1060.dp
        val preview = constrainedPreviewHeight(900.dp, 120.dp, loaded = true, contentWidth = contentWidth)
        assertEquals((contentWidth * (9f / 16f)).value, preview.value, 0.5f)
    }

    @Test
    fun previewDoesNotShrinkBelowTheMinimum() {
        val preview = constrainedPreviewHeight(400.dp, 300.dp, loaded = true, contentWidth = 820.dp)
        assertEquals(PreviewMinHeight, preview)
    }

    @Test
    fun emptyWindowKeepsThePlaceholderPreview() {
        val viewport = 700.dp
        assertEquals(
            viewport * PreviewPreferredEmptyFraction,
            constrainedPreviewHeight(viewport, 400.dp, loaded = false, contentWidth = 820.dp),
        )
    }
}
