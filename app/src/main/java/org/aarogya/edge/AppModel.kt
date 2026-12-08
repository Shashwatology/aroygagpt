package org.aarogya.edge

import android.app.Application
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Turn(
    val q: String,
    val title: String,
    val text: String,
    val source: String?,
    val mode: String,
    val language: Lang,
    val citations: List<String> = emptyList(),
    val metrics: GenerationMetrics? = null,
)

class EncryptedHistoryStore(context: ContextAlias) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "history-vault"))
    private val alias = "aarogya.history.vault.v1"
    val exists get() = file.baseFile.exists()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun save(turns: List<Turn>) {
        val arr = JSONArray()
        turns.takeLast(30).forEach { t ->
            arr.put(
                JSONObject()
                    .put("q", t.q)
                    .put("title", t.title)
                    .put("text", t.text)
                    .put("source", t.source ?: "")
                    .put("mode", t.mode)
                    .put("lang", t.language.tag)
            )
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(arr.toString().toByteArray(Charsets.UTF_8))
        val stream = file.startWrite()
        try {
            stream.write(cipher.iv.size)
            stream.write(cipher.iv)
            stream.write(encrypted)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun read(): List<Turn> {
        if (!exists) return emptyList()
        val bytes = file.readFully()
        val size = bytes.first().toInt()
        if (size != 12 || bytes.size <= size + 1) return emptyList()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 1, size))
        val json = cipher.doFinal(bytes, 1 + size, bytes.size - 1 - size).toString(Charsets.UTF_8)
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val lang = Lang.entries.firstOrNull { it.tag == o.optString("lang") } ?: Lang.EN
            val src = o.optString("source").takeIf { it.isNotEmpty() }
            Turn(
                q = o.optString("q"),
                title = o.optString("title"),
                text = o.optString("text"),
                source = src,
                mode = o.optString("mode"),
                language = lang,
                citations = src?.let(::listOf).orEmpty(),
            )
        }
    }

    fun delete() {
        file.delete()
    }
}

private typealias ContextAlias = android.content.Context

class AppModel(val app: Application) : AndroidViewModel(app) {
    private val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val library = lazy { Knowledge(app) }
    private val preferences = app.getSharedPreferences("display", 0)
    val files = ModelFiles(app)
    private val note = PrivateNote(app)
    private val historyStore = EncryptedHistoryStore(app)
    private val recordStore = VerifiedRecordStore(app)

    var hasNote by mutableStateOf(note.exists); private set
    var language by mutableStateOf(Lang.entries.firstOrNull { it.tag == preferences.getString("language", "en") } ?: Lang.EN); private set
    var onboardingSeen by mutableStateOf(preferences.getBoolean("onboarding_seen", false)); private set
    var historyEnabled by mutableStateOf(preferences.getBoolean("history_enabled", false)); private set
    var highContrast by mutableStateOf(preferences.getBoolean("high_contrast", false)); private set
    var largeReadingText by mutableStateOf(preferences.getBoolean("large_reading_text", false)); private set

    var draft by mutableStateOf("")
    var topics by mutableStateOf(emptyList<Topic>()); private set
    val turns = mutableStateListOf<Turn>()
    val savedHistory = mutableStateListOf<Turn>()
    val verifiedRecords = mutableStateListOf<VerifiedRecord>()
    val unitComparisons get() = VerifiedRecordCodec.compareMatchingUnits(verifiedRecords)
    var busy by mutableStateOf(false); private set
    var loadingLabel by mutableStateOf(""); private set
    var notice by mutableStateOf(""); private set
    var activeSpec by mutableStateOf<ModelSpec?>(null); private set
    var installed by mutableStateOf(ModelSpec.entries.filter(files::installed)); private set
    var scan by mutableStateOf<Scan?>(null); private set
    var transcription by mutableStateOf(""); private set
    var confirmed by mutableStateOf(false); private set
    var pageType by mutableStateOf<String?>(null); private set
    @Volatile private var engine: InferenceEngine = KnowledgeOnlyEngine()
    private var job: Job? = null

    init {
        launchWork(app.getString(android.R.string.ok).let { "" }) {
            topics = withContext(worker) { library.value.topics }
            if (historyEnabled) {
                val restored = withContext(worker) { runCatching { historyStore.read() }.getOrDefault(emptyList()) }
                savedHistory.clear()
                savedHistory.addAll(restored)
            }
            val savedRecs = withContext(worker) { runCatching { recordStore.readAll() }.getOrDefault(emptyList()) }
            verifiedRecords.clear()
            verifiedRecords.addAll(savedRecs)
        }
    }

