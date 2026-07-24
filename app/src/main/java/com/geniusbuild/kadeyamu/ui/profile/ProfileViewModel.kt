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
    data class Error(val message: String) : PasswordChangeState()
}

class ProfileViewModel(
    private val authRepository: AuthRepository = RepositoryProvider.authRepository
) : ViewModel() {

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _passwordChangeState = MutableStateFlow<PasswordChangeState>(PasswordChangeState.Idle)
    val passwordChangeState: StateFlow<PasswordChangeState> = _passwordChangeState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _userProfile.value = user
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

    fun updateTheme(theme: String) {
        viewModelScope.launch {
            authRepository.updateThemePreference(theme)
        }
    }

    fun updateNotificationSettings(enabled: Boolean, timeSlot: String) {
        viewModelScope.launch {
            authRepository.updateNotificationSettings(enabled, timeSlot)
        }
    }

    fun changePassword(newPassword: String) {
        viewModelScope.launch {
            _passwordChangeState.value = PasswordChangeState.Loading
            val result = authRepository.updatePassword(newPassword)
            _passwordChangeState.value = result.fold(
                onSuccess = { PasswordChangeState.Success },
                onFailure = { PasswordChangeState.Error(it.message ?: "Failed to update password") }
            )
        }
    }

    fun resetPasswordChangeState() {
        _passwordChangeState.value = PasswordChangeState.Idle
    }
}
