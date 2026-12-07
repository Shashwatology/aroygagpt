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
        compose.onNodeWithText("Library").performClick()
        compose.onNodeWithText("Offline health library").assertExists()
        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText("Privacy centre").performClick()
        compose.onNodeWithText("• INTERNET permission: Removed").assertExists()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("हिन्दी").performClick()
        compose.onNodeWithText("पूछें").assertExists()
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
            val tiny = Bitmap.createScaledBitmap(base, width / 5, height / 5, true)
            base.recycle()
            return Bitmap.createScaledBitmap(tiny, width, height, true).also { tiny.recycle() }
        }
        if (rotateDeg != 0f) {
            val m = Matrix().apply { postRotate(rotateDeg) }
            val rotated = Bitmap.createBitmap(base, 0, 0, width, height, m, true)
            base.recycle()
            return rotated
        }
        return base
    }

    @Test fun androidNativeDocumentIntelligenceBenchmark() = runBlocking {
        val reader = DocumentReader(ctx)
        val coreLines = listOf(
            "Hemoglobin 13.4 g/dL (12.0-15.5)" to 40f,
            "HbA1c 6.8 % (4.0-5.6)" to 40f,
            "TSH 4.2 uIU/mL (0.4-4.5)" to 40f,
            "Creatinine 1.1 mg/dL (0.6-1.3)" to 40f,
            "Base Excess -1.2 mEq/L (-2.0-2.0)" to 40f,
        )
        // 1. Clean single-column panel via real bundled Android ML Kit OCR
        val cleanBmp = renderLinesBitmap(coreLines)
        val (cleanText, cleanQual) = reader.readBitmapStructured(cleanBmp, Lang.EN)
        cleanBmp.recycle()
        val cleanRows = LabParser.extract(cleanText)
        println("MLKIT_BENCH_CLEAN: usable=${cleanQual.usableForOcr} blurVar=${cleanQual.blurVariance} rows=${cleanRows.size}/5 text=${cleanText.replace('\n', '|')}")
        assertTrue("Expected ML Kit clean rows >= 3, got ${cleanRows.size}: $cleanText", cleanRows.size >= 3)

        // 2. Rotated +4.5 deg panel
        val rotBmp = renderLinesBitmap(coreLines, rotateDeg = 4.5f)
        val (rotText, rotQual) = reader.readBitmapStructured(rotBmp, Lang.EN)
        rotBmp.recycle()
        val rotRows = LabParser.extract(rotText)
        println("MLKIT_BENCH_ROT4: usable=${rotQual.usableForOcr} blurVar=${rotQual.blurVariance} rows=${rotRows.size}/5 text=${rotText.replace('\n', '|')}")

        // 3. Simulated defocus blur -> CV gate catches BLURRY before silent row drops
        val blurBmp = renderLinesBitmap(coreLines, simulateBlur = true)
        val (blurText, blurQual) = reader.readBitmapStructured(blurBmp, Lang.EN)
        blurBmp.recycle()
        val blurRows = LabParser.extract(blurText)
        println("MLKIT_BENCH_BLUR: sharpness=${blurQual.sharpness} usable=${blurQual.usableForOcr} blurVar=${blurQual.blurVariance} rows=${blurRows.size}/5")
        assertFalse("Expected simulated blur to trigger unusable/blurry gate", blurQual.usableForOcr)

        // 4. Low contrast (dark gray ink on muted gray paper)
        val lowBmp = renderLinesBitmap(coreLines, bgColor = Color.rgb(175, 175, 175), fgColor = Color.rgb(125, 125, 125))
        val (lowText, lowQual) = reader.readBitmapStructured(lowBmp, Lang.EN)
        lowBmp.recycle()
        val lowRows = LabParser.extract(lowText)
        println("MLKIT_BENCH_LOWCONTRAST: lighting=${lowQual.lighting} spread=${lowQual.contrastSpread} rows=${lowRows.size}/5")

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
        val (twoText, twoQual) = reader.readBitmapStructured(twoColBmp, Lang.EN)
        twoColBmp.recycle()
        val twoRows = LabParser.extract(twoText)
        println("MLKIT_BENCH_TWOCOL: usable=${twoQual.usableForOcr} rows=${twoRows.size}/4 text=${twoText.replace('\n', '|')}")
        assertTrue("Expected two-column spatial rows >= 2, got ${twoRows.size}: $twoText", twoRows.size >= 2)

        // 6. Partial-row abstention test
        val partialBmp = renderLinesBitmap(
            listOf(
                "Hemoglobin 13.4 g/dL (12.0-15.5)" to 40f,
                "Serum Glucose 142" to 40f,
                "Unknown Marker 99 (10-20)" to 40f,
            )
        )
        val (partText, _) = reader.readBitmapStructured(partialBmp, Lang.EN)
        partialBmp.recycle()
        val partRows = LabParser.extract(partText)
        println("MLKIT_BENCH_PARTIAL: rows=${partRows.size}/1 text=${partText.replace('\n', '|')}")
        assertTrue(partRows.size <= 1)

        // 7. Mixed Devanagari + English numeric via merged recognizer
        val hiBmp = renderLinesBitmap(
            listOf(
                "हिमोग्लोबिन 12.1 g/dL (12.0-15.5)" to 40f,
                "टीएसएच 4.8 uIU/mL (0.4-4.5)" to 40f,
            )
        )
        val (hiText, _) = reader.readBitmapStructured(hiBmp, Lang.HI)
        hiBmp.recycle()
        println("MLKIT_BENCH_DEVANAGARI: text=${hiText.replace('\n', '|')}")
        assertTrue(hiText.contains("12.1") || hiText.contains("हिमोग्लोबिन"))
    }
}
