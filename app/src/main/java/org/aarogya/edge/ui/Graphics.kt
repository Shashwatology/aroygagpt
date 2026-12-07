package org.aarogya.edge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class LineGlyph {
    HOME, CHAT, SCAN, LIBRARY, MORE, LEAF, SHIELD, LANGUAGE, MODEL, HISTORY, ACCESSIBILITY, INFO, DOCUMENT, ALERT
}

@Composable
fun AarogyaLineIcon(
    glyph: LineGlyph,
    tint: Color = LocalAarogyaColors.current.forest,
    size: Dp = 20.dp,
    description: String? = null,
) {
    val mod = Modifier
        .size(size)
        .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)

    Canvas(modifier = mod) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            LineGlyph.HOME -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.46f)
                    moveTo(w * 0.24f, h * 0.40f)
                    lineTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.40f)
                }
                drawPath(p, tint, style = stroke)
            }
            LineGlyph.CHAT -> {
                val p = Path().apply {
                    moveTo(w * 0.16f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.68f)
                    lineTo(w * 0.44f, h * 0.68f)
                    lineTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.24f, h * 0.68f)
                    lineTo(w * 0.16f, h * 0.68f)
                    close()
                }
                drawPath(p, tint, style = stroke)
            }
            LineGlyph.SCAN -> {
                drawRoundRect(tint, topLeft = Offset(w * 0.22f, h * 0.16f), size = Size(w * 0.56f, h * 0.68f), cornerRadius = CornerRadius(w * 0.08f), style = stroke)
                drawLine(tint, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            LineGlyph.LIBRARY -> {
                drawLine(tint, Offset(w * 0.20f, h * 0.20f), Offset(w * 0.20f, h * 0.80f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.46f, h * 0.20f), Offset(w * 0.46f, h * 0.80f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.68f, h * 0.24f), Offset(w * 0.82f, h * 0.78f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            LineGlyph.MORE -> {
                drawLine(tint, Offset(w * 0.20f, h * 0.30f), Offset(w * 0.80f, h * 0.30f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.20f, h * 0.70f), Offset(w * 0.64f, h * 0.70f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            LineGlyph.LEAF -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.78f)
                    quadraticTo(w * 0.20f, h * 0.26f, w * 0.78f, h * 0.20f)
                    quadraticTo(w * 0.74f, h * 0.72f, w * 0.22f, h * 0.78f)
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.60f, h * 0.40f), strokeWidth = stroke.width * 0.8f, cap = StrokeCap.Round)
            }
            LineGlyph.SHIELD -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.82f, h * 0.26f)
                    lineTo(w * 0.82f, h * 0.52f)
                    quadraticTo(w * 0.80f, h * 0.74f, w * 0.50f, h * 0.86f)
                    quadraticTo(w * 0.20f, h * 0.74f, w * 0.18f, h * 0.52f)
                    lineTo(w * 0.18f, h * 0.26f)
                    close()
                }
                drawPath(p, tint, style = stroke)
            }
            LineGlyph.LANGUAGE -> {
                drawCircle(tint, radius = w * 0.34f, style = stroke)
                drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = stroke.width * 0.85f)
                drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.84f), strokeWidth = stroke.width * 0.85f)
            }
            LineGlyph.MODEL -> {
                drawRoundRect(tint, topLeft = Offset(w * 0.24f, h * 0.24f), size = Size(w * 0.52f, h * 0.52f), cornerRadius = CornerRadius(w * 0.08f), style = stroke)
                drawLine(tint, Offset(w * 0.40f, h * 0.14f), Offset(w * 0.40f, h * 0.24f), strokeWidth = stroke.width)
                drawLine(tint, Offset(w * 0.60f, h * 0.14f), Offset(w * 0.60f, h * 0.24f), strokeWidth = stroke.width)
                drawLine(tint, Offset(w * 0.40f, h * 0.76f), Offset(w * 0.40f, h * 0.86f), strokeWidth = stroke.width)
                drawLine(tint, Offset(w * 0.60f, h * 0.76f), Offset(w * 0.60f, h * 0.86f), strokeWidth = stroke.width)
            }
            LineGlyph.HISTORY -> {
                drawCircle(tint, radius = w * 0.34f, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.30f), Offset(w * 0.50f, h * 0.52f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.66f, h * 0.62f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            LineGlyph.ACCESSIBILITY -> {
                drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.50f, h * 0.22f), style = stroke)
                drawLine(tint, Offset(w * 0.22f, h * 0.42f), Offset(w * 0.78f, h * 0.42f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.42f), Offset(w * 0.50f, h * 0.64f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.64f), Offset(w * 0.32f, h * 0.84f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.64f), Offset(w * 0.68f, h * 0.84f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            LineGlyph.INFO -> {
                drawCircle(tint, radius = w * 0.34f, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.44f), Offset(w * 0.50f, h * 0.68f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.03f, center = Offset(w * 0.50f, h * 0.32f))
            }
            LineGlyph.DOCUMENT -> {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.16f)
                    lineTo(w * 0.62f, h * 0.16f)
                    lineTo(w * 0.78f, h * 0.32f)
                    lineTo(w * 0.78f, h * 0.84f)
                    lineTo(w * 0.24f, h * 0.84f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.36f, h * 0.48f), Offset(w * 0.66f, h * 0.48f), strokeWidth = stroke.width * 0.85f)
                drawLine(tint, Offset(w * 0.36f, h * 0.64f), Offset(w * 0.58f, h * 0.64f), strokeWidth = stroke.width * 0.85f)
            }
            LineGlyph.ALERT -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.80f)
                    lineTo(w * 0.14f, h * 0.80f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.40f), Offset(w * 0.50f, h * 0.58f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.035f, center = Offset(w * 0.50f, h * 0.69f))
            }
        }
    }
}

@Composable
fun BotanicalAccent(modifier: Modifier = Modifier) {
    val c = LocalAarogyaColors.current
    Canvas(modifier = modifier.size(72.dp)) {
        val w = size.width
        val h = size.height
        val stem = Stroke(width = 2.2f, cap = StrokeCap.Round)
        val stemPath = Path().apply {
            moveTo(w * 0.22f, h * 0.90f)
            quadraticTo(w * 0.42f, h * 0.52f, w * 0.78f, h * 0.16f)
        }
        drawPath(stemPath, c.olive.copy(alpha = 0.55f), style = stem)

        val leaf1 = Path().apply {
            moveTo(w * 0.44f, h * 0.58f)
            quadraticTo(w * 0.18f, h * 0.48f, w * 0.24f, h * 0.26f)
            quadraticTo(w * 0.46f, h * 0.32f, w * 0.44f, h * 0.58f)
        }
        drawPath(leaf1, c.sageSoft)
        drawPath(leaf1, c.olive.copy(alpha = 0.65f), style = Stroke(width = 1.6f))

        val leaf2 = Path().apply {
            moveTo(w * 0.60f, h * 0.36f)
            quadraticTo(w * 0.86f, h * 0.34f, w * 0.88f, h * 0.52f)
            quadraticTo(w * 0.68f, h * 0.54f, w * 0.60f, h * 0.36f)
        }
        drawPath(leaf2, c.oliveSoft)
        drawPath(leaf2, c.olive.copy(alpha = 0.65f), style = Stroke(width = 1.6f))
    }
}
