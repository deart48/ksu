package dto

// ---- Geo-Verification & Reviews ----

data class VisitToggleRequest(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val visited: Boolean? = null,
    val clientRecordedAt: String? = null
)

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

data class PointRatingRequest(
    val rating: Int,
    val notes: String? = null
)

data class PointReviewDto(
    val userId: String,
    val userName: String,
    val userAvatarFullUrl: String? = null,
    val rating: Int,
    val notes: String? = null,
    val visitedAt: String? = null
)

data class PointReviewsResponse(
    val pointId: String,
    val averageRating: Double? = null,
    val ratingsCount: Int = 0,
    val reviews: List<PointReviewDto>
)

// ---- TSP Route Optimization & Saved Routes ----

data class OptimizeRouteRequest(
    val poiIds: List<String>,
    val algorithm: String = "2-opt",
    val startLatitude: Double? = null,
    val startLongitude: Double? = null
)

data class TspAlgorithmComparisonDto(
    val algorithm: String,
    val totalDistanceMeters: Double,
    val improvementVsOriginalPercent: Double,
    val computationTimeMs: Double,
    val orderedPoiIds: List<String>
)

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

data class CreateSavedRouteRequest(
    val title: String,
    val poiIds: List<String>,
    val totalDistanceMeters: Double? = null,
    val algorithm: String = "2-opt"
)

data class SavedRouteDto(
    val id: String,
    val title: String,
    val poiIds: List<String>,
    val totalDistanceMeters: Double,
    val algorithm: String,
    val createdAt: String
)

// ---- Hybrid Recommender, Tags, Interests, Favorites ----

data class TagDto(
    val id: String,
    val name: String,
    val slug: String,
    val category: String? = null,
    val poiCount: Int = 0
)

data class UserInterestsDto(
    val tagIds: List<String>,
    val weights: Map<String, Double>,
    val hasCompletedOnboarding: Boolean
)

data class UpdateInterestsRequest(
    val tagIds: List<String>
)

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

data class FeedResponse(
    val strategy: String,
    val userInteractionCount: Int,
    val totalCollaborativeUsers: Int,
    val switchingThresholdMet: Boolean,
    val items: List<RecommendedPoiDto>
)

data class FavoritesResponse(
    val pointIds: List<String>,
    val points: List<PointDto>
)

data class FavoriteToggleRequest(
    val pointId: String
)

// ---- Achievements & Leaderboard ----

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

data class LeaderboardEntryDto(
    val rank: Int,
    val userId: String,
    val name: String,
    val avatarFullUrl: String? = null,
    val questPoints: Int,
    val achievementPoints: Int,
    val totalScore: Int,
    val visitedPoints: Int,
    val completedQuests: Int,
    val achievementsCount: Int,
    val streakDays: Int
)

data class LeaderboardResponse(
    val entries: List<LeaderboardEntryDto>,
    val currentUserEntry: LeaderboardEntryDto? = null
)

// ---- Password Reset ----

data class ForgotPasswordRequest(
    val email: String? = null,
    val login: String? = null
)

data class ForgotPasswordResponse(
    val accepted: Boolean,
    val expiresInMinutes: Long
)

data class ResetPasswordRequest(
    val token: String,
    val newPassword: String
)
