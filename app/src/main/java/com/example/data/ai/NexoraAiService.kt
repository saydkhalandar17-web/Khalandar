package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "NexoraAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class NexoraAiService {

    private val systemPrompt = content {
        text(
            "You are NEXORA AI, an all-in-one futuristic artificial intelligence platform " +
                "founded and owned by Khalandar. Provide clear, accurate, structured, helpful responses. " +
                "Never claim hacking is impossible. Never invent private account access or fake credentials. " +
                "Respect the user's requested language and format code cleanly in markdown code blocks."
        )
    }

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryTextModel by lazy {
        buildTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val imageGenModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryTextModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackTextModel) }
    }

    fun streamChatReply(
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        mode: ChatMode,
        targetLanguage: String
    ): Flow<String> = flow {
        val modeInstruction = when (mode) {
            ChatMode.CHAT -> ""
            ChatMode.CODING -> "[Mode: Coding Center] Provide clean, production-ready code with clear explanations."
            ChatMode.VOICE -> "[Mode: Voice Assistant] Respond concisely and conversationally so it sounds natural when read aloud."
            ChatMode.DOCUMENT -> "[Mode: Document Intelligence] Analyze structure, key findings, and action items clearly."
            ChatMode.IMAGE -> "[Mode: Visual Intelligence] Describe and analyze visual details thoroughly."
            ChatMode.TRANSLATE -> "[Mode: Global Translator] Translate accurately, preserve tone/nuance, and note detected source language."
        }
        val langDirective = if (targetLanguage == "Auto-Detect") {
            "Detect the user's language automatically and reply in that same language."
        } else {
            "Respond in $targetLanguage unless the user asks for another target language."
        }

        val fullPrompt = buildString {
            if (modeInstruction.isNotBlank()) appendLine(modeInstruction)
            appendLine(langDirective)
            appendLine()
            append(userPrompt)
        }

        val history: List<Content> = historyMessages.takeLast(14).map { msg ->
            content(role = if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryTextModel.startChat(history = history)
                val accumulated = StringBuilder()
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emittedAny = true
                        emit(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("Primary model returned an empty response.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (emittedAny) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary stream timed out before first token; falling back", e)
            streamFallbackChat(history, fullPrompt).collect { emit(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary stream failed with transient error; falling back", e)
            streamFallbackChat(history, fullPrompt).collect { emit(it) }
        }
    }

    private fun streamFallbackChat(history: List<Content>, prompt: String): Flow<String> = flow {
        withTimeout(FALLBACK_TIMEOUT_MS) {
            val chat = fallbackTextModel.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
        }
    }

    fun streamSinglePrompt(prompt: String): Flow<String> = flow {
        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val accumulated = StringBuilder()
                primaryTextModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emittedAny = true
                        emit(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("Model returned an empty response.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (emittedAny) throw e
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val accumulated = StringBuilder()
                fallbackTextModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) throw IllegalStateException("Fallback model returned empty text.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransientAiFailure(e)) throw e
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val accumulated = StringBuilder()
                fallbackTextModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) throw IllegalStateException("Fallback model returned empty text.")
            }
        }
    }

    suspend fun analyzeImages(bitmaps: List<Bitmap>, promptText: String): String {
        val multimodalPrompt = content {
            bitmaps.take(4).forEach { image(it) }
            text(promptText)
        }
        val response = runWithFallback { model ->
            model.generateContent(multimodalPrompt)
        }
        return response.text?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Model returned an empty analysis.")
    }

    suspend fun generateImage(promptText: String): Bitmap {
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = imageGenModel.generateContent(promptText)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException(
                "No image was returned. Note: Gemini image generation requires a Firebase Blaze billing plan."
            )
        }
    }

    suspend fun editImage(inputBitmap: Bitmap, editInstruction: String): Bitmap {
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = imageGenModel.generateContent(
                content {
                    image(inputBitmap)
                    text(editInstruction)
                }
            )
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException(
                "No edited image was returned. Note: Gemini image generation requires a Firebase Blaze billing plan."
            )
        }
    }
}
