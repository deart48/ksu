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
data class ForgotPasswordRequest(
    val email: String? = null,
    val login: String? = null
)

@Serializable
data class ForgotPasswordResponse(
    val accepted: Boolean,
    val expiresInMinutes: Long
)

@Serializable
data class ResetPasswordRequest(
    val token: String,
    val newPassword: String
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
    val avatarFullUrl: String? = null,
    val streakDays: Int = 1,
    val longestStreakDays: Int = 1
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
data class VisitToggleRequest(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val visited: Boolean? = null,
    val clientRecordedAt: String? = null
)

@Serializable
data class VisitToggleResponse(
    val visited: Boolean,
    val geoVerified: Boolean = false,
    val distanceToPointMeters: Double? = null,
    val effectiveRadiusMeters: Double? = null,
    val distanceFromPreviousMeters: Double? = null,
    val elapsedSeconds: Long? = null,
    val speedFromPreviousMps: Double? = null,
    val plausibilityStatus: String = "MANUAL",
    val anomalyDetected: Boolean = false,
    val anomalyReason: String? = null,
    val recordedAt: String? = null
)

@Serializable
data class GeoAnomalyDto(
    val id: String,
    val pointId: String,
    val pointTitle: String,
    val prevPointId: String? = null,
    val distanceToPointMeters: Double,
    val distanceFromPreviousMeters: Double? = null,
    val elapsedSeconds: Long? = null,
    val speedMps: Double? = null,
    val anomalyType: String,
    val details: String? = null,
    val createdAt: String
)

@Serializable
data class PointRatingRequest(
    val rating: Int,
    val notes: String? = null
)

@Serializable
data class PointReviewDto(
    val userId: String,
    val userName: String,
    val userAvatarFullUrl: String? = null,
    val rating: Int,
    val notes: String? = null,
    val visitedAt: String? = null
)

@Serializable
data class PointReviewsResponse(
    val pointId: String,
    val averageRating: Double? = null,
    val ratingsCount: Int = 0,
    val reviews: List<PointReviewDto>
)

@Serializable
data class OptimizeRouteRequest(
    val poiIds: List<String>,
    val algorithm: String = "2-opt",
    val startLatitude: Double? = null,
    val startLongitude: Double? = null
)

@Serializable
data class TspAlgorithmComparisonDto(
    val algorithm: String,
    val totalDistanceMeters: Double,
    val improvementVsOriginalPercent: Double,
    val computationTimeMs: Double,
    val orderedPoiIds: List<String>
)

@Serializable
data class OptimizeRouteResponse(
    val algorithmUsed: String,
    val orderedPoiIds: List<String>,
    val points: List<PointDto>,
    val totalDistanceMeters: Double,
    val originalDistanceMeters: Double,
    val improvementPercent: Double,
    val computationTimeMs: Double,
    val comparisons: List<TspAlgorithmComparisonDto>
)

@Serializable
data class CreateSavedRouteRequest(
    val title: String,
    val poiIds: List<String>,
    val totalDistanceMeters: Double? = null,
    val algorithm: String = "2-opt"
)

@Serializable
data class SavedRouteDto(
    val id: String,
    val title: String,
    val poiIds: List<String>,
    val totalDistanceMeters: Double,
    val algorithm: String,
    val createdAt: String
)

@Serializable
data class TagDto(
    val id: String,
    val name: String,
    val slug: String,
    val category: String? = null,
    val poiCount: Int = 0
)

@Serializable
data class UserInterestsDto(
    val tagIds: List<String>,
    val weights: Map<String, Double> = emptyMap(),
    val hasCompletedOnboarding: Boolean = false
)

@Serializable
data class UpdateInterestsRequest(
    val tagIds: List<String>
)

@Serializable
data class RecommendedPoiDto(
    val poi: PointDto,
    val score: Double,
    val contentScore: Double,
    val cfScore: Double? = null,
    val distanceMeters: Double? = null,
    val averageRating: Double? = null,
    val ratingsCount: Int = 0,
    val tags: List<String> = emptyList(),
    val reason: String
)

@Serializable
data class FeedResponse(
    val strategy: String,
    val userInteractionCount: Int = 0,
    val totalCollaborativeUsers: Int = 0,
    val switchingThresholdMet: Boolean = false,
    val items: List<RecommendedPoiDto> = emptyList()
)

@Serializable
data class FavoritesResponse(
    val pointIds: List<String> = emptyList(),
    val points: List<PointDto> = emptyList()
)

@Serializable
data class FavoriteToggleRequest(
    val pointId: String
)

@Serializable
data class PoiViewResponse(
    val viewId: String? = null,
    val viewsCount: Int = 0
)

@Serializable
data class AchievementDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val iconUrl: String? = null,
    val iconFullUrl: String? = null,
    val pointsReward: Int = 0,
    val unlocked: Boolean = false,
    val earnedAt: String? = null,
    val current: Int = 0,
    val target: Int = 1
)

@Serializable
data class LeaderboardEntryDto(
    val rank: Int,
    val userId: String,
    val name: String,
    val avatarFullUrl: String? = null,
    val questPoints: Int = 0,
    val achievementPoints: Int = 0,
    val totalScore: Int = 0,
    val visitedPoints: Int = 0,
    val completedQuests: Int = 0,
    val achievementsCount: Int = 0,
    val streakDays: Int = 1
)

@Serializable
data class LeaderboardResponse(
    val entries: List<LeaderboardEntryDto> = emptyList(),
    val currentUserEntry: LeaderboardEntryDto? = null
)

@Serializable
data class StatsDto(
    val completedQuests: Int,
    val totalQuests: Int,
    val visitedPoints: Int,
    val totalPoints: Int,
    val photosCount: Int,
    val questsProgress: List<QuestProgressDto>? = emptyList(),
    val streakDays: Int = 1,
    val longestStreakDays: Int = 1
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
    val isPublic: Boolean = false,
    val thumbnailUrl: String? = null,
    val thumbnailFullUrl: String? = null
)

@Serializable
data class PhotoDto(
    val id: String,
    val photoUrl: String,
    val fullUrl: String,
    val description: String? = null,
    val createdAt: String? = null,
    val isPublic: Boolean = false,
    val thumbnailUrl: String? = null,
    val thumbnailFullUrl: String? = null,
    val likesCount: Int = 0,
    val likedByMe: Boolean = false
)

@Serializable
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

@Serializable
data class PublicPhotoFeedResponse(
    val items: List<PublicPhotoDto> = emptyList(),
    val total: Int = 0
)

@Serializable
data class PhotoLikeResponse(
    val photoId: String,
    val liked: Boolean,
    val likesCount: Int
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
    var defaultBaseUrl: String = "https://myvoronez.deartdevops.tech/"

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
