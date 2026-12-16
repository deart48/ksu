package dto

data class PhotoDto(
    val id: String,
    val photoUrl: String,
    val fullUrl: String,
    val description: String?,
    val createdAt: String?,
    val isPublic: Boolean = false,
    val thumbnailUrl: String? = null,
    val thumbnailFullUrl: String? = null,
    val likesCount: Int = 0,
    val likedByMe: Boolean = false
)

data class PhotoUploadResponse(
    val id: String,
    val photoUrl: String,
    val fullUrl: String,
    val description: String?,
    val pointId: String,
    val isPublic: Boolean = false,
    val thumbnailUrl: String? = null,
    val thumbnailFullUrl: String? = null
)

data class LocationPhotosDto(
    val pointId: String,
    val locationName: String,
    val questName: String,
    val date: String,
    val photos: List<PhotoDto>
)

data class MyPhotosResponse(
    val data: List<LocationPhotosDto>,
    val total: Int
)

data class PublicPhotoDto(
    val id: String,
    val pointId: String,
    val pointTitle: String,
    val userId: String,
    val userName: String,
    val userAvatarFullUrl: String? = null,
    val photoUrl: String,
    val fullUrl: String,
    val thumbnailUrl: String? = null,
    val thumbnailFullUrl: String? = null,
    val description: String? = null,
    val likesCount: Int = 0,
    val likedByMe: Boolean = false,
    val createdAt: String? = null
)

data class PublicPhotoFeedResponse(
    val items: List<PublicPhotoDto>,
    val total: Int
)

data class PhotoLikeResponse(
    val photoId: String,
    val liked: Boolean,
    val likesCount: Int
)
