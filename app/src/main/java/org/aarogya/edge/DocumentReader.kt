package org.aarogya.edge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import org.aarogya.edge.ui.LensGeometry
import org.aarogya.edge.ui.SpatialTableParser
import org.aarogya.edge.ui.UprightBox
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

data class Scan(
    val pages: List<String>,
    val processed: Int,
    val total: Int?,
    val image: ByteArray? = null,
    val quality: DocumentQualityReport? = null,
) {
    val text get() = pages.joinToString("\n\n").take(24000)
}

class DocumentReader(private val context: Context) {
    private fun extractLines(visionText: com.google.mlkit.vision.text.Text, w: Int, h: Int): List<UprightBox> =
        visionText.textBlocks.flatMap { it.lines }.mapNotNull { ln ->
            val box = ln.boundingBox ?: return@mapNotNull null
            val txt = ln.text.trim()
            if (txt.isEmpty()) null else UprightBox(txt, box.left, box.top, box.right, box.bottom, w, h)
        }

    suspend fun readBitmapStructured(bitmap: Bitmap, lang: Lang): Pair<String, DocumentQualityReport> {
        val quality = DocumentQuality.assessBitmap(bitmap)
        val input = InputImage.fromBitmap(bitmap, 0)
        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { it.process(input).await() }
        val latLines = extractLines(latin, bitmap.width, bitmap.height)
        val mergedLines = if (lang == Lang.EN) {
            latLines
        } else {
            val indic = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()).use { it.process(input).await() }
            val devLines = extractLines(indic, bitmap.width, bitmap.height)
            LensGeometry.mergeDualScript(devLines, latLines)
        }
        val reconstructed = SpatialTableParser.reconstructLines(mergedLines)
        val text = if (reconstructed.isNotEmpty()) {
            reconstructed.joinToString("\n")
        } else {
            latin.text.trim()
        }
        return text to quality
    }

    private suspend fun readBitmap(bitmap: Bitmap, lang: Lang): String = readBitmapStructured(bitmap, lang).first
    suspend fun read(uri: Uri, lang: Lang): Scan {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(uri.lastPathSegment?.substringAfterLast('.')?.lowercase()).orEmpty()
        var lastQuality: DocumentQualityReport? = null
        if (mime == "application/pdf") {
            val fd = requireNotNull(resolver.openFileDescriptor(uri,"r"))
            fd.use {
                PdfRenderer(it).use { pdf ->
                    val pages = mutableListOf<String>()
                    for (i in 0 until minOf(pdf.pageCount,6)) {
                        pdf.openPage(i).use { page ->
                            val scale = 1800.0 / maxOf(page.width, page.height)
                            val bmp = Bitmap.createBitmap(maxOf(1,(page.width*scale).roundToInt()), maxOf(1,(page.height*scale).roundToInt()), Bitmap.Config.ARGB_8888)
                            try {
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val (txt, q) = readBitmapStructured(bmp, lang)
                                if (lastQuality == null) lastQuality = q
                                pages.add(txt)
                            } finally { bmp.recycle() }
                        }
                    }
                    return Scan(pages, pages.size, pdf.pageCount, quality = lastQuality)
                }
            }
        }
        if (mime.startsWith("video/")) {
            MediaMetadataRetriever().use { media ->
                media.setDataSource(context,uri)
                val duration = requireNotNull(media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull())
                val samples = linkedSetOf<String>()
                var frames = 0
                for (percent in listOf(15L,50L,85L)) {
                    val bmp = media.getScaledFrameAtTime(duration * 10L * percent,MediaMetadataRetriever.OPTION_CLOSEST,1280,1280) ?: continue
                    try { frames++; readBitmap(bmp,lang).takeIf { it.isNotBlank() }?.let(samples::add) } finally { bmp.recycle() }
                }
                return Scan(samples.toList(),frames,null)
            }
        }
        require(mime.startsWith("image/") || uri.scheme == "file")
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val factor = minOf(1.0, 2000.0 / maxOf(info.size.width,info.size.height))
            decoder.setTargetSize(maxOf(1,(info.size.width*factor).roundToInt()),maxOf(1,(info.size.height*factor).roundToInt()))
        }
        try {
            val bytes = ByteArrayOutputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG,80,out); out.toByteArray() }
            val (txt, qual) = readBitmapStructured(bmp, lang)
            return Scan(listOf(txt), 1, 1, bytes, qual)
        } finally { bmp.recycle() }
    }
}
