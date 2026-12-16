package com.example.myvoronesh.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.core.ui.theme.ThemeManager
import com.example.myvoronesh.core.utils.normalizeBirthDateFromApi
import com.example.myvoronesh.core.utils.normalizeBirthDateToApi
import com.example.myvoronesh.data.local.OfflineCacheStore
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.LogoutRequest
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.TokenManager
import com.example.myvoronesh.data.remote.UpdateProfileRequest
import com.example.myvoronesh.data.remote.UserDto
import com.example.myvoronesh.features.profile.models.Profile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.common_error_prefix
import myvoronesh.shared.generated.resources.common_unknown_error
import myvoronesh.shared.generated.resources.profile_avatar_updated
import myvoronesh.shared.generated.resources.profile_error_load
import myvoronesh.shared.generated.resources.profile_error_save
import myvoronesh.shared.generated.resources.profile_error_upload_avatar
import myvoronesh.shared.generated.resources.profile_saved

data class ProfileUiState(
    val profile: Profile = Profile(),
    val showEditDialog: Boolean = false,
    val isLoading: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

class ProfileViewModel(
    private val apiService: ApiService,
    private val tokenManager: TokenManager,
    private val themeManager: ThemeManager,
    private val stringProvider: StringProvider,
    private val cacheStore: OfflineCacheStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            profile = cacheStore?.getCachedUserProfile()?.toProfile() ?: Profile()
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    val isDarkTheme: Boolean
        get() = themeManager.isDarkTheme

    init {
        loadProfile()
    }

    fun toggleDarkTheme() {
        themeManager.toggle()
    }

    fun loadProfile() {
        viewModelScope.launch {
            val cached = cacheStore?.getCachedUserProfile()?.toProfile()
            if (cached != null) {
                _uiState.value = _uiState.value.copy(
                    profile = cached,
                    isLoading = false,
                    error = null
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = true,
                    error = null
                )
            }

            try {
                val user = apiService.getProfile()
                cacheStore?.upsertUserProfile(user)

                _uiState.value = _uiState.value.copy(
                    profile = user.toProfile(),
                    isLoading = false,
                    error = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = if (cached != null) {
                        null
                    } else {
                        stringProvider.getString(
                            Res.string.profile_error_load,
                            e.message ?: stringProvider.getString(Res.string.common_unknown_error)
                        )
                    }
                )
            }
        }
    }

    fun uploadAvatar(image: PickedImage) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isUploadingAvatar = true,
                error = null
            )

            try {
                val response = apiService.uploadAvatar(image = image)

                if (response.success && response.data != null) {
                    _uiState.value = _uiState.value.copy(
                        profile = _uiState.value.profile.copy(
                            avatarUrl = response.data.avatarUrl,
                            avatarFullUrl = MediaUrlResolver.resolve(
                                response.data.fullUrl,
                                response.data.avatarUrl
                            )
                        ),
                        isUploadingAvatar = false,
                        successMessage = stringProvider.getString(Res.string.profile_avatar_updated)
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isUploadingAvatar = false,
                        error = response.message
                            ?: stringProvider.getString(Res.string.profile_error_upload_avatar)
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isUploadingAvatar = false,
                    error = stringProvider.getString(
                        Res.string.common_error_prefix,
                        e.message ?: stringProvider.getString(Res.string.common_unknown_error)
                    )
                )
            }
        }
    }

    fun updateProfile(name: String, birthDate: String, email: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSaving = true,
                error = null,
                successMessage = null
            )

            try {
                val updatedUser = apiService.updateProfile(
                    UpdateProfileRequest(
                        name = name.trim(),
                        email = email.trim().ifBlank { null },
                        birthDate = birthDate
                            .trim()
                            .ifBlank { null }
                            ?.let { normalizeBirthDateToApi(it) }
                    )
                )

                _uiState.value = _uiState.value.copy(
                    profile = _uiState.value.profile.copy(
                        name = updatedUser.name,
                        birthDate = normalizeBirthDateFromApi(updatedUser.birthDate ?: ""),
                        email = updatedUser.email ?: "",
                        streakDays = updatedUser.streakDays,
                        longestStreakDays = updatedUser.longestStreakDays
                    ),
                    showEditDialog = false,
                    isSaving = false,
                    successMessage = stringProvider.getString(Res.string.profile_saved)
                )

                tokenManager.userName = updatedUser.name
                tokenManager.userEmail = updatedUser.email
                cacheStore?.upsertUserProfile(updatedUser)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = stringProvider.getString(
                        Res.string.profile_error_save,
                        e.message ?: stringProvider.getString(Res.string.common_unknown_error)
                    )
                )
            }
        }
    }

    fun showEditDialog() {
        _uiState.value = _uiState.value.copy(showEditDialog = true)
    }

    fun hideEditDialog() {
        _uiState.value = _uiState.value.copy(showEditDialog = false)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(
            error = null,
            successMessage = null
        )
    }

    fun logout(onLogout: () -> Unit) {
        val refreshToken = tokenManager.refreshToken
        viewModelScope.launch {
            runCatching {
                apiService.logout(LogoutRequest(refreshToken = refreshToken))
            }
            cacheStore?.clearUserData()
            tokenManager.clear()
            onLogout()
        }
    }

    private fun UserDto.toProfile(): Profile = Profile(
        name = name,
        birthDate = normalizeBirthDateFromApi(birthDate ?: ""),
        email = email ?: "",
        avatarUrl = avatarUrl,
        avatarFullUrl = MediaUrlResolver.resolve(avatarFullUrl, avatarUrl),
        streakDays = streakDays,
        longestStreakDays = longestStreakDays
    )
}
