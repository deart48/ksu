package dto

// ---- Admin POI Management ----

data class AdminPoiCollectionRefDto(
    val collectionId: String,
    val collectionTitle: String,
    val orderIndex: Int
)

data class AdminPoiDto(
    val id: String,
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
    val pointsReward: Int = 10,
    val isActive: Boolean = true,
    val tagIds: List<String> = emptyList(),
    val collections: List<AdminPoiCollectionRefDto> = emptyList(),
    val viewsCount: Int = 0,
    val checkInsCount: Int = 0,
    val averageRating: Double? = null,
    val ratingsCount: Int = 0,
    val createdAt: String,
    val updatedAt: String
)

data class AdminPoiListResponse(
    val items: List<AdminPoiDto>,
    val total: Int
)

data class AdminUpsertPoiRequest(
    val id: String? = null,
    val title: String,
    val description: String,
    val shortDescription: String? = null,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val imageUrl: String? = null,
    val audioUrl: String? = null,
    val visitDurationMin: Int = 30,
    val pointsReward: Int = 10,
    val isActive: Boolean = true,
    val tagIds: List<String>? = null,
    val collectionId: String? = null,
    val orderIndex: Int = 0
)

// ---- Admin Collections & Collection-POI Ordering ----

data class AdminCollectionDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val imageFullUrl: String? = null,
    val iconUrl: String? = null,
    val iconFullUrl: String? = null,
    val color: String = "#FFD54F",
    val difficulty: String = "medium",
    val estimatedTimeMinutes: Int = 60,
    val orderIndex: Int = 0,
    val isQuest: Boolean = true,
    val isActive: Boolean = true,
    val totalPois: Int = 0,
    val activePois: Int = 0,
    val createdAt: String
)

data class AdminCollectionPoiItemDto(
    val poiId: String,
    val title: String,
    val shortDescription: String? = null,
    val latitude: Double,
    val longitude: Double,
    val imageUrl: String? = null,
    val imageFullUrl: String? = null,
    val visitDurationMin: Int,
    val pointsReward: Int,
    val isActive: Boolean,
    val orderIndex: Int
)

data class AdminCollectionDetailDto(
    val collection: AdminCollectionDto,
    val pois: List<AdminCollectionPoiItemDto>
)

data class AdminCreateCollectionRequest(
    val id: String? = null,
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val iconUrl: String? = null,
    val color: String = "#FFD54F",
    val difficulty: String = "medium",
    val estimatedTimeMinutes: Int = 60,
    val orderIndex: Int = 0,
    val isQuest: Boolean = true,
    val isActive: Boolean = true,
    val poiIds: List<String>? = null
)

data class AdminUpdateCollectionRequest(
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val iconUrl: String? = null,
    val color: String = "#FFD54F",
    val difficulty: String = "medium",
    val estimatedTimeMinutes: Int = 60,
    val orderIndex: Int = 0,
    val isQuest: Boolean = true,
    val isActive: Boolean = true
)

data class CollectionPoiOrderItem(
    val poiId: String,
    val orderIndex: Int
)

data class UpdateCollectionPoisRequest(
    val items: List<CollectionPoiOrderItem>? = null,
    val poiIds: List<String>? = null
)

data class AddCollectionPoiRequest(
    val poiId: String,
    val orderIndex: Int = 0
)

// ---- Admin Tags ----

data class AdminTagUpsertRequest(
    val id: String? = null,
    val name: String,
    val slug: String? = null,
    val category: String? = null
)

// ---- Admin Achievements & Media Upload ----

data class AdminAchievementDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val iconUrl: String? = null,
    val iconFullUrl: String? = null,
    val pointsRequired: Int = 0,
    val questsRequired: Int = 0,
    val pointsReward: Int = 0
)

data class AdminMediaUploadResponse(
    val relativePath: String,
    val fullUrl: String,
    val contentType: String,
    val sizeBytes: Long
)

// ---- Admin Analytics ----

data class AdminAnalyticsSummaryDto(
    val totalPois: Int,
    val activePois: Int,
    val totalCollections: Int,
    val activeCollections: Int,
    val totalUsers: Int,
    val totalViews: Int,
    val windowViews: Int,
    val totalCheckIns: Int,
    val geoVerifiedCheckIns: Int,
    val overallConversionRate: Double,
    val totalGeoAnomalies: Int
)

data class DailyViewStatDto(
    val date: String,
    val views: Int,
    val uniqueUsers: Int,
    val checkIns: Int
)

data class PoiAnalyticsDto(
    val poiId: String,
    val title: String,
    val isActive: Boolean,
    val viewsCount: Int,
    val uniqueViewersCount: Int,
    val checkInsCount: Int,
    val conversionRate: Double,
    val averageRating: Double? = null,
    val ratingsCount: Int = 0
)

data class CollectionAnalyticsDto(
    val collectionId: String,
    val title: String,
    val color: String,
    val totalPois: Int,
    val viewsCount: Int,
    val checkInsCount: Int,
    val conversionRate: Double
)

data class AdminGeoAnomalyDto(
    val id: String,
    val userId: String,
    val userLogin: String,
    val userName: String,
    val pointId: String,
    val pointTitle: String,
    val anomalyType: String,
    val distanceToPointMeters: Double,
    val distanceFromPreviousMeters: Double? = null,
    val elapsedSeconds: Long? = null,
    val speedMps: Double? = null,
    val details: String? = null,
    val createdAt: String
)

data class AdminAnalyticsOverviewDto(
    val days: Int,
    val summary: AdminAnalyticsSummaryDto,
    val dailyViews: List<DailyViewStatDto>,
    val topPois: List<PoiAnalyticsDto>,
    val topCollections: List<CollectionAnalyticsDto>,
    val recentAnomalies: List<AdminGeoAnomalyDto>
)

data class AdminAnomaliesResponse(
    val items: List<AdminGeoAnomalyDto>,
    val total: Int
)
