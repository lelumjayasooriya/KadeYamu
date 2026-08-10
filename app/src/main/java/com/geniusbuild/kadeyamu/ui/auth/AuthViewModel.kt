package com.geniusbuild.kadeyamu.ui.auth

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.data.model.UserProfile
import com.geniusbuild.kadeyamu.data.repository.AuthRepository
import com.geniusbuild.kadeyamu.data.repository.RepositoryProvider
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Authenticated(val user: UserProfile) : AuthState()
    object Unauthenticated : AuthState()
    data class Error(@StringRes val messageRes: Int) : AuthState()
}

sealed class PasswordResetState {
    object Idle : PasswordResetState()
    object Loading : PasswordResetState()
    object Success : PasswordResetState()
    data class Error(@StringRes val messageRes: Int) : PasswordResetState()
}

// Raw Firebase exception messages are developer-facing English text, so they are
// never shown to the user; each failure maps to a localized string resource here.
@StringRes
private fun authErrorRes(e: Throwable, @StringRes fallback: Int): Int = when (e) {
    // Must precede FirebaseAuthInvalidCredentialsException, which it extends.
    is FirebaseAuthWeakPasswordException -> R.string.auth_error_weak_password
    is FirebaseAuthInvalidCredentialsException -> when (e.errorCode) {
        "ERROR_INVALID_EMAIL" -> R.string.auth_error_invalid_email
        else -> R.string.auth_error_invalid_credentials
    }
    is FirebaseAuthInvalidUserException -> when (e.errorCode) {
        "ERROR_USER_DISABLED" -> R.string.auth_error_user_disabled
        else -> R.string.auth_error_user_not_found
    }
    is FirebaseAuthUserCollisionException -> R.string.auth_error_email_in_use
    is FirebaseNetworkException -> R.string.auth_error_network
    is FirebaseTooManyRequestsException -> R.string.auth_error_too_many_requests
    else -> fallback
}

class AuthViewModel(
    private val authRepository: AuthRepository = RepositoryProvider.authRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _passwordResetState = MutableStateFlow<PasswordResetState>(PasswordResetState.Idle)
    val passwordResetState: StateFlow<PasswordResetState> = _passwordResetState.asStateFlow()

    init {
        checkSession()
    }

    private fun checkSession() {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            delay(1500) // Simulate splash delay
            authRepository.currentUser.collect { user ->
                _authState.value = if (user != null) {
                    AuthState.Authenticated(user)
                } else {
                    AuthState.Unauthenticated
                }
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.login(email, password)
            result.onSuccess { user ->
                _authState.value = AuthState.Authenticated(user)
            }.onFailure {
                _authState.value = AuthState.Error(authErrorRes(it, R.string.auth_error_login_failed))
            }
        }
    }

    fun register(name: String, email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.register(name, email, password)
            result.onSuccess { user ->
                _authState.value = AuthState.Authenticated(user)
            }.onFailure {
                _authState.value = AuthState.Error(authErrorRes(it, R.string.auth_error_register_failed))
            }
        }
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.signInWithGoogle(idToken)
            result.onSuccess { user ->
                _authState.value = AuthState.Authenticated(user)
            }.onFailure {
                _authState.value = AuthState.Error(authErrorRes(it, R.string.auth_error_google_signin_failed))
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    fun sendPasswordResetEmail(email: String) {
        viewModelScope.launch {
            _passwordResetState.value = PasswordResetState.Loading
            val result = authRepository.sendPasswordResetEmail(email)
            _passwordResetState.value = result.fold(
                onSuccess = { PasswordResetState.Success },
                onFailure = { PasswordResetState.Error(authErrorRes(it, R.string.auth_error_reset_failed)) }
            )
        }
    }

    fun resetPasswordResetState() {
        _passwordResetState.value = PasswordResetState.Idle
    }
}
