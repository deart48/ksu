package com.example.myvoronesh.features.album.models

data class Photo(
    val id: String,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val description: String,
    val isPublic: Boolean = false,
    val likesCount: Int = 0,
    val likedByMe: Boolean = false
)

data class PublicPhoto(
    val id: String,
    val pointId: String,
    val pointTitle: String,
    val userId: String,
    val userName: String,
    val userAvatarUrl: String? = null,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val description: String = "",
    val likesCount: Int = 0,
    val likedByMe: Boolean = false,
    val createdAt: String? = null
)

data class LocationPhotos(
    val pointId: String,
    val locationName: String,
    val questName: String,
    val date: String,
    val photos: List<Photo>
)
