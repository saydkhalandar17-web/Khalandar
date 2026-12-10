package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.data.model.NexoraCatalogs
import com.example.ui.components.NexoraBrandBadge
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.NexoraNeonBackdrop

@Composable
fun AuthScreen(
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onAuthSuccess: () -> Unit
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPolicyDialog by remember { mutableStateOf<String?>(null) }

    NexoraNeonBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoraBrandBadge(subtitle = "By ${NexoraCatalogs.FOUNDER_NAME}")
                    IconButton(
                        onClick = { onToggleTheme(!isDarkTheme) },
                        modifier = Modifier.testTag("auth_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexora_hero_1796932584406),
                        contentDescription = "NEXORA AI Platform Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "FIRST 30 DAYS FREE FOR EVERY NEW USER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Welcome to NEXORA AI",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sign in or register instantly with your Google account to unlock AI Chat, Voice Assistant, 12-Language Coding Center, Image Studio, PDF Intelligence, and Global Translation.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(18.dp))

                NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    AuthHighlightRow(Icons.Filled.Verified, "30-Day Free Trial", "Activated automatically on first sign-in. No card or auto-charges.")
                    Spacer(modifier = Modifier.height(10.dp))
                    AuthHighlightRow(Icons.Filled.Code, "AI Development Center", "HTML, Python, Kotlin, React, SQL, Java, C/C++, PHP & more.")
                    Spacer(modifier = Modifier.height(10.dp))
                    AuthHighlightRow(Icons.Filled.GraphicEq, "Voice, Vision & PDF Tools", "Speech recognition, AI image synthesis & PDF summarization.")
                    Spacer(modifier = Modifier.height(10.dp))
                    AuthHighlightRow(Icons.Filled.Language, "Worldwide Multilingual", "Hindi, Kannada, Urdu, Arabic, English, Spanish, Japanese & more.")
                    Spacer(modifier = Modifier.height(10.dp))
                    AuthHighlightRow(Icons.Filled.Security, "Hardened Cloud Security", "Google Auth, Firebase App Check & strict user-isolated rules.")
                }

                Spacer(modifier = Modifier.height(20.dp))

                GoogleSignInButton(
                    label = "Sign In / Register with Google",
                    onAuthSuccess = {
                        errorMessage = null
                        onAuthSuccess()
                    },
                    onAuthError = { msg -> errorMessage = msg }
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    NexoraGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentColor = MaterialTheme.colorScheme.error
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { showPolicyDialog = "privacy" }) {
                        Text("Privacy Policy")
                    }
                    TextButton(onClick = { showPolicyDialog = "terms" }) {
                        Text("Terms & Conditions")
                    }
                    TextButton(onClick = { showPolicyDialog = "about" }) {
                        Text("About")
                    }
                }

                Text(
                    text = "NEXORA AI • Founded & Owned by Khalandar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }
        }
    }

    if (showPolicyDialog != null) {
        val (title, body) = when (showPolicyDialog) {
            "privacy" -> "NEXORA AI Privacy Policy" to
                "Your conversations, profile, and usage stats are isolated to your authenticated Google UID in Cloud Firestore with TLS encryption in transit and App Check verification. We never sell personal data or claim unauthorized access to external accounts. You may delete your account and saved conversations anytime from Profile & Settings. Note: No digital system can guarantee hacking is impossible; we apply layered defense-in-depth."
            "terms" -> "NEXORA AI Terms & Conditions" to
                "Every newly registered user receives a 30-day free trial with zero automatic charges. After 30 days, you continue on the Free Plan unless you explicitly opt into a paid tier. Do not use NEXORA AI for unlawful activity or unauthorized system intrusion."
            else -> "About NEXORA AI" to
                "Official Name: NEXORA AI\nFounder & Owner: Khalandar\nVision: ONE PLATFORM. MULTIPLE AI CAPABILITIES. WORLDWIDE ACCESS.\nPowered by Firebase AI Logic (Gemini models), Cloud Firestore, and Jetpack Compose."
        }
        AlertDialog(
            onDismissRequest = { showPolicyDialog = null },
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { showPolicyDialog = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun AuthHighlightRow(icon: ImageVector, title: String, desc: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
