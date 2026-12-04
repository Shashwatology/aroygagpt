package org.aarogya.edge

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.Executors

data class Turn(val q: String, val title: String, val text: String, val source: String?, val mode: String, val language: Lang)

class AppModel(val app: Application) : AndroidViewModel(app) {
    private val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val library = lazy { Knowledge(app) }
    private val preferences = app.getSharedPreferences("display",0)
    val files = ModelFiles(app)
    private val note = PrivateNote(app)
    var hasNote by mutableStateOf(note.exists); private set
    var language by mutableStateOf(Lang.entries.firstOrNull { it.tag == preferences.getString("language","en") } ?: Lang.EN); private set
    var draft by mutableStateOf("")
    var topics by mutableStateOf(emptyList<Topic>()); private set
    val turns = mutableStateListOf<Turn>()
    var busy by mutableStateOf(false); private set
    var notice by mutableStateOf(""); private set
    var activeSpec by mutableStateOf<ModelSpec?>(null); private set
    var installed by mutableStateOf(ModelSpec.entries.filter(files::installed)); private set
    var scan by mutableStateOf<Scan?>(null); private set
    var transcription by mutableStateOf(""); private set
    var confirmed by mutableStateOf(false); private set
    var pageType by mutableStateOf<String?>(null); private set
    @Volatile private var engine: InferenceEngine = KnowledgeOnlyEngine()
    private var job: Job? = null
    init { launchWork { topics = withContext(worker) { library.value.topics } } }

    fun setLang(value: Lang) {
        language = value
        preferences.edit().putString("language", value.tag).apply()
        notice = ""
    }
    fun tell(message: String) { notice = message }
    fun clearNotice() { notice = "" }
    private fun launchWork(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = ""
        job = viewModelScope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { problem(e.message) }
            catch (e: LinkageError) { problem("runtime") }
            finally { busy = false }
        }
    }
    private fun problem(code: String?) {
        notice = when (code) {
            "wrong_file" -> language.t("File size or checksum differs from the supported release.","फ़ाइल का आकार या चेकसम मेल नहीं खाता।","फाइलचा आकार किंवा चेकसम जुळत नाही.")
            "space" -> language.t("Free more storage for this model.","मॉडल के लिए अधिक जगह खाली करें।","मॉडेलसाठी आणखी जागा मोकळी करा.")
            "device" -> language.t("This model needs more device memory.","इस मॉडल को अधिक मेमोरी चाहिए।","या मॉडेलला अधिक मेमरी हवी.")
            "runtime" -> language.t("The local model could not start. The library is available.","स्थानीय मॉडल शुरू नहीं हुआ। पुस्तकालय उपलब्ध है।","स्थानिक मॉडेल सुरू झाले नाही. ग्रंथालय उपलब्ध आहे.")
            else -> language.t("This operation could not finish. Check the file or try again.","प्रक्रिया पूरी नहीं हुई। फ़ाइल जाँचें या फिर प्रयास करें।","प्रक्रिया पूर्ण झाली नाही. फाइल तपासा किंवा पुन्हा प्रयत्न करा.")
        }
    }
    private fun append(turn: Turn) {
        if (turns.size >= 24) turns.removeAt(0)
        turns.add(turn)
    }
    fun ask(query: String = draft) {
        val q = query.trim().take(1500)
        if (q.isEmpty() || busy) return
        val l = language
        draft = ""
        val route = Safety.route(q)
        val emergencyUrl = "https://www.mha.gov.in/emergency-response-support-system-erss"
        if (route != Route.LIBRARY) {
            append(Turn(q,"",Safety.message(route,l),if (route == Route.EMERGENCY) emergencyUrl else null,"",l))
            return
        }
        launchWork {
            val answer = withContext(worker) {
                val matches = library.value.retrieve(q)
                if (matches.isEmpty()) Answer(null,"")
                else try { engine.generate(q,matches,l) } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    engine.release()
                    engine = KnowledgeOnlyEngine()
                    withContext(Dispatchers.Main) { activeSpec = null; problem("runtime") }
                    engine.generate(q,matches,l)
                }
            }
            val topic = answer.topic
            append(Turn(q,topic?.title(l).orEmpty(),topic?.body(l) ?: Safety.message(Route.OUTSIDE,l),topic?.url,answer.mode,l))
        }
    }
    fun chooseTopic(t: Topic) {
        val l = language
        append(Turn(t.title(l),t.title(l),t.body(l),t.url,l.t("Library","पुस्तकालय","ग्रंथालय"),l))
    }
    fun clearChat() { if (!busy) turns.clear() }
    fun importModel(uri: Uri, spec: ModelSpec) = launchWork {
        withContext(worker) { files.import(uri,spec) }
        installed = ModelSpec.entries.filter(files::installed)
        activate(spec)
    }
    fun useModel(spec: ModelSpec?) = launchWork { activate(spec) }
    private suspend fun activate(spec: ModelSpec?) {
        activeSpec = null
        withContext(worker) {
            engine.release()
            engine = KnowledgeOnlyEngine()
            val candidate: InferenceEngine = when (spec) {
                ModelSpec.MEDICAL -> LiteRtMedicalEngine(files,app.cacheDir)
                ModelSpec.LIGHT -> LightweightLocalEngine(files,app.cacheDir)
                null -> KnowledgeOnlyEngine()
            }
            try { candidate.initialize(); engine = candidate }
            catch (e: Exception) { candidate.release(); throw IllegalStateException("runtime",e) }
        }
        activeSpec = spec
    }
    fun read(uri: Uri, temporary: File? = null) = launchWork {
        try {
            val result = withContext(worker) { DocumentReader(app).read(uri,language) }
            scan = result
            editText(result.text)
            pageType = null
        } finally { temporary?.delete() }
    }
    fun editText(text: String) { transcription = text.take(24000); confirmed = false }
    fun confirm() { confirmed = transcription.isNotBlank() }
    fun forgetScan() { scan = null; editText(""); pageType = null }
    fun classifyPage() = launchWork {
        val bytes = scan?.image ?: return@launchWork
        pageType = withContext(worker) { engine.analyzeImage(bytes) } ?: "OTHER"
    }
    fun saveNote() = launchWork {
        if (confirmed) { val copy = transcription; withContext(worker) { note.save(copy) }; hasNote = true
            tell(language.t("Saved on this device.","इस डिवाइस पर सहेजा गया।","या उपकरणावर जतन केले.")) }
    }
    fun loadNote() = launchWork { val copy = withContext(worker) { note.read() }; scan = null; pageType = null; editText(copy); confirm() }
    fun deleteNote() = launchWork { withContext(worker) { note.delete() }; hasNote = false }
    fun cancel() { engine.cancelGeneration(); job?.cancel() }
    override fun onCleared() {
        engine.cancelGeneration()
        worker.executor.execute { engine.release(); if (library.isInitialized()) library.value.close(); worker.close() }
        super.onCleared()
    }
}
