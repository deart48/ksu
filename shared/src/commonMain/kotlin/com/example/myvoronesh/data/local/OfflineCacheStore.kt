package com.example.myvoronesh.data.local

import app.cash.sqldelight.db.SqlDriver
import com.example.myvoronesh.core.platform.currentTimeMillis
import com.example.myvoronesh.core.utils.currentIsoUtcTimestamp
import com.example.myvoronesh.data.local.db.MyVoroneshDatabase
import com.example.myvoronesh.data.local.db.Poi
import com.example.myvoronesh.data.remote.AchievementDto
import com.example.myvoronesh.data.remote.FeedResponse
import com.example.myvoronesh.data.remote.LeaderboardResponse
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.data.remote.PointReviewDto
import com.example.myvoronesh.data.remote.PointReviewsResponse
import com.example.myvoronesh.data.remote.QuestDto
import com.example.myvoronesh.data.remote.SavedRouteDto
import com.example.myvoronesh.data.remote.StatsDto
import com.example.myvoronesh.data.remote.TagDto
import com.example.myvoronesh.data.remote.UserDto
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.models.Quest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.vor
import myvoronesh.shared.generated.resources.vor2
import myvoronesh.shared.generated.resources.vor3
import myvoronesh.shared.generated.resources.vor4
import myvoronesh.shared.generated.resources.vor5
import myvoronesh.shared.generated.resources.vor6
import org.jetbrains.compose.resources.DrawableResource
import kotlin.math.roundToInt

object PendingActionTypes {
    const val CHECK_IN = "CHECK_IN"
    const val FAVORITE_ADD = "FAVORITE_ADD"
    const val FAVORITE_REMOVE = "FAVORITE_REMOVE"
    const val RATE_POINT = "RATE_POINT"
    const val UPDATE_INTERESTS = "UPDATE_INTERESTS"
    const val SAVE_ROUTE = "SAVE_ROUTE"
    const val DELETE_ROUTE = "DELETE_ROUTE"
    const val POI_VIEW = "POI_VIEW"
    const val QUEST_TOGGLE = "QUEST_TOGGLE"
    const val QUEST_ENABLED = "QUEST_ENABLED"
}

object PendingActionStatus {
    const val PENDING = "PENDING"
    const val SYNCING = "SYNCING"
    const val FAILED = "FAILED"
}

@Serializable
data class CheckInActionPayload(
    val pointId: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val visited: Boolean = true,
    val clientRecordedAt: String
)

@Serializable
data class FavoriteActionPayload(
    val pointId: String
)

@Serializable
data class RatePointActionPayload(
    val pointId: String,
    val rating: Int,
    val notes: String? = null
)

@Serializable
data class UpdateInterestsActionPayload(
    val tagIds: List<String>
)

@Serializable
data class SaveRouteActionPayload(
    val localRouteId: String,
    val title: String,
    val poiIds: List<String>,
    val totalDistanceMeters: Double,
    val algorithm: String = "2-opt"
)

@Serializable
data class DeleteRouteActionPayload(
    val routeId: String
)

@Serializable
data class PoiViewActionPayload(
    val pointId: String
)

@Serializable
data class QuestToggleActionPayload(
    val questId: String
)

@Serializable
data class QuestEnabledActionPayload(
    val questId: String,
    val enabled: Boolean
)

data class PendingActionRecord(
    val id: String,
    val actionType: String,
    val targetId: String,
    val payloadJson: String,
    val clientRecordedAt: String,
    val createdAtMs: Long,
    val retryCount: Long = 0,
    val status: String = PendingActionStatus.PENDING,
    val lastError: String? = null
)

