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
    }
}
