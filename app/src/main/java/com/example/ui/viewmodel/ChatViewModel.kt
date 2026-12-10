package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.NexoraAiService
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMode
import com.example.data.model.ChatSession
import com.example.data.repository.NexoraRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: NexoraRepository,
    private val aiService: NexoraAiService,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _activeMode = MutableStateFlow(ChatMode.CHAT)
    val activeMode: StateFlow<ChatMode> = _activeMode.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("English")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _streamState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val streamState: StateFlow<StreamUiState> = _streamState.asStateFlow()

    private val _translationState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val translationState: StateFlow<StreamUiState> = _translationState.asStateFlow()

    val chatsState: StateFlow<UiState<List<ChatSession>>> = repository.observeChats(currentUserId)
        .map<List<ChatSession>, UiState<List<ChatSession>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load chat history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(currentUserId, chatId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Success(emptyList()))

    fun selectChat(chatId: String?) {
        _selectedChatId.value = chatId
        _streamState.value = StreamUiState.Idle
    }

    fun setMode(mode: ChatMode) {
        _activeMode.value = mode
    }

    fun setLanguage(language: String) {
        _selectedLanguage.value = language
    }

    fun startNewChat(mode: ChatMode = _activeMode.value) {
        _selectedChatId.value = null
        _activeMode.value = mode
        _streamState.value = StreamUiState.Idle
    }

    fun togglePin(chat: ChatSession) {
        viewModelScope.launch {
            repository.togglePinChat(chat.id, !chat.pinned)
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            if (_selectedChatId.value == chatId) {
                _selectedChatId.value = null
            }
            repository.deleteChatSession(chatId)
        }
    }

    fun sendMessage(userText: String) {
        val cleanText = userText.trim()
        if (cleanText.isBlank()) return

        viewModelScope.launch {
            _streamState.value = StreamUiState.Loading
            val mode = _activeMode.value
            val language = _selectedLanguage.value
            val existingHistory = (messagesState.value as? UiState.Success)?.data ?: emptyList()

            val chatId = _selectedChatId.value ?: run {
                val title = cleanText.take(48).ifBlank { "${mode.label} Chat" }
                val created = repository.createChatSession(title, mode, language, cleanText)
                if (created.isFailure) {
                    val msg = created.exceptionOrNull()?.localizedMessage ?: "Failed to start chat session."
                    _streamState.value = StreamUiState.Error(msg)
                    return@launch
                }
                created.getOrThrow().also { _selectedChatId.value = it }
            }

            val userAppend = repository.appendMessage(
                chatId = chatId,
                role = "user",
                text = cleanText,
                mode = mode,
                language = language
            )
            if (userAppend.isFailure) {
                _streamState.value = StreamUiState.Error(
                    userAppend.exceptionOrNull()?.localizedMessage ?: "Failed to save message"
                )
                return@launch
            }

            try {
                var finalReply = ""
                aiService.streamChatReply(
                    historyMessages = existingHistory,
                    userPrompt = cleanText,
                    mode = mode,
                    targetLanguage = language
                ).collect { accumulated ->
                    finalReply = accumulated
                    _streamState.value = StreamUiState.Streaming(accumulated)
                }

                if (finalReply.isNotBlank()) {
                    repository.appendMessage(
                        chatId = chatId,
                        role = "model",
                        text = finalReply,
                        mode = mode,
                        language = language
                    )
                    val estimatedTokens = ((cleanText.length + finalReply.length) / 4L).coerceAtLeast(10L)
                    repository.incrementUsage(estimatedTokens)
                    _streamState.value = StreamUiState.Success(finalReply)
                } else {
                    _streamState.value = StreamUiState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                repository.logAppError("AiChat", e.message ?: "Timeout", "warning")
                _streamState.value = StreamUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                repository.logAppError("AiChat", e.localizedMessage ?: "Unknown error", "error")
                _streamState.value = StreamUiState.Error(
                    e.localizedMessage ?: "AI generation failed."
                )
            }
        }
    }

    fun translateText(inputText: String, sourceLang: String, targetLang: String) {
        val clean = inputText.trim()
        if (clean.isBlank()) {
            _translationState.value = StreamUiState.Error("Enter text to translate.")
            return
        }
        viewModelScope.launch {
            _translationState.value = StreamUiState.Loading
            val prompt = buildString {
                appendLine("You are NEXORA AI Global Translator.")
                if (sourceLang == "Auto-Detect") {
                    appendLine("Automatically detect the source language, name it briefly on the first line as 'Detected Language: <Language>', then provide the natural translation into $targetLang.")
                } else {
                    appendLine("Translate the following text accurately from $sourceLang into $targetLang, preserving tone and meaning.")
                }
                appendLine()
                append(clean)
            }
            try {
                var finalOutput = ""
                aiService.streamSinglePrompt(prompt).collect { accumulated ->
                    finalOutput = accumulated
                    _translationState.value = StreamUiState.Streaming(accumulated)
                }
                if (finalOutput.isNotBlank()) {
                    repository.incrementUsage(((clean.length + finalOutput.length) / 4L).coerceAtLeast(8L))
                    _translationState.value = StreamUiState.Success(finalOutput)
                } else {
                    _translationState.value = StreamUiState.Error("Empty translation returned.")
                }
            } catch (e: TimeoutCancellationException) {
                _translationState.value = StreamUiState.Error("Translation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                repository.logAppError("Translator", e.localizedMessage ?: "Translation failed", "error")
                _translationState.value = StreamUiState.Error(e.localizedMessage ?: "Translation failed.")
            }
        }
    }

    companion object {
        private const val TAG = "ChatViewModel"
    }
}
