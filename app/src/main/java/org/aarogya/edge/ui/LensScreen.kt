package org.aarogya.edge.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.aarogya.edge.*
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

private fun rotateUprightDownsampled(proxy: ImageProxy): Bitmap? {
    val raw = runCatching { proxy.toBitmap() }.getOrNull() ?: return null
    val rot = proxy.imageInfo.rotationDegrees
    val maxDim = max(raw.width, raw.height).toFloat()
    val downScale = if (maxDim > 1280f) 1280f / maxDim else 1f
    if (rot == 0 && downScale >= 0.99f) return raw
    val m = Matrix().apply {
        if (downScale < 0.99f) postScale(downScale, downScale)
        if (rot != 0) postRotate(rot.toFloat())
    }
    return runCatching {
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also {
            if (it !== raw) raw.recycle()
        }
    }.getOrElse {
        raw
    }
}

private fun cropRegion(bitmap: Bitmap?, blk: UprightBox): Bitmap? {
    val bmp = bitmap ?: return null
    if (bmp.isRecycled || blk.imageWidth <= 0 || blk.imageHeight <= 0) return null
    val sx = bmp.width.toFloat() / blk.imageWidth.toFloat()
    val sy = bmp.height.toFloat() / blk.imageHeight.toFloat()
    val pad = 12
    val l = max(0, (blk.left * sx).toInt() - pad)
    val t = max(0, (blk.top * sy).toInt() - pad)
    val r = min(bmp.width, (blk.right * sx).toInt() + pad)
    val b = min(bmp.height, (blk.bottom * sy).toInt() + pad)
    val w = r - l
    val h = b - t
    if (w < 8 || h < 8) return null
    return runCatching { Bitmap.createBitmap(bmp, l, t, w, h) }.getOrNull()
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@OptIn(ExperimentalGetImage::class)
@Composable
fun AarogyaLensPane(
    vm: AppModel,
    voice: OfflineVoice? = null,
    onFreezeToVerify: (String) -> Unit,
    onAskTerm: (String) -> Unit,
    onClose: () -> Unit,
    onCameraError: () -> Unit,
) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current

    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var blocks by remember { mutableStateOf<List<UprightBox>>(emptyList()) }
    var lineBoxes by remember { mutableStateOf<List<UprightBox>>(emptyList()) }
    var qualityReport by remember { mutableStateOf<DocumentQualityReport?>(null) }
    var selectedBlock by remember { mutableStateOf<UprightBox?>(null) }
    var editedText by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    var latestFrame by remember { mutableStateOf<Bitmap?>(null) }
    var cropPreview by remember { mutableStateOf<Bitmap?>(null) }

    val latinRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val devanagariRecognizer = remember { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    fun openInspection(blk: UprightBox) {
        selectedBlock = blk
        editedText = blk.text
        paused = true
        cropPreview?.let { old -> if (!old.isRecycled) old.recycle() }
        cropPreview = cropRegion(latestFrame, blk)
    }

    fun closeInspection() {
        selectedBlock = null
        cropPreview?.let { old -> if (!old.isRecycled) old.recycle() }
        cropPreview = null
    }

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
            val uprightW = if (rotation == 90 || rotation == 270) proxy.height else proxy.width
            val uprightH = if (rotation == 90 || rotation == 270) proxy.width else proxy.height
            val snapshot = rotateUprightDownsampled(proxy)
            val measuredQuality = snapshot?.let { DocumentQuality.assessBitmap(it) }
            val input = InputImage.fromMediaImage(mediaImage, rotation)

            fun extractPair(visionText: Text): Pair<List<UprightBox>, List<UprightBox>> {
                val blkList = visionText.textBlocks.mapNotNull { blk ->
                    val box: Rect = blk.boundingBox ?: return@mapNotNull null
                    val cleaned = blk.text.trim()
                    if (cleaned.isEmpty() || uprightW <= 0 || uprightH <= 0) return@mapNotNull null
                    UprightBox(cleaned, box.left, box.top, box.right, box.bottom, uprightW, uprightH)
                }
                val lnList = visionText.textBlocks.flatMap { it.lines }.mapNotNull { ln ->
                    val box: Rect = ln.boundingBox ?: return@mapNotNull null
                    val cleaned = ln.text.trim()
                    if (cleaned.isEmpty() || uprightW <= 0 || uprightH <= 0) return@mapNotNull null
                    UprightBox(cleaned, box.left, box.top, box.right, box.bottom, uprightW, uprightH)
                }
                return blkList to lnList
            }

            val mergedTask = if (l == Lang.EN) {
                latinRecognizer.process(input).continueWith { task -> extractPair(task.result) }
            } else {
                val devTask = devanagariRecognizer.process(input)
                val latTask = latinRecognizer.process(input)
                Tasks.whenAllSuccess<Text>(devTask, latTask).continueWith {
                    val devPair = if (devTask.isSuccessful) extractPair(devTask.result) else emptyList<UprightBox>() to emptyList()
                    val latPair = if (latTask.isSuccessful) extractPair(latTask.result) else emptyList<UprightBox>() to emptyList()
                    LensGeometry.mergeDualScript(devPair.first, latPair.first) to
                        LensGeometry.mergeDualScript(devPair.second, latPair.second)
                }
            }

            mergedTask
                .addOnSuccessListener(ctx.mainExecutor) { (mergedBlocks, mergedLines) ->
                    if (!open || paused) {
                        snapshot?.let { if (!it.isRecycled) it.recycle() }
                        return@addOnSuccessListener
                    }
                    latestFrame?.let { old -> if (old !== snapshot && !old.isRecycled) old.recycle() }
                    latestFrame = snapshot
                    qualityReport = measuredQuality
                    blocks = mergedBlocks
                    lineBoxes = mergedLines
                }
                .addOnFailureListener(ctx.mainExecutor) {
                    snapshot?.let { if (!it.isRecycled) it.recycle() }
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
            latestFrame?.let { if (!it.isRecycled) it.recycle() }
            cropPreview?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black),
        ) {
            AndroidView({ previewView }, modifier = Modifier.fillMaxSize())
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(blocks) {
                        detectTapGestures { offset ->
                            val hit = LensGeometry.hitTest(
                                tapX = offset.x,
                                tapY = offset.y,
                                blocks = blocks,
                                viewW = size.width.toFloat(),
                                viewH = size.height.toFloat(),
                            )
                            if (hit != null) openInspection(hit)
                        }
                    },
            ) {
                blocks.forEach { b ->
                    val rect = LensGeometry.mapToViewport(
                        b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
                        b.imageWidth.toFloat(), b.imageHeight.toFloat(),
                        size.width, size.height,
                    )
                    if (rect.right >= 0f && rect.left <= size.width && rect.bottom >= 0f && rect.top <= size.height) {
                        val isSelected = selectedBlock == b
                        drawRect(
                            color = if (isSelected) Color(0xFF164234) else Color(0xFF5E6B47),
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width.coerceAtLeast(12f), rect.height.coerceAtLeast(12f)),
                            style = Stroke(width = if (isSelected) 5f else 2.5f),
                        )
                    }
                }
            }
        }

        qualityReport?.let { qr ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (qr.usableForOcr) c.sageSoft else c.warnBg,
                border = BorderStroke(1.dp, if (qr.usableForOcr) c.forest else c.hairline),
            ) {
                Text(
                    qr.guidance(l),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.ink,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = blocks.isNotEmpty() || lineBoxes.isNotEmpty(),
                onClick = {
                    val text = if (lineBoxes.isNotEmpty()) {
                        SpatialTableParser.reconstructLines(lineBoxes).joinToString("\n")
                    } else {
                        blocks.joinToString("\n\n") { it.text }
                    }
                    onFreezeToVerify(text)
                },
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
                    "Point the camera steadily at a printed report. Tap any highlighted box on screen or below to verify the cropped image and text.",
                    "कैमरा छपे रिपोर्ट पर स्थिर रखें। क्रॉप की गई छवि और पाठ जाँचने के लिए किसी भी बॉक्स पर टैप करें।",
                    "कॅमेरा छापील अहवालावर स्थिर धरा. क्रॉप प्रतिमा आणि मजकूर तपासण्यासाठी कोणत्याही चौकटीवर टॅप करा."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        } else {
            SectionCaption(l.t("Tap box on camera or list below (${blocks.size} detected)", "कैमरा बॉक्स या नीचे दी सूची पर टैप करें (${blocks.size})", "कॅमेरा चौकट किंवा खालील यादीवर टॅप करा (${blocks.size})"))
            blocks.take(8).forEach { blk ->
                val active = selectedBlock == blk
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { openInspection(blk) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) c.sageSoft else c.parchment,
                    border = BorderStroke(1.dp, if (active) c.forest else c.hairline),
                ) {
                    Text(blk.text, style = MaterialTheme.typography.bodyMedium, color = c.ink, modifier = Modifier.padding(10.dp))
                }
            }
        }
    }

    selectedBlock?.let {
        val matchedLabs = remember(editedText) { LabParser.extract(editedText) }
        val pickedWords = remember(editedText) { words(editedText).toSet() }
        val matchedTopic = remember(editedText, vm.topics) {
            vm.topics.firstOrNull { topic -> topic.aliases.any { alias -> words(alias).all { w -> w in pickedWords } } }
        }
        ModalBottomSheet(
            onDismissRequest = { closeInspection() },
            containerColor = c.paper,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        l.t("Inspect & verify region", "चयनित भाग जाँचें", "निवडलेला भाग तपासा"),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Lang.entries.forEach { langOption ->
                            FilterChip(
                                selected = l == langOption,
                                onClick = { vm.setLang(langOption) },
                                label = { Text(langOption.tag.uppercase()) },
                            )
                        }
                    }
                }

                cropPreview?.takeIf { !it.isRecycled }?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.hairline),
                        color = Color.White,
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = l.t("Cropped scan region", "क्रॉप स्कैन भाग", "क्रॉप केलेला भाग"),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp).padding(6.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }

                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(l.t("Edit OCR text if digits or units misread", "गलत अक्षर या अंक सुधारें", "अक्षर किंवा अंक चुकल्यास दुरुस्त करा")) },
                    minLines = 2,
                    maxLines = 4,
                )

                if (matchedLabs.isNotEmpty()) {
                    QuietPanel(containerColor = c.sageSoft, borderColor = c.forest) {
                        SectionCaption(l.t("Parsed printed lab row", "पढ़ी गई लैब पंक्ति", "ओळखलेली प्रयोगशाळा नोंद"))
                        matchedLabs.forEach { r ->
                            Text("${r.name}: ${r.value} ${r.unit} (${r.range})", style = MaterialTheme.typography.bodyLarge, color = c.forest)
                        }
                    }
                }

                if (matchedTopic != null) {
                    QuietPanel(containerColor = c.parchment) {
                        Text(matchedTopic.title(l), style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text(matchedTopic.body(l), style = MaterialTheme.typography.bodyMedium, color = c.muted)
                        Text(matchedTopic.url, style = MaterialTheme.typography.labelSmall, color = c.forest)
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = editedText.isNotBlank(),
                        onClick = {
                            val payload = editedText.trim()
                            closeInspection()
                            onAskTerm(payload)
                        },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Explain offline", "ऑफ़लाइन समझें", "ऑफलाइन समजून घ्या"))
                    }
                    OutlinedButton(
                        enabled = editedText.isNotBlank(),
                        onClick = {
                            val payload = editedText.trim()
                            closeInspection()
                            onFreezeToVerify(payload)
                        },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Verify full page", "पूर्ण पृष्ठ जाँचें", "पूर्ण पान तपासा"))
                    }
                    if (voice != null && (matchedTopic != null || editedText.isNotBlank())) {
                        TextButton(
                            onClick = {
                                val spoken = matchedTopic?.let { "${it.title(l)}. ${it.body(l)}" } ?: editedText
                                if (!voice.speak(spoken, l)) {
                                    vm.tell(l.t("Offline voice unavailable for this language.", "इस भाषा की ऑफ़लाइन आवाज़ उपलब्ध नहीं है।", "या भाषेसाठी ऑफलाइन आवाज उपलब्ध नाही."))
                                }
                            },
                        ) {
                            Text(l.t("Read aloud", "सुनें", "ऐका"))
                        }
                    }
                }
            }
        }
    }
}
