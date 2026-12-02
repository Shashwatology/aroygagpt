package org.aarogya.edge

/** Groups exact, user-verified lines under explicit headings in a prescription or discharge note. */
data class WrittenSection(val heading: String, val lines: List<String>)
object DocumentSections {
    private val headings = setOf("medicines","medications","prescription","medication instructions","discharge instructions",
        "aftercare","follow-up","follow up","follow-up appointment","when to seek help","return precautions",
        "दवाएँ","दवाइयाँ","दवाएं","दवाइयां","दवाइयों के निर्देश","डिस्चार्ज निर्देश","अगली मुलाकात","दोबारा कब आएँ",
        "औषधे","औषधांच्या सूचना","घरी घ्यायची काळजी","पुढील भेट","डिस्चार्ज सूचना")
    fun extract(text: String): List<WrittenSection> {
        val sections = mutableListOf<WrittenSection>()
        var heading: String? = null
        var content = mutableListOf<String>()
        fun flush() {
            val title = heading
            if (title != null && content.isNotEmpty()) sections.add(WrittenSection(title,content.toList()))
            content = mutableListOf()
            heading = null
        }
        for (line in text.lineSequence().take(1200)) {
            val trimmed = line.trim()
            val label = trimmed.substringBefore(':').trim()
            when {
                label.lowercase() in headings -> {
                    flush()
                    heading = label
                    trimmed.substringAfter(':',"").trim().takeIf(String::isNotEmpty)?.let(content::add)
                }
                trimmed.isEmpty() || (':' in trimmed && !trimmed.first().isDigit()) -> flush()
                heading != null -> content.add(trimmed)
            }
        }
        flush()
        return sections
    }
}