    fun setLang(value: Lang) {
        language = value
        preferences.edit().putString("language", value.tag).apply()
        notice = ""
    }

    fun completeOnboarding() {
        onboardingSeen = true
        preferences.edit().putBoolean("onboarding_seen", true).apply()
    }

    fun setHistoryOptIn(enabled: Boolean) {
        historyEnabled = enabled
        preferences.edit().putBoolean("history_enabled", enabled).apply()
        if (!enabled) {
            launchWork {
                withContext(worker) { historyStore.delete() }
                savedHistory.clear()
            }
        } else {
            persistHistorySnapshot()
        }
    }

    fun setHighContrastMode(enabled: Boolean) {
        highContrast = enabled
        preferences.edit().putBoolean("high_contrast", enabled).apply()
    }

    fun setLargeReadingMode(enabled: Boolean) {
        largeReadingText = enabled
        preferences.edit().putBoolean("large_reading_text", enabled).apply()
    }

    fun tell(message: String) { notice = message }
    fun clearNotice() { notice = "" }

    private fun launchWork(statusText: String = "", block: suspend () -> Unit) {
        if (busy) return
        busy = true
        loadingLabel = statusText
        notice = ""
        job = viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { problem(e.message) }
            catch (e: LinkageError) { problem("runtime") }
            finally {
                busy = false
                loadingLabel = ""
            }
        }
    }

    private fun problem(code: String?) {
        notice = when (code) {
            "wrong_file" -> language.t(
                "This file does not match the expected size or SHA-256 verification.",
                "यह फ़ाइल अपेक्षित आकार या SHA-256 जाँच से मेल नहीं खाती।",
                "ही फाइल अपेक्षित आकार किंवा SHA-256 तपासणीशी जुळत नाही."
            )
            "space" -> language.t(
                "Please free more device storage before importing this model.",
                "मॉडल आयात करने से पहले फ़ोन में और स्थान खाली करें।",
                "हे मॉडेल घेण्यापूर्वी उपकरणात अधिक जागा मोकळी करा."
            )
            "device" -> language.t(
                "Advanced AI is unavailable on this device. You can still explore health information.",
                "इस डिवाइस पर उन्नत AI उपलब्ध नहीं है। आप फिर भी स्वास्थ्य जानकारी देख सकते हैं।",
                "या उपकरणावर प्रगत AI उपलब्ध नाही. तुम्ही तरीही आरोग्य माहिती पाहू शकता."
            )
            "runtime" -> language.t(
                "The AI model couldn't start. You can still explore health information.",
                "AI मॉडल शुरू नहीं हो सका। आप फिर भी स्वास्थ्य जानकारी देख सकते हैं।",
                "AI मॉडेल सुरू होऊ शकले नाही. तुम्ही तरीही आरोग्य माहिती पाहू शकता."
            )
            else -> language.t(
                "We couldn't finish that step. Please check the file or try again.",
                "यह प्रक्रिया पूरी नहीं हो सकी। कृपया फ़ाइल जाँचें या फिर प्रयास करें।",
                "ही प्रक्रिया पूर्ण होऊ शकली नाही. कृपया फाइल तपासा किंवा पुन्हा प्रयत्न करा."
            )
        }
    }

    private fun append(turn: Turn): Int {
        if (turns.size >= 24) turns.removeAt(0)
        turns.add(turn)
        return turns.lastIndex
    }

    private fun persistHistorySnapshot() {
        if (!historyEnabled || turns.isEmpty()) return
        val snapshot = turns.toList()
        viewModelScope.launch(worker) {
            runCatching { historyStore.save(snapshot) }
            val loaded = runCatching { historyStore.read() }.getOrDefault(snapshot)
            withContext(Dispatchers.Main) {
                savedHistory.clear()
                savedHistory.addAll(loaded)
            }
        }
    }

    fun ask(query: String = draft, scanContext: String? = null) {
        val q = query.trim().take(1500)
        if (q.isEmpty() || busy) return
        val l = language
        draft = ""
        val route = Safety.route(q)
        val emergencyUrl = "https://www.mha.gov.in/emergency-response-support-system-erss"
        if (route != Route.LIBRARY) {
            append(Turn(q, "", Safety.message(route, l), if (route == Route.EMERGENCY) emergencyUrl else null, "", l))
            persistHistorySnapshot()
            return
        }
        val status = if (activeSpec != null) {
            l.t("Preparing grounded answer…", "संदर्भ-आधारित उत्तर तैयार हो रहा है…", "संदर्भावर आधारित उत्तर तयार होत आहे…")
        } else {
            l.t("Searching health library…", "स्वास्थ्य पुस्तकालय में खोज रहे हैं…", "आरोग्य ग्रंथालयात शोधत आहे…")
        }
        launchWork(status) {
            val matches = withContext(worker) { library.value.retrieve(q) }
            val decision = AdaptivePolicy.decide(
                RoutingSignals(
                    route = route,
                    language = l,
                    evidenceCount = matches.size,
                    totalRamBytes = files.ram,
                    medicalModelReady = activeSpec == ModelSpec.MEDICAL,
                    lightweightModelReady = activeSpec == ModelSpec.LIGHT,
                )
            )
            if (decision.pathway == ExecutionPathway.SAFE_ABSTENTION || matches.isEmpty()) {
                append(Turn(q, "", Safety.message(Route.OUTSIDE, l), null, "", l))
                persistHistorySnapshot()
                return@launchWork
            }
            val activeEngine: InferenceEngine = when (decision.pathway) {
                ExecutionPathway.MEDICAL_GROUNDED, ExecutionPathway.LIGHTWEIGHT_GROUNDED -> engine
                else -> KnowledgeOnlyEngine()
            }
            val slot = append(Turn(q, matches.first().title(l), "", matches.first().url, "", l))
            withContext(worker) {
                try {
                    activeEngine.generateStream(q, matches, l, scanContext).collect { answer ->
                        val topic = answer.topic
                        val bodyText = answer.generatedText ?: topic?.body(l) ?: Safety.message(Route.OUTSIDE, l)
                        val updated = Turn(
                            q = q,
                            title = topic?.title(l).orEmpty(),
                            text = bodyText,
                            source = topic?.url,
                            mode = answer.mode,
                            language = l,
                            citations = answer.citations,
                            metrics = answer.metrics,
                        )
                        withContext(Dispatchers.Main) { turns[slot] = updated }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    engine.release()
                    engine = KnowledgeOnlyEngine()
                    withContext(Dispatchers.Main) { activeSpec = null; problem("runtime") }
                    val fallback = engine.generate(q, matches, l)
                    val topic = fallback.topic
                    withContext(Dispatchers.Main) {
                        turns[slot] = Turn(q, topic?.title(l).orEmpty(), topic?.body(l) ?: Safety.message(Route.OUTSIDE, l), topic?.url, fallback.mode, l, fallback.citations)
                    }
                }
            }
            persistHistorySnapshot()
        }
    }

    fun chooseTopic(t: Topic) {
        val l = language
        append(Turn(t.title(l), t.title(l), t.body(l), t.url, l.t("Library · retrieved text", "पुस्तकालय · संदर्भ पाठ", "ग्रंथालय · संदर्भ मजकूर"), l, listOf(t.url)))
        persistHistorySnapshot()
    }

    fun clearChat() {
        if (!busy) turns.clear()
    }

    fun clearHistory() {
        if (busy) return
        launchWork {
            withContext(worker) { historyStore.delete() }
            savedHistory.clear()
        }
    }

    fun importModel(uri: Uri, spec: ModelSpec) = launchWork(
        language.t("Verifying model checksum…", "मॉडल फ़ाइल की जाँच हो रही है…", "मॉडेल फाइल तपासली जात आहे…")
    ) {
        withContext(worker) { files.import(uri, spec) }
        installed = ModelSpec.entries.filter(files::installed)
        activate(spec)
    }

    fun useModel(spec: ModelSpec?) = launchWork(
        if (spec != null) language.t("Starting local AI model…", "स्थानीय AI मॉडल शुरू हो रहा है…", "स्थानिक AI मॉडेल सुरू होत आहे…")
        else ""
    ) { activate(spec) }

    fun removeModel(spec: ModelSpec) = launchWork {
        if (activeSpec == spec) {
            withContext(worker) { engine.release(); engine = KnowledgeOnlyEngine() }
            activeSpec = null
        }
        withContext(worker) { files.delete(spec) }
        installed = ModelSpec.entries.filter(files::installed)
    }

    private suspend fun activate(spec: ModelSpec?) {
        activeSpec = null
        withContext(worker) {
            engine.release()
            engine = KnowledgeOnlyEngine()
            val candidate: InferenceEngine = when (spec) {
                ModelSpec.MEDICAL -> LiteRtMedicalEngine(files, app.cacheDir)
                ModelSpec.LIGHT -> LightweightLocalEngine(files, app.cacheDir)
                null -> KnowledgeOnlyEngine()
            }
            try { candidate.initialize(); engine = candidate }
            catch (e: Exception) { candidate.release(); throw IllegalStateException("runtime", e) }
        }
        activeSpec = spec
    }

    fun read(uri: Uri, temporary: File? = null) = launchWork(
        language.t("Reading your document…", "आपका दस्तावेज़ पढ़ा जा रहा है…", "तुमचे कागदपत्र वाचले जात आहे…")
    ) {
        try {
            val result = withContext(worker) { DocumentReader(app).read(uri, language) }
            scan = result
            editText(result.text)
            pageType = null
        } finally { temporary?.delete() }
    }

    fun editText(text: String) { transcription = text.take(24000); confirmed = false }
    fun loadFromLens(text: String) { scan = Scan(listOf(text), 1, 1); editText(text); pageType = null }
    fun confirm() { confirmed = transcription.isNotBlank() }
    fun forgetScan() { scan = null; editText(""); pageType = null }
    fun classifyPage() = launchWork(language.t("Inspecting page type…", "पृष्ठ का प्रकार देखा जा रहा है…", "पानाचा प्रकार तपासला जात आहे…")) {
        val bytes = scan?.image ?: return@launchWork
        pageType = withContext(worker) { engine.analyzeImage(bytes) } ?: "OTHER"
    }

    fun saveNote() = launchWork {
        if (confirmed) {
            val copy = transcription
            withContext(worker) { note.save(copy) }
            hasNote = true
            tell(language.t("Saved encrypted on this device.", "इस डिवाइस पर एन्क्रिप्ट कर सहेजा गया।", "या उपकरणावर कूटबद्ध जतन केले."))
        }
    }

    fun loadNote() = launchWork { val copy = withContext(worker) { note.read() }; scan = null; pageType = null; editText(copy); confirm() }
    fun deleteNote() = launchWork { withContext(worker) { note.delete() }; hasNote = false }

    fun saveVerifiedRecord(customTitle: String? = null) = launchWork {
        if (!confirmed || transcription.isBlank()) return@launchWork
        val textCopy = transcription
        val extracted = LabParser.extract(textCopy).map {
            VerifiedLabEntry(it.name, it.value, it.unit, it.range)
        }
        val title = customTitle?.takeIf { it.isNotBlank() }
            ?: textCopy.lineSequence().firstOrNull { it.isNotBlank() }?.take(48)
            ?: language.t("Verified document", "सत्यापित दस्तावेज़", "पडताळलेले कागदपत्र")
        val rec = VerifiedRecord(
            id = "rec-${System.currentTimeMillis()}",
            timestampMs = System.currentTimeMillis(),
            title = title,
            rawText = textCopy,
            labRows = extracted,
        )
        val next = (listOf(rec) + verifiedRecords).sortedByDescending { it.timestampMs }.take(50)
        withContext(worker) { recordStore.saveAll(next) }
        verifiedRecords.clear()
        verifiedRecords.addAll(next)
        tell(language.t("Added to local encrypted timeline.", "स्थानीय एन्क्रिप्टेड समयरेखा में सहेजा गया।", "स्थानिक कूटबद्ध टाइमलाइनमध्ये जतन केले."))
    }

    fun deleteVerifiedRecord(id: String) = launchWork {
        val next = verifiedRecords.filterNot { it.id == id }
        withContext(worker) {
            if (next.isEmpty()) recordStore.deleteAll() else recordStore.saveAll(next)
        }
        verifiedRecords.clear()
        verifiedRecords.addAll(next)
    }

    fun deleteAllLocalData() = launchWork {
        withContext(worker) {
            note.delete()
            historyStore.delete()
            recordStore.deleteAll()
        }
        turns.clear()
        savedHistory.clear()
        verifiedRecords.clear()
        hasNote = false
        scan = null
        editText("")
        pageType = null
        tell(language.t("All local health notes and history removed.", "सभी स्थानीय स्वास्थ्य नोट्स और इतिहास हटा दिए गए।", "सर्व स्थानिक आरोग्य नोंदी व इतिहास हटवला."))
    }

    fun cancel() { engine.cancelGeneration(); job?.cancel() }

    override fun onCleared() {
        engine.cancelGeneration()
        worker.executor.execute { engine.release(); if (library.isInitialized()) library.value.close(); worker.close() }
        super.onCleared()
    }
}
