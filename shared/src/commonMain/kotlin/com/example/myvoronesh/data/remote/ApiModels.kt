package com.example.myvoronesh.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class ApiResponse<T>(
    val success: Boolean,
    val message: String? = null,
    val data: T? = null
)

@Serializable
data class LoginRequest(
    val login: String,
    val password: String
)

@Serializable
data class RegisterRequest(
    val login: String,
    val password: String
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String
)

@Serializable
data class LogoutRequest(
    val refreshToken: String? = null,
    val allDevices: Boolean = false
)

@Serializable
data class AuthResponse(
    val success: Boolean,
    val token: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresIn: Long? = null,
    val userId: String? = null,
    val user: UserDto? = null,
    val message: String? = null
) {
    fun resolvedAccessToken(): String? =
        accessToken?.takeIf { it.isNotBlank() } ?: token?.takeIf { it.isNotBlank() }
}

@Serializable
data class UserDto(
    val id: String,
    val login: String,
    val name: String,
    val role: String = "USER",
    val email: String? = null,
    val birthDate: String? = null,
    val avatarUrl: String? = null,
    val avatarFullUrl: String? = null
)

@Serializable
data class UpdateProfileRequest(
    val name: String,
    val email: String?,
    val birthDate: String?
)

@Serializable
data class QuestDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val iconUrl: String? = null,
    val color: String? = "#FFD54F",
    val difficulty: String = "medium",
    val estimatedTimeMinutes: Int = 60,
    val orderIndex: Int = 0,
    val isSelected: Int = 0,
    val isEnabled: Int = 0,
    val totalPoints: Int = 0,
    val completedPoints: Int = 0
)

@Serializable
data class SetQuestEnabledRequest(
    val enabled: Boolean
)

@Serializable
data class PointDto(
    val id: String,
    val questId: String,
    val title: String,
    val description: String,
    val shortDescription: String? = null,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val imageUrl: String? = null,
    val imageFullUrl: String? = null,
    val audioUrl: String? = null,
    val visitDurationMin: Int = 30,
    val orderIndex: Int = 0,
    val pointsReward: Int = 10,
    val visited: Int = 0,
    val questTitle: String? = null,
    val questColor: String? = null
)

@Serializable
data class ToggleVisitedResponse(
    val visited: Boolean
)

@Serializable
data class StatsDto(
    val completedQuests: Int,
    val totalQuests: Int,
    val visitedPoints: Int,
    val totalPoints: Int,
    val photosCount: Int,
    val questsProgress: List<QuestProgressDto>? = emptyList()
)

@Serializable
data class QuestProgressDto(
    val id: String,
    val title: String,
    val color: String?,
    val total: Int,
    val completed: Int
)

@Serializable
data class PhotoUploadResponse(
    val id: String,
    val photoUrl: String,
    val fullUrl: String,
    val description: String? = null,
    val pointId: String,
    val isPublic: Boolean = false
)

@Serializable
data class PhotoDto(
    val id: String,
    val photoUrl: String,
    val fullUrl: String,
    val description: String? = null,
    val createdAt: String? = null,
    val isPublic: Boolean = false
)

@Serializable
data class LocationPhotosDto(
    val pointId: String,
    val locationName: String,
    val questName: String,
    val date: String,
    val photos: List<PhotoDto>
)

@Serializable
data class MyPhotosData(
    val data: List<LocationPhotosDto>,
    val total: Int
)

@Serializable
data class AvatarUploadResponse(
    val avatarUrl: String,
    val fullUrl: String
)

@Serializable
data class EmptyPayload(
    val raw: JsonElement? = null
)

object MediaUrlResolver {
    var defaultBaseUrl: String = "https://api.myvoronesh.example/"

    fun resolve(
        fullUrl: String?,
        relativeUrl: String? = null,
        baseUrl: String = defaultBaseUrl
    ): String? {
        val candidate = fullUrl?.takeIf { it.isNotBlank() }
            ?: relativeUrl?.takeIf { it.isNotBlank() }
            ?: return null

        val trimmed = candidate.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }

        val normalizedBase = baseUrl.trimEnd('/')
        val cleanPath = trimmed.trimStart('/')
        return if (cleanPath.startsWith("uploads/", ignoreCase = true) ||
            cleanPath.startsWith("api/", ignoreCase = true)
        ) {
            "$normalizedBase/$cleanPath"
        } else {
            "$normalizedBase/uploads/$cleanPath"
        }
    }
}
