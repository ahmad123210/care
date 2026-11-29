package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.model.AppRole
import com.example.data.model.UserSession
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.i18n.str
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Caregiver sign-in and sign-up. On success the session is published by
 * [AuthRepository.sessionState], which [CareViewModel] observes to load the dashboard.
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepo: AuthRepository,
    private val userPrefs: UserPreferencesRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun signIn(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) return fail(str(R.string.enter_email_password))
        run(R.string.sign_in_failed) { authRepo.signIn(email.trim(), pass) }
    }

    fun signUp(email: String, pass: String, confirmPass: String) {
        validateSignUp(email, pass, confirmPass)?.let { return fail(str(it)) }
        run(R.string.sign_up_failed) { authRepo.signUp(email.trim(), pass) }
    }

    fun signInWithGoogle(context: Context) {
        run(R.string.google_sign_in_failed) { authRepo.signInWithGoogle(context) }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    private fun fail(message: String) {
        _state.value = AuthUiState(errorMessage = message)
    }

    private fun run(fallbackError: Int, call: suspend () -> Result<UserSession>) {
        if (_state.value.isLoading) return
        _state.value = AuthUiState(isLoading = true)
        viewModelScope.launch {
            call().onSuccess { session ->
                userPrefs.saveAuthSession(session)
                userPrefs.setRole(AppRole.MONITOR)
                _state.value = AuthUiState()
            }.onFailure { err ->
                _state.value = AuthUiState(errorMessage = err.localizedMessage ?: str(fallbackError))
            }
        }
    }

    companion object {
        /** Returns the error to show, or null when the form is valid. */
        fun validateSignUp(email: String, pass: String, confirmPass: String): Int? = when {
            email.isBlank() || pass.isBlank() -> R.string.fill_all_fields
            pass != confirmPass -> R.string.passwords_mismatch
            pass.length < 6 -> R.string.password_too_short
            else -> null
        }
    }
}
