package com.example.data

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Classe UNIQUE dédiée aux services vocaux Android gratuits (SpeechRecognizer + TextToSpeech en français).
 */
class VoiceService(context: Context) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    init {
        try {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = textToSpeech?.setLanguage(Locale.FRENCH)
                    ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                            activeOnDone?.invoke()
                            activeOnDone = null
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                            activeOnDone?.invoke()
                            activeOnDone = null
                        }
                    })
                } else {
                    Log.w("VoiceService", "TTS initialization failed: $status")
                }
            }
        } catch (e: Exception) {
            Log.e("VoiceService", "TTS error", e)
        }
    }

    private var activeOnDone: (() -> Unit)? = null

    fun isRecognitionAvailable(): Boolean = try {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    } catch (_: Exception) {
        false
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun startListening(
        onFinalResult: (String) -> Unit,
        onErrorMessage: (String) -> Unit
    ) {
        if (!isRecognitionAvailable()) {
            val msg = "La reconnaissance vocale n'est pas disponible sur cet appareil."
            _voiceError.value = msg
            onErrorMessage(msg)
            return
        }
        stopSpeaking()
        stopListening()
        _partialText.value = ""
        _voiceError.value = null

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Coupure réseau pendant l'écoute."
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "Je n'ai pas entendu clairement. Réessayez."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Aucun son détecté. Appuyez pour parler."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Permission du micro refusée."
                        else -> "Erreur de reconnaissance vocale."
                    }
                    _voiceError.value = message
                    onErrorMessage(message)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    _partialText.value = ""
                    if (text.isNotEmpty()) {
                        onFinalResult(text)
                    } else {
                        onErrorMessage("Aucun texte reconnu.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    _partialText.value = text
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            val msg = "Impossible de démarrer le micro."
            _voiceError.value = msg
            onErrorMessage(msg)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            _isListening.value = false
        }
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val clean = text
            .replace(Regex("```[\\s\\S]*?```"), " bloc de code omis ")
            .replace(Regex("[#*_`>]"), "")
            .trim()
        if (clean.isEmpty()) {
            onDone?.invoke()
            return
        }
        if (!ttsReady || textToSpeech == null) {
            _voiceError.value = "La synthèse vocale française n'est pas disponible."
            onDone?.invoke()
            return
        }
        activeOnDone = onDone
        _isSpeaking.value = true
        textToSpeech?.speak(clean.take(1500), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        activeOnDone = null
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
    }

    fun release() {
        stopListening()
        stopSpeaking()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
    }
}
