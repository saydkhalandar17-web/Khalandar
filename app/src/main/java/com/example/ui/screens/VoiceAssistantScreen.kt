package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMode
import com.example.data.model.NexoraCatalogs
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.StreamResultPanel
import com.example.ui.viewmodel.StreamUiState
import com.example.ui.viewmodel.ToolsViewModel
import java.util.Locale

@Composable
fun VoiceAssistantScreen(
    toolsViewModel: ToolsViewModel,
    defaultLanguage: String,
    voiceEnabled: Boolean,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val voiceState by toolsViewModel.voiceState.collectAsStateWithLifecycle()

    var spokenText by rememberSaveable { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var voiceTranslateMode by rememberSaveable { mutableStateOf(false) }
    var sourceLanguage by rememberSaveable { mutableStateOf(defaultLanguage) }
    var targetLanguage by rememberSaveable { mutableStateOf("Hindi") }
    var micStatusNote by remember { mutableStateOf<String?>(null) }
    var autoSpeakReplies by rememberSaveable { mutableStateOf(true) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
            }
        }
        instance
    }

    val speechAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    val speechRecognizer = remember(context, speechAvailable) {
        if (speechAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    fun startListeningInternal() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            micStatusNote = "On-device Speech Recognition service unavailable on this device. Type your prompt below to use AI + Voice Output."
            return
        }
        val bcp47 = NexoraCatalogs.supportedLanguages
            .firstOrNull { it.name == sourceLanguage }?.bcp47Tag ?: "en-US"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                micStatusNote = "Listening in $sourceLanguage..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                micStatusNote = "Speech recognition ended (code $error). You can retry or type below."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty()
                if (transcript.isNotBlank()) {
                    spokenText = transcript
                    micStatusNote = "Captured: \"$transcript\""
                    toolsViewModel.askVoiceAssistant(
                        spokenPrompt = transcript,
                        language = sourceLanguage,
                        voiceTranslationTarget = if (voiceTranslateMode) targetLanguage else null
                    )
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    spokenText = partial
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListeningInternal()
        } else {
            micStatusNote = "Microphone permission denied. Enable microphone in settings or type below."
        }
    }

    LaunchedEffect(voiceState) {
        if (voiceState is StreamUiState.Success && autoSpeakReplies) {
            val reply = (voiceState as StreamUiState.Success).text
            val langName = if (voiceTranslateMode) targetLanguage else sourceLanguage
            val tag = NexoraCatalogs.supportedLanguages.firstOrNull { it.name == langName }?.bcp47Tag ?: "en-US"
            tts.language = Locale.forLanguageTag(tag)
            tts.speak(reply.take(3500), TextToSpeech.QUEUE_FLUSH, null, "nexora_voice")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
            tts.stop()
            tts.shutdown()
        }
    }

    val pulse = rememberInfiniteTransition(label = "voiceOrb")
    val orbScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.18f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "NEXORA Voice Assistant",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Hands-free speech recognition, AI neural voice replies, and real-time voice translation.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!voiceEnabled) {
            NexoraGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = MaterialTheme.colorScheme.error
            ) {
                Text(
                    text = "Voice Assistant is currently disabled by Admin Khalandar.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Animated Voice Orb
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(orbScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                )
                            )
                        )
                        .border(
                            width = 2.dp,
                            color = if (isListening) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    FilledIconButton(
                        onClick = {
                            if (isListening) {
                                speechRecognizer?.stopListening()
                                isListening = false
                            } else {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    startListeningInternal()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = voiceEnabled,
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("voice_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Start voice recognition",
                            modifier = Modifier.size(34.dp),
                            tint = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isListening) "Listening... Speak now" else "Tap microphone to speak",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (micStatusNote != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = micStatusNote.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Settings Card
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Voice Translation Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Speak in one language, reply & speak in another", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = voiceTranslateMode,
                    onCheckedChange = { voiceTranslateMode = it },
                    modifier = Modifier.testTag("voice_translate_switch")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto-Speak AI Replies (TTS)", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = autoSpeakReplies, onCheckedChange = { autoSpeakReplies = it })
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Input / Assistant Language", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.height(4.dp))
            LanguageSelectorRow(
                selectedLanguage = sourceLanguage,
                onLanguageSelected = { sourceLanguage = it },
                includeAutoDetect = false
            )
            if (voiceTranslateMode) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Translate Voice Output To", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(4.dp))
                LanguageSelectorRow(
                    selectedLanguage = targetLanguage,
                    onLanguageSelected = { targetLanguage = it },
                    includeAutoDetect = false
                )
            }
        }

        // Text / Transcript Input + Send
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = spokenText,
                onValueChange = { spokenText = it },
                label = { Text("Voice transcript or quick prompt") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_prompt_input"),
                maxLines = 3
            )
            FilledIconButton(
                onClick = {
                    toolsViewModel.askVoiceAssistant(
                        spokenPrompt = spokenText,
                        language = sourceLanguage,
                        voiceTranslationTarget = if (voiceTranslateMode) targetLanguage else null
                    )
                },
                enabled = voiceEnabled && spokenText.isNotBlank(),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("voice_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send voice prompt")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { tts.stop() }) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Stop Voice")
            }
            if (voiceState is StreamUiState.Success) {
                Button(onClick = {
                    val reply = (voiceState as StreamUiState.Success).text
                    toolsViewModel.saveResultToHistory(
                        title = "Voice: ${spokenText.take(36)}",
                        prompt = spokenText,
                        response = reply,
                        mode = ChatMode.VOICE,
                        language = if (voiceTranslateMode) targetLanguage else sourceLanguage
                    )
                }) {
                    Text("Save Transcript")
                }
            }
        }

        StreamResultPanel(
            state = voiceState,
            title = if (voiceTranslateMode) "Translated Voice Output ($targetLanguage)" else "Voice Assistant Reply",
            onSpeak = { text ->
                val langName = if (voiceTranslateMode) targetLanguage else sourceLanguage
                val tag = NexoraCatalogs.supportedLanguages.firstOrNull { it.name == langName }?.bcp47Tag ?: "en-US"
                tts.language = Locale.forLanguageTag(tag)
                tts.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "nexora_voice_replay")
            }
        )
    }
}
