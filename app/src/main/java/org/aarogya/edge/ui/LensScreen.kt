package org.aarogya.edge.ui

import android.graphics.Rect
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.aarogya.edge.*
import java.util.concurrent.Executors

data class LensBlock(
    val text: String,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
)

@OptIn(ExperimentalGetImage::class)
@Composable
fun AarogyaLensPane(
    vm: AppModel,
    onFreezeToVerify: (String) -> Unit,
    onAskTerm: (String) -> Unit,
    onClose: () -> Unit,
    onCameraError: () -> Unit,
) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current

    val previewView = remember { PreviewView(ctx) }
    var blocks by remember { mutableStateOf<List<LensBlock>>(emptyList()) }
    var selectedText by remember { mutableStateOf<String?>(null) }
    var paused by remember { mutableStateOf(false) }

    val latinRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val devanagariRecognizer = remember { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(owner) {
        var open = true
        var provider: ProcessCameraProvider? = null
        var lastProcessedMs = 0L

        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        analysis.setAnalyzer(analysisExecutor) { proxy ->
            val now = System.currentTimeMillis()
            val mediaImage = proxy.image
            if (!open || paused || mediaImage == null || now - lastProcessedMs < 650L) {
                proxy.close()
                return@setAnalyzer
            }
            lastProcessedMs = now
            val rotation = proxy.imageInfo.rotationDegrees
            val uprightW = if (rotation == 90 || rotation == 270) proxy.height.toFloat() else proxy.width.toFloat()
            val uprightH = if (rotation == 90 || rotation == 270) proxy.width.toFloat() else proxy.height.toFloat()
            val input = InputImage.fromMediaImage(mediaImage, rotation)

            val recognizer = if (l == Lang.EN) latinRecognizer else devanagariRecognizer
            recognizer.process(input)
                .addOnSuccessListener(ctx.mainExecutor) { visionText ->
                    if (!open) return@addOnSuccessListener
                    val mapped = visionText.textBlocks.mapNotNull { blk ->
                        val box: Rect = blk.boundingBox ?: return@mapNotNull null
                        val cleaned = blk.text.trim()
                        if (cleaned.isEmpty() || uprightW <= 0f || uprightH <= 0f) return@mapNotNull null
                        LensBlock(
                            text = cleaned,
                            normLeft = (box.left / uprightW).coerceIn(0f, 1f),
                            normTop = (box.top / uprightH).coerceIn(0f, 1f),
                            normRight = (box.right / uprightW).coerceIn(0f, 1f),
                            normBottom = (box.bottom / uprightH).coerceIn(0f, 1f),
                        )
                    }
                    blocks = mapped
                }
                .addOnCompleteListener { proxy.close() }
        }

        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            if (!open) return@addListener
            try {
                val cam = future.get()
                provider = cam
                cam.unbindAll()
                cam.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (_: Exception) {
                onCameraError()
            }
        }, ctx.mainExecutor)

        onDispose {
            open = false
            runCatching { provider?.unbindAll() }
            runCatching { latinRecognizer.close() }
            runCatching { devanagariRecognizer.close() }
            analysisExecutor.shutdown()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
            AndroidView({ previewView }, modifier = Modifier.fillMaxSize())
            Canvas(modifier = Modifier.fillMaxSize()) {
                blocks.forEach { b ->
                    val isSelected = b.text == selectedText
                    val left = b.normLeft * size.width
                    val top = b.normTop * size.height
                    val w = ((b.normRight - b.normLeft) * size.width).coerceAtLeast(12f)
                    val h = ((b.normBottom - b.normTop) * size.height).coerceAtLeast(12f)
                    drawRect(
                        color = if (isSelected) Color(0xFF164234) else Color(0xFF5E6B47),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        style = Stroke(width = if (isSelected) 4.5f else 2.5f),
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                enabled = blocks.isNotEmpty(),
                onClick = { onFreezeToVerify(blocks.joinToString("\n\n") { it.text }) },
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(l.t("Freeze & verify text", "पाठ स्थिर कर जाँचें", "मजकूर तपासा"))
            }
            OutlinedButton(onClick = { paused = !paused }, shape = RoundedCornerShape(10.dp)) {
                Text(if (paused) l.t("Resume", "जारी रखें", "पुन्हा सुरू") else l.t("Pause", "रोकें", "थांबा"))
            }
            TextButton(onClick = onClose) {
                Text(l.t("Close", "बंद करें", "बंद करा"))
            }
        }

        if (blocks.isEmpty()) {
            Text(
                l.t(
                    "Point the camera steadily at printed report text. Detected regions will appear below to tap and inspect.",
                    "कैमरा किसी छपे हुए रिपोर्ट पाठ पर स्थिर रखें। पहचाने गए हिस्से नीचे दिखाई देंगे।",
                    "कॅमेरा छापील अहवालावर स्थिर धरा. ओळखलेला मजकूर खाली दिसेल."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        } else {
            SectionCaption(l.t("Tap any recognized block to inspect", "जाँचने के लिए किसी भी ब्लॉक पर टैप करें", "तपासण्यासाठी ओळखलेल्या भागावर टॅप करा"))
            blocks.take(8).forEach { blk ->
                val active = blk.text == selectedText
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { selectedText = blk.text },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) c.sageSoft else c.parchment,
                    border = BorderStroke(1.dp, if (active) c.forest else c.hairline),
                ) {
                    Text(blk.text, style = MaterialTheme.typography.bodyMedium, color = c.ink, modifier = Modifier.padding(10.dp))
                }
            }
        }

        selectedText?.let { picked ->
            val matchedLabs = remember(picked) { LabParser.extract(picked) }
            val pickedWords = remember(picked) { words(picked).toSet() }
            val matchedTopic = remember(picked, vm.topics) {
                vm.topics.firstOrNull { topic -> topic.aliases.any { alias -> words(alias).all { it in pickedWords } } }
            }
            QuietPanel(containerColor = c.paper, borderColor = c.forest) {
                SectionCaption(l.t("Inspected region", "चयनित भाग", "निवडलेला भाग"))
                Text(picked, style = MaterialTheme.typography.bodyLarge, color = c.ink)
                if (matchedLabs.isNotEmpty()) {
                    matchedLabs.forEach { r ->
                        Text("${r.name}: ${r.value} ${r.unit} (${r.range})", style = MaterialTheme.typography.bodySmall, color = c.forest)
                    }
                }
                if (matchedTopic != null) {
                    Text(matchedTopic.title(l) + ": " + matchedTopic.body(l), style = MaterialTheme.typography.bodySmall, color = c.muted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onAskTerm(picked) }, shape = RoundedCornerShape(10.dp)) {
                        Text(l.t("Explain offline", "ऑफ़लाइन समझें", "ऑफलाइन समजून घ्या"))
                    }
                    TextButton(onClick = { onFreezeToVerify(picked) }) {
                        Text(l.t("Edit & save", "सुधारें व सहेजें", "दुरुस्त करा"))
                    }
                }
            }
        }
    }
}
