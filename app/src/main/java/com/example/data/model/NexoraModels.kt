package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ChatMode(val label: String) {
    CHAT("AI Chat"),
    CODING("Coding Center"),
    VOICE("Voice Assistant"),
    DOCUMENT("Document & PDF"),
    IMAGE("Image Studio"),
    TRANSLATE("Global Translator");

    companion object {
        fun fromRaw(raw: String): ChatMode =
            entries.firstOrNull { it.name == raw } ?: CHAT
    }
}

enum class PlanTier(
    val displayName: String,
    val defaultMonthlyInr: Int,
    val dailyRequestsLimit: Int,
    val badge: String,
    val summary: String,
    val highlights: List<String>
) {
    TRIAL_30_DAY(
        displayName = "30-Day Free Trial",
        defaultMonthlyInr = 0,
        dailyRequestsLimit = 200,
        badge = "NEW USER GIFT",
        summary = "Full platform preview free for your first 30 days. Zero auto-charges.",
        highlights = listOf(
            "All AI Chat, Coding & Translation modes",
            "Voice Assistant & Document/PDF Q&A",
            "Image Understanding & Generation preview",
            "No credit card or auto-renewal required"
        )
    ),
    FREE(
        displayName = "Free Plan",
        defaultMonthlyInr = 0,
        dailyRequestsLimit = 25,
        badge = "ALWAYS FREE",
        summary = "Essential daily AI access after your 30-day trial.",
        highlights = listOf(
            "25 AI requests per day",
            "Multilingual chat & basic translation",
            "Code explanation & syntax helper",
            "Cloud chat history sync"
        )
    ),
    BASIC(
        displayName = "Basic Plan",
        defaultMonthlyInr = 199,
        dailyRequestsLimit = 100,
        badge = "STARTER",
        summary = "Expanded daily quota for students and everyday creators.",
        highlights = listOf(
            "100 AI requests per day",
            "Full Coding Center (12 languages)",
            "Document & PDF summarization",
            "Priority response routing"
        )
    ),
    PRO(
        displayName = "Pro Plan",
        defaultMonthlyInr = 499,
        dailyRequestsLimit = 350,
        badge = "MOST POPULAR",
        summary = "High-capacity AI suite for developers, writers & researchers.",
        highlights = listOf(
            "350 AI requests per day",
            "AI Image Generation & Editing",
            "Project scaffolding & documentation AI",
            "Voice-to-voice multilingual translation"
        )
    ),
    PREMIUM(
        displayName = "Premium Plan",
        defaultMonthlyInr = 999,
        dailyRequestsLimit = 1000,
        badge = "POWER USER",
        summary = "Heavy-duty creative & analytical workflows with max throughput.",
        highlights = listOf(
            "1,000 AI requests per day",
            "Deep STEM, math & business analysis",
            "Resume & presentation studio",
            "Priority support from Khalandar team"
        )
    ),
    BUSINESS(
        displayName = "Business Plan",
        defaultMonthlyInr = 2499,
        dailyRequestsLimit = 5000,
        badge = "ENTERPRISE",
        summary = "Organization-grade capacity for teams & agencies.",
        highlights = listOf(
            "5,000 AI requests per day",
            "Dedicated admin & workspace controls",
            "Full tool library & multi-project templates",
            "SLA support & custom billing invoices"
        )
    );

    companion object {
        fun fromRaw(raw: String): PlanTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val planTier: String = PlanTier.TRIAL_30_DAY.name,
    val subscriptionStatus: String = "trial_active",
    val trialStartEpochMs: Long = 0L,
    val trialEndEpochMs: Long = 0L,
    val planExpiryEpochMs: Long? = null,
    val billingCycle: String? = "trial",
    val cancelledAtEpochMs: Long? = null,
    val aiRequestsCount: Long = 0L,
    val tokensEstimate: Long = 0L,
    val preferredLanguage: String = "English",
    val darkTheme: Boolean = true,
    val accountStatus: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = ChatMode.CHAT.name,
    val language: String = "English",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val mode: String = ChatMode.CHAT.name,
    val language: String = "English",
    val codeLanguage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planTier: String = PlanTier.TRIAL_30_DAY.name,
    val amountInr: Long = 0L,
    val currency: String = "INR",
    val status: String = "trial_activated",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val subject: String = "",
    val message: String = "",
    val category: String = "General",
    val status: String = "open",
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = "info",
    val active: Boolean = true,
    val authorEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "global",
    val basicPriceInr: Long = 199L,
    val proPriceInr: Long = 499L,
    val premiumPriceInr: Long = 999L,
    val businessPriceInr: Long = 2499L,
    val trialDays: Long = 30L,
    val voiceEnabled: Boolean = true,
    val imageGenEnabled: Boolean = true,
    val codingCenterEnabled: Boolean = true,
    val documentToolsEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val updatedBy: String = "saydkhalandar17@gmail.com",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ErrorLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val screen: String = "",
    val errorMessage: String = "",
    val severity: String = "error",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val role: String = "admin",
    val grantedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
