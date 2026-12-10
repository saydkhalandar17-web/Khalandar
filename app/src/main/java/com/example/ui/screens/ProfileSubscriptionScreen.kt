package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NexoraCatalogs
import com.example.data.model.PlanTier
import com.example.data.model.UserProfile
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.NexoraGlassCard
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun ProfileSubscriptionScreen(
    mainViewModel: MainViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    isAdmin: Boolean,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val profileState by mainViewModel.userProfileState.collectAsStateWithLifecycle()
    val platformConfig by mainViewModel.platformConfig.collectAsStateWithLifecycle()
    val billingHistory by mainViewModel.billingHistory.collectAsStateWithLifecycle()
    val myTickets by mainViewModel.myTickets.collectAsStateWithLifecycle()
    val feedback by mainViewModel.actionFeedback.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val effectivePlan = MainViewModel.effectivePlanTier(profile)
    val daysRemaining = MainViewModel.trialDaysRemaining(profile)

    var editName by rememberSaveable(profile?.displayName) {
        mutableStateOf(profile?.displayName.orEmpty())
    }
    var ticketSubject by rememberSaveable { mutableStateOf("") }
    var ticketMessage by rememberSaveable { mutableStateOf("") }
    var showPaymentInfoForPlan by remember { mutableStateOf<PlanTier?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedback) {
        feedback?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            mainViewModel.clearActionFeedback()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Account, Plans & Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        // Admin Portal Entry for Founder Khalandar / Authorized Admins
        if (isAdmin) {
            NexoraGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_admin_dashboard_card"),
                accentColor = MaterialTheme.colorScheme.secondary,
                onClick = onOpenAdmin
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = "Admin Dashboard",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text("Owner & Admin Console", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Manage users, pricing, tickets & announcements", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text("OPEN", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        // User Profile & Usage Card
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName?.ifBlank { "NEXORA User" } ?: "NEXORA User",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = profile?.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = profile?.accountStatus?.uppercase() ?: "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("AI Requests: ${profile?.aiRequestsCount ?: 0L}", style = MaterialTheme.typography.bodyMedium)
                Text("Est. Tokens: ${profile?.tokensEstimate ?: 0L}", style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = editName,
                onValueChange = { editName = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { mainViewModel.updateDisplayName(editName) },
                enabled = editName.isNotBlank()
            ) {
                Text("Save Profile Name")
            }
        }

        // Appearance & Language Settings
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Settings & Localization", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Futuristic Dark Theme", style = MaterialTheme.typography.titleMedium)
                    Text("Switch between Obsidian Neon Dark and Crisp Light", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = {
                        onToggleTheme(it)
                        mainViewModel.toggleDarkTheme(it)
                    },
                    modifier = Modifier.testTag("settings_theme_switch")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Default AI Language", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.height(6.dp))
            LanguageSelectorRow(
                selectedLanguage = profile?.preferredLanguage ?: "English",
                onLanguageSelected = { mainViewModel.updatePreferredLanguage(it) }
            )
        }

        // Subscription Dashboard
        NexoraGlassCard(modifier = Modifier.fillMaxWidth(), accentColor = MaterialTheme.colorScheme.secondary) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Subscription Dashboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Current Plan: ${effectivePlan.displayName} (${effectivePlan.dailyRequestsLimit} reqs/day)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            if (profile?.planTier == PlanTier.TRIAL_30_DAY.name) {
                Text(
                    text = if (daysRemaining > 0) "$daysRemaining days remaining in your 30-Day Free Trial. Zero automatic charges."
                    else "Your 30-day free trial has ended. You are on the Free Plan with zero charges.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (profile?.planTier == PlanTier.TRIAL_30_DAY.name || effectivePlan != PlanTier.FREE) {
                OutlinedButton(
                    onClick = { mainViewModel.switchToFreePlan(cancelTrial = profile?.planTier == PlanTier.TRIAL_30_DAY.name) },
                    modifier = Modifier.testTag("cancel_or_free_plan_button")
                ) {
                    Text("Cancel / Switch to Free Plan (₹0)")
                }
            }
        }

        // Configurable Plan Catalog
        Text("All NEXORA AI Plans", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val configurablePlans = listOf(
            PlanTier.FREE to 0L,
            PlanTier.BASIC to platformConfig.basicPriceInr,
            PlanTier.PRO to platformConfig.proPriceInr,
            PlanTier.PREMIUM to platformConfig.premiumPriceInr,
            PlanTier.BUSINESS to platformConfig.businessPriceInr
        )
        configurablePlans.forEach { (plan, priceInr) ->
            val isCurrent = effectivePlan == plan
            NexoraGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(plan.badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(plan.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (priceInr == 0L) "₹0 / mo" else "₹$priceInr / mo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(plan.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                plan.highlights.forEach { bullet ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(bullet, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (isCurrent) {
                    Text("Active Plan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                } else if (plan == PlanTier.FREE) {
                    OutlinedButton(onClick = { mainViewModel.switchToFreePlan(cancelTrial = false) }) {
                        Text("Select Free Plan")
                    }
                } else {
                    Button(onClick = { showPaymentInfoForPlan = plan }) {
                        Text("Request / Activate ${plan.displayName}")
                    }
                }
            }
        }

        // Billing History
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Billing & Trial History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            if (billingHistory.isEmpty()) {
                Text("No billing records yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                billingHistory.take(8).forEachIndexed { idx, record ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.planTier, style = MaterialTheme.typography.titleMedium)
                            Text(record.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("₹${record.amountInr}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        // Contact & Support Ticket
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Support & Contact Khalandar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = ticketSubject,
                onValueChange = { ticketSubject = it },
                label = { Text("Subject") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = ticketMessage,
                onValueChange = { ticketMessage = it },
                label = { Text("Message or Subscription Request") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    mainViewModel.submitSupportTicket(ticketSubject, ticketMessage, "Support")
                    ticketSubject = ""
                    ticketMessage = ""
                },
                enabled = ticketSubject.isNotBlank() && ticketMessage.isNotBlank()
            ) {
                Text("Submit Support Ticket")
            }

            if (myTickets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text("Your Recent Tickets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                myTickets.take(5).forEach { ticket ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Text("${ticket.subject} (${ticket.status.uppercase()})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            Text(ticket.message, style = MaterialTheme.typography.bodyMedium)
                            if (!ticket.adminReply.isNullOrBlank()) {
                                Text("Admin Reply: ${ticket.adminReply}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Legal & Account Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { showLegalDialog = "about" }) { Text("About NEXORA AI") }
            TextButton(onClick = { showLegalDialog = "privacy" }) { Text("Privacy Policy") }
            TextButton(onClick = { showLegalDialog = "terms" }) { Text("Terms") }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sign Out")
            }
            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .weight(1f)
                    .testTag("delete_account_button")
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete Account")
            }
        }
    }

    showPaymentInfoForPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { showPaymentInfoForPlan = null },
            title = { Text("${plan.displayName} Activation") },
            text = {
                Text(
                    "NEXORA AI never charges your account automatically without explicit consent. " +
                        "Live card/UPI payment gateway credentials (Google Play Billing / Stripe) are not linked in this free-tier environment. " +
                        "You can send an upgrade request directly to Founder Khalandar's Admin Console for manual activation."
                )
            },
            confirmButton = {
                Button(onClick = {
                    mainViewModel.submitSupportTicket(
                        subject = "Plan Upgrade Request: ${plan.displayName}",
                        message = "Please activate ${plan.displayName} (${plan.dailyRequestsLimit} daily requests) for my NEXORA AI account.",
                        category = "Billing"
                    )
                    showPaymentInfoForPlan = null
                }) {
                    Text("Send Upgrade Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaymentInfoForPlan = null }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete NEXORA AI Account?") },
            text = { Text("This permanently deletes your profile, saved AI chat history, and billing history from Firestore.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        mainViewModel.deleteAccount(onSignOut)
                    }
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Keep Account") }
            }
        )
    }

    if (showLegalDialog != null) {
        val (t, b) = when (showLegalDialog) {
            "about" -> "About NEXORA AI" to
                "Official Name: ${NexoraCatalogs.BRAND_NAME}\nFounder & Owner: ${NexoraCatalogs.FOUNDER_NAME}\nVision: ${NexoraCatalogs.VISION_TAGLINE}"
            "privacy" -> "Privacy Policy" to
                "Your NEXORA AI records are isolated to your Google UID in Cloud Firestore with App Check protection. No system can claim hacking is impossible; we apply strict least-privilege rules and encryption in transit."
            else -> "Terms & Conditions" to
                "New accounts include a 30-day free trial with zero automatic billing. Paid tiers require explicit consent."
        }
        AlertDialog(
            onDismissRequest = { showLegalDialog = null },
            title = { Text(t) },
            text = { Text(b) },
            confirmButton = { TextButton(onClick = { showLegalDialog = null }) { Text("Close") } }
        )
    }
}
