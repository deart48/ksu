package com.example.myvoronesh.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.R
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.AuthResponse
import com.example.myvoronesh.data.remote.LoginRequest
import com.example.myvoronesh.data.remote.TokenManager
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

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
    private val gson = Gson()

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

        if (state.login.isBlank()) {
            _uiState.value = state.copy(error = stringProvider.getString(R.string.auth_error_enter_login))
            return
        }
        if (state.password.isBlank()) {
            _uiState.value = state.copy(error = stringProvider.getString(R.string.auth_error_enter_password))
            return
        }

        viewModelScope.launch {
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
                        error = response.message ?: stringProvider.getString(R.string.auth_error_login_failed)
                    )
                }
            } catch (e: HttpException) {
                val errorMessage = try {
                    val errorBody = e.response()?.errorBody()?.string()
                    if (errorBody != null) {
                        val errorResponse = gson.fromJson(errorBody, AuthResponse::class.java)
                        errorResponse?.message ?: stringProvider.getString(R.string.auth_error_http, e.code())
                    } else {
                        stringProvider.getString(R.string.auth_error_server, e.code())
                    }
                } catch (_: Exception) {
                    stringProvider.getString(R.string.auth_error_server, e.code())
                }

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = errorMessage
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = stringProvider.getString(
                        R.string.auth_error_network,
                        e.message ?: stringProvider.getString(R.string.common_unknown_error)
                    )
                )
            }
        }
    }
}
