package com.geniusbuild.kadeyamu.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geniusbuild.kadeyamu.data.model.UserProfile
import com.geniusbuild.kadeyamu.data.repository.AuthRepository
import com.geniusbuild.kadeyamu.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class PasswordChangeState {
    object Idle : PasswordChangeState()
    object Loading : PasswordChangeState()
    object Success : PasswordChangeState()
    // Null when the underlying exception has no message — the UI supplies a
    // localized fallback in that case rather than a hardcoded English string.
    data class Error(val message: String?) : PasswordChangeState()
}

sealed class DeleteAccountState {
    object Idle : DeleteAccountState()
    object Loading : DeleteAccountState()
    object Success : DeleteAccountState()
    data class Error(val message: String?) : DeleteAccountState()
}

class ProfileViewModel(
    private val authRepository: AuthRepository = RepositoryProvider.authRepository
) : ViewModel() {

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _passwordChangeState = MutableStateFlow<PasswordChangeState>(PasswordChangeState.Idle)
    val passwordChangeState: StateFlow<PasswordChangeState> = _passwordChangeState.asStateFlow()

    private val _deleteAccountState = MutableStateFlow<DeleteAccountState>(DeleteAccountState.Idle)
    val deleteAccountState: StateFlow<DeleteAccountState> = _deleteAccountState.asStateFlow()

    // False for accounts that only ever signed in via Google — settings hides the
    // change-password option for them since there's no password to change.
    private val _hasPasswordProvider = MutableStateFlow(true)
    val hasPasswordProvider: StateFlow<Boolean> = _hasPasswordProvider.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _userProfile.value = user
                _hasPasswordProvider.value = authRepository.hasPasswordProvider()
            }
        }
    }

    fun updateName(name: String) {
        viewModelScope.launch {
            authRepository.updateProfile(name)
        }
    }

    fun addFavoriteStore(storeName: String) {
        val currentStores = _userProfile.value?.favoriteStores ?: emptyList()
        if (storeName.isNotBlank() && !currentStores.contains(storeName)) {
            viewModelScope.launch {
                authRepository.updateFavoriteStores(currentStores + storeName)
            }
        }
    }

    fun removeFavoriteStore(storeName: String) {
        val currentStores = _userProfile.value?.favoriteStores ?: emptyList()
        viewModelScope.launch {
            authRepository.updateFavoriteStores(currentStores - storeName)
        }
    }

    fun updateNotificationsEnabled(enabled: Boolean, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onResult(authRepository.updateNotificationsEnabled(enabled))
        }
    }

    fun updateReminderTime(slot: String, time: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onResult(authRepository.updateReminderTime(slot, time))
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            authRepository.setOnboardingCompleted()
        }
    }

    fun deleteAccount(password: String?, googleIdToken: String?) {
        viewModelScope.launch {
            _deleteAccountState.value = DeleteAccountState.Loading
            val result = authRepository.deleteAccount(password, googleIdToken)
            _deleteAccountState.value = result.fold(
                onSuccess = { DeleteAccountState.Success },
                onFailure = { DeleteAccountState.Error(it.message) }
            )
        }
    }

    fun resetDeleteAccountState() {
        _deleteAccountState.value = DeleteAccountState.Idle
    }

    fun changePassword(newPassword: String) {
        viewModelScope.launch {
            _passwordChangeState.value = PasswordChangeState.Loading
            val result = authRepository.updatePassword(newPassword)
            _passwordChangeState.value = result.fold(
                onSuccess = { PasswordChangeState.Success },
                onFailure = { PasswordChangeState.Error(it.message) }
            )
        }
    }

    fun resetPasswordChangeState() {
        _passwordChangeState.value = PasswordChangeState.Idle
    }
}
