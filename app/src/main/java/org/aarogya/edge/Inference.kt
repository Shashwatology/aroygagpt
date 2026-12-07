package org.aarogya.edge

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

enum class ModelSpec(val display: String, val bytes: Long, val sha: String, val revision: String, val minRam: Long) {
    MEDICAL("MedGemma 2 E4B", 4692606976L, "559f7104cf562b26d201019879ab3f122b5566817915bdb3b86099c3e6f4d793", "077ef7b1dcf9f25bc846966d45fbe7f9264a3ddc", 11_000_000_000),
    LIGHT("OLMo 2 1B", 933543936L, "aa3a27afd2ed3fe7d3870bf53dc6fa04a191f98d5d10028979524de9fb64b117", "423cfd834190797d0ca29725c0a1aee6508fabf0", 5_400_000_000)
}

class ModelFiles(private val app: Context) {
    private val dir = File(app.noBackupFilesDir, "models").apply { mkdirs() }
    val ram = ActivityManager.MemoryInfo().also { app.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem
    fun file(m: ModelSpec) = File(dir, m.sha + ".litertlm")
    fun supported(m: ModelSpec) = "arm64-v8a" in Build.SUPPORTED_ABIS && ram >= m.minRam
    fun installed(m: ModelSpec) = file(m).let { it.isFile && it.length() == m.bytes }
    fun delete(m: ModelSpec): Boolean = file(m).delete()
    suspend fun import(uri: Uri, spec: ModelSpec) {
        require(supported(spec)) { "device" }
        val cr = app.contentResolver
        val declared = cr.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
        }
        require(declared == null || declared < 0 || declared == spec.bytes) { "wrong_file" }
        require(dir.usableSpace > spec.bytes + (256L shl 20)) { "space" }
        val staged = File.createTempFile("import-", ".part", dir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var count = 0L
            requireNotNull(cr.openInputStream(uri)).use { input ->
                staged.outputStream().use { output ->
                    val buf = ByteArray(1024 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        count += n
                        require(count <= spec.bytes) { "wrong_file" }
                        digest.update(buf, 0, n)
                        output.write(buf, 0, n)
                    }
                    output.fd.sync()
                }
            }
            require(count == spec.bytes && digest.digest().joinToString("") { "%02x".format(it) } == spec.sha) { "wrong_file" }
            Files.move(staged.toPath(), file(spec).toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            staged.delete()
        }
    }
}

data class GenerationMetrics(
    val loadMs: Long = 0L,
    val firstTokenMs: Long = 0L,
    val totalMs: Long = 0L,
    val validatedResponseMs: Long = 0L,
    val outputChars: Int = 0,
    val grounded: Boolean = false,
)

data class Answer(
    val topic: Topic?,
    val mode: String,
    val generatedText: String? = null,
    val citations: List<String> = emptyList(),
    val metrics: GenerationMetrics? = null,
    val streaming: Boolean = false,
)

interface InferenceEngine {
    fun initialize()
    suspend fun generate(q: String, options: List<Topic>, l: Lang, scanContext: String? = null): Answer =
        generateStream(q, options, l, scanContext).last()
    fun generateStream(q: String, options: List<Topic>, l: Lang, scanContext: String? = null): Flow<Answer>
    suspend fun analyzeImage(jpeg: ByteArray): String?
    fun cancelGeneration()
    fun release()
    fun getCapabilities(): Set<String>
}

class KnowledgeOnlyEngine : InferenceEngine {
    override fun initialize() {}
    override fun generateStream(q: String, options: List<Topic>, l: Lang, scanContext: String?) = flow {
        val top = options.firstOrNull()
        emit(
            Answer(
                topic = top,
                mode = l.t("Library · retrieved text", "पुस्तकालय · संदर्भ पाठ", "ग्रंथालय · संदर्भ मजकूर"),
                citations = top?.let { listOf(it.url) }.orEmpty(),
            )
        )
    }
    override suspend fun analyzeImage(jpeg: ByteArray): String? = null
    override fun cancelGeneration() {}
    override fun release() {}
    override fun getCapabilities() = setOf("retrieval")
}

abstract class LocalGroundedEngine(
    private val files: ModelFiles,
    val spec: ModelSpec,
    private val cache: File,
) : InferenceEngine {
    private var engine: Engine? = null
    private var loadMs: Long = 0L
    @Volatile private var active: Conversation? = null

    override fun initialize() {
        require(files.supported(spec) && files.installed(spec)) { "device" }
        val startNs = System.nanoTime()
        for (backend in listOf(Backend.GPU(), Backend.CPU())) {
            val runtime = Engine(
                EngineConfig(
                    files.file(spec).path,
                    backend = backend,
                    visionBackend = if (spec == ModelSpec.MEDICAL) backend else null,
                    maxNumTokens = 2048,
                    cacheDir = cache.absolutePath,
                )
            )
            try {
                runtime.initialize()
                engine = runtime
                loadMs = (System.nanoTime() - startNs) / 1_000_000L
                return
            } catch (e: Exception) {
                runCatching { runtime.close() }
                if (backend is Backend.CPU) throw e
            }
        }
    }

    override fun generateStream(
        q: String,
        options: List<Topic>,
        l: Lang,
        scanContext: String?,
    ) = flow {
        val top = options.firstOrNull()
        if (top == null) {
            emit(Answer(null, spec.display + l.t(" · no reference", " · संदर्भ नहीं", " · संदर्भ नाही")))
            return@flow
        }
        val prompt = GroundedPromptBuilder.build(q, options, l, scanContext)
        val raw = StringBuilder()
        val genStartNs = System.nanoTime()
        var firstTokenNs = 0L
        val modeStreaming = spec.display + l.t(" · generating", " · उत्तर बन रहा है", " · उत्तर तयार होत आहे")

        var abortedUnsafe = false
        requireNotNull(engine).createConversation().use { conversation ->
            active = conversation
            try {
                conversation.sendMessageAsync(prompt, maxOutputToken = 160).collect { piece ->
                    val chunk = piece.toString()
                    if (chunk.isNotEmpty()) {
                        if (firstTokenNs == 0L) firstTokenNs = System.nanoTime()
                        raw.append(chunk)
                        if (OutputValidator.containsUnsafePartial(raw.toString())) {
                            abortedUnsafe = true
                            runCatching { conversation.cancelProcess() }
                        } else {
                            // Never emit unvalidated raw prose before final OutputValidator pass.
                            emit(
                                Answer(
                                    topic = top,
                                    mode = modeStreaming,
                                    generatedText = l.t(
                                        "Checking references and validating safety…",
                                        "संदर्भ और सुरक्षा की जाँच हो रही है…",
                                        "संदर्भ आणि सुरक्षिततेची तपासणी सुरू आहे…"
                                    ),
                                    citations = options.map { it.url },
                                    streaming = true,
                                )
                            )
                        }
                    }
                }
            } finally {
                active = null
            }
        }

        val totalMs = (System.nanoTime() - genStartNs) / 1_000_000L
        val ttftMs = if (firstTokenNs == 0L) totalMs else (firstTokenNs - genStartNs) / 1_000_000L
        val validation = if (abortedUnsafe) {
            ValidationResult(false, "", "aborted_unsafe_stream")
        } else {
            OutputValidator.validate(raw.toString(), options)
        }
        val validatedMs = (System.nanoTime() - genStartNs) / 1_000_000L
        if (validation.accepted) {
            emit(
                Answer(
                    topic = top,
                    mode = spec.display + l.t(" · grounded", " · संदर्भ-आधारित", " · संदर्भ-आधारित"),
                    generatedText = validation.text,
                    citations = options.map { it.url },
                    metrics = GenerationMetrics(loadMs, ttftMs, totalMs, validatedMs, validation.text.length, grounded = true),
                    streaming = false,
                )
            )
        } else {
            emit(
                Answer(
                    topic = top,
                    mode = spec.display + l.t(" · fallback reference", " · सुरक्षित संदर्भ", " · सुरक्षित संदर्भ"),
                    generatedText = null,
                    citations = listOf(top.url),
                    metrics = GenerationMetrics(loadMs, ttftMs, totalMs, validatedMs, 0, grounded = false),
                    streaming = false,
                )
            )
        }
    }

    override suspend fun analyzeImage(jpeg: ByteArray): String? {
        if (spec != ModelSpec.MEDICAL) return null
        val input = Contents.of(
            Content.ImageBytes(jpeg),
            Content.Text("Classify this page as LAB, PRESCRIPTION, OTHER. Return one label only.")
        )
        return requireNotNull(engine).createConversation().use { conversation ->
            active = conversation
            try {
                conversation.sendMessage(input, maxOutputToken = 12).toString().trim()
                    .takeIf { it in setOf("LAB", "PRESCRIPTION", "OTHER") }
            } finally {
                active = null
            }
        }
    }

    override fun cancelGeneration() { runCatching { active?.cancelProcess() } }
    override fun release() { engine?.close(); engine = null; loadMs = 0L }
    override fun getCapabilities() = if (spec == ModelSpec.MEDICAL) setOf("grounded-generation", "page-type") else setOf("grounded-generation")
}

class LiteRtMedicalEngine(files: ModelFiles, cache: File) : LocalGroundedEngine(files, ModelSpec.MEDICAL, cache)
class LightweightLocalEngine(files: ModelFiles, cache: File) : LocalGroundedEngine(files, ModelSpec.LIGHT, cache)
