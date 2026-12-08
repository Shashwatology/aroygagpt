package org.aarogya.edge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedRecordStoreTest {
    @Test fun codecRoundTripsAndGroupsOnlyMatchingBiomarkerUnitsChronologically() {
        val r1 = VerifiedRecord(
            id = "rec-1",
            timestampMs = 1000L,
            title = "January CBC",
            rawText = "Hemoglobin 11.8 g/dL (12.0-15.5)",
            labRows = listOf(VerifiedLabEntry("Hemoglobin", "11.8", "g/dL", "12.0-15.5")),
        )
        val r2 = VerifiedRecord(
            id = "rec-2",
            timestampMs = 2000L,
            title = "March CBC",
            rawText = "Hemoglobin 12.6 g/dL (12.0-15.5)\nGlucose 5.4 mmol/L (3.9-5.5)",
            labRows = listOf(
                VerifiedLabEntry("Hemoglobin", "12.6", "g/dL", "12.0-15.5"),
                VerifiedLabEntry("Glucose", "5.4", "mmol/L", "3.9-5.5"),
            ),
        )
        val r3DiffUnit = VerifiedRecord(
            id = "rec-3",
            timestampMs = 3000L,
            title = "April Sugar",
            rawText = "Glucose 98 mg/dL (70-99)",
            labRows = listOf(VerifiedLabEntry("Glucose", "98", "mg/dL", "70-99")),
        )
        val encoded = VerifiedRecordCodec.toJson(listOf(r1, r2, r3DiffUnit))
        val decoded = VerifiedRecordCodec.fromJson(encoded)
        assertEquals(3, decoded.size)
        assertEquals("rec-3", decoded.first().id)

        val comparisons = VerifiedRecordCodec.compareMatchingUnits(decoded)
        assertTrue(comparisons.containsKey("hemoglobin (g/dL)"))
        assertEquals(listOf("11.8", "12.6"), comparisons.getValue("hemoglobin (g/dL)").map { it.value })
        // Different Glucose units (mmol/L vs mg/dL) must NEVER be merged into one comparison series!
        assertFalse(comparisons.containsKey("glucose (mmol/L)"))
        assertFalse(comparisons.containsKey("glucose (mg/dL)"))
    }
}
