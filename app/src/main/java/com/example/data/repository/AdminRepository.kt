package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminEntry
import com.example.data.model.Announcement
import com.example.data.model.ErrorLogEntry
import com.example.data.model.NexoraCatalogs
import com.example.data.model.PlanTier
import com.example.data.model.PlatformConfig
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    suspend fun checkIsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (uid.isBlank()) return false
        if (email == NexoraCatalogs.FOUNDER_EMAIL && emailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = auth.currentUser?.uid ?: return@flow
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserSubscriptionByAdmin(
        targetUid: String,
        planTier: PlanTier,
        subscriptionStatus: String,
        accountStatus: String
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
            val updates = mapOf(
                "planTier" to planTier.name,
                "subscriptionStatus" to subscriptionStatus,
                "planExpiryEpochMs" to (System.currentTimeMillis() + thirtyDaysMs),
                "billingCycle" to if (planTier == PlanTier.FREE) "free" else if (planTier == PlanTier.TRIAL_30_DAY) "trial" else "monthly",
                "accountStatus" to accountStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(updates).await()

            db.collection("users").document(targetUid)
                .collection("billing_history").document()
                .set(
                    mapOf(
                        "userId" to targetUid,
                        "planTier" to planTier.name,
                        "amountInr" to planTier.defaultMonthlyInr.toLong(),
                        "currency" to "INR",
                        "status" to "admin_granted",
                        "description" to "Plan updated to ${planTier.displayName} by Admin Khalandar",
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

    fun observeAllTickets(): Flow<List<SupportTicket>> = flow {
        val uid = auth.currentUser?.uid ?: return@flow
        emitAll(
            db.collection("support_tickets")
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
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "support_tickets")
                    }
                    throw error
                }
        )
    }

    suspend fun replyToTicket(ticketId: String, status: String, reply: String): Result<Unit> {
        val path = "support_tickets/$ticketId"
        return try {
            db.document(path).update(
                mapOf(
                    "status" to status,
                    "adminReply" to reply.trim().take(1000),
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

    fun observeAllAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = auth.currentUser?.uid ?: return@flow
        emitAll(
            db.collection("announcements")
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
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "announcements")
                    }
                    throw error
                }
        )
    }

    suspend fun publishAnnouncement(
        title: String,
        body: String,
        priority: String,
        authorEmail: String
    ): Result<Unit> {
        val docRef = db.collection("announcements").document()
        return try {
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(1000),
                    "priority" to priority,
                    "active" to true,
                    "authorEmail" to authorEmail.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleAnnouncementActive(id: String, active: Boolean): Result<Unit> {
        val path = "announcements/$id"
        return try {
            db.document(path).update(
                mapOf(
                    "active" to active,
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

    suspend fun deleteAnnouncement(id: String): Result<Unit> {
        val path = "announcements/$id"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlatformConfig(config: PlatformConfig, adminEmail: String): Result<Unit> {
        val path = "platform_config/global"
        return try {
            db.document(path).set(
                mapOf(
                    "basicPriceInr" to config.basicPriceInr.coerceIn(0L, 100000L),
                    "proPriceInr" to config.proPriceInr.coerceIn(0L, 100000L),
                    "premiumPriceInr" to config.premiumPriceInr.coerceIn(0L, 100000L),
                    "businessPriceInr" to config.businessPriceInr.coerceIn(0L, 500000L),
                    "trialDays" to config.trialDays.coerceIn(1L, 90L),
                    "voiceEnabled" to config.voiceEnabled,
                    "imageGenEnabled" to config.imageGenEnabled,
                    "codingCenterEnabled" to config.codingCenterEnabled,
                    "documentToolsEnabled" to config.documentToolsEnabled,
                    "maintenanceMode" to config.maintenanceMode,
                    "updatedBy" to adminEmail.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeErrorLogs(): Flow<List<ErrorLogEntry>> = flow {
        val uid = auth.currentUser?.uid ?: return@flow
        emitAll(
            db.collection("app_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ErrorLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "app_logs")
                    }
                    throw error
                }
        )
    }

    fun observeAdmins(): Flow<List<AdminEntry>> = flow {
        val uid = auth.currentUser?.uid ?: return@flow
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "admins")
                    }
                    throw error
                }
        )
    }

    suspend fun grantAdmin(targetUid: String, email: String, grantedBy: String): Result<Unit> {
        val cleanUid = targetUid.trim()
        val path = "admins/$cleanUid"
        return try {
            db.document(path).set(
                mapOf(
                    "uid" to cleanUid,
                    "email" to email.trim().take(160),
                    "role" to "admin",
                    "grantedBy" to grantedBy.take(160),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAdmin(targetUid: String): Result<Unit> {
        val path = "admins/$targetUid"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
