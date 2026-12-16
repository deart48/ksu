package com.example.myvoronesh.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.ApiHttpException
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.LoginRequest
import com.example.myvoronesh.data.remote.TokenManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.auth_error_enter_login
import myvoronesh.shared.generated.resources.auth_error_enter_password
import myvoronesh.shared.generated.resources.auth_error_http
import myvoronesh.shared.generated.resources.auth_error_login_failed
import myvoronesh.shared.generated.resources.auth_error_network
import myvoronesh.shared.generated.resources.common_unknown_error

data class LoginUiState(
    val login: String = "",
    val password: String = "",
    val showPassword: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null
)

class LoginViewModel(
    private val apiService: ApiService,
    private val tokenManager: TokenManager,
    private val stringProvider: StringProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun updateLogin(value: String) {
        _uiState.value = _uiState.value.copy(login = value, error = null)
    }

    fun updatePassword(value: String) {
        _uiState.value = _uiState.value.copy(password = value, error = null)
    }

    fun togglePasswordVisibility() {
        _uiState.value = _uiState.value.copy(showPassword = !_uiState.value.showPassword)
    }

    fun login(onSuccess: () -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            if (state.login.isBlank()) {
                _uiState.value = state.copy(error = stringProvider.getString(Res.string.auth_error_enter_login))
                return@launch
            }
            if (state.password.isBlank()) {
                _uiState.value = state.copy(error = stringProvider.getString(Res.string.auth_error_enter_password))
                return@launch
            }

            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            try {
                val response = apiService.login(
                    LoginRequest(
                        login = state.login.trim(),
                        password = state.password
                    )
                )

                val accessToken = response.resolvedAccessToken()
                if (response.success && accessToken != null) {
                    tokenManager.saveAuthData(
                        accessToken = accessToken,
                        refreshToken = response.refreshToken,
                        expiresInSeconds = response.expiresIn,
                        userId = response.user?.id ?: response.userId ?: "",
                        userName = response.user?.name,
                        userLogin = response.user?.login,
                        email = response.user?.email,
                        role = response.user?.role
                    )
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = response.message ?: stringProvider.getString(Res.string.auth_error_login_failed)
                    )
                }
            } catch (e: ApiHttpException) {
                val errorMessage = e.serverMessage
                    ?: stringProvider.getString(Res.string.auth_error_http, e.statusCode)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = errorMessage
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = stringProvider.getString(
                        Res.string.auth_error_network,
                        e.message ?: stringProvider.getString(Res.string.common_unknown_error)
                    )
                )
            }
        }
    }
}
