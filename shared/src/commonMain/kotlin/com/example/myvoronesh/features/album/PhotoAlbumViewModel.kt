package com.example.myvoronesh.features.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.features.album.models.LocationPhotos
import com.example.myvoronesh.features.album.models.Photo
import com.example.myvoronesh.features.album.models.PublicPhoto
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
    val publicPhotos: List<PublicPhoto> = emptyList(),
    val totalPhotos: Int = 0,
    val isLoading: Boolean = false,
    val isLoadingPublic: Boolean = false,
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
        loadPublicPhotos()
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
                                val full = MediaUrlResolver.resolve(p.fullUrl, p.photoUrl)
                                val thumb = MediaUrlResolver.resolve(p.thumbnailFullUrl, p.thumbnailUrl) ?: full
                                Photo(
                                    id = p.id,
                                    imageUrl = full,
                                    thumbnailUrl = thumb,
                                    description = p.description ?: "",
                                    isPublic = p.isPublic,
                                    likesCount = p.likesCount,
                                    likedByMe = p.likedByMe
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

    fun loadPublicPhotos() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingPublic = true)
            repository.getPublicPhotos(limit = 40, offset = 0)
                .onSuccess { feed ->
                    val mapped = feed.items.map { p ->
                        val full = MediaUrlResolver.resolve(p.fullUrl, p.photoUrl)
                        val thumb = MediaUrlResolver.resolve(p.thumbnailFullUrl, p.thumbnailUrl) ?: full
                        PublicPhoto(
                            id = p.id,
                            pointId = p.pointId,
                            pointTitle = p.pointTitle,
                            userId = p.userId,
                            userName = p.userName,
                            userAvatarUrl = MediaUrlResolver.resolve(p.userAvatarFullUrl, null),
                            imageUrl = full,
                            thumbnailUrl = thumb,
                            description = p.description ?: "",
                            likesCount = p.likesCount,
                            likedByMe = p.likedByMe,
                            createdAt = p.createdAt
                        )
                    }
                    _uiState.value = _uiState.value.copy(
                        publicPhotos = mapped,
                        isLoadingPublic = false
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoadingPublic = false)
                }
        }
    }

    fun togglePublicPhotoLike(photoId: String) {
        val currentList = _uiState.value.publicPhotos
        // Optimistic update
        _uiState.value = _uiState.value.copy(
            publicPhotos = currentList.map { photo ->
                if (photo.id == photoId) {
                    val nextLiked = !photo.likedByMe
                    photo.copy(
                        likedByMe = nextLiked,
                        likesCount = (photo.likesCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
                    )
                } else {
                    photo
                }
            }
        )
        viewModelScope.launch {
            repository.togglePhotoLike(photoId)
                .onSuccess { res ->
                    _uiState.value = _uiState.value.copy(
                        publicPhotos = _uiState.value.publicPhotos.map { photo ->
                            if (photo.id == res.photoId) {
                                photo.copy(likedByMe = res.liked, likesCount = res.likesCount)
                            } else {
                                photo
                            }
                        }
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(publicPhotos = currentList)
                }
        }
    }

    fun uploadPhoto(image: PickedImage, pointId: String, isPublic: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploading = true, error = null)

            repository.uploadPhoto(image, pointId, isPublic = isPublic)
                .onSuccess {
                    loadPhotos()
                    if (isPublic) loadPublicPhotos()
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
                    loadPublicPhotos()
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
