package com.example.myvoronesh.features.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.R
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.core.ui.theme.ThemeManager
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.LogoutRequest
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.TokenManager
import com.example.myvoronesh.data.remote.UpdateProfileRequest
import com.example.myvoronesh.features.profile.models.Profile
import com.example.myvoronesh.profile.utils.normalizeBirthDateFromApi
import com.example.myvoronesh.profile.utils.normalizeBirthDateToApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream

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
    private val context: Context,
    private val apiService: ApiService,
    private val tokenManager: TokenManager,
    private val themeManager: ThemeManager,
    private val stringProvider: StringProvider
) : ViewModel() {

    private val appContext = context.applicationContext
    private val _uiState = MutableStateFlow(ProfileUiState())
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
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null
            )

            try {
                val user = apiService.getProfile()

                _uiState.value = _uiState.value.copy(
                    profile = Profile(
                        name = user.name,
                        birthDate = normalizeBirthDateFromApi(user.birthDate ?: ""),
                        email = user.email ?: "",
                        avatarUrl = user.avatarUrl,
                        avatarFullUrl = MediaUrlResolver.resolve(user.avatarFullUrl, user.avatarUrl)
                    ),
                    isLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = stringProvider.getString(
                        R.string.profile_error_load,
                        e.message ?: stringProvider.getString(R.string.common_unknown_error)
                    )
                )
            }
        }
    }

    fun uploadAvatar(imageUri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isUploadingAvatar = true,
                error = null
            )

            var tempFile: File? = null
            try {
                tempFile = createTempFileFromUri(imageUri)
                if (tempFile == null) {
                    _uiState.value = _uiState.value.copy(
                        isUploadingAvatar = false,
                        error = stringProvider.getString(R.string.profile_error_read_file)
                    )
                    return@launch
                }

                val requestFile = tempFile.asRequestBody("image/*".toMediaTypeOrNull())
                val avatarPart = MultipartBody.Part.createFormData("avatar", tempFile.name, requestFile)

                val response = apiService.uploadAvatar(avatar = avatarPart)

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
                        successMessage = stringProvider.getString(R.string.profile_avatar_updated)
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isUploadingAvatar = false,
                        error = response.message ?: stringProvider.getString(R.string.profile_error_upload_avatar)
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isUploadingAvatar = false,
                    error = stringProvider.getString(
                        R.string.common_error_prefix,
                        e.message ?: stringProvider.getString(R.string.common_unknown_error)
                    )
                )
            } finally {
                tempFile?.delete()
            }
        }
    }

    private suspend fun createTempFileFromUri(uri: Uri): File? = withContext(Dispatchers.IO) {
        try {
            val mimeType = appContext.contentResolver.getType(uri)
            val extension = when (mimeType) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val tempFile = File.createTempFile("avatar_", ".$extension", appContext.cacheDir)
            val copied = appContext.contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(tempFile).use { output ->
                    inputStream.copyTo(output)
                }
                true
            } ?: false

            if (copied) {
                tempFile
            } else {
                tempFile.delete()
                null
            }
        } catch (_: Exception) {
            null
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
                        email = updatedUser.email ?: ""
                    ),
                    showEditDialog = false,
                    isSaving = false,
                    successMessage = stringProvider.getString(R.string.profile_saved)
                )

                tokenManager.userName = updatedUser.name
                tokenManager.userEmail = updatedUser.email
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = stringProvider.getString(
                        R.string.profile_error_save,
                        e.message ?: stringProvider.getString(R.string.common_unknown_error)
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
            tokenManager.clear()
            onLogout()
        }
    }
}
