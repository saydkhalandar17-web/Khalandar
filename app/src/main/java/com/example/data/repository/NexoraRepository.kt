package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Announcement
import com.example.data.model.BillingRecord
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMode
import com.example.data.model.ChatSession
import com.example.data.model.PlanTier
import com.example.data.model.PlatformConfig
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L

class NexoraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val nowMs = System.currentTimeMillis()
                val name = (user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "NEXORA Explorer").take(80)
                val email = (user.email ?: "").take(160)
                val photo = user.photoUrl?.toString()?.take(500)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to name,
                    "email" to email,
                    "photoUrl" to photo,
                    "planTier" to PlanTier.TRIAL_30_DAY.name,
                    "subscriptionStatus" to "trial_active",
                    "trialStartEpochMs" to nowMs,
                    "trialEndEpochMs" to (nowMs + THIRTY_DAYS_MS),
                    "billingCycle" to "trial",
                    "aiRequestsCount" to 0L,
                    "tokensEstimate" to 0L,
                    "preferredLanguage" to "English",
                    "darkTheme" to true,
                    "accountStatus" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                docRef.set(payload).await()

                val billingRef = docRef.collection("billing_history").document()
                val billingPayload = mapOf(
                    "userId" to uid,
                    "planTier" to PlanTier.TRIAL_30_DAY.name,
                    "amountInr" to 0L,
                    "currency" to "INR",
                    "status" to "trial_activated",
                    "description" to "30-Day Free Trial activated for new NEXORA AI member",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                billingRef.set(billingPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) return@flow
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updatePreferences(
        preferredLanguage: String? = null,
        darkTheme: Boolean? = null,
        displayName: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            preferredLanguage?.let { updates["preferredLanguage"] = it.take(40).ifBlank { "English" } }
            darkTheme?.let { updates["darkTheme"] = it }
            displayName?.let { updates["displayName"] = it.trim().take(80).ifBlank { "NEXORA User" } }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementUsage(tokensDelta: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val safeTokens = tokensDelta.coerceAtLeast(1L)
            db.collection("users").document(uid).update(
                mapOf(
                    "aiRequestsCount" to FieldValue.increment(1L),
                    "tokensEstimate" to FieldValue.increment(safeTokens),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun switchToFreeOrCancel(cancelTrial: Boolean): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            val nowMs = System.currentTimeMillis()
            val status = if (cancelTrial) "cancelled" else "active"
            val updates = mutableMapOf<String, Any>(
                "planTier" to PlanTier.FREE.name,
                "subscriptionStatus" to status,
                "billingCycle" to "free",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cancelTrial) {
                updates["cancelledAtEpochMs"] = nowMs
            }
            db.collection("users").document(uid).update(updates).await()

            val billingRef = db.collection("users").document(uid)
                .collection("billing_history").document()
            billingRef.set(
                mapOf(
                    "userId" to uid,
                    "planTier" to PlanTier.FREE.name,
                    "amountInr" to 0L,
                    "currency" to "INR",
                    "status" to if (cancelTrial) "cancelled" else "free_active",
                    "description" to if (cancelTrial) {
                        "Trial cancelled by user; moved to Free Plan (no charges)"
                    } else {
                        "Switched to Free Plan (₹0/month)"
                    },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeChats(userId: String): Flow<List<ChatSession>> = flow {
        if (userId.isBlank()) return@flow
        val path = "users/$userId/chats"
        emitAll(
            db.collection("users").document(userId).collection("chats")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<ChatSession> { it.pinned }
                                .thenByDescending { it.updatedAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createChatSession(
        title: String,
        mode: ChatMode,
        language: String,
        preview: String = ""
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("chats").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(120).ifBlank { "${mode.label} Session" },
                "mode" to mode.name,
                "language" to language.take(40).ifBlank { "English" },
                "lastMessagePreview" to preview.take(300),
                "messageCount" to 0L,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> = flow {
        if (userId.isBlank() || chatId.isBlank()) return@flow
        val path = "users/$userId/chats/$chatId/messages"
        emitAll(
            db.collection("users").document(userId).collection("chats")
                .document(chatId).collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun appendMessage(
        chatId: String,
        role: String,
        text: String,
        mode: ChatMode,
        language: String,
        codeLanguage: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        return try {
            val safeText = text.take(29900).ifBlank { "..." }
            val msgPayload = mapOf(
                "userId" to uid,
                "role" to role,
                "text" to safeText,
                "mode" to mode.name,
                "language" to language.take(40).ifBlank { "English" },
                "codeLanguage" to codeLanguage?.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(msgPayload).await()

            chatRef.update(
                mapOf(
                    "lastMessagePreview" to safeText.replace("\n", " ").take(280),
                    "messageCount" to FieldValue.increment(1L),
                    "language" to language.take(40).ifBlank { "English" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePinChat(chatId: String, pinned: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chats/$chatId"
        return try {
            db.document(path).update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatSession(chatId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
        return try {
            val msgs = chatRef.collection("messages").get().await()
            for (msg in msgs.documents) {
                msg.reference.delete().await()
            }
            chatRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, chatRef.path)
            Result.failure(e)
        }
    }

    fun observeBillingHistory(userId: String): Flow<List<BillingRecord>> = flow {
        if (userId.isBlank()) return@flow
        val path = "users/$userId/billing_history"
        emitAll(
            db.collection("users").document(userId).collection("billing_history")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BillingRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyTickets(userId: String): Flow<List<SupportTicket>> = flow {
        if (userId.isBlank()) return@flow
        val path = "support_tickets"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitSupportTicket(
        userEmail: String,
        userName: String,
        subject: String,
        message: String,
        category: String
    ): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("support_tickets").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "userEmail" to userEmail.take(160),
                "userName" to userName.trim().take(80).ifBlank { "NEXORA User" },
                "subject" to subject.trim().take(140),
                "message" to message.trim().take(2000),
                "category" to category.take(40).ifBlank { "General" },
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeActiveAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = auth.currentUser?.uid ?: return@flow
        val path = "announcements"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePlatformConfig(): Flow<PlatformConfig> = flow {
        val uid = auth.currentUser?.uid ?: return@flow
        val path = "platform_config/global"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformConfig()
                    } else {
                        PlatformConfig()
                    }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    emit(PlatformConfig())
                }
        )
    }

    suspend fun logAppError(screen: String, errorMessage: String, severity: String = "error") {
        val uid = auth.currentUser?.uid ?: return
        val docRef = db.collection("app_logs").document()
        try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "screen" to screen.take(60),
                    "errorMessage" to errorMessage.take(1000).ifBlank { "Unknown error" },
                    "severity" to if (severity == "warning") "warning" else "error",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
        }
    }

    suspend fun deleteUserAccountData(userId: String): Result<Unit> {
        val uid = requireUserId()
        if (uid != userId) return Result.failure(SecurityException("Cross-user delete forbidden"))
        val userRef = db.collection("users").document(uid)
        return try {
            val chats = userRef.collection("chats").get().await()
            for (chat in chats.documents) {
                val msgs = chat.reference.collection("messages").get().await()
                for (msg in msgs.documents) {
                    msg.reference.delete().await()
                }
                chat.reference.delete().await()
            }
            val billing = userRef.collection("billing_history").get().await()
            for (record in billing.documents) {
                record.reference.delete().await()
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userRef.path)
            Result.failure(e)
        }
    }
}
