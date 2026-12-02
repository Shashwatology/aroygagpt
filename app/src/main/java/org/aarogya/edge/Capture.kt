package org.aarogya.edge

import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

@Composable
fun Capture(lang: Lang, onImage: (File) -> Unit, onClose: () -> Unit, onError: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val preview = remember { PreviewView(ctx) }
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    var ready by remember { mutableStateOf(false) }
    var taking by remember { mutableStateOf(false) }
    DisposableEffect(owner) {
        var open = true
        var provider: ProcessCameraProvider? = null
        val useCase = Preview.Builder().build().also { it.surfaceProvider = preview.surfaceProvider }
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            if (open) try {
                val camera = future.get()
                provider = camera
                camera.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA,useCase,capture)
                ready = true
            } catch (_: Exception) { onError() }
        },ctx.mainExecutor)
        onDispose { open = false; provider?.unbind(useCase,capture) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AndroidView({ preview },Modifier.fillMaxWidth().height(320.dp))
        Row {
            Button(enabled = ready && !taking, onClick = {
                taking = true
                val file = File.createTempFile("capture-", ".jpg",ctx.cacheDir)
                capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(),ctx.mainExecutor,object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) { onImage(file) }
                    override fun onError(exception: ImageCaptureException) { file.delete(); onError() }
                })
            }) { Text(lang.t("Capture page","पृष्ठ की फ़ोटो लें","पानाचा फोटो घ्या")) }
            TextButton(enabled = !taking, onClick=onClose) { Text(lang.t("Close","बंद करें","बंद करा")) }
        }
    }
}
