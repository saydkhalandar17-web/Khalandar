package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminEntry
import com.example.data.model.Announcement
import com.example.data.model.ErrorLogEntry
import com.example.data.model.PlanTier
import com.example.data.model.PlatformConfig
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepository: AdminRepository,
    private val adminEmail: String
) : ViewModel() {

    private val _adminFeedback = MutableStateFlow<String?>(null)
    val adminFeedback: StateFlow<String?> = _adminFeedback.asStateFlow()

    val usersState: StateFlow<UiState<List<UserProfile>>> = adminRepository.observeAllUsers()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Failed to observe all users", fsError ?: error)
            emit(UiState.Error((fsError ?: error).localizedMessage ?: "Admin permission required"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val ticketsState: StateFlow<List<SupportTicket>> = adminRepository.observeAllTickets()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val announcementsState: StateFlow<List<Announcement>> = adminRepository.observeAllAnnouncements()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val errorLogsState: StateFlow<List<ErrorLogEntry>> = adminRepository.observeErrorLogs()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val adminsState: StateFlow<List<AdminEntry>> = adminRepository.observeAdmins()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun clearFeedback() {
        _adminFeedback.value = null
    }

    fun updateUserPlan(
        targetUid: String,
        planTier: PlanTier,
        subscriptionStatus: String,
        accountStatus: String
    ) {
        viewModelScope.launch {
            val res = adminRepository.updateUserSubscriptionByAdmin(
                targetUid = targetUid,
                planTier = planTier,
                subscriptionStatus = subscriptionStatus,
                accountStatus = accountStatus
            )
            _adminFeedback.value = if (res.isSuccess) {
                "Updated user plan to ${planTier.displayName}"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update user plan"
            }
        }
    }

    fun replyToTicket(ticketId: String, status: String, reply: String) {
        viewModelScope.launch {
            val res = adminRepository.replyToTicket(ticketId, status, reply)
            _adminFeedback.value = if (res.isSuccess) {
                "Support ticket updated"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update ticket"
            }
        }
    }

    fun publishAnnouncement(title: String, body: String, priority: String) {
        if (title.isBlank() || body.isBlank()) {
            _adminFeedback.value = "Title and message are required."
            return
        }
        viewModelScope.launch {
            val res = adminRepository.publishAnnouncement(title, body, priority, adminEmail)
            _adminFeedback.value = if (res.isSuccess) {
                "Announcement published to NEXORA AI"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to publish announcement"
            }
        }
    }

    fun toggleAnnouncement(id: String, active: Boolean) {
        viewModelScope.launch {
            adminRepository.toggleAnnouncementActive(id, active)
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            adminRepository.deleteAnnouncement(id)
        }
    }

    fun savePlatformConfig(config: PlatformConfig) {
        viewModelScope.launch {
            val res = adminRepository.updatePlatformConfig(config, adminEmail)
            _adminFeedback.value = if (res.isSuccess) {
                "Platform pricing & feature flags saved"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save config"
            }
        }
    }

    fun grantAdmin(uid: String, email: String) {
        if (uid.isBlank() || email.isBlank()) {
            _adminFeedback.value = "Enter both target UID and email."
            return
        }
        viewModelScope.launch {
            val res = adminRepository.grantAdmin(uid, email, adminEmail)
            _adminFeedback.value = if (res.isSuccess) {
                "Admin role granted to $email"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Only Founder Khalandar can grant admin roles"
            }
        }
    }

    fun revokeAdmin(uid: String) {
        viewModelScope.launch {
            val res = adminRepository.revokeAdmin(uid)
            _adminFeedback.value = if (res.isSuccess) {
                "Admin access revoked"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to revoke admin"
            }
        }
    }

    companion object {
        private const val TAG = "AdminViewModel"
    }
}
