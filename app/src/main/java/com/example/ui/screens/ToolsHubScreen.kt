package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMode
import com.example.data.model.NexoraCatalogs
import com.example.data.model.PlatformConfig
import com.example.data.model.ToolIntegrationType
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.NeonPulseLoader
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.StreamResultPanel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.ImageGenUiState
import com.example.ui.viewmodel.PendingChatLaunch
import com.example.ui.viewmodel.ToolsViewModel

@Composable
fun ToolsHubScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    toolsViewModel: ToolsViewModel,
    chatViewModel: ChatViewModel,
    platformConfig: PlatformConfig,
    defaultLanguage: String,
    onLaunchChatTool: (PendingChatLaunch) -> Unit,
    onNavigateTab: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val tabs = listOf("AI Tools", "Image Studio", "PDF & Docs", "Translator", "Web & Social")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        Text(
            text = "NEXORA AI Hub",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        ScrollableTabRow(
            selectedTabIndex = selectedSubTab.coerceIn(0, tabs.lastIndex),
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedSubTab == index,
                    onClick = { onSelectSubTab(index) },
                    text = { Text(title, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        when (selectedSubTab) {
            0 -> AiToolsLibraryTab(
                onLaunchChatTool = onLaunchChatTool,
                onNavigateTab = onNavigateTab,
                onSelectSubTab = onSelectSubTab
            )
            1 -> ImageStudioTab(
                toolsViewModel = toolsViewModel,
                imageGenEnabled = platformConfig.imageGenEnabled
            )
            2 -> DocumentPdfTab(
                toolsViewModel = toolsViewModel,
                documentToolsEnabled = platformConfig.documentToolsEnabled,
                defaultLanguage = defaultLanguage
            )
            3 -> TranslatorTab(
                chatViewModel = chatViewModel,
                defaultLanguage = defaultLanguage
            )
            4 -> SocialIntegrationsTab()
        }
    }
}

@Composable
private fun AiToolsLibraryTab(
    onLaunchChatTool: (PendingChatLaunch) -> Unit,
    onNavigateTab: (String) -> Unit,
    onSelectSubTab: (Int) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    val filteredTools = remember(searchQuery, selectedCategory) {
        NexoraCatalogs.aiTools.filter { tool ->
            val matchesCat = selectedCategory == "All" || tool.category == selectedCategory
            val matchesQuery = searchQuery.isBlank() ||
                tool.name.contains(searchQuery, ignoreCase = true) ||
                tool.description.contains(searchQuery, ignoreCase = true) ||
                tool.category.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search AI tools across 10 categories...") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexoraCatalogs.toolCategories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        filteredTools.forEach { tool ->
            NexoraGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = when (tool.integrationType) {
                    ToolIntegrationType.NATIVE_GEMINI -> MaterialTheme.colorScheme.secondary
                    ToolIntegrationType.AUTHORIZED_LINK -> MaterialTheme.colorScheme.primary
                    ToolIntegrationType.EXTERNAL_API_REQUIRED -> MaterialTheme.colorScheme.outline
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tool.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Surface(
                        color = if (tool.integrationType == ToolIntegrationType.EXTERNAL_API_REQUIRED) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = tool.integrationType.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tool.integrationType == ToolIntegrationType.EXTERNAL_API_REQUIRED) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tool.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (tool.integrationType == ToolIntegrationType.EXTERNAL_API_REQUIRED) {
                    OutlinedButton(
                        onClick = {
                            Toast.makeText(
                                context,
                                "Unavailable without external third-party API authorization.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    ) {
                        Text("External API Required (Not Bundled)")
                    }
                } else {
                    Button(
                        onClick = {
                            when (tool.targetMode) {
                                ChatMode.CODING -> onNavigateTab("coding")
                                ChatMode.VOICE -> onNavigateTab("voice")
                                ChatMode.IMAGE -> onSelectSubTab(1)
                                ChatMode.DOCUMENT -> onSelectSubTab(2)
                                ChatMode.TRANSLATE -> onSelectSubTab(3)
                                ChatMode.CHAT -> {
                                    onLaunchChatTool(
                                        PendingChatLaunch(
                                            mode = ChatMode.CHAT,
                                            promptPrefix = tool.presetPrompt,
                                            title = tool.name
                                        )
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open ${tool.name}")
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageStudioTab(
    toolsViewModel: ToolsViewModel,
    imageGenEnabled: Boolean
) {
    val context = LocalContext.current
    val visionState by toolsViewModel.visionState.collectAsStateWithLifecycle()
    val imageGenState by toolsViewModel.imageGenState.collectAsStateWithLifecycle()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var visionQuestion by rememberSaveable { mutableStateOf("Describe this image in detail and extract any text or key insights.") }
    var imagePrompt by rememberSaveable { mutableStateOf("") }
    var editInstruction by rememberSaveable { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = decodeScaledBitmap(context, uri, maxSize = 1024)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Image, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Image Understanding & Editing", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick any photo securely via Android Photo Picker for multimodal AI analysis or AI image editing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (selectedBitmap == null) "Select Photo from Device" else "Change Selected Photo")
            }

            selectedBitmap?.let { bmp ->
                Spacer(modifier = Modifier.height(10.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Selected photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = visionQuestion,
                    onValueChange = { visionQuestion = it },
                    label = { Text("Ask AI about this image") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { toolsViewModel.analyzeImage(bmp, visionQuestion) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Analyze Image with Gemini Vision")
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editInstruction,
                    onValueChange = { editInstruction = it },
                    label = { Text("AI Edit instruction (e.g., Add neon cyber lighting)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { toolsViewModel.editImage(bmp, editInstruction) },
                    enabled = imageGenEnabled && editInstruction.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Edit Photo with Nano Banana 2.1")
                }
            }
        }

        StreamResultPanel(state = visionState, title = "Image Understanding Result")

        // Text-to-Image Generation
        NexoraGlassCard(modifier = Modifier.fillMaxWidth(), accentColor = MaterialTheme.colorScheme.primary) {
            Text(
                text = "AI Image Generation (Nano Banana 2.1)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Describe any scene, logo concept, or artwork. Synthesis takes 30–60 seconds.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = imagePrompt,
                onValueChange = { imagePrompt = it },
                label = { Text("Image generation prompt") },
                placeholder = { Text("e.g., Futuristic cyber city skyline in neon purple and blue, 8k concept art") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_gen_prompt"),
                minLines = 2
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { toolsViewModel.generateImage(imagePrompt) },
                enabled = imageGenEnabled && imagePrompt.isNotBlank() && imageGenState !is ImageGenUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_gen_button")
            ) {
                Text(if (imageGenEnabled) "Generate Image" else "Disabled by Admin")
            }
        }

        when (val state = imageGenState) {
            ImageGenUiState.Idle -> Unit
            ImageGenUiState.Loading -> {
                NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    NeonPulseLoader("Synthesizing image with Nano Banana 2.1 (30–60s)...")
                }
            }
            is ImageGenUiState.Success -> {
                NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Generated Artwork",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        bitmap = state.bitmap.asImageBitmap(),
                        contentDescription = state.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                }
            }
            is ImageGenUiState.Error -> {
                NexoraGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = MaterialTheme.colorScheme.error
                ) {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentPdfTab(
    toolsViewModel: ToolsViewModel,
    documentToolsEnabled: Boolean,
    defaultLanguage: String
) {
    val context = LocalContext.current
    val documentState by toolsViewModel.documentState.collectAsStateWithLifecycle()

    var docName by rememberSaveable { mutableStateOf("") }
    var extractedText by rememberSaveable { mutableStateOf("") }
    var pdfPageBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var docQuestion by rememberSaveable { mutableStateOf("Summarize this document, list key points, and extract action items.") }
    var targetLang by rememberSaveable { mutableStateOf(defaultLanguage) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val loaded = readDocumentUri(context, uri)
            docName = loaded.name
            extractedText = loaded.textContent.orEmpty()
            pdfPageBitmaps = loaded.pdfBitmaps
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("PDF & Document Intelligence", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Open PDF, TXT, Markdown, CSV, JSON, or code files using the Android Document Picker. PDFs render locally for multimodal AI reading & summarization.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    openDocLauncher.launch(
                        arrayOf("application/pdf", "text/*", "application/json")
                    )
                },
                enabled = documentToolsEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_document_button")
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Choose PDF or Document")
            }

            if (docName.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Loaded: $docName" + if (pdfPageBitmaps.isNotEmpty()) " (${pdfPageBitmaps.size} PDF pages rendered)" else " (${extractedText.length} chars)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        LanguageSelectorRow(
            selectedLanguage = targetLang,
            onLanguageSelected = { targetLang = it }
        )

        OutlinedTextField(
            value = docQuestion,
            onValueChange = { docQuestion = it },
            label = { Text("What should NEXORA AI extract or summarize?") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        Button(
            onClick = {
                toolsViewModel.analyzeDocument(
                    docName = docName.ifBlank { "Document" },
                    extractedText = extractedText.takeIf { it.isNotBlank() },
                    pdfPageBitmaps = pdfPageBitmaps,
                    userQuestion = docQuestion,
                    targetLanguage = targetLang
                )
            },
            enabled = documentToolsEnabled && (extractedText.isNotBlank() || pdfPageBitmaps.isNotEmpty()),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("analyze_document_button")
        ) {
            Text("Read & Summarize Document")
        }

        StreamResultPanel(state = documentState, title = "Document Analysis")
    }
}

@Composable
private fun TranslatorTab(
    chatViewModel: ChatViewModel,
    defaultLanguage: String
) {
    val translationState by chatViewModel.translationState.collectAsStateWithLifecycle()
    var sourceLanguage by rememberSaveable { mutableStateOf("Auto-Detect") }
    var targetLanguage by rememberSaveable {
        mutableStateOf(if (defaultLanguage == "Auto-Detect") "Hindi" else defaultLanguage)
    }
    var sourceText by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("Global AI Language System", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text(
            text = "Automatic language detection & translation across Hindi, Kannada, Urdu, Arabic, English, Spanish, French, German, Chinese, Japanese & more.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("Source Language", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        LanguageSelectorRow(
            selectedLanguage = sourceLanguage,
            onLanguageSelected = { sourceLanguage = it },
            includeAutoDetect = true
        )

        Text("Target Language", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        LanguageSelectorRow(
            selectedLanguage = targetLanguage,
            onLanguageSelected = { targetLanguage = it },
            includeAutoDetect = false
        )

        OutlinedTextField(
            value = sourceText,
            onValueChange = { sourceText = it },
            label = { Text("Text to translate") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("translator_input"),
            minLines = 3,
            maxLines = 6
        )

        Button(
            onClick = { chatViewModel.translateText(sourceText, sourceLanguage, targetLanguage) },
            enabled = sourceText.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("translate_button")
        ) {
            Text("Translate to $targetLanguage")
        }

        StreamResultPanel(state = translationState, title = "Translation ($targetLanguage)")
    }
}

@Composable
private fun SocialIntegrationsTab() {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Share, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("Authorized Web & Social Links", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text(
            text = "Direct authorized links to official platforms. NEXORA AI never claims unauthorized access to private third-party accounts.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        NexoraCatalogs.socialIntegrations.forEach { item ->
            NexoraGlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "No browser found to open ${item.name}", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open ${item.name}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxSize: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (_: Exception) {
        null
    }
}

private data class LoadedDoc(
    val name: String,
    val textContent: String?,
    val pdfBitmaps: List<Bitmap>
)

private fun readDocumentUri(context: Context, uri: Uri): LoadedDoc {
    val resolver = context.contentResolver
    var displayName = "Document"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            displayName = cursor.getString(0) ?: "Document"
        }
    }
    val mime = resolver.getType(uri).orEmpty()
    if (mime == "application/pdf" || displayName.endsWith(".pdf", ignoreCase = true)) {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pages = renderer.pageCount.coerceAtMost(4)
                    for (i in 0 until pages) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val bmp = Bitmap.createBitmap(
                                (page.width * scale).coerceAtMost(1400),
                                (page.height * scale).coerceAtMost(1800),
                                Bitmap.Config.ARGB_8888
                            )
                            val canvas = Canvas(bmp)
                            canvas.drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through cleanly
        }
        return LoadedDoc(displayName, null, bitmaps)
    }

    val text = try {
        resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    } catch (_: Exception) {
        null
    }
    return LoadedDoc(displayName, text, emptyList())
}
