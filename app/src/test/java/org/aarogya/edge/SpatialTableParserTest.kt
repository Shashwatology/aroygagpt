package org.aarogya.edge

import org.aarogya.edge.ui.SpatialTableParser
import org.aarogya.edge.ui.UprightBox
import org.junit.Assert.assertEquals
import org.junit.Test

class SpatialTableParserTest {
    @Test fun twoColumnLabBoxesReconstructIntoIndependentRowsAndParseCleanly() {
        val boxes = listOf(
            // Row 1 Left & Right columns (wide horizontal gap 520 - 380 = 140 px >> 2.2 * 24 = 52.8 px)
            UprightBox("Hemoglobin 13.4", 40, 100, 220, 124, 1000, 800),
            UprightBox("g/dL (12.0-15.5)", 230, 102, 380, 125, 1000, 800),
            UprightBox("Sodium 140 mEq/L (135-145)", 520, 101, 820, 125, 1000, 800),
            // Row 2 Left & Right columns
            UprightBox("Creatinine 1.1 mg/dL (0.6-1.3)", 40, 160, 385, 184, 1000, 800),
            UprightBox("Potassium 4.3 mEq/L (3.5-5.1)", 520, 162, 830, 185, 1000, 800),
        )
        val lines = SpatialTableParser.reconstructLines(boxes)
        assertEquals(4, lines.size)
        val rows = LabParser.extract(lines.joinToString("\n"))
        assertEquals(4, rows.size)
        assertEquals("Hemoglobin", rows[0].name)
        assertEquals("Sodium", rows[1].name)
        assertEquals("Creatinine", rows[2].name)
        assertEquals("Potassium", rows[3].name)
    }
}
