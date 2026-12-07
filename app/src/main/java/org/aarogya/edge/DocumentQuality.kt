package org.aarogya.edge

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class SharpnessLevel { SHARP, MILD_BLUR, BLURRY }
enum class LightingCondition { ADEQUATE, TOO_DARK, OVEREXPOSED, LOW_CONTRAST }

data class DocumentQualityReport(
    val blurVariance: Double,
    val sharpness: SharpnessLevel,
    val meanLuma: Double,
    val contrastSpread: Double,
    val lighting: LightingCondition,
    val edgeDensity: Double,
) {
    val usableForOcr: Boolean
        get() = sharpness != SharpnessLevel.BLURRY && lighting != LightingCondition.TOO_DARK

    fun guidance(l: Lang): String = when {
        lighting == LightingCondition.TOO_DARK -> l.t(
            "Too dark — move toward brighter light or avoid shadows.",
            "रोशनी कम है — रोशनी वाली जगह जाएँ या छाया हटाएँ।",
            "अंधार आहे — चांगल्या प्रकाशात जा किंवा सावली टाळा."
        )
        sharpness == SharpnessLevel.BLURRY -> l.t(
            "Looks blurry — hold phone steady and let camera focus.",
            "तस्वीर धुँधली है — फ़ोन स्थिर रखें और फ़ोकस होने दें।",
            "प्रतिमा धूसर आहे — फोन स्थिर धरा आणि फोकस होऊ द्या."
        )
        lighting == LightingCondition.LOW_CONTRAST -> l.t(
            "Low contrast — flatten paper and reduce glare.",
            "कंट्रास्ट कम है — कागज़ सीधा रखें और चमक हटाएँ।",
            "कमी कॉन्ट्रास्ट — कागद सपाट ठेवा आणि चमक टाळा."
        )
        lighting == LightingCondition.OVEREXPOSED -> l.t(
            "Too bright / glare — tilt slightly to avoid reflection.",
            "चमक ज़्यादा है — प्रतिबिंब हटाने के लिए थोड़ा झुकाएँ।",
            "प्रखर चमक — परावर्तन टाळण्यासाठी कागद किंचित तिरका धरा."
        )
        sharpness == SharpnessLevel.MILD_BLUR -> l.t(
            "Slightly soft — steady frame improves small numbers.",
            "हल्का धुँधलापन — छोटे अंक पढ़ने के लिए स्थिर रखें।",
            "किंचित धूसर — लहान अंक स्पष्ट वाचण्यासाठी स्थिर ठेवा."
        )
        else -> l.t(
            "Clear frame — tap any box to verify and understand.",
            "साफ़ फ़्रेम — जाँचने और समझने के लिए किसी भी बॉक्स पर टैप करें।",
            "स्पष्ट फ्रेम — तपासण्यासाठी व समजून घेण्यासाठी चौकटीवर टॅप करा."
        )
    }
}

/**
 * Lightweight on-device document quality assessment using discrete Laplacian focus variance,
 * P90-P10 luminance contrast spread, and local stroke gradient density.
 */
object DocumentQuality {
    fun assessLuminance(luma: IntArray, width: Int, height: Int): DocumentQualityReport {
        if (width < 4 || height < 4 || luma.size < width * height) {
            return DocumentQualityReport(0.0, SharpnessLevel.BLURRY, 0.0, 0.0, LightingCondition.TOO_DARK, 0.0)
        }
        val n = width * height
        val hist = IntArray(256)
        var sumLuma = 0L
        for (i in 0 until n) {
            val v = luma[i].coerceIn(0, 255)
            sumLuma += v
            hist[v]++
        }
        val meanLuma = sumLuma.toDouble() / n

        var minBin = 255
        var p99 = 255
        for (bin in 0..255) {
            if (hist[bin] > 0) {
                minBin = bin
                break
            }
        }
        var acc = 0
        val t99 = (n * 0.99).toInt()
        for (bin in 0..255) {
            acc += hist[bin]
            if (acc >= t99) {
                p99 = bin
                break
            }
        }
        val contrastSpread = (p99 - minBin).toDouble()
        var saturated = 0
        for (bin in 245..255) saturated += hist[bin]
        val satFrac = saturated.toDouble() / n

        var lapSum = 0.0
        var lapSqSum = 0.0
        var edgeHits = 0
        val interiorCount = (width - 2) * (height - 2)
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val c = luma[row + x]
                val up = luma[row - width + x]
                val dn = luma[row + width + x]
                val lf = luma[row + x - 1]
                val rt = luma[row + x + 1]
                val lap = (up + dn + lf + rt - 4 * c).toDouble()
                lapSum += lap
                lapSqSum += lap * lap
                if (abs(rt - lf) + abs(dn - up) >= 40) edgeHits++
            }
        }
        val meanLap = lapSum / interiorCount
        val blurVariance = max(0.0, (lapSqSum / interiorCount) - (meanLap * meanLap))
        val edgeDensity = edgeHits.toDouble() / interiorCount

        val sharpness = when {
            blurVariance < 45.0 -> SharpnessLevel.BLURRY
            blurVariance < 110.0 -> SharpnessLevel.MILD_BLUR
            else -> SharpnessLevel.SHARP
        }
        val lighting = when {
            meanLuma < 58.0 -> LightingCondition.TOO_DARK
            satFrac > 0.72 && contrastSpread < 45.0 -> LightingCondition.OVEREXPOSED
            contrastSpread < 50.0 -> LightingCondition.LOW_CONTRAST
            else -> LightingCondition.ADEQUATE
        }
        return DocumentQualityReport(
            blurVariance = blurVariance,
            sharpness = sharpness,
            meanLuma = meanLuma,
            contrastSpread = contrastSpread,
            lighting = lighting,
            edgeDensity = edgeDensity,
        )
    }

    fun assessBitmap(bitmap: Bitmap): DocumentQualityReport {
        // Measure native-resolution center patch (<=360x240) so downsampling does not erase real defocus blur.
        val cw = min(bitmap.width, 360)
        val ch = min(bitmap.height, 240)
        val ox = max(0, (bitmap.width - cw) / 2)
        val oy = max(0, (bitmap.height - ch) / 2)
        val pixels = IntArray(cw * ch)
        bitmap.getPixels(pixels, 0, cw, ox, oy, cw, ch)
        val luma = IntArray(cw * ch) { i ->
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            (77 * r + 150 * g + 29 * b) shr 8
        }
        return assessLuminance(luma, cw, ch)
    }
}
