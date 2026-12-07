package org.aarogya.edge

import org.aarogya.edge.ui.LensGeometry
import org.aarogya.edge.ui.UprightBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LensGeometryTest {
    @Test fun fillCenterMappingAppliesUniformScaleAndCenterCropOffset() {
        // 1080x1920 image inside a square 1080x1080 PreviewView -> scale = 1.0, dy = -420
        val mapped = LensGeometry.mapToViewport(
            left = 100f,
            top = 600f,
            right = 400f,
            bottom = 700f,
            uprightW = 1080f,
            uprightH = 1920f,
            viewW = 1080f,
            viewH = 1080f,
        )
        assertEquals(100f, mapped.left, 0.5f)
        assertEquals(180f, mapped.top, 0.5f)
        assertEquals(400f, mapped.right, 0.5f)
        assertEquals(280f, mapped.bottom, 0.5f)
    }

    @Test fun hitTestPrefersSmallerInnerRegionWhenBoxesOverlap() {
        val outer = UprightBox("Full header Hemoglobin 13.4", 50, 500, 900, 900, 1080, 1920)
        val inner = UprightBox("Hemoglobin 13.4", 120, 620, 420, 680, 1080, 1920)
        // Inside inner on 1080x1080 PreviewView: y = 650 - 420 = 230
        val hit = LensGeometry.hitTest(200f, 230f, listOf(outer, inner), 1080f, 1080f)
        assertNotNull(hit)
        assertEquals("Hemoglobin 13.4", hit?.text)
        assertNull(LensGeometry.hitTest(10f, 10f, listOf(outer, inner), 1080f, 1080f))
    }

    @Test fun mergeDualScriptDeduplicatesOverlappingBoxesAndKeepsDistinctOnes() {
        val primary = listOf(UprightBox("हिमोग्लोबिन 12.1", 100, 200, 500, 260, 1080, 1920))
        val secondaryOverlap = UprightBox("Hemoglobin 12.1", 105, 202, 495, 258, 1080, 1920)
        val secondaryDistinct = UprightBox("TSH 4.2 uIU/mL (0.4-4.5)", 100, 340, 600, 390, 1080, 1920)
        val merged = LensGeometry.mergeDualScript(primary, listOf(secondaryOverlap, secondaryDistinct))
        assertEquals(2, merged.size)
        assertEquals("हिमोग्लोबिन 12.1", merged[0].text)
        assertEquals("TSH 4.2 uIU/mL (0.4-4.5)", merged[1].text)
    }
}
