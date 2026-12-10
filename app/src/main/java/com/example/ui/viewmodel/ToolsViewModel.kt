package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.NexoraAiService
import com.example.data.model.ChatMode
import com.example.data.repository.NexoraRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ToolsViewModel(
    private val repository: NexoraRepository,
    private val aiService: NexoraAiService
) : ViewModel() {

    // Coding Center State
    private val _codingState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val codingState: StateFlow<StreamUiState> = _codingState.asStateFlow()

    // Image Studio States
    private val _visionState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val visionState: StateFlow<StreamUiState> = _visionState.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    // Document & PDF Tools State
    private val _documentState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val documentState: StateFlow<StreamUiState> = _documentState.asStateFlow()

    // Voice Assistant State
    private val _voiceState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val voiceState: StateFlow<StreamUiState> = _voiceState.asStateFlow()

    fun runCodingAction(
        language: String,
        action: String,
        taskPrompt: String,
        existingCode: String
    ) {
        if (taskPrompt.isBlank() && existingCode.isBlank()) {
            _codingState.value = StreamUiState.Error("Provide a coding task or paste code first.")
            return
        }
        viewModelScope.launch {
            _codingState.value = StreamUiState.Loading
            val fullPrompt = buildString {
                appendLine("You are the NEXORA AI Development Center expert engineer.")
                appendLine("Target Technology/Language: $language")
                appendLine("Requested Operation: $action")
                if (taskPrompt.isNotBlank()) {
                    appendLine("Instructions: $taskPrompt")
                }
                if (existingCode.isNotBlank()) {
                    appendLine("Source Code / Error Log:")
                    appendLine("```")
                    appendLine(existingCode.take(12000))
                    appendLine("```")
                }
                appendLine("Deliver clean, production-grade code, concise root-cause diagnostics when debugging, and structured documentation when requested.")
            }
            try {
                var resultText = ""
                aiService.streamSinglePrompt(fullPrompt).collect { accumulated ->
                    resultText = accumulated
                    _codingState.value = StreamUiState.Streaming(accumulated)
                }
                if (resultText.isNotBlank()) {
                    repository.incrementUsage(((fullPrompt.length + resultText.length) / 4L).coerceAtLeast(15L))
                    _codingState.value = StreamUiState.Success(resultText)
                } else {
                    _codingState.value = StreamUiState.Error("Model returned an empty coding response.")
                }
            } catch (e: TimeoutCancellationException) {
                _codingState.value = StreamUiState.Error("Coding request timed out. Try a shorter snippet.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coding request failed", e)
                repository.logAppError("CodingCenter", e.localizedMessage ?: "Error", "error")
                _codingState.value = StreamUiState.Error(e.localizedMessage ?: "Coding generation failed.")
            }
        }
    }

    fun saveResultToHistory(title: String, prompt: String, response: String, mode: ChatMode, language: String, codeLanguage: String? = null) {
        viewModelScope.launch {
            val created = repository.createChatSession(title, mode, language, prompt)
            created.getOrNull()?.let { chatId ->
                repository.appendMessage(chatId, "user", prompt, mode, language, codeLanguage)
                repository.appendMessage(chatId, "model", response, mode, language, codeLanguage)
            }
        }
    }

    fun analyzeImage(bitmap: Bitmap, question: String) {
        val cleanQuestion = question.trim().ifBlank { "Describe and analyze everything important in this image." }
        viewModelScope.launch {
            _visionState.value = StreamUiState.Loading
            try {
                val answer = aiService.analyzeImages(listOf(bitmap), cleanQuestion)
                repository.incrementUsage((answer.length / 4L).coerceAtLeast(20L))
                _visionState.value = StreamUiState.Success(answer)
            } catch (e: TimeoutCancellationException) {
                _visionState.value = StreamUiState.Error("Image analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                repository.logAppError("ImageVision", e.localizedMessage ?: "Error", "error")
                _visionState.value = StreamUiState.Error(e.localizedMessage ?: "Image analysis failed.")
            }
        }
    }

    fun generateImage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) {
            _imageGenState.value = ImageGenUiState.Error("Enter an image prompt first.")
            return
        }
        viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            try {
                val bmp = aiService.generateImage(clean)
                repository.incrementUsage(50L)
                _imageGenState.value = ImageGenUiState.Success(bmp, clean)
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = ImageGenUiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                repository.logAppError("ImageGen", e.localizedMessage ?: "Error", "error")
                _imageGenState.value = ImageGenUiState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    fun editImage(inputBitmap: Bitmap, instruction: String) {
        val clean = instruction.trim()
        if (clean.isBlank()) {
            _imageGenState.value = ImageGenUiState.Error("Enter an edit instruction first.")
            return
        }
        viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            try {
                val bmp = aiService.editImage(inputBitmap, clean)
                repository.incrementUsage(50L)
                _imageGenState.value = ImageGenUiState.Success(bmp, clean)
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = ImageGenUiState.Error("Image editing timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image edit failed", e)
                repository.logAppError("ImageEdit", e.localizedMessage ?: "Error", "error")
                _imageGenState.value = ImageGenUiState.Error(e.localizedMessage ?: "Image editing failed.")
            }
        }
    }

    fun analyzeDocument(
        docName: String,
        extractedText: String?,
        pdfPageBitmaps: List<Bitmap>,
        userQuestion: String,
        targetLanguage: String
    ) {
        if (extractedText.isNullOrBlank() && pdfPageBitmaps.isEmpty()) {
            _documentState.value = StreamUiState.Error("Please select a PDF or text document first.")
            return
        }
        val cleanQuestion = userQuestion.trim().ifBlank {
            "Provide a clear executive summary, key takeaways, and action items."
        }
        viewModelScope.launch {
            _documentState.value = StreamUiState.Loading
            try {
                if (pdfPageBitmaps.isNotEmpty()) {
                    val prompt = "Document filename: $docName\nLanguage: $targetLanguage\nTask: $cleanQuestion"
                    val answer = aiService.analyzeImages(pdfPageBitmaps, prompt)
                    repository.incrementUsage((answer.length / 4L).coerceAtLeast(25L))
                    _documentState.value = StreamUiState.Success(answer)
                } else {
                    val prompt = buildString {
                        appendLine("You are NEXORA AI Document Intelligence.")
                        appendLine("Document: $docName")
                        appendLine("Respond in: $targetLanguage")
                        appendLine("Task: $cleanQuestion")
                        appendLine()
                        appendLine("Document Content:")
                        append(extractedText.orEmpty().take(18000))
                    }
                    var finalOutput = ""
                    aiService.streamSinglePrompt(prompt).collect { accumulated ->
                        finalOutput = accumulated
                        _documentState.value = StreamUiState.Streaming(accumulated)
                    }
                    if (finalOutput.isNotBlank()) {
                        repository.incrementUsage((finalOutput.length / 4L).coerceAtLeast(20L))
                        _documentState.value = StreamUiState.Success(finalOutput)
                    } else {
                        _documentState.value = StreamUiState.Error("Model returned an empty document summary.")
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _documentState.value = StreamUiState.Error("Document analysis timed out. Try fewer pages or a shorter prompt.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document analysis failed", e)
                repository.logAppError("DocumentTools", e.localizedMessage ?: "Error", "error")
                _documentState.value = StreamUiState.Error(e.localizedMessage ?: "Document analysis failed.")
            }
        }
    }

    fun askVoiceAssistant(
        spokenPrompt: String,
        language: String,
        voiceTranslationTarget: String?
    ) {
        val clean = spokenPrompt.trim()
        if (clean.isBlank()) {
            _voiceState.value = StreamUiState.Error("Speak or enter a voice prompt first.")
            return
        }
        viewModelScope.launch {
            _voiceState.value = StreamUiState.Loading
            val prompt = if (!voiceTranslationTarget.isNullOrBlank()) {
                "Translate the following spoken message accurately into $voiceTranslationTarget. Provide only the clear translated speech text so it can be spoken aloud naturally:\n\n$clean"
            } else {
                "You are NEXORA AI Voice Assistant. Respond concisely and naturally in $language so your response sounds great when spoken aloud:\n\n$clean"
            }
            try {
                var finalOutput = ""
                aiService.streamSinglePrompt(prompt).collect { accumulated ->
                    finalOutput = accumulated
                    _voiceState.value = StreamUiState.Streaming(accumulated)
                }
                if (finalOutput.isNotBlank()) {
                    repository.incrementUsage((finalOutput.length / 4L).coerceAtLeast(10L))
                    _voiceState.value = StreamUiState.Success(finalOutput)
                } else {
                    _voiceState.value = StreamUiState.Error("Voice assistant returned an empty reply.")
                }
            } catch (e: TimeoutCancellationException) {
                _voiceState.value = StreamUiState.Error("Voice request timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice assistant failed", e)
                repository.logAppError("VoiceAssistant", e.localizedMessage ?: "Error", "error")
                _voiceState.value = StreamUiState.Error(e.localizedMessage ?: "Voice assistant failed.")
            }
        }
    }

    companion object {
        private const val TAG = "ToolsViewModel"
    }
}
