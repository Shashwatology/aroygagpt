package org.aarogya.edge

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.*
import android.speech.tts.TextToSpeech
import java.util.Locale

class OfflineVoice(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private var ready = false
    private val tts = TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS }
    fun speak(text: String, lang: Lang): Boolean {
        if (!ready) return false
        val voice = tts.voices.orEmpty().firstOrNull {
            it.locale.language == lang.tag && !it.isNetworkConnectionRequired && "notInstalled" !in it.features.orEmpty()
        } ?: return false
        if (tts.setVoice(voice) != TextToSpeech.SUCCESS) return false
        return tts.speak(text.take(3500),TextToSpeech.QUEUE_FLUSH,null,"reference") == TextToSpeech.SUCCESS
    }
    fun listen(lang: Lang, result: (String?) -> Unit) {
        stopListening()
        if (Build.VERSION.SDK_INT < 33 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) { result(null); return }
        val rec = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = rec
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag + "-IN")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
        fun finish(text: String?) {
            if (recognizer === rec) { stopListening(); result(text) }
        }
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onError(error: Int) = finish(null)
            override fun onResults(results: Bundle?) = finish(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
        })
        rec.checkRecognitionSupport(intent, context.mainExecutor, object : RecognitionSupportCallback {
            override fun onError(error: Int) = finish(null)
            override fun onSupportResult(support: RecognitionSupport) {
                if (recognizer !== rec) return
                val tag = support.installedOnDeviceLanguages.firstOrNull { Locale.forLanguageTag(it).language == lang.tag }
                if (tag == null) finish(null) else rec.startListening(intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,tag))
            }
        })
    }
    fun stopListening() { val old = recognizer; recognizer = null; old?.destroy() }
    fun close() { stopListening(); tts.stop(); tts.shutdown() }
}
