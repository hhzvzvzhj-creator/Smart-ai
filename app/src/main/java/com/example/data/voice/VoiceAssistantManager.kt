package com.example.data.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val rmsDb: Float = 0f,
    val partialTranscript: String = "",
    val finalTranscript: String = "",
    val statusText: String = "Tap mic to start speaking",
    val errorMessage: String? = null,
    val speechRecognizerAvailable: Boolean = true,
    val ttsReady: Boolean = false,
    val availableVoices: List<String> = emptyList(),
    val selectedVoiceName: String? = null,
)

class VoiceAssistantManager(private val context: Context) {
    private val _state = MutableStateFlow(
        VoiceUiState(
            speechRecognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var onFinalResultCallback: ((String) -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val voices = tts?.voices
                        ?.filter { it.locale.language in setOf("en", "ur", "ar", "hi") }
                        ?.map { it.name }
                        ?.sorted()
                        ?.take(12)
                        .orEmpty()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(
                                isSpeaking = true,
                                statusText = "Speaking...",
                            )
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.value = _state.value.copy(
                                isSpeaking = false,
                                statusText = "Tap mic to speak again",
                            )
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.value = _state.value.copy(
                                isSpeaking = false,
                                statusText = "Voice playback finished",
                            )
                        }
                    })
                    _state.value = _state.value.copy(
                        ttsReady = true,
                        availableVoices = voices,
                        selectedVoiceName = tts?.defaultVoice?.name,
                    )
                }
            }
        } catch (_: Exception) {
            _state.value = _state.value.copy(ttsReady = false)
        }
    }

    fun startListening(localeTag: String, onFinalResult: (String) -> Unit) {
        stopSpeaking()
        onFinalResultCallback = onFinalResult

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                speechRecognizerAvailable = false,
                errorMessage = "Speech recognition service is not installed on this device.",
                statusText = "Speech recognition unavailable",
            )
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(
                            isListening = true,
                            errorMessage = null,
                            partialTranscript = "",
                            statusText = "Listening ($localeTag)...",
                        )
                    }

                    override fun onBeginningOfSpeech() {
                        _state.value = _state.value.copy(statusText = "Hearing your voice...")
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1.0f)
                        _state.value = _state.value.copy(rmsDb = normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsDb = 0f,
                            statusText = "Processing speech...",
                        )
                    }

                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Network error during speech recognition."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Try again."
                            else -> "Voice recognition stopped (code $error)."
                        }
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsDb = 0f,
                            errorMessage = msg,
                            statusText = "Tap mic to try again",
                        )
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsDb = 0f,
                            finalTranscript = text,
                            partialTranscript = text,
                            statusText = if (text.isNotEmpty()) "Heard: ready" else "No speech captured",
                        )
                        if (text.isNotEmpty()) {
                            onFinalResultCallback?.invoke(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull().orEmpty()
                        if (partial.isNotEmpty()) {
                            _state.value = _state.value.copy(partialTranscript = partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = e.localizedMessage ?: "Failed to start microphone.",
                statusText = "Tap mic to try again",
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(
            isListening = false,
            rmsDb = 0f,
            statusText = "Tap mic to start speaking",
        )
    }

    fun speak(text: String, localeTag: String, speed: Float) {
        val cleanText = text
            .replace(Regex("[*_`#>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1500)
        if (cleanText.isBlank() || !_state.value.ttsReady) return

        try {
            tts?.language = Locale.forLanguageTag(localeTag)
            tts?.setSpeechRate(speed.coerceIn(0.6f, 1.8f))
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "smart_ai_tts_${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }

    fun selectVoice(voiceName: String) {
        val target = tts?.voices?.firstOrNull { it.name == voiceName }
        if (target != null) {
            tts?.voice = target
            _state.value = _state.value.copy(selectedVoiceName = target.name)
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
    }
}
