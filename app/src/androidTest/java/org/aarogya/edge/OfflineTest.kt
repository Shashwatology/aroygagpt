package org.aarogya.edge

import android.app.Application
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class OfflineTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun manifestDeniesNetworkAndRetrievalWorksInThreeScripts() {
        assertEquals(PackageManager.PERMISSION_DENIED,ctx.checkSelfPermission(android.Manifest.permission.INTERNET))
        Knowledge(ctx).use { library ->
            for ((query,id) in listOf("What is fever?" to "fever","मधुमेह क्या है" to "diabetes","रक्तदाब म्हणजे काय" to "pressure"))
                assertEquals(id,library.retrieve(query).first().id)
            assertTrue(library.retrieve("knitting patterns OR *").isEmpty())
            assertTrue(library.retrieve("aid for a music project").isEmpty())
        }
    }
    @Test fun readerHandlesSyntheticLatinAndDevanagariPages() = runBlocking {
        for ((text,lang,needle) in listOf(Triple("Glucose 92 mg/dL",Lang.EN,"Glucose"),Triple("रक्तदाब तपासणी",Lang.MR,"रक्तदाब"))) {
            val image = Bitmap.createBitmap(1000,250,Bitmap.Config.ARGB_8888)
            val file = File.createTempFile("synthetic-", ".png",ctx.cacheDir)
            try {
                image.eraseColor(Color.WHITE)
                Canvas(image).drawText(text,40f,145f,Paint(Paint.ANTI_ALIAS_FLAG).apply {textSize=65f;color=Color.BLACK})
                file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
                val scan=DocumentReader(ctx).read(Uri.fromFile(file),lang)
                assertTrue(scan.text,scan.text.contains(needle))
            } finally { image.recycle(); file.delete() }
        }
    }
    @Test fun pdfReadsVisibleTextAndReportsPageLimit() = runBlocking {
        val file=File.createTempFile("synthetic-", ".pdf",ctx.cacheDir)
        try {
            val pdf = PdfDocument()
            try {
                repeat(7) { index ->
                    val page=pdf.startPage(PdfDocument.PageInfo.Builder(500,250,index+1).create())
                    page.canvas.drawText("Report page "+(index+1),20f,100f,Paint(Paint.ANTI_ALIAS_FLAG).apply {textSize=32f})
                    pdf.finishPage(page)
                }
                file.outputStream().use(pdf::writeTo)
            } finally { pdf.close() }
            val scan=DocumentReader(ctx).read(Uri.fromFile(file),Lang.EN)
            assertEquals(7,scan.total)
            assertEquals(6,scan.processed)
            assertTrue(scan.text,scan.text.contains("Report"))
        } finally { file.delete() }
    }
    @Test fun encryptedNoteRoundTripAndErase() {
        val n=PrivateNote(ctx)
        try {
            n.save("Synthetic sample note")
            assertEquals("Synthetic sample note",n.read())
            assertFalse(File(ctx.noBackupFilesDir,"verified-note").readBytes().toString(Charsets.UTF_8).contains("Synthetic"))
        } finally { n.delete() }
        assertFalse(n.exists)
    }
    @Test fun readerCanAskThroughTheNormalUi() {
        compose.onNodeWithText("Your question").performTextInput("What is fever?")
        compose.onNodeWithTag("submit-question").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("https://medlineplus.gov/fever.html").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Library · retrieved text").assertExists()
    }
    @Test fun navigationLibraryPrivacyAndHindiDevanagariWork() {
        val dir = java.io.File(ctx.getExternalFilesDir(null), "evidence").apply { mkdirs() }
        fun snap(name: String) {
            runCatching {
                val bmp = compose.onRoot().captureToImage().let { img ->
                    val b = Bitmap.createBitmap(img.width, img.height, Bitmap.Config.ARGB_8888)
                    val arr = IntArray(img.width * img.height)
                    img.readPixels(arr)
                    b.setPixels(arr, 0, img.width, 0, 0, img.width, img.height)
                    b
                }
                java.io.File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bmp.recycle()
            }
        }
        compose.waitForIdle()
        snap("01_home_en.png")
        compose.onNodeWithText("Library").performClick()
        compose.onNodeWithText("Offline health library").assertExists()
        compose.waitForIdle()
        snap("02_library_en.png")
        compose.onNodeWithText("Scan").performClick()
        compose.waitForIdle()
        snap("03_scanner_en.png")
        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText("Privacy centre").performClick()
        compose.onNodeWithText("• INTERNET permission: Removed").assertExists()
        compose.waitForIdle()
        snap("04_privacy_centre.png")
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("हिन्दी").performClick()
        compose.onAllNodesWithText("पूछें").onFirst().assertExists()
        compose.waitForIdle()
        snap("05_home_hi.png")
        compose.onNodeWithText("EN").performClick()
    }

    private fun renderLinesBitmap(
        lines: List<Pair<String, Float>>,
        bgColor: Int = Color.rgb(250, 248, 242),
        fgColor: Int = Color.rgb(22, 32, 26),
        rotateDeg: Float = 0f,
        simulateBlur: Boolean = false,
        width: Int = 1100,
        height: Int = 360,
    ): Bitmap {
        val base = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        base.eraseColor(bgColor)
        val c = Canvas(base)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 28f
            color = fgColor
            typeface = Typeface.MONOSPACE
        }
        lines.forEachIndexed { idx, (text, x) ->
            c.drawText(text, x, 54f + idx * 52f, paint)
        }
        if (simulateBlur) {
            // Apply genuine separable 5x5 average defocus blur (3 passes) so pixels smooth naturally
            val w = base.width
            val h = base.height
            var src = IntArray(w * h)
            var dst = IntArray(w * h)
            base.getPixels(src, 0, w, 0, 0, w, h)
            repeat(3) {
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        var rs = 0; var gs = 0; var bs = 0; var cnt = 0
                        for (dy in -2..2) {
                            val yy = (y + dy).coerceIn(0, h - 1)
                            val rOff = yy * w
                            for (dx in -2..2) {
                                val p = src[rOff + (x + dx).coerceIn(0, w - 1)]
                                rs += (p shr 16) and 0xFF
                                gs += (p shr 8) and 0xFF
                                bs += p and 0xFF
                                cnt++
                            }
                        }
                        dst[row + x] = Color.rgb(rs / cnt, gs / cnt, bs / cnt)
                    }
                }
                val tmp = src; src = dst; dst = tmp
            }
            base.setPixels(src, 0, w, 0, 0, w, h)
            return base
        }
        if (rotateDeg != 0f) {
            val m = Matrix().apply { postRotate(rotateDeg) }
            val rotated = Bitmap.createBitmap(base, 0, 0, width, height, m, true)
            base.recycle()
            return rotated
        }
        return base
    }

    private fun editDistance(a: String, b: String): Int {
        val m = a.length; val n = b.length
        val dp = IntArray(n + 1) { it }
        for (i in 1..m) {
            var prev = dp[0]; dp[0] = i
            for (j in 1..n) {
                val tmp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev else 1 + minOf(prev, dp[j], dp[j - 1])
                prev = tmp
            }
        }
        return dp[n]
    }

    @Test fun androidNativeDocumentIntelligenceBenchmark() = runBlocking {
        val reader = DocumentReader(ctx)
        val outArr = org.json.JSONArray()
        fun record(id: String, ref: String, hyp: String, qual: DocumentQualityReport, rowsCount: Int, expectedRows: Int, extra: String = "") {
            val rc = ref.replace(Regex("\\s+"), " ").trim()
            val hc = hyp.replace(Regex("\\s+"), " ").trim()
            val cer = editDistance(rc, hc).toDouble() / maxOf(1, rc.length)
            outArr.put(
                org.json.JSONObject()
                    .put("id", id)
                    .put("cer", kotlin.math.round(cer * 10000.0) / 10000.0)
                    .put("blurVariance", kotlin.math.round(qual.blurVariance * 100.0) / 100.0)
                    .put("sharpness", qual.sharpness.name)
                    .put("lighting", qual.lighting.name)
                    .put("usableForOcr", qual.usableForOcr)
                    .put("labParserRows", rowsCount)
                    .put("expectedRows", expectedRows)
                    .put("ocrText", hyp)
                    .put("note", extra)
            )
        }
        val coreLines = listOf(
            "Hemoglobin 13.4 g/dL (12.0-15.5)" to 40f,
            "HbA1c 6.8 % (4.0-5.6)" to 40f,
            "TSH 4.2 uIU/mL (0.4-4.5)" to 40f,
            "Creatinine 1.1 mg/dL (0.6-1.3)" to 40f,
            "Base Excess -1.2 mEq/L (-2.0-2.0)" to 40f,
        )
        val coreRef = coreLines.joinToString("\n") { it.first }
        // 1. Clean single-column panel via real bundled Android ML Kit OCR
        val cleanBmp = renderLinesBitmap(coreLines)
        val (cleanText, cleanQual) = reader.readBitmapStructured(cleanBmp, Lang.EN)
        cleanBmp.recycle()
        val cleanRows = LabParser.extract(cleanText)
        record("MLKIT_clean_en", coreRef, cleanText, cleanQual, cleanRows.size, 5)
        assertTrue("Expected ML Kit clean rows >= 3, got ${cleanRows.size}: $cleanText", cleanRows.size >= 3)

        // 2. Rotated +4.5 deg panel
        val rotBmp = renderLinesBitmap(coreLines, rotateDeg = 4.5f)
        val (rotText, rotQual) = reader.readBitmapStructured(rotBmp, Lang.EN)
        rotBmp.recycle()
        val rotRows = LabParser.extract(rotText)
        record("MLKIT_rot4_en", coreRef, rotText, rotQual, rotRows.size, 5)

        // 3. Separable 5x5 defocus blur -> CV gate catches BLURRY before silent row drops
        val blurBmp = renderLinesBitmap(coreLines, simulateBlur = true)
        val (blurText, blurQual) = reader.readBitmapStructured(blurBmp, Lang.EN)
        blurBmp.recycle()
        val blurRows = LabParser.extract(blurText)
        record("MLKIT_blur5x5_en", coreRef, blurText, blurQual, blurRows.size, 5)
        assertFalse("Expected simulated blur to trigger unusable/blurry gate (var=${blurQual.blurVariance})", blurQual.usableForOcr)

        // 4. Low contrast (dark gray ink on muted gray paper)
        val lowBmp = renderLinesBitmap(coreLines, bgColor = Color.rgb(175, 175, 175), fgColor = Color.rgb(138, 138, 138))
        val (lowText, lowQual) = reader.readBitmapStructured(lowBmp, Lang.EN)
        lowBmp.recycle()
        val lowRows = LabParser.extract(lowText)
        record("MLKIT_lowcontrast_en", coreRef, lowText, lowQual, lowRows.size, 5)

        // 5. Two-column table reconstructed by SpatialTableParser on real Android ML Kit line boxes
        val twoColBmp = Bitmap.createBitmap(1200, 260, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            val cv = Canvas(this)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 24f; color = Color.BLACK; typeface = Typeface.MONOSPACE }
            cv.drawText("Hemoglobin 13.4 g/dL (12.0-15.5)", 30f, 80f, p)
            cv.drawText("Sodium 140 mEq/L (135-145)", 640f, 80f, p)
            cv.drawText("Creatinine 1.1 mg/dL (0.6-1.3)", 30f, 150f, p)
            cv.drawText("Potassium 4.3 mEq/L (3.5-5.1)", 640f, 150f, p)
        }
        val twoRef = "Hemoglobin 13.4 g/dL (12.0-15.5)\nSodium 140 mEq/L (135-145)\nCreatinine 1.1 mg/dL (0.6-1.3)\nPotassium 4.3 mEq/L (3.5-5.1)"
        val (twoText, twoQual) = reader.readBitmapStructured(twoColBmp, Lang.EN)
        twoColBmp.recycle()
        val twoRows = LabParser.extract(twoText)
        record("MLKIT_two_col_spatial_en", twoRef, twoText, twoQual, twoRows.size, 4)
        assertTrue("Expected two-column spatial rows >= 2, got ${twoRows.size}: $twoText", twoRows.size >= 2)

        // 6. Partial-row abstention test
        val partialBmp = renderLinesBitmap(
            listOf(
                "Hemoglobin 13.4 g/dL (12.0-15.5)" to 40f,
                "Serum Glucose 142" to 40f,
                "Unknown Marker 99 (10-20)" to 40f,
            )
        )
        val (partText, partQual) = reader.readBitmapStructured(partialBmp, Lang.EN)
        partialBmp.recycle()
        val partRows = LabParser.extract(partText)
        record("MLKIT_partial_abstention", "Hemoglobin 13.4 g/dL (12.0-15.5)", partText, partQual, partRows.size, 1)
        assertTrue(partRows.size <= 1)

        // 7. Mixed Devanagari + English numeric via merged recognizer
        val hiBmp = renderLinesBitmap(
            listOf(
                "हिमोग्लोबिन 12.1 g/dL (12.0-15.5)" to 40f,
                "टीएसएच 4.8 uIU/mL (0.4-4.5)" to 40f,
            )
        )
        val (hiText, hiQual) = reader.readBitmapStructured(hiBmp, Lang.HI)
        hiBmp.recycle()
        record("MLKIT_devanagari_merged", "हिमोग्लोबिन 12.1 g/dL (12.0-15.5)\nटीएसएच 4.8 uIU/mL (0.4-4.5)", hiText, hiQual, LabParser.extract(hiText).size, 2)
        val evDir = java.io.File(ctx.getExternalFilesDir(null), "evidence").apply { mkdirs() }
        java.io.File(evDir, "mlkit_benchmark_android.json").writeText(outArr.toString(2))
        assertTrue(hiText.contains("12.1") || hiText.contains("हिमोग्लोबिन"))
    }
}
