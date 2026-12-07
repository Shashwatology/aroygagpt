package org.aarogya.edge.ui

import kotlin.math.max
import kotlin.math.min

data class UprightBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val imageWidth: Int,
    val imageHeight: Int,
)

data class ViewRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = max(0f, right - left)
    val height: Float get() = max(0f, bottom - top)
    val area: Float get() = width * height
}

/**
 * Pure coordinate projection and dual-script block merging for CameraX PreviewView (FILL_CENTER).
 */
object LensGeometry {
    fun mapToViewport(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        uprightW: Float,
        uprightH: Float,
        viewW: Float,
        viewH: Float,
    ): ViewRect {
        if (uprightW <= 0f || uprightH <= 0f || viewW <= 0f || viewH <= 0f) {
            return ViewRect(0f, 0f, 0f, 0f)
        }
        // PreviewView uses FILL_CENTER: scale to fill container and center-crop overflow.
        val scale = max(viewW / uprightW, viewH / uprightH)
        val dx = (viewW - uprightW * scale) / 2f
        val dy = (viewH - uprightH * scale) / 2f
        return ViewRect(
            left = left * scale + dx,
            top = top * scale + dy,
            right = right * scale + dx,
            bottom = bottom * scale + dy,
        )
    }

    fun hitTest(
        tapX: Float,
        tapY: Float,
        blocks: List<UprightBox>,
        viewW: Float,
        viewH: Float,
        slopPx: Float = 12f,
    ): UprightBox? {
        return blocks
            .map { blk ->
                blk to mapToViewport(
                    blk.left.toFloat(),
                    blk.top.toFloat(),
                    blk.right.toFloat(),
                    blk.bottom.toFloat(),
                    blk.imageWidth.toFloat(),
                    blk.imageHeight.toFloat(),
                    viewW,
                    viewH,
                )
            }
            .filter { (_, r) ->
                tapX in (r.left - slopPx)..(r.right + slopPx) &&
                    tapY in (r.top - slopPx)..(r.bottom + slopPx)
            }
            .minByOrNull { (_, r) -> r.area }
            ?.first
    }

    private fun iou(a: UprightBox, b: UprightBox): Float {
        val ix1 = max(a.left, b.left)
        val iy1 = max(a.top, b.top)
        val ix2 = min(a.right, b.right)
        val iy2 = min(a.bottom, b.bottom)
        val inter = max(0, ix2 - ix1) * max(0, iy2 - iy1)
        if (inter == 0) return 0f
        val areaA = max(1, a.right - a.left) * max(1, a.bottom - a.top)
        val areaB = max(1, b.right - b.left) * max(1, b.bottom - b.top)
        return inter.toFloat() / (areaA + areaB - inter).toFloat()
    }

    fun mergeDualScript(primary: List<UprightBox>, secondary: List<UprightBox>): List<UprightBox> {
        val out = primary.toMutableList()
        for (cand in secondary) {
            val dup = out.any { existing ->
                existing.text.equals(cand.text, ignoreCase = true) || iou(existing, cand) >= 0.55f
            }
            if (!dup) out.add(cand)
        }
        return out.sortedWith(compareBy<UprightBox> { it.top }.thenBy { it.left })
    }
}
