package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMode
import com.example.data.model.ChatSession
import com.example.data.model.NexoraCatalogs
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.NeonPulseLoader
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.copyToClipboard
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.PendingChatLaunch
import com.example.ui.viewmodel.StreamUiState
import com.example.ui.viewmodel.UiState
import java.util.Locale

private data class ChatPreset(val label: String, val prefix: String)

private val CHAT_PRESETS = listOf(
    ChatPreset("AI Writing", "Write a polished, compelling piece on: "),
    ChatPreset("AI Research", "Provide a structured research breakdown with key insights on: "),
    ChatPreset("AI Math", "Solve step-by-step with clear mathematical reasoning: "),
    ChatPreset("Business AI", "Provide a practical business strategy and KPI analysis for: "),
    ChatPreset("Data Analysis", "Analyze these trends, metrics, or dataset patterns: "),
    ChatPreset("Resume Builder", "Draft an ATS-friendly resume and bullet achievements for: "),
    ChatPreset("Presentation", "Create a 10-slide presentation outline with talking points for: ")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    chatViewModel: ChatViewModel,
    pendingLaunch: PendingChatLaunch?,
    onConsumeLaunch: () -> Unit,
    defaultLanguage: String,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val chatsState by chatViewModel.chatsState.collectAsStateWithLifecycle()
    val messagesState by chatViewModel.messagesState.collectAsStateWithLifecycle()
    val streamState by chatViewModel.streamState.collectAsStateWithLifecycle()
    val selectedChatId by chatViewModel.selectedChatId.collectAsStateWithLifecycle()
    val selectedLanguage by chatViewModel.selectedLanguage.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
            }
        }
        instance
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    LaunchedEffect(defaultLanguage) {
        chatViewModel.setLanguage(defaultLanguage)
    }

    LaunchedEffect(pendingLaunch) {
        if (pendingLaunch != null) {
            chatViewModel.startNewChat(pendingLaunch.mode)
            if (pendingLaunch.promptPrefix.isNotBlank()) {
                inputText = pendingLaunch.promptPrefix
            }
            onConsumeLaunch()
        }
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "NEXORA AI Chat",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (selectedChatId == null) "New Conversation" else "Saved Cloud Thread",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row {
                IconButton(
                    onClick = { showHistorySheet = true },
                    modifier = Modifier.testTag("chat_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = "Saved conversations",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = { chatViewModel.startNewChat(ChatMode.CHAT) },
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddComment,
                        contentDescription = "New chat",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Language selector
        LanguageSelectorRow(
            selectedLanguage = selectedLanguage,
            onLanguageSelected = { chatViewModel.setLanguage(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Assistant Specialization Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CHAT_PRESETS.forEach { preset ->
                AssistChip(
                    onClick = { inputText = preset.prefix },
                    label = { Text(preset.label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Chat Feed
        Box(modifier = Modifier.weight(1f)) {
            if (messages.isEmpty() && streamState is StreamUiState.Idle) {
                NexoraGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                ) {
                    Text(
                        text = "NEXORA Neural Assistant Ready",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ask anything across AI Writing, Research, Mathematics, Business Strategy, Data Analysis, Resumes, Presentations, or Multilingual Chat. Conversations auto-save to your cloud history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubble(
                            message = msg,
                            onSpeak = { textToSpeak ->
                                val tag = NexoraCatalogs.supportedLanguages
                                    .firstOrNull { it.name == selectedLanguage }?.bcp47Tag ?: "en-US"
                                tts.language = Locale.forLanguageTag(tag)
                                tts.speak(textToSpeak.take(3500), TextToSpeech.QUEUE_FLUSH, null, "nexora_tts")
                            }
                        )
                    }

                    if (streamState is StreamUiState.Loading) {
                        item(key = "loading_indicator") {
                            NeonPulseLoader("NEXORA AI is thinking...")
                        }
                    } else if (streamState is StreamUiState.Streaming) {
                        val streamingText = (streamState as StreamUiState.Streaming).text
                        item(key = "streaming_bubble") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(0.92f)
                            ) {
                                Text(
                                    text = streamingText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else if (streamState is StreamUiState.Error) {
                        val err = (streamState as StreamUiState.Error).message
                        item(key = "error_bubble") {
                            NexoraGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentColor = MaterialTheme.colorScheme.error
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Composer Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask NEXORA AI in $selectedLanguage...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input"),
                maxLines = 4,
                shape = MaterialTheme.shapes.medium
            )
            FilledIconButton(
                onClick = {
                    val toSend = inputText.trim()
                    if (toSend.isNotBlank()) {
                        inputText = ""
                        chatViewModel.sendMessage(toSend)
                    }
                },
                enabled = inputText.isNotBlank() &&
                    streamState !is StreamUiState.Loading &&
                    streamState !is StreamUiState.Streaming,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("send_chat_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send prompt"
                )
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Saved Conversations",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                when (val state = chatsState) {
                    is UiState.Loading -> NeonPulseLoader("Loading history...")
                    is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Text(
                                text = "No saved conversations yet. Send a message to start one.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(state.data, key = { it.id }) { session ->
                                    SavedChatRow(
                                        session = session,
                                        onSelect = {
                                            chatViewModel.selectChat(session.id)
                                            showHistorySheet = false
                                        },
                                        onPin = { chatViewModel.togglePin(session) },
                                        onDelete = { chatViewModel.deleteChat(session.id) }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isUser) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(14.dp)
        ) {
            Text(
                text = if (isUser) "You" else "NEXORA AI",
                style = MaterialTheme.typography.labelSmall,
                color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface
                )
            }
            if (!isUser) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { onSpeak(message.text) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Speak reply",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(
                        onClick = { copyToClipboard(context, message.text) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy reply",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedChatRow(
    session: ChatSession,
    onSelect: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${session.mode} • ${session.language} • ${session.messageCount} msgs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            IconButton(onClick = onPin) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Pin conversation",
                    tint = if (session.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete conversation",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
