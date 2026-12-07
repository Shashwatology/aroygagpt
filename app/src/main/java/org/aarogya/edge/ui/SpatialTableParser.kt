package org.aarogya.edge.ui

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Reconstructs multi-column laboratory/prescription lines into independent row-cell strings
 * before structured LabParser extraction so adjacent columns do not merge into single lines.
 */
object SpatialTableParser {
    fun reconstructLines(boxes: List<UprightBox>): List<String> {
        if (boxes.isEmpty()) return emptyList()

        // Sort top-to-bottom first by vertical center
        val sorted = boxes.sortedBy { (it.top + it.bottom) * 0.5f }
        val bands = mutableListOf<MutableList<UprightBox>>()

        for (b in sorted) {
            val cy = (b.top + b.bottom) * 0.5f
            val h = max(1, b.bottom - b.top).toFloat()
            val targetBand = bands.firstOrNull { band ->
                val rep = band.first()
                val repCy = band.map { (it.top + it.bottom) * 0.5f }.average().toFloat()
                val repH = max(1, rep.bottom - rep.top).toFloat()
                val tol = max(min(h, repH) * 0.65f, 10f)
                abs(cy - repCy) <= tol
            }
            if (targetBand != null) {
                targetBand.add(b)
            } else {
                bands.add(mutableListOf(b))
            }
        }

        val lines = mutableListOf<String>()
        for (band in bands) {
            val ordered = band.sortedBy { it.left }
            val avgH = band.map { max(8, it.bottom - it.top) }.average().toFloat()
            // A wide horizontal gutter exceeding ~2.2x line height indicates separate table columns
            val colGapThreshold = max(44f, avgH * 2.2f)

            val currentCell = StringBuilder()
            var prevRight = ordered.first().left
            for ((idx, item) in ordered.withIndex()) {
                val clean = item.text.replace(Regex("\\s+"), " ").trim()
                if (clean.isEmpty()) continue
                if (idx == 0) {
                    currentCell.append(clean)
                    prevRight = item.right
                    continue
                }
                val gap = (item.left - prevRight).toFloat()
                if (gap >= colGapThreshold) {
                    if (currentCell.isNotEmpty()) {
                        lines.add(currentCell.toString().trim())
                        currentCell.clear()
                    }
                    currentCell.append(clean)
                } else {
                    if (currentCell.isNotEmpty()) currentCell.append(' ')
                    currentCell.append(clean)
                }
                prevRight = max(prevRight, item.right)
            }
            if (currentCell.isNotEmpty()) {
                lines.add(currentCell.toString().trim())
            }
        }
        return lines
    }
}
