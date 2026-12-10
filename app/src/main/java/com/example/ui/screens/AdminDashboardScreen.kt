package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.PlatformConfig
import com.example.ui.components.NeonPulseLoader
import com.example.ui.components.NexoraGlassCard
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    platformConfig: PlatformConfig,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
    val tickets by adminViewModel.ticketsState.collectAsStateWithLifecycle()
    val announcements by adminViewModel.announcementsState.collectAsStateWithLifecycle()
    val errorLogs by adminViewModel.errorLogsState.collectAsStateWithLifecycle()
    val admins by adminViewModel.adminsState.collectAsStateWithLifecycle()
    val feedback by adminViewModel.adminFeedback.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Users & Plans", "Pricing & Features", "Broadcast & Support", "Logs & Admins")

    LaunchedEffect(feedback) {
        feedback?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            adminViewModel.clearFeedback()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("NEXORA Admin Console", fontWeight = FontWeight.Bold)
                        Text(
                            "Founder & Owner: ${NexoraCatalogs.FOUNDER_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            when (selectedTab) {
                0 -> AdminOverviewTab(usersState, tickets.size, errorLogs.size, platformConfig)
                1 -> AdminUsersTab(usersState, adminViewModel)
                2 -> AdminConfigTab(platformConfig, adminViewModel)
                3 -> AdminBroadcastSupportTab(announcements, tickets, adminViewModel)
                4 -> AdminLogsAndRolesTab(errorLogs, admins, adminViewModel)
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    usersState: UiState<List<com.example.data.model.UserProfile>>,
    ticketCount: Int,
    errorCount: Int,
    config: PlatformConfig
) {
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val activeUsers = users.count { it.accountStatus == "active" }
    val weekAgoMs = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
    val newRegistrations = users.count { (it.createdAt?.toDate()?.time ?: it.trialStartEpochMs) >= weekAgoMs }
    val totalAiRequests = users.sumOf { it.aiRequestsCount }
    val estRevenueInr = users.sumOf { u ->
        when (PlanTier.fromRaw(u.planTier)) {
            PlanTier.BASIC -> config.basicPriceInr
            PlanTier.PRO -> config.proPriceInr
            PlanTier.PREMIUM -> config.premiumPriceInr
            PlanTier.BUSINESS -> config.businessPriceInr
            else -> 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (usersState is UiState.Loading) {
            NeonPulseLoader("Loading live Firestore telemetry...")
        } else if (usersState is UiState.Error) {
            NexoraGlassCard(modifier = Modifier.fillMaxWidth(), accentColor = MaterialTheme.colorScheme.error) {
                Text(usersState.message, color = MaterialTheme.colorScheme.error)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminStatCard("Total Users", "${users.size}", Modifier.weight(1f))
            AdminStatCard("Active Users", "$activeUsers", Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminStatCard("New (7 Days)", "$newRegistrations", Modifier.weight(1f))
            AdminStatCard("AI Requests", "$totalAiRequests", Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminStatCard("Est. MRR", "₹$estRevenueInr", Modifier.weight(1f))
            AdminStatCard("Open/Total Tickets", "$ticketCount", Modifier.weight(1f))
        }

        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("System & Server Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Firebase Firestore: Online (Enterprise DB)", style = MaterialTheme.typography.bodyMedium)
            Text("Firebase AI Logic + App Check: Active", style = MaterialTheme.typography.bodyMedium)
            Text("Error Events Logged: $errorCount", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Maintenance Mode: ${if (config.maintenanceMode) "ENABLED" else "Normal"}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (config.maintenanceMode) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    NexoraGlassCard(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AdminUsersTab(
    usersState: UiState<List<com.example.data.model.UserProfile>>,
    adminViewModel: AdminViewModel
) {
    val users = (usersState as? UiState.Success)?.data ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Registered Users & Subscription Control", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        users.forEach { user ->
            NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(user.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "UID: ${user.userId} • Plan: ${user.planTier} (${user.subscriptionStatus}) • Reqs: ${user.aiRequestsCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlanTier.entries.forEach { tier ->
                        FilterChip(
                            selected = user.planTier == tier.name,
                            onClick = {
                                adminViewModel.updateUserPlan(
                                    targetUid = user.userId,
                                    planTier = tier,
                                    subscriptionStatus = if (tier == PlanTier.TRIAL_30_DAY) "trial_active" else "active",
                                    accountStatus = user.accountStatus
                                )
                            },
                            label = { Text(tier.name) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(onClick = {
                    val nextStatus = if (user.accountStatus == "active") "suspended" else "active"
                    adminViewModel.updateUserPlan(
                        targetUid = user.userId,
                        planTier = PlanTier.fromRaw(user.planTier),
                        subscriptionStatus = user.subscriptionStatus,
                        accountStatus = nextStatus
                    )
                }) {
                    Text(if (user.accountStatus == "active") "Suspend User" else "Reactivate User")
                }
            }
        }
    }
}

@Composable
private fun AdminConfigTab(
    platformConfig: PlatformConfig,
    adminViewModel: AdminViewModel
) {
    var basicPrice by remember(platformConfig.basicPriceInr) { mutableStateOf(platformConfig.basicPriceInr.toString()) }
    var proPrice by remember(platformConfig.proPriceInr) { mutableStateOf(platformConfig.proPriceInr.toString()) }
    var premiumPrice by remember(platformConfig.premiumPriceInr) { mutableStateOf(platformConfig.premiumPriceInr.toString()) }
    var businessPrice by remember(platformConfig.businessPriceInr) { mutableStateOf(platformConfig.businessPriceInr.toString()) }
    var trialDays by remember(platformConfig.trialDays) { mutableStateOf(platformConfig.trialDays.toString()) }

    var voiceEnabled by remember(platformConfig.voiceEnabled) { mutableStateOf(platformConfig.voiceEnabled) }
    var imageGenEnabled by remember(platformConfig.imageGenEnabled) { mutableStateOf(platformConfig.imageGenEnabled) }
    var codingEnabled by remember(platformConfig.codingCenterEnabled) { mutableStateOf(platformConfig.codingCenterEnabled) }
    var docsEnabled by remember(platformConfig.documentToolsEnabled) { mutableStateOf(platformConfig.documentToolsEnabled) }
    var maintenanceMode by remember(platformConfig.maintenanceMode) { mutableStateOf(platformConfig.maintenanceMode) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Configurable Subscription Pricing (INR)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = basicPrice, onValueChange = { basicPrice = it }, label = { Text("Basic Plan (INR/mo)") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = proPrice, onValueChange = { proPrice = it }, label = { Text("Pro Plan (INR/mo)") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = premiumPrice, onValueChange = { premiumPrice = it }, label = { Text("Premium Plan (INR/mo)") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = businessPrice, onValueChange = { businessPrice = it }, label = { Text("Business Plan (INR/mo)") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = trialDays, onValueChange = { trialDays = it }, label = { Text("Free Trial Days") }, modifier = Modifier.fillMaxWidth())
        }

        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Feature Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            FeatureToggleRow("Voice Assistant", voiceEnabled) { voiceEnabled = it }
            FeatureToggleRow("AI Image Generation", imageGenEnabled) { imageGenEnabled = it }
            FeatureToggleRow("Coding Center", codingEnabled) { codingEnabled = it }
            FeatureToggleRow("Document & PDF Tools", docsEnabled) { docsEnabled = it }
            FeatureToggleRow("Maintenance Mode", maintenanceMode) { maintenanceMode = it }
        }

        Button(
            onClick = {
                adminViewModel.savePlatformConfig(
                    PlatformConfig(
                        basicPriceInr = basicPrice.toLongOrNull() ?: 199L,
                        proPriceInr = proPrice.toLongOrNull() ?: 499L,
                        premiumPriceInr = premiumPrice.toLongOrNull() ?: 999L,
                        businessPriceInr = businessPrice.toLongOrNull() ?: 2499L,
                        trialDays = trialDays.toLongOrNull() ?: 30L,
                        voiceEnabled = voiceEnabled,
                        imageGenEnabled = imageGenEnabled,
                        codingCenterEnabled = codingEnabled,
                        documentToolsEnabled = docsEnabled,
                        maintenanceMode = maintenanceMode
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Pricing & Feature Config")
        }
    }
}

@Composable
private fun FeatureToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AdminBroadcastSupportTab(
    announcements: List<com.example.data.model.Announcement>,
    tickets: List<com.example.data.model.SupportTicket>,
    adminViewModel: AdminViewModel
) {
    var annTitle by rememberSaveable { mutableStateOf("") }
    var annBody by rememberSaveable { mutableStateOf("") }
    var annPriority by rememberSaveable { mutableStateOf("feature") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Publish Global Announcement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = annTitle, onValueChange = { annTitle = it }, label = { Text("Announcement Title") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = annBody, onValueChange = { annBody = it }, label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("info", "feature", "maintenance").forEach { p ->
                    FilterChip(selected = annPriority == p, onClick = { annPriority = p }, label = { Text(p.uppercase()) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = {
                adminViewModel.publishAnnouncement(annTitle, annBody, annPriority)
                annTitle = ""
                annBody = ""
            }) {
                Text("Publish Announcement")
            }
        }

        announcements.forEach { ann ->
            NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ann.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(ann.body, style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { adminViewModel.deleteAnnouncement(ann.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (ann.active) "Visible to Users" else "Hidden", style = MaterialTheme.typography.labelSmall)
                    Switch(checked = ann.active, onCheckedChange = { adminViewModel.toggleAnnouncement(ann.id, it) })
                }
            }
        }

        Text("User Support Tickets", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        tickets.forEach { ticket ->
            var replyText by remember(ticket.id) { mutableStateOf(ticket.adminReply.orEmpty()) }
            NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("${ticket.subject} • ${ticket.status.uppercase()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${ticket.userName} (${ticket.userEmail})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(ticket.message, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    label = { Text("Admin Reply") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { adminViewModel.replyToTicket(ticket.id, "resolved", replyText) }) {
                        Text("Resolve & Reply")
                    }
                    OutlinedButton(onClick = { adminViewModel.replyToTicket(ticket.id, "in_progress", replyText) }) {
                        Text("Mark In Progress")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLogsAndRolesTab(
    errorLogs: List<com.example.data.model.ErrorLogEntry>,
    admins: List<com.example.data.model.AdminEntry>,
    adminViewModel: AdminViewModel
) {
    var targetUid by rememberSaveable { mutableStateOf("") }
    var targetEmail by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Admin Permissions (Founder Control)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = targetUid, onValueChange = { targetUid = it }, label = { Text("Target User UID") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = targetEmail, onValueChange = { targetEmail = it }, label = { Text("Target User Email") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = {
                adminViewModel.grantAdmin(targetUid, targetEmail)
                targetUid = ""
                targetEmail = ""
            }) {
                Text("Grant Admin Permission")
            }
            admins.forEach { admin ->
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(admin.email, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("UID: ${admin.uid} • ${admin.role}", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { adminViewModel.revokeAdmin(admin.uid) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Revoke admin", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Text("Error Monitoring Feed", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (errorLogs.isEmpty()) {
            NexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("No client errors logged.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
        } else {
            errorLogs.take(25).forEach { log ->
                NexoraGlassCard(modifier = Modifier.fillMaxWidth(), accentColor = MaterialTheme.colorScheme.error) {
                    Text("${log.screen} • ${log.severity.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    Text(log.errorMessage, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
