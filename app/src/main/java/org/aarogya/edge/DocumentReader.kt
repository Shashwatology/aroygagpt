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
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

data class Scan(val pages: List<String>, val processed: Int, val total: Int?, val image: ByteArray? = null) {
    val text get() = pages.joinToString("\n\n").take(24000)
}

class DocumentReader(private val context: Context) {
    private suspend fun readBitmap(bitmap: Bitmap, lang: Lang): String {
        val input = InputImage.fromBitmap(bitmap,0)
        val indic = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()).use { it.process(input).await().text }
        if (indic.any { it in '\u0900'..'\u097F' }) return indic.trim()
        return TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { it.process(input).await().text.trim() }
    }
    suspend fun read(uri: Uri, lang: Lang): Scan {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(uri.lastPathSegment?.substringAfterLast('.')?.lowercase()).orEmpty()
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
                                pages.add(readBitmap(bmp,lang))
                            } finally { bmp.recycle() }
                        }
                    }
                    return Scan(pages,pages.size,pdf.pageCount)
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
            return Scan(listOf(readBitmap(bmp,lang)),1,1,bytes)
        } finally { bmp.recycle() }
    }
}
