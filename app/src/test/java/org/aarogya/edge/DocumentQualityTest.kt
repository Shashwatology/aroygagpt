package org.aarogya.edge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentQualityTest {
    @Test fun blurryFlatImageTriggersBlurryClassification() {
        val w = 32
        val h = 32
        val blurry = IntArray(w * h) { 200 }
        // Very gentle smooth ramp (no sharp text strokes)
        for (y in 0 until h) for (x in 0 until w) blurry[y * w + x] = 160 + (x % 3)
        val report = DocumentQuality.assessLuminance(blurry, w, h)
        assertEquals(SharpnessLevel.BLURRY, report.sharpness)
        assertEquals(LightingCondition.LOW_CONTRAST, report.lighting)
        assertFalse(report.usableForOcr)
    }

    @Test fun crispHighContrastDocumentPassesQualityChecks() {
        val w = 40
        val h = 40
        val crisp = IntArray(w * h) { 242 }
        // Crisp dark text-like strokes against bright paper background
        for (y in 8..30 step 5) {
            for (x in 6..32) {
                if (x % 3 != 0) crisp[y * w + x] = 22
            }
        }
        val report = DocumentQuality.assessLuminance(crisp, w, h)
        assertEquals(SharpnessLevel.SHARP, report.sharpness)
        assertEquals(LightingCondition.ADEQUATE, report.lighting)
        assertTrue(report.usableForOcr)
        assertTrue(report.blurVariance > 100.0)
    }

    @Test fun darkFrameIsFlaggedAsTooDark() {
        val w = 24
        val h = 24
        val dark = IntArray(w * h) { 28 }
        val report = DocumentQuality.assessLuminance(dark, w, h)
        assertEquals(LightingCondition.TOO_DARK, report.lighting)
        assertFalse(report.usableForOcr)
    }
}
