package dto

data class PhotoDto(
    val id: String,
    val photoUrl: String,
    val fullUrl: String,
    val description: String?,
    val createdAt: String?,
    val isPublic: Boolean = false
)

data class PhotoUploadResponse(
    val id: String,
    val photoUrl: String,
    val fullUrl: String,
    val description: String?,
    val pointId: String,
    val isPublic: Boolean = false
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