class OfflineCacheStore(
    driver: SqlDriver
) {
    val database: MyVoroneshDatabase = MyVoroneshDatabase(driver)
    private val queries = database.myVoroneshQueries

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        explicitNulls = false
    }

    private val _pendingActionsCount = MutableStateFlow(
        queries.countPendingActions().executeAsOne().toInt()
    )
    val pendingActionsCount: StateFlow<Int> = _pendingActionsCount.asStateFlow()

    private val _offlineDownloadedQuestIds = MutableStateFlow(readOfflineDownloadedQuestIds())
    val offlineDownloadedQuestIds: StateFlow<Set<String>> = _offlineDownloadedQuestIds.asStateFlow()

    private var idSequence: Long = 0L

    private fun nextActionId(prefix: String): String {
        idSequence += 1L
        return "${prefix}_${currentTimeMillis()}_$idSequence"
    }

    private fun refreshPendingCount() {
        _pendingActionsCount.value = queries.countPendingActions().executeAsOne().toInt()
    }

    private fun readOfflineDownloadedQuestIds(): Set<String> =
        queries.selectAllCollections().executeAsList()
            .filter { it.offline_downloaded != 0L }
            .map { it.id }
            .toSet()

    // ---- POIs & Collection-POI ----

    fun upsertPois(points: List<PointDto>, collectionIdOverride: String? = null) {
        val now = currentTimeMillis()
        database.transaction {
            val pendingCheckIns = queries.selectAllPendingActions().executeAsList()
                .filter { it.action_type == PendingActionTypes.CHECK_IN }
                .associateBy { it.target_id }

            points.forEach { dto ->
                val existing = queries.selectPoiById(dto.id).executeAsOneOrNull()
                queries.upsertPoi(
                    id = dto.id,
                    primary_quest_id = dto.questId,
                    title = dto.title,
                    description = dto.description,
                    short_description = dto.shortDescription,
                    latitude = dto.latitude,
                    longitude = dto.longitude,
                    address = dto.address,
                    image_url = dto.imageUrl,
                    image_full_url = dto.imageFullUrl,
                    audio_url = dto.audioUrl,
                    visit_duration_min = dto.visitDurationMin.toLong(),
                    points_reward = dto.pointsReward.toLong(),
                    order_index = dto.orderIndex.toLong(),
                    quest_title = dto.questTitle,
                    quest_color = dto.questColor,
                    tags_json = existing?.tags_json ?: "[]",
                    average_rating = existing?.average_rating,
                    ratings_count = existing?.ratings_count ?: 0L,
                    updated_at_ms = now
                )

                val collectionId = collectionIdOverride?.takeIf { it.isNotBlank() } ?: dto.questId
                if (collectionId.isNotBlank()) {
                    queries.upsertCollectionPoi(
                        collection_id = collectionId,
                        poi_id = dto.id,
                        order_index = dto.orderIndex.toLong()
                    )
                }

                if (dto.id !in pendingCheckIns) {
                    val existingProgress = queries.selectPointProgressByPointId(dto.id).executeAsOneOrNull()
                    queries.upsertPointProgress(
                        point_id = dto.id,
                        visited = if (dto.visited == 1) 1L else 0L,
                        visited_at = existingProgress?.visited_at,
                        geo_verified = existingProgress?.geo_verified ?: 0L,
                        rating = existingProgress?.rating,
                        notes = existingProgress?.notes,
                        updated_at_ms = now
                    )
                }
            }
        }
    }

    fun getCachedPoints(questId: String? = null): List<QuestPoint> {
        val rows = if (questId.isNullOrBlank()) {
            queries.selectAllPois().executeAsList()
        } else {
            val mapped = queries.selectPoisForCollection(questId).executeAsList()
            if (mapped.isNotEmpty()) mapped else queries.selectPoisByQuestId(questId).executeAsList()
        }
        return mapPoisWithProgress(rows)
    }

    fun getCachedVisiblePoints(): List<QuestPoint> {
        val enabledCollections = queries.selectAllCollections().executeAsList()
            .filter { it.is_enabled != 0L }
            .map { it.id }
            .toSet()
        if (enabledCollections.isEmpty()) return emptyList()

        val collected = linkedMapOf<String, Poi>()
        enabledCollections.forEach { colId ->
            val fromMapping = queries.selectPoisForCollection(colId).executeAsList()
            val list = if (fromMapping.isNotEmpty()) {
                fromMapping
            } else {
                queries.selectPoisByQuestId(colId).executeAsList()
            }
            list.forEach { poi ->
                if (poi.id !in collected) {
                    collected[poi.id] = poi
                }
            }
        }
        return mapPoisWithProgress(collected.values.toList())
    }

    private fun mapPoisWithProgress(rows: List<Poi>): List<QuestPoint> {
        if (rows.isEmpty()) return emptyList()
        val progressById = queries.selectAllPointProgress().executeAsList()
            .associateBy { it.point_id }
        val pendingVisitedOverrides = queries.selectAllPendingActions().executeAsList()
            .filter { it.action_type == PendingActionTypes.CHECK_IN }
            .mapNotNull { action ->
                runCatching {
                    json.decodeFromString<CheckInActionPayload>(action.payload_json)
                }.getOrNull()
            }
            .associate { it.pointId to it.visited }

        return rows.map { row ->
            val progressVisited = (progressById[row.id]?.visited ?: 0L) != 0L
            val effectiveVisited = pendingVisitedOverrides[row.id] ?: progressVisited
            QuestPoint(
                id = row.id,
                questId = row.primary_quest_id,
                title = row.title,
                description = row.description,
                latitude = row.latitude,
                longitude = row.longitude,
                address = row.address,
                imageUrl = MediaUrlResolver.resolve(row.image_full_url, row.image_url),
                audioUrl = MediaUrlResolver.resolve(row.audio_url, null),
                shortDescription = row.short_description,
                visitDurationMin = row.visit_duration_min.toInt(),
                pointsReward = row.points_reward.toInt(),
                orderIndex = row.order_index.toInt(),
                visited = effectiveVisited
            )
        }
    }

    fun setLocalPointVisited(
        pointId: String,
        visited: Boolean,
        visitedAt: String? = null,
        geoVerified: Boolean = false
    ) {
        val now = currentTimeMillis()
        database.transaction {
            val existing = queries.selectPointProgressByPointId(pointId).executeAsOneOrNull()
            queries.upsertPointProgress(
                point_id = pointId,
                visited = if (visited) 1L else 0L,
                visited_at = visitedAt ?: if (visited) existing?.visited_at ?: currentIsoUtcTimestamp() else null,
                geo_verified = if (geoVerified) 1L else (existing?.geo_verified ?: 0L),
                rating = existing?.rating,
                notes = existing?.notes,
                updated_at_ms = now
            )
        }
    }

    // ---- Collections / Quests ----

    fun upsertQuests(quests: List<QuestDto>) {
        val now = currentTimeMillis()
        database.transaction {
            val existingById = queries.selectAllCollections().executeAsList().associateBy { it.id }
            val pendingEnabled = queries.selectAllPendingActions().executeAsList()
                .filter { it.action_type == PendingActionTypes.QUEST_ENABLED }
                .mapNotNull {
                    runCatching {
                        json.decodeFromString<QuestEnabledActionPayload>(it.payload_json)
                    }.getOrNull()
                }
                .associate { it.questId to it.enabled }

            quests.forEach { dto ->
                val existing = existingById[dto.id]
                val effectiveEnabled = pendingEnabled[dto.id]?.let { if (it) 1L else 0L }
                    ?: dto.isEnabled.toLong()
                queries.upsertCollection(
                    id = dto.id,
                    title = dto.title,
                    description = dto.description,
                    image_url = dto.imageUrl,
                    icon_url = dto.iconUrl,
                    color = dto.color ?: "#FFD54F",
                    difficulty = dto.difficulty,
                    estimated_time_minutes = dto.estimatedTimeMinutes.toLong(),
                    order_index = dto.orderIndex.toLong(),
                    is_selected = dto.isSelected.toLong(),
                    is_enabled = effectiveEnabled,
                    total_points = dto.totalPoints.toLong(),
                    completed_points = dto.completedPoints.toLong(),
                    offline_downloaded = existing?.offline_downloaded ?: 0L,
                    offline_downloaded_at_ms = existing?.offline_downloaded_at_ms,
                    updated_at_ms = now
                )
            }
        }
        _offlineDownloadedQuestIds.value = readOfflineDownloadedQuestIds()
    }

    fun getCachedQuests(): Pair<List<Quest>, Set<String>> {
        val rows = queries.selectAllCollections().executeAsList()
        val quests = rows.map { row ->
            Quest(
                id = row.id,
                title = row.title,
                isEnabled = row.is_enabled != 0L,
                imageRes = questImageResFor(row.id),
                description = row.description.orEmpty(),
                difficulty = row.difficulty,
                estimatedTimeMinutes = row.estimated_time_minutes.toInt(),
                totalPoints = row.total_points.toInt(),
                completedPoints = row.completed_points.toInt(),
                imageUrl = MediaUrlResolver.resolve(row.image_url, null)
            )
        }
        val selected = rows.filter { it.is_selected != 0L }.map { it.id }.toSet()
        return quests to selected
    }

    fun updateLocalCollectionFlags(questId: String, isSelected: Boolean, isEnabled: Boolean) {
        queries.updateCollectionFlags(
            is_selected = if (isSelected) 1L else 0L,
            is_enabled = if (isEnabled) 1L else 0L,
            updated_at_ms = currentTimeMillis(),
            id = questId
        )
    }

    fun markCollectionOfflineDownloaded(questId: String, downloaded: Boolean = true) {
        val now = currentTimeMillis()
        queries.updateCollectionOfflineStatus(
            offline_downloaded = if (downloaded) 1L else 0L,
            offline_downloaded_at_ms = if (downloaded) now else null,
            updated_at_ms = now,
            id = questId
        )
        _offlineDownloadedQuestIds.value = readOfflineDownloadedQuestIds()
    }

    fun questImageResFor(questId: String): DrawableResource = when (questId) {
        "literature", "literary" -> Res.drawable.vor
        "architecture" -> Res.drawable.vor2
        "parks" -> Res.drawable.vor3
        "street_art" -> Res.drawable.vor4
        "music" -> Res.drawable.vor5
        "memory" -> Res.drawable.vor6
        else -> Res.drawable.vor
    }

    // ---- Tags ----

    fun upsertTags(tags: List<TagDto>) {
        val now = currentTimeMillis()
        database.transaction {
            queries.deleteAllTags()
            tags.forEach { tag ->
                queries.upsertTag(
                    id = tag.id,
                    name = tag.name,
                    slug = tag.slug,
                    category = tag.category,
                    poi_count = tag.poiCount.toLong(),
                    updated_at_ms = now
                )
            }
        }
    }

    fun getCachedTags(): List<TagDto> =
        queries.selectAllTags().executeAsList().map { row ->
            TagDto(
                id = row.id,
                name = row.name,
                slug = row.slug,
                category = row.category,
                poiCount = row.poi_count.toInt()
            )
        }

    // ---- POI Reviews ----

    fun upsertPointReviews(reviews: PointReviewsResponse) {
        val now = currentTimeMillis()
        queries.upsertPoiReviews(
            point_id = reviews.pointId,
            average_rating = reviews.averageRating,
            ratings_count = reviews.ratingsCount.toLong(),
            reviews_json = json.encodeToString(reviews.reviews),
            updated_at_ms = now
        )
    }

    fun getCachedPointReviews(pointId: String): PointReviewsResponse? {
        val row = queries.selectPoiReviewsByPointId(pointId).executeAsOneOrNull() ?: return null
        val reviews = runCatching {
            json.decodeFromString<List<PointReviewDto>>(row.reviews_json)
        }.getOrElse { emptyList() }
        return PointReviewsResponse(
            pointId = row.point_id,
            averageRating = row.average_rating,
            ratingsCount = row.ratings_count.toInt(),
            reviews = reviews
        )
    }

    fun recordLocalPointRating(
        pointId: String,
        rating: Int,
        notes: String?,
        authorName: String = "Вы"
    ): PointReviewsResponse {
        val now = currentTimeMillis()
        val nowIso = currentIsoUtcTimestamp()
        database.transaction {
            val existingProgress = queries.selectPointProgressByPointId(pointId).executeAsOneOrNull()
            queries.upsertPointProgress(
                point_id = pointId,
                visited = existingProgress?.visited ?: 0L,
                visited_at = existingProgress?.visited_at,
                geo_verified = existingProgress?.geo_verified ?: 0L,
                rating = rating.toLong(),
                notes = notes,
                updated_at_ms = now
            )
        }

        val currentReviews = getCachedPointReviews(pointId)
        val existingList = currentReviews?.reviews.orEmpty()
            .filterNot { it.userId == "local_me" }
        val localEntry = PointReviewDto(
            userId = "local_me",
            userName = authorName,
            userAvatarFullUrl = null,
            rating = rating,
            notes = notes,
            visitedAt = nowIso
        )
        val nextList = listOf(localEntry) + existingList
        val nextAvg = nextList.map { it.rating }.average()
        val nextResponse = PointReviewsResponse(
            pointId = pointId,
            averageRating = nextAvg,
            ratingsCount = nextList.size,
            reviews = nextList
        )
        upsertPointReviews(nextResponse)
        return nextResponse
    }

    // ---- User Profile ----

    fun upsertUserProfile(user: UserDto) {
        queries.upsertUserProfile(
            id = user.id,
            login = user.login,
            name = user.name,
            role = user.role,
            email = user.email,
            birth_date = user.birthDate,
            avatar_url = user.avatarUrl,
            avatar_full_url = user.avatarFullUrl,
            streak_days = user.streakDays.toLong(),
            longest_streak_days = user.longestStreakDays.toLong(),
            updated_at_ms = currentTimeMillis()
        )
    }

    fun getCachedUserProfile(): UserDto? {
        val row = queries.selectUserProfile().executeAsOneOrNull() ?: return null
        return UserDto(
            id = row.id,
            login = row.login,
            name = row.name,
            role = row.role,
            email = row.email,
            birthDate = row.birth_date,
            avatarUrl = row.avatar_url,
            avatarFullUrl = row.avatar_full_url,
            streakDays = row.streak_days.toInt(),
            longestStreakDays = row.longest_streak_days.toInt()
        )
    }

    // ---- User Interests & Meta ----

    fun upsertUserInterests(
        tagIds: Set<String>,
        weights: Map<String, Double> = emptyMap(),
        onboardingCompleted: Boolean
    ) {
        database.transaction {
            queries.clearUserInterests()
            tagIds.forEach { tagId ->
                queries.upsertUserInterest(
                    tag_id = tagId,
                    weight = weights[tagId] ?: 1.0,
                    onboarding_completed = if (onboardingCompleted) 1L else 0L
                )
            }
            queries.upsertMeta(
                meta_key = META_INTERESTS_DONE,
                meta_value = if (onboardingCompleted) "1" else "0"
            )
        }
    }

    fun getCachedUserInterests(): Pair<Set<String>, Boolean> {
        val rows = queries.selectAllUserInterests().executeAsList()
        val ids = rows.map { it.tag_id }.toSet()
        val doneMeta = queries.selectMeta(META_INTERESTS_DONE).executeAsOneOrNull() == "1"
        val doneRow = rows.any { it.onboarding_completed != 0L }
        return ids to (doneMeta || doneRow)
    }

    fun getMeta(key: String): String? = queries.selectMeta(key).executeAsOneOrNull()

    fun putMeta(key: String, value: String) {
        queries.upsertMeta(meta_key = key, meta_value = value)
    }

    // ---- Favorites ----

    fun replaceFavorites(pointIds: Set<String>) {
        val now = currentTimeMillis()
        database.transaction {
            val pendingFavs = queries.selectAllPendingActions().executeAsList()
                .filter {
                    it.action_type == PendingActionTypes.FAVORITE_ADD ||
                        it.action_type == PendingActionTypes.FAVORITE_REMOVE
                }
            val addOverrides = pendingFavs
                .filter { it.action_type == PendingActionTypes.FAVORITE_ADD }
                .map { it.target_id }
                .toSet()
            val removeOverrides = pendingFavs
                .filter { it.action_type == PendingActionTypes.FAVORITE_REMOVE }
                .map { it.target_id }
                .toSet()

            val effective = (pointIds + addOverrides) - removeOverrides
            queries.clearFavorites()
            effective.forEach { pid ->
                queries.upsertFavorite(point_id = pid, created_at_ms = now)
            }
        }
    }

    fun setFavorite(pointId: String, favorite: Boolean) {
        if (favorite) {
            queries.upsertFavorite(point_id = pointId, created_at_ms = currentTimeMillis())
        } else {
            queries.deleteFavorite(pointId)
        }
    }

    fun getCachedFavoriteIds(): Set<String> =
        queries.selectAllFavorites().executeAsList().map { it.point_id }.toSet()

    // ---- Saved Routes ----

    fun replaceSyncedSavedRoutes(routes: List<SavedRouteDto>) {
        val now = currentTimeMillis()
        database.transaction {
            queries.deleteSyncedSavedRoutes()
            routes.forEach { dto ->
                queries.upsertSavedRoute(
                    id = dto.id,
                    title = dto.title,
                    poi_ids_json = json.encodeToString(dto.poiIds),
                    total_distance_meters = dto.totalDistanceMeters,
                    algorithm = dto.algorithm,
                    created_at = dto.createdAt,
                    completed = 1L,
                    is_local_only = 0L,
                    updated_at_ms = now
                )
            }
        }
    }

    fun upsertSavedRoute(route: SavedRoute, isLocalOnly: Boolean = false) {
        queries.upsertSavedRoute(
            id = route.id,
            title = route.title,
            poi_ids_json = json.encodeToString(route.pointIds),
            total_distance_meters = route.distanceMeters.toDouble(),
            algorithm = route.algorithm,
            created_at = route.createdAt.ifBlank { currentIsoUtcTimestamp() },
            completed = if (route.completed) 1L else 0L,
            is_local_only = if (isLocalOnly) 1L else 0L,
            updated_at_ms = currentTimeMillis()
        )
    }

    fun replaceLocalRouteWithServerRoute(localId: String, serverRoute: SavedRouteDto) {
        database.transaction {
            queries.deleteSavedRouteById(localId)
            queries.upsertSavedRoute(
                id = serverRoute.id,
                title = serverRoute.title,
                poi_ids_json = json.encodeToString(serverRoute.poiIds),
                total_distance_meters = serverRoute.totalDistanceMeters,
                algorithm = serverRoute.algorithm,
                created_at = serverRoute.createdAt,
                completed = 1L,
                is_local_only = 0L,
                updated_at_ms = currentTimeMillis()
            )
        }
    }

    fun deleteSavedRoute(routeId: String) {
        queries.deleteSavedRouteById(routeId)
    }

    fun getCachedSavedRoutes(): List<SavedRoute> =
        queries.selectAllSavedRoutes().executeAsList().map { row ->
            val ids = runCatching {
                json.decodeFromString<List<String>>(row.poi_ids_json)
            }.getOrElse { emptyList() }
            SavedRoute(
                id = row.id,
                title = row.title,
                pointIds = ids,
                distanceMeters = row.total_distance_meters.roundToInt(),
                algorithm = row.algorithm,
                createdAt = row.created_at,
                completed = row.completed != 0L
            )
        }

    // ---- Feed Cache ----

    fun upsertFeedCache(cacheKey: String, feed: FeedResponse) {
        queries.upsertFeedCache(
            cache_key = cacheKey,
            strategy = feed.strategy,
            payload_json = json.encodeToString(feed),
            updated_at_ms = currentTimeMillis()
        )
    }

    fun getCachedFeed(cacheKey: String): FeedResponse? {
        val row = queries.selectFeedCache(cacheKey).executeAsOneOrNull() ?: return null
        return runCatching {
            json.decodeFromString<FeedResponse>(row.payload_json)
        }.getOrNull()
    }

    // ---- Goals / Stats / Achievements / Leaderboard ----

    fun upsertStats(stats: StatsDto) {
        val existing = queries.selectStatsCache(STATS_CACHE_KEY).executeAsOneOrNull()
        queries.upsertStatsCache(
            cache_key = STATS_CACHE_KEY,
            stats_json = json.encodeToString(stats),
            leaderboard_json = existing?.leaderboard_json,
            updated_at_ms = currentTimeMillis()
        )
    }

    fun getCachedStats(): StatsDto? {
        val row = queries.selectStatsCache(STATS_CACHE_KEY).executeAsOneOrNull() ?: return null
        if (row.stats_json.isBlank()) return null
        return runCatching { json.decodeFromString<StatsDto>(row.stats_json) }.getOrNull()
    }

    fun upsertLeaderboard(leaderboard: LeaderboardResponse) {
        val existing = queries.selectStatsCache(STATS_CACHE_KEY).executeAsOneOrNull()
        queries.upsertStatsCache(
            cache_key = STATS_CACHE_KEY,
            stats_json = existing?.stats_json ?: "",
            leaderboard_json = json.encodeToString(leaderboard),
            updated_at_ms = currentTimeMillis()
        )
    }

    fun getCachedLeaderboard(): LeaderboardResponse? {
        val raw = queries.selectStatsCache(STATS_CACHE_KEY).executeAsOneOrNull()?.leaderboard_json
            ?: return null
        return runCatching { json.decodeFromString<LeaderboardResponse>(raw) }.getOrNull()
    }

    fun upsertAchievements(items: List<AchievementDto>) {
        val now = currentTimeMillis()
        database.transaction {
            queries.clearAchievements()
            items.forEach { item ->
                queries.upsertAchievement(
                    id = item.id,
                    title = item.title,
                    description = item.description,
                    icon_url = item.iconUrl,
                    icon_full_url = item.iconFullUrl,
                    points_reward = item.pointsReward.toLong(),
                    unlocked = if (item.unlocked) 1L else 0L,
                    earned_at = item.earnedAt,
                    current = item.current.toLong(),
                    target = item.target.toLong(),
                    updated_at_ms = now
                )
            }
        }
    }

    fun getCachedAchievements(): List<AchievementDto> =
        queries.selectAllAchievements().executeAsList().map { row ->
            AchievementDto(
                id = row.id,
                title = row.title,
                description = row.description,
                iconUrl = row.icon_url,
                iconFullUrl = row.icon_full_url,
                pointsReward = row.points_reward.toInt(),
                unlocked = row.unlocked != 0L,
                earnedAt = row.earned_at,
                current = row.current.toInt(),
                target = row.target.toInt()
            )
        }

    // ---- Pending Actions Queue ----

    fun enqueueAction(
        actionType: String,
        targetId: String,
        payloadJson: String,
        clientRecordedAt: String = currentIsoUtcTimestamp(),
        replaceExistingForTypeAndTarget: Boolean = false
    ): PendingActionRecord {
        val record = PendingActionRecord(
            id = nextActionId(actionType.lowercase()),
            actionType = actionType,
            targetId = targetId,
            payloadJson = payloadJson,
            clientRecordedAt = clientRecordedAt,
            createdAtMs = currentTimeMillis(),
            retryCount = 0L,
            status = PendingActionStatus.PENDING,
            lastError = null
        )
        database.transaction {
            if (replaceExistingForTypeAndTarget) {
                queries.deletePendingActionsByTypeAndTarget(actionType, targetId)
            }
            queries.insertPendingAction(
                id = record.id,
                action_type = record.actionType,
                target_id = record.targetId,
                payload_json = record.payloadJson,
                client_recorded_at = record.clientRecordedAt,
                created_at_ms = record.createdAtMs,
                retry_count = record.retryCount,
                status = record.status,
                last_error = record.lastError
            )
        }
        refreshPendingCount()
        return record
    }

    fun replacePendingActionsByTypesAndTarget(
        actionTypesToRemove: List<String>,
        targetId: String,
        newActionType: String,
        payloadJson: String,
        clientRecordedAt: String = currentIsoUtcTimestamp()
    ): PendingActionRecord {
        val record = PendingActionRecord(
            id = nextActionId(newActionType.lowercase()),
            actionType = newActionType,
            targetId = targetId,
            payloadJson = payloadJson,
            clientRecordedAt = clientRecordedAt,
            createdAtMs = currentTimeMillis()
        )
        database.transaction {
            actionTypesToRemove.forEach { oldType ->
                queries.deletePendingActionsByTypeAndTarget(oldType, targetId)
            }
            queries.insertPendingAction(
                id = record.id,
                action_type = record.actionType,
                target_id = record.targetId,
                payload_json = record.payloadJson,
                client_recorded_at = record.clientRecordedAt,
                created_at_ms = record.createdAtMs,
                retry_count = record.retryCount,
                status = record.status,
                last_error = record.lastError
            )
        }
        refreshPendingCount()
        return record
    }

    fun getPendingActions(): List<PendingActionRecord> =
        queries.selectAllPendingActions().executeAsList().map { row ->
            PendingActionRecord(
                id = row.id,
                actionType = row.action_type,
                targetId = row.target_id,
                payloadJson = row.payload_json,
                clientRecordedAt = row.client_recorded_at,
                createdAtMs = row.created_at_ms,
                retryCount = row.retry_count,
                status = row.status,
                lastError = row.last_error
            )
        }

    fun getPendingActionsCount(): Int =
        queries.countPendingActions().executeAsOne().toInt()

    fun hasPendingAction(actionType: String, targetId: String): Boolean =
        queries.selectPendingActionsByTypeAndTarget(actionType, targetId).executeAsList().isNotEmpty()

    fun updatePendingActionStatus(
        id: String,
        status: String,
        lastError: String?,
        retryCount: Long
    ) {
        queries.updatePendingActionStatus(
            status = status,
            last_error = lastError,
            retry_count = retryCount,
            id = id
        )
    }

    fun deletePendingAction(id: String) {
        queries.deletePendingActionById(id)
        refreshPendingCount()
    }

    fun deletePendingActionsByTypeAndTarget(actionType: String, targetId: String) {
        queries.deletePendingActionsByTypeAndTarget(actionType, targetId)
        refreshPendingCount()
    }

    // ---- Session cleanup on explicit logout ----

    fun clearUserData() {
        database.transaction {
            queries.clearUserProfile()
            queries.clearUserInterests()
            queries.clearAllMeta()
            queries.clearFavorites()
            queries.clearUserPointProgress()
            queries.clearAchievements()
            queries.clearStatsCache()
            queries.clearSavedRoutes()
            queries.clearFeedCache()
            queries.clearPendingActions()
            val now = currentTimeMillis()
            queries.selectAllCollections().executeAsList().forEach { col ->
                queries.updateCollectionFlags(
                    is_selected = 0L,
                    is_enabled = 0L,
                    updated_at_ms = now,
                    id = col.id
                )
            }
        }
        refreshPendingCount()
    }

    companion object {
        private const val STATS_CACHE_KEY = "current"
        private const val META_INTERESTS_DONE = "interests_onboarding_done"
    }
}
