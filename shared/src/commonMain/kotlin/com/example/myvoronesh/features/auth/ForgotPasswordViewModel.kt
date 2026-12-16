package com.example.myvoronesh.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.core.utils.isValidEmail
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.ForgotPasswordRequest
import com.example.myvoronesh.data.remote.ResetPasswordRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.auth_error_password_min_length
import myvoronesh.shared.generated.resources.common_unknown_error
import myvoronesh.shared.generated.resources.forgot_password_invalid_identifier
import myvoronesh.shared.generated.resources.forgot_password_reset_success
import myvoronesh.shared.generated.resources.forgot_password_token_required

data class ForgotPasswordUiState(
    val identifier: String = "",
    val token: String = "",
    val newPassword: String = "",
    val showPassword: Boolean = false,
    val stepReset: Boolean = false,
    val submittedIdentifier: String? = null,
    val expiresInMinutes: Long? = null,
    val resetCompleted: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

class ForgotPasswordViewModel(
    private val apiService: ApiService,
    private val stringProvider: StringProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    fun updateIdentifier(value: String) {
        _uiState.value = _uiState.value.copy(identifier = value, error = null)
    }

    fun updateToken(value: String) {
        _uiState.value = _uiState.value.copy(token = value, error = null)
    }

    fun updateNewPassword(value: String) {
        _uiState.value = _uiState.value.copy(newPassword = value, error = null)
    }

    fun togglePasswordVisibility() {
        _uiState.value = _uiState.value.copy(showPassword = !_uiState.value.showPassword)
    }

    fun switchToTokenStep() {
        _uiState.value = _uiState.value.copy(stepReset = true, error = null)
    }

    fun requestReset() {
        val id = _uiState.value.identifier.trim()
        if (id.isBlank()) {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(
                    error = stringProvider.getString(Res.string.forgot_password_invalid_identifier)
                )
            }
            return
        }

        val request = if (isValidEmail(id)) {
            ForgotPasswordRequest(email = id)
        } else {
            ForgotPasswordRequest(login = id)
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, resetCompleted = false)
            runCatching { apiService.forgotPassword(request) }
                .onSuccess { res ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        submittedIdentifier = id,
                        expiresInMinutes = res.data?.expiresInMinutes ?: 30L,
                        stepReset = true
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = err.message ?: stringProvider.getString(Res.string.common_unknown_error)
                    )
                }
        }
    }

    fun submitNewPassword() {
        val token = _uiState.value.token.trim()
        val password = _uiState.value.newPassword

        if (token.isBlank()) {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(
                    error = stringProvider.getString(Res.string.forgot_password_token_required)
                )
            }
            return
        }
        if (password.length < 6) {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(
                    error = stringProvider.getString(Res.string.auth_error_password_min_length)
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching { apiService.resetPassword(ResetPasswordRequest(token = token, newPassword = password)) }
                .onSuccess { res ->
                    if (res.success) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            resetCompleted = true,
                            successMessage = stringProvider.getString(Res.string.forgot_password_reset_success)
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = res.message ?: stringProvider.getString(Res.string.common_unknown_error)
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = err.message ?: stringProvider.getString(Res.string.common_unknown_error)
                    )
                }
        }
    }
}
