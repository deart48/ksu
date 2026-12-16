package com.example.myvoronesh.features.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.features.album.models.LocationPhotos
import com.example.myvoronesh.features.album.models.Photo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.album_error_delete
import myvoronesh.shared.generated.resources.album_error_load
import myvoronesh.shared.generated.resources.album_error_upload
import myvoronesh.shared.generated.resources.album_photo_deleted
import myvoronesh.shared.generated.resources.album_photo_uploaded

data class PhotoAlbumUiState(
    val photosByLocation: List<LocationPhotos> = emptyList(),
    val totalPhotos: Int = 0,
    val isLoading: Boolean = false,
    val isUploading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

class PhotoAlbumViewModel(
    private val repository: PhotoRepository,
    private val stringProvider: StringProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(PhotoAlbumUiState())
    val uiState: StateFlow<PhotoAlbumUiState> = _uiState.asStateFlow()

    init {
        loadPhotos()
    }

    fun loadPhotos() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            repository.getMyPhotos()
                .onSuccess { dtoList ->
                    val locations = dtoList.map { dto ->
                        LocationPhotos(
                            pointId = dto.pointId,
                            locationName = dto.locationName,
                            questName = dto.questName,
                            date = dto.date,
                            photos = dto.photos.map { p ->
                                Photo(
                                    id = p.id,
                                    imageUrl = MediaUrlResolver.resolve(p.fullUrl, p.photoUrl),
                                    description = p.description ?: ""
                                )
                            }
                        )
                    }

                    _uiState.value = _uiState.value.copy(
                        photosByLocation = locations,
                        totalPhotos = locations.sumOf { it.photos.size },
                        isLoading = false
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = it.message ?: stringProvider.getString(Res.string.album_error_load)
                    )
                }
        }
    }

    fun uploadPhoto(image: PickedImage, pointId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploading = true, error = null)

            repository.uploadPhoto(image, pointId)
                .onSuccess {
                    loadPhotos()
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        successMessage = stringProvider.getString(Res.string.album_photo_uploaded)
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        error = it.message ?: stringProvider.getString(Res.string.album_error_upload)
                    )
                }
        }
    }

    fun deletePhoto(photoId: String) {
        viewModelScope.launch {
            repository.deletePhoto(photoId)
                .onSuccess {
                    loadPhotos()
                    _uiState.value = _uiState.value.copy(
                        successMessage = stringProvider.getString(Res.string.album_photo_deleted)
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        error = it.message ?: stringProvider.getString(Res.string.album_error_delete)
                    )
                }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(error = null, successMessage = null)
    }
}
