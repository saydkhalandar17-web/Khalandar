package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMode
import com.example.data.model.NexoraCatalogs
import com.example.ui.components.NeonPulseLoader
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.StreamUiState
import com.example.ui.viewmodel.ToolsViewModel

@Composable
fun CodingCenterScreen(
    toolsViewModel: ToolsViewModel,
    codingEnabled: Boolean,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val codingState by toolsViewModel.codingState.collectAsStateWithLifecycle()

    var selectedLang by rememberSaveable { mutableStateOf("Kotlin") }
    var selectedAction by rememberSaveable { mutableStateOf("Generate Code") }
    var taskPrompt by rememberSaveable { mutableStateOf("") }
    var sourceCode by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Code, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Column {
                Text(
                    text = "AI Development Center",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "HTML, CSS, JS, Java, Python, C, C++, Kotlin, PHP, SQL, React, Node.js",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        if (!codingEnabled) {
            NexoraGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = MaterialTheme.colorScheme.error
            ) {
                Text(
                    text = "Coding Center is paused by Admin Khalandar.",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Text("Language / Stack", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexoraCatalogs.codingLanguages.forEach { lang ->
                FilterChip(
                    selected = selectedLang == lang,
                    onClick = { selectedLang = lang },
                    label = { Text(lang) }
                )
            }
        }

        Text("Developer Operation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexoraCatalogs.codingActions.forEach { action ->
                FilterChip(
                    selected = selectedAction == action,
                    onClick = { selectedAction = action },
                    label = { Text(action) }
                )
            }
        }

        OutlinedTextField(
            value = taskPrompt,
            onValueChange = { taskPrompt = it },
            label = { Text("Describe what to build, debug, or document") },
            placeholder = { Text("e.g., Build a responsive portfolio page or fix NullPointerException") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coding_prompt_input"),
            minLines = 2,
            maxLines = 4
        )

        OutlinedTextField(
            value = sourceCode,
            onValueChange = { sourceCode = it },
            label = { Text("Paste source code or compiler error (optional)") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coding_source_input"),
            textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp),
            minLines = 4,
            maxLines = 8
        )

        Button(
            onClick = {
                toolsViewModel.runCodingAction(
                    language = selectedLang,
                    action = selectedAction,
                    taskPrompt = taskPrompt,
                    existingCode = sourceCode
                )
            },
            enabled = codingEnabled && (taskPrompt.isNotBlank() || sourceCode.isNotBlank()),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("run_coding_button")
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text("$selectedAction ($selectedLang)")
        }

        when (val state = codingState) {
            StreamUiState.Idle -> Unit
            StreamUiState.Loading -> {
                NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    NeonPulseLoader("Compiling $selectedLang neural output...")
                }
            }
            is StreamUiState.Streaming -> {
                NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "$selectedLang • Streaming...",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SelectionContainer {
                        Text(
                            text = state.text,
                            style = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, lineHeight = 19.sp)
                        )
                    }
                }
            }
            is StreamUiState.Success -> {
                NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$selectedLang • $selectedAction",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row {
                            IconButton(onClick = { copyToClipboard(context, state.text) }) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy code",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    SelectionContainer {
                        Text(
                            text = state.text,
                            style = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, lineHeight = 19.sp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = {
                        toolsViewModel.saveResultToHistory(
                            title = "$selectedLang: $selectedAction",
                            prompt = taskPrompt.ifBlank { sourceCode.take(80) },
                            response = state.text,
                            mode = ChatMode.CODING,
                            language = "English",
                            codeLanguage = selectedLang
                        )
                    }) {
                        Text("Save to Chat History")
                    }
                }
            }
            is StreamUiState.Error -> {
                NexoraGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = MaterialTheme.colorScheme.error
                ) {
                    Text(text = state.message, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
