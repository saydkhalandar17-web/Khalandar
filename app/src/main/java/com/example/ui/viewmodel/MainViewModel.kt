package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Announcement
import com.example.data.model.BillingRecord
import com.example.data.model.ChatMode
import com.example.data.model.PlanTier
import com.example.data.model.PlatformConfig
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.AdminRepository
import com.example.data.repository.NexoraRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
import kotlinx.coroutines.tasks.await
import kotlin.math.ceil

data class PendingChatLaunch(
    val mode: ChatMode,
    val promptPrefix: String = "",
    val title: String = ""
)

class MainViewModel(
    private val repository: NexoraRepository,
    private val adminRepository: AdminRepository,
    private val themePreferences: ThemePreferences,
    private val currentUserId: String,
    private val currentUserEmail: String?,
    private val emailVerified: Boolean
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _pendingChatLaunch = MutableStateFlow<PendingChatLaunch?>(null)
    val pendingChatLaunch: StateFlow<PendingChatLaunch?> = _pendingChatLaunch.asStateFlow()

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            profile?.let {
                themePreferences.setDarkTheme(it.darkTheme)
                themePreferences.setPreferredLanguage(it.preferredLanguage)
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing user profile", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    val announcements: StateFlow<List<Announcement>> = repository.observeActiveAnnouncements()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing announcements", fsError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val platformConfig: StateFlow<PlatformConfig> = repository.observePlatformConfig()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(PlatformConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), PlatformConfig())

    val billingHistory: StateFlow<List<BillingRecord>> = repository.observeBillingHistory(currentUserId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val myTickets: StateFlow<List<SupportTicket>> = repository.observeMyTickets(currentUserId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfile(user)
            }
            _isAdmin.value = adminRepository.checkIsAdmin(
                uid = currentUserId,
                email = currentUserEmail,
                emailVerified = emailVerified
            )
        }
    }

    fun clearActionFeedback() {
        _actionFeedback.value = null
    }

    fun requestChatLaunch(launch: PendingChatLaunch) {
        _pendingChatLaunch.value = launch
    }

    fun consumePendingChatLaunch(): PendingChatLaunch? {
        val current = _pendingChatLaunch.value
        _pendingChatLaunch.value = null
        return current
    }

    fun toggleDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            themePreferences.setDarkTheme(isDark)
            val result = repository.updatePreferences(darkTheme = isDark)
            if (result.isFailure) {
                _actionFeedback.value = "Could not sync theme preference to cloud."
            }
        }
    }

    fun updatePreferredLanguage(language: String) {
        viewModelScope.launch {
            themePreferences.setPreferredLanguage(language)
            val result = repository.updatePreferences(preferredLanguage = language)
            _actionFeedback.value = if (result.isSuccess) {
                "Default AI language set to $language"
            } else {
                "Failed to update language preference"
            }
        }
    }

    fun updateDisplayName(name: String) {
        if (name.isBlank()) {
            _actionFeedback.value = "Display name cannot be empty."
            return
        }
        viewModelScope.launch {
            val result = repository.updatePreferences(displayName = name)
            _actionFeedback.value = if (result.isSuccess) {
                "Profile updated"
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to update profile"
            }
        }
    }

    fun switchToFreePlan(cancelTrial: Boolean) {
        viewModelScope.launch {
            val result = repository.switchToFreeOrCancel(cancelTrial)
            _actionFeedback.value = if (result.isSuccess) {
                if (cancelTrial) "Trial cancelled. Moved to Free Plan with ₹0 charges."
                else "Switched to Free Plan."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to update plan"
            }
        }
    }

    fun submitSupportTicket(subject: String, message: String, category: String) {
        if (subject.isBlank() || message.isBlank()) {
            _actionFeedback.value = "Please enter both a subject and message."
            return
        }
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val result = repository.submitSupportTicket(
                userEmail = profile?.email ?: currentUserEmail.orEmpty(),
                userName = profile?.displayName ?: "NEXORA Member",
                subject = subject,
                message = message,
                category = category
            )
            _actionFeedback.value = if (result.isSuccess) {
                "Ticket submitted to Khalandar Support."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to submit ticket"
            }
        }
    }

    fun deleteAccount(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            val dataResult = repository.deleteUserAccountData(currentUserId)
            if (dataResult.isFailure) {
                _actionFeedback.value = dataResult.exceptionOrNull()?.localizedMessage
                    ?: "Failed to remove user data"
                return@launch
            }
            try {
                Firebase.auth.currentUser?.delete()?.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auth account deletion requires recent login; signing out cleanly", e)
            }
            Firebase.auth.signOut()
            onSignedOut()
        }
    }

    companion object {
        private const val TAG = "MainViewModel"

        fun trialDaysRemaining(profile: UserProfile?): Int {
            if (profile == null) return 30
            val diff = profile.trialEndEpochMs - System.currentTimeMillis()
            if (diff <= 0L) return 0
            return ceil(diff / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceIn(0, 30)
        }

        fun effectivePlanTier(profile: UserProfile?): PlanTier {
            if (profile == null) return PlanTier.TRIAL_30_DAY
            val tier = PlanTier.fromRaw(profile.planTier)
            return if (tier == PlanTier.TRIAL_30_DAY && System.currentTimeMillis() > profile.trialEndEpochMs) {
                PlanTier.FREE
            } else {
                tier
            }
        }
    }
}
