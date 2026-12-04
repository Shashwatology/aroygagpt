package org.aarogya.edge

import org.junit.Assert.*
import org.junit.Test

class DocumentSectionsTest {
    @Test fun retainsVerbatimInstructionsAndStopsAtNextField() {
        val text = "Discharge instructions:\nKeep the original form.\nFollow-up: 10 Dec, clinic B\nOther: sample metadata"
        assertEquals(listOf(WrittenSection("Discharge instructions",listOf("Keep the original form.")),
            WrittenSection("Follow-up",listOf("10 Dec, clinic B"))),DocumentSections.extract(text))
    }
    @Test fun preservesUncertainPrescriptionText() {
        val text = "औषधे:\nनाव अस्पष्ट [?]\n\nलॅब अहवाल"
        assertEquals(listOf(WrittenSection("औषधे",listOf("नाव अस्पष्ट [?]"))),DocumentSections.extract(text))
    }
    @Test fun unlabeledTextDoesNotBecomeInstructions() {
        assertTrue(DocumentSections.extract("Synthetic discharge sheet\nUnknown handwriting 2?").isEmpty())
    }
}
