package com.example.myvoronesh.data.local

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.KeyValueStorage
import com.example.myvoronesh.core.platform.currentTimeMillis
import com.example.myvoronesh.core.utils.currentIsoUtcTimestamp
import com.example.myvoronesh.core.utils.haversineDistanceMeters
import com.example.myvoronesh.core.utils.optimizeRouteNearestNeighbor2Opt
import com.example.myvoronesh.core.utils.totalRouteDistanceMeters
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.CreateSavedRouteRequest
import com.example.myvoronesh.data.remote.FeedResponse
import com.example.myvoronesh.data.remote.OptimizeRouteRequest
import com.example.myvoronesh.data.remote.OptimizeRouteResponse
import com.example.myvoronesh.data.remote.SavedRouteDto
import com.example.myvoronesh.data.remote.TagDto
import com.example.myvoronesh.data.remote.TspAlgorithmComparisonDto
import com.example.myvoronesh.data.remote.UpdateInterestsRequest
import com.example.myvoronesh.data.remote.isNetworkOrTransientError
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.models.Quest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

data class InterestTheme(
    val id: String,
    val title: String,
    val subtitle: String,
    val poiCount: Int = 0
)

object QuestThemeCatalog {
    val themes: List<InterestTheme> = listOf(
        InterestTheme("architecture", "Архитектура", "Храмы, усадьбы и модерн"),
        InterestTheme("parks", "Парки и скверы", "Набережная, скверы и зелень"),
        InterestTheme("street_art", "Уличное искусство", "Муралы и арт-объекты"),
        InterestTheme("music", "Музыкальный квест", "Театры, филармония и залы"),
        InterestTheme("literature", "Литература", "Бунин, Маршак, Никитин"),
        InterestTheme("memory", "Память", "Мемориалы и военная история")
    )

    fun subtitleForSlug(slug: String): String =
        themes.firstOrNull { it.id == slug }?.subtitle ?: "Места и прогулки по Воронежу"
}

@Serializable
data class SavedRoute(
    val id: String,
    val title: String,
    val pointIds: List<String>,
    val distanceMeters: Int,
    val algorithm: String = "2-opt",
    val createdAt: String = "",
    val completed: Boolean = false
)

interface KeyValueStore {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, defaultValue: String?): String?
    fun putString(key: String, value: String?)
}

class PlatformKeyValueStore(
    private val storage: KeyValueStorage
) : KeyValueStore {
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        storage.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) =
        storage.putBoolean(key, value)

    override fun getString(key: String, defaultValue: String?): String? =
        storage.getString(key, defaultValue)

    override fun putString(key: String, value: String?) =
        storage.putString(key, value)
}

interface InterestsRepository {
    val selectedInterests: StateFlow<Set<String>>
    val hasCompletedOnboarding: StateFlow<Boolean>
    val availableTags: StateFlow<List<TagDto>>
    fun toggleInterest(themeId: String)
    fun saveInterests(themeIds: Set<String>)
    fun markOnboardingCompleted()
    suspend fun syncTagsFromServer(): List<TagDto>
    suspend fun syncUserInterestsFromServer()
    suspend fun saveInterestsToServer(themeIds: Set<String>): Boolean
}

class LocalInterestsRepository(
    private val storage: KeyValueStore,
    private val apiService: ApiService? = null,
    private val cacheStore: OfflineCacheStore? = null,
    private val syncManager: OfflineSyncManager? = null
) : InterestsRepository {
    constructor(
        storage: KeyValueStorage,
        apiService: ApiService? = null,
        cacheStore: OfflineCacheStore? = null,
        syncManager: OfflineSyncManager? = null
    ) : this(PlatformKeyValueStore(storage), apiService, cacheStore, syncManager)

    private val _selectedInterests = MutableStateFlow(
        cacheStore?.getCachedUserInterests()?.first?.takeIf { it.isNotEmpty() } ?: readSet(KEY_INTERESTS)
    )
    override val selectedInterests: StateFlow<Set<String>> = _selectedInterests.asStateFlow()

    private val _hasCompletedOnboarding = MutableStateFlow(
        (cacheStore?.getCachedUserInterests()?.second == true) ||
            storage.getBoolean(KEY_INTERESTS_DONE, false)
    )
    override val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

    private val _availableTags = MutableStateFlow(cacheStore?.getCachedTags().orEmpty())
    override val availableTags: StateFlow<List<TagDto>> = _availableTags.asStateFlow()

    override fun toggleInterest(themeId: String) {
        val next = _selectedInterests.value.let { current ->
            if (themeId in current) current - themeId else current + themeId
        }
        saveInterests(next)
    }

    override fun saveInterests(themeIds: Set<String>) {
        _selectedInterests.value = themeIds
        storage.putString(KEY_INTERESTS, themeIds.joinToString(","))
        cacheStore?.upsertUserInterests(
            tagIds = themeIds,
            onboardingCompleted = _hasCompletedOnboarding.value
        )
    }

    override fun markOnboardingCompleted() {
        _hasCompletedOnboarding.value = true
        storage.putBoolean(KEY_INTERESTS_DONE, true)
        cacheStore?.upsertUserInterests(
            tagIds = _selectedInterests.value,
            onboardingCompleted = true
        )
    }

    override suspend fun syncTagsFromServer(): List<TagDto> {
        if (_availableTags.value.isEmpty() && cacheStore != null) {
            val cached = cacheStore.getCachedTags()
            if (cached.isNotEmpty()) _availableTags.value = cached
        }
        val api = apiService ?: return _availableTags.value
        val tags = runCatching { api.getTags() }
            .getOrNull()
            ?.takeIf { it.success && it.data != null }
            ?.data
            ?: return _availableTags.value
        _availableTags.value = tags
        cacheStore?.upsertTags(tags)
        return tags
    }

    override suspend fun syncUserInterestsFromServer() {
        val api = apiService ?: return
        if (cacheStore?.hasPendingAction(PendingActionTypes.UPDATE_INTERESTS, "interests") == true) {
            return
        }
        val res = runCatching { api.getUserInterests() }.getOrNull()
        val data = res?.takeIf { it.success }?.data ?: return
        if (data.tagIds.isNotEmpty() || _selectedInterests.value.isEmpty()) {
            _selectedInterests.value = data.tagIds.toSet()
            storage.putString(KEY_INTERESTS, data.tagIds.joinToString(","))
        }
        if (data.hasCompletedOnboarding) {
            _hasCompletedOnboarding.value = true
            storage.putBoolean(KEY_INTERESTS_DONE, true)
        }
        cacheStore?.upsertUserInterests(
            tagIds = _selectedInterests.value,
            weights = data.weights,
            onboardingCompleted = _hasCompletedOnboarding.value
        )
    }

    override suspend fun saveInterestsToServer(themeIds: Set<String>): Boolean {
        saveInterests(themeIds)
        markOnboardingCompleted()
        val api = apiService ?: return false
        if (syncManager != null && !syncManager.isOnline.value) {
            syncManager.enqueueUpdateInterests(themeIds.toList())
            return true
        }
        return try {
            val response = api.updateUserInterests(UpdateInterestsRequest(themeIds.toList()))
            if (response.success && response.data != null) {
                saveInterests(response.data.tagIds.toSet())
                cacheStore?.upsertUserInterests(
                    tagIds = response.data.tagIds.toSet(),
                    weights = response.data.weights,
                    onboardingCompleted = true
                )
                true
            } else {
                false
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                syncManager.enqueueUpdateInterests(themeIds.toList())
                true
            } else {
                false
            }
        }
    }

    private fun readSet(key: String): Set<String> =
        storage.getString(key, null)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()

    companion object {
        private const val KEY_INTERESTS = "user_interests_v1"
        private const val KEY_INTERESTS_DONE = "interests_onboarding_done_v1"
    }
}

interface FavoritesRepository {
    val favoritePointIds: StateFlow<Set<String>>
    fun toggleFavorite(pointId: String)
    fun isFavorite(pointId: String): Boolean
    suspend fun syncFavoritesFromServer()
    suspend fun toggleFavoriteRemote(pointId: String): Boolean
}

class LocalFavoritesRepository(
    private val storage: KeyValueStore,
    private val apiService: ApiService? = null,
    private val cacheStore: OfflineCacheStore? = null,
    private val syncManager: OfflineSyncManager? = null
) : FavoritesRepository {
    constructor(
        storage: KeyValueStorage,
        apiService: ApiService? = null,
        cacheStore: OfflineCacheStore? = null,
        syncManager: OfflineSyncManager? = null
    ) : this(PlatformKeyValueStore(storage), apiService, cacheStore, syncManager)

    private val _favoritePointIds = MutableStateFlow(
        cacheStore?.getCachedFavoriteIds()?.takeIf { it.isNotEmpty() } ?: readSet()
    )
    override val favoritePointIds: StateFlow<Set<String>> = _favoritePointIds.asStateFlow()

    override fun toggleFavorite(pointId: String) {
        val next = _favoritePointIds.value.let { current ->
            if (pointId in current) current - pointId else current + pointId
        }
        persistSet(next)
        cacheStore?.setFavorite(pointId, pointId in next)
    }

    override fun isFavorite(pointId: String): Boolean = pointId in _favoritePointIds.value

    override suspend fun syncFavoritesFromServer() {
        val api = apiService ?: return
        val res = runCatching { api.getFavorites() }.getOrNull()
        val data = res?.takeIf { it.success }?.data ?: return
        if (cacheStore != null) {
            cacheStore.replaceFavorites(data.pointIds.toSet())
            val effective = cacheStore.getCachedFavoriteIds()
            _favoritePointIds.value = effective
            storage.putString(KEY_FAVORITES, effective.joinToString(","))
        } else {
            persistSet(data.pointIds.toSet())
        }
    }

    override suspend fun toggleFavoriteRemote(pointId: String): Boolean {
        val wasFavorite = isFavorite(pointId)
        val nowFavorite = !wasFavorite
        toggleFavorite(pointId)
        val api = apiService ?: return nowFavorite

        if (syncManager != null && !syncManager.isOnline.value) {
            syncManager.enqueueFavorite(pointId, nowFavorite)
            return nowFavorite
        }

        try {
            if (wasFavorite) {
                api.removeFavorite(pointId)
            } else {
                api.addFavorite(pointId)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                syncManager.enqueueFavorite(pointId, nowFavorite)
            } else {
                // Revert optimistic change on explicit server rejection
                toggleFavorite(pointId)
                return wasFavorite
            }
        }
        return nowFavorite
    }

    private fun persistSet(next: Set<String>) {
        _favoritePointIds.value = next
        storage.putString(KEY_FAVORITES, next.joinToString(","))
    }

    private fun readSet(): Set<String> =
        storage.getString(KEY_FAVORITES, null)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()

    companion object {
        private const val KEY_FAVORITES = "favorite_poi_ids_v1"
    }
}

interface RouteRepository {
    val basketPointIds: StateFlow<List<String>>
    val savedRoutes: StateFlow<List<SavedRoute>>
    val activityStreakDays: StateFlow<Int>
    fun addToRoute(pointId: String)
    fun removeFromRoute(pointId: String)
    fun setRouteOrder(pointIds: List<String>)
    fun movePoint(fromIndex: Int, toIndex: Int)
    fun clearBasket()
    fun optimizeBasket(allPoints: List<QuestPoint>, start: GeoPoint?): List<QuestPoint>
    fun saveCompletedRoute(title: String, points: List<QuestPoint>)
    suspend fun syncSavedRoutesFromServer()
    suspend fun optimizeBasketRemote(
        allPoints: List<QuestPoint>,
        algorithm: String,
        start: GeoPoint?
    ): OptimizeRouteResponse?
    suspend fun saveRouteToServer(
        title: String,
        points: List<QuestPoint>,
        algorithm: String = "2-opt",
        totalDistanceMeters: Double? = null
    ): SavedRoute?
    suspend fun deleteSavedRouteRemote(routeId: String): Boolean
}

class LocalRouteRepository(
    private val storage: KeyValueStore,
    private val apiService: ApiService? = null,
    private val cacheStore: OfflineCacheStore? = null,
    private val syncManager: OfflineSyncManager? = null
) : RouteRepository {
    constructor(
        storage: KeyValueStorage,
        apiService: ApiService? = null,
        cacheStore: OfflineCacheStore? = null,
        syncManager: OfflineSyncManager? = null
    ) : this(PlatformKeyValueStore(storage), apiService, cacheStore, syncManager)

    private val json = Json { ignoreUnknownKeys = true }

    private val _basketPointIds = MutableStateFlow(readBasket())
    override val basketPointIds: StateFlow<List<String>> = _basketPointIds.asStateFlow()

    private val _savedRoutes = MutableStateFlow(
        cacheStore?.getCachedSavedRoutes()?.takeIf { it.isNotEmpty() } ?: readSavedRoutes()
    )
    override val savedRoutes: StateFlow<List<SavedRoute>> = _savedRoutes.asStateFlow()

    private val _activityStreakDays = MutableStateFlow(
        storage.getString(KEY_STREAK, "1")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
    )
    override val activityStreakDays: StateFlow<Int> = _activityStreakDays.asStateFlow()

    override fun addToRoute(pointId: String) {
        if (pointId in _basketPointIds.value) return
        updateBasket(_basketPointIds.value + pointId)
    }

    override fun removeFromRoute(pointId: String) {
        updateBasket(_basketPointIds.value.filterNot { it == pointId })
    }

    override fun setRouteOrder(pointIds: List<String>) {
        updateBasket(pointIds.distinct())
    }

    override fun movePoint(fromIndex: Int, toIndex: Int) {
        val current = _basketPointIds.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        updateBasket(current)
    }

    override fun clearBasket() {
        updateBasket(emptyList())
    }

    override fun optimizeBasket(allPoints: List<QuestPoint>, start: GeoPoint?): List<QuestPoint> {
        val byId = allPoints.associateBy { it.id }
        val selected = _basketPointIds.value.mapNotNull { byId[it] }
        val optimized = optimizeRouteNearestNeighbor2Opt(selected, start)
        updateBasket(optimized.map { it.id })
        return optimized
    }

    override fun saveCompletedRoute(title: String, points: List<QuestPoint>) {
        if (points.isEmpty()) return
        val dist = totalRouteDistanceMeters(points).roundToInt()
        val entry = SavedRoute(
            id = "route_${currentTimeMillis()}_${points.first().id}",
            title = title,
            pointIds = points.map { it.id },
            distanceMeters = dist,
            createdAt = currentIsoUtcTimestamp(),
            completed = true
        )
        cacheStore?.upsertSavedRoute(entry, isLocalOnly = true)
        persistSavedRoutes(listOf(entry) + _savedRoutes.value)
        val nextStreak = _activityStreakDays.value + 1
        _activityStreakDays.value = nextStreak
        storage.putString(KEY_STREAK, nextStreak.toString())
    }

    override suspend fun syncSavedRoutesFromServer() {
        val api = apiService ?: return
        val res = runCatching { api.getSavedRoutes() }.getOrNull()
        val list = res?.takeIf { it.success }?.data ?: return
        if (cacheStore != null) {
            cacheStore.replaceSyncedSavedRoutes(list)
            persistSavedRoutes(cacheStore.getCachedSavedRoutes())
        } else {
            persistSavedRoutes(list.map { it.toSavedRoute() })
        }
    }

    override suspend fun optimizeBasketRemote(
        allPoints: List<QuestPoint>,
        algorithm: String,
        start: GeoPoint?
    ): OptimizeRouteResponse? {
        val selectedIds = _basketPointIds.value
        if (selectedIds.size < 2) return null

        val api = apiService
        if (api != null && (syncManager == null || syncManager.isOnline.value)) {
            val remote = runCatching {
                api.optimizeRoute(
                    OptimizeRouteRequest(
                        poiIds = selectedIds,
                        algorithm = algorithm,
                        startLatitude = start?.latitude,
                        startLongitude = start?.longitude
                    )
                )
            }.getOrNull()?.takeIf { it.success }?.data

            if (remote != null) {
                updateBasket(remote.orderedPoiIds)
                return remote
            }
        }

        // Local fallback when offline
        val byId = allPoints.associateBy { it.id }
        val selectedPoints = selectedIds.mapNotNull { byId[it] }
        val origDist = totalRouteDistanceMeters(selectedPoints, start)
        val optimized = optimizeBasket(allPoints, start)
        val optDist = totalRouteDistanceMeters(optimized, start)
        val improvement = if (origDist > 0.0) ((origDist - optDist) / origDist) * 100.0 else 0.0
        val optIds = optimized.map { it.id }
        return OptimizeRouteResponse(
            algorithmUsed = "2-opt (offline)",
            orderedPoiIds = optIds,
            points = emptyList(),
            totalDistanceMeters = optDist,
            originalDistanceMeters = origDist,
            improvementPercent = improvement,
            computationTimeMs = 0.5,
            comparisons = listOf(
                TspAlgorithmComparisonDto(
                    algorithm = "2-opt",
                    totalDistanceMeters = optDist,
                    improvementVsOriginalPercent = improvement,
                    computationTimeMs = 0.5,
                    orderedPoiIds = optIds
                )
            )
        )
    }

    override suspend fun saveRouteToServer(
        title: String,
        points: List<QuestPoint>,
        algorithm: String,
        totalDistanceMeters: Double?
    ): SavedRoute? {
        if (points.isEmpty()) return null
        val dist = totalDistanceMeters ?: totalRouteDistanceMeters(points)
        val poiIds = points.map { it.id }
        val api = apiService

        if (api != null && (syncManager == null || syncManager.isOnline.value)) {
            try {
                val created = api.createSavedRoute(
                    CreateSavedRouteRequest(
                        title = title,
                        poiIds = poiIds,
                        totalDistanceMeters = dist,
                        algorithm = algorithm
                    )
                ).takeIf { it.success }?.data

                if (created != null) {
                    val model = created.toSavedRoute()
                    cacheStore?.upsertSavedRoute(model, isLocalOnly = false)
                    val filtered = _savedRoutes.value.filterNot { it.id == model.id }
                    persistSavedRoutes(listOf(model) + filtered)
                    return model
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                if (!isNetworkOrTransientError(e)) {
                    return null
                }
            }
        }

        saveCompletedRoute(title, points)
        val localEntry = _savedRoutes.value.firstOrNull()
        if (localEntry != null && syncManager != null && api != null) {
            syncManager.enqueueSaveRoute(
                localRouteId = localEntry.id,
                title = title,
                poiIds = poiIds,
                totalDistanceMeters = dist,
                algorithm = algorithm
            )
        }
        return localEntry
    }

    override suspend fun deleteSavedRouteRemote(routeId: String): Boolean {
        val before = _savedRoutes.value
        persistSavedRoutes(before.filterNot { it.id == routeId })
        cacheStore?.deleteSavedRoute(routeId)

        val api = apiService ?: return true
        if (routeId.startsWith("route_")) {
            syncManager?.enqueueDeleteRoute(routeId)
            return true
        }
        if (syncManager != null && !syncManager.isOnline.value) {
            syncManager.enqueueDeleteRoute(routeId)
            return true
        }
        return try {
            val ok = api.deleteSavedRoute(routeId).success
            if (!ok) {
                persistSavedRoutes(before)
                false
            } else {
                true
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                syncManager.enqueueDeleteRoute(routeId)
                true
            } else {
                persistSavedRoutes(before)
                false
            }
        }
    }

    private fun SavedRouteDto.toSavedRoute() = SavedRoute(
        id = id,
        title = title,
        pointIds = poiIds,
        distanceMeters = totalDistanceMeters.roundToInt(),
        algorithm = algorithm,
        createdAt = createdAt,
        completed = true
    )

    private fun persistSavedRoutes(list: List<SavedRoute>) {
        _savedRoutes.value = list
        storage.putString(KEY_SAVED_ROUTES, json.encodeToString(list))
    }

    private fun updateBasket(ids: List<String>) {
        _basketPointIds.value = ids
        storage.putString(KEY_BASKET, ids.joinToString(","))
    }

    private fun readBasket(): List<String> =
        storage.getString(KEY_BASKET, null)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    private fun readSavedRoutes(): List<SavedRoute> {
        val raw = storage.getString(KEY_SAVED_ROUTES, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedRoute>>(raw) }.getOrElse { emptyList() }
    }

    companion object {
        private const val KEY_BASKET = "route_basket_ids_v1"
        private const val KEY_SAVED_ROUTES = "saved_routes_v1"
        private const val KEY_STREAK = "activity_streak_days_v1"
    }
}

data class ScoredPoi(
    val point: QuestPoint,
    val score: Double,
    val distanceMeters: Double?,
    val reason: String? = null,
    val tags: List<String> = emptyList(),
    val averageRating: Double? = null,
    val ratingsCount: Int = 0
)

class DiscoveryRepository(
    private val apiService: ApiService? = null,
    private val cacheStore: OfflineCacheStore? = null,
    private val syncManager: OfflineSyncManager? = null
) {

    suspend fun fetchFeedFromServer(
        location: GeoPoint?,
        tagFilter: String? = null,
        limit: Int = 40
    ): FeedResponse? {
        val cacheKey = tagFilter?.takeIf { it.isNotBlank() } ?: DEFAULT_FEED_CACHE_KEY
        val api = apiService ?: return cacheStore?.getCachedFeed(cacheKey)

        return try {
            val res = api.getFeed(
                latitude = location?.latitude,
                longitude = location?.longitude,
                tag = tagFilter,
                excludeVisited = false,
                limit = limit
            )
            if (res.success && res.data != null) {
                cacheStore?.upsertFeedCache(cacheKey, res.data)
                res.data
            } else {
                cacheStore?.getCachedFeed(cacheKey)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            cacheStore?.getCachedFeed(cacheKey)
        }
    }

    suspend fun recordPoiView(pointId: String) {
        val api = apiService ?: return
        if (syncManager != null && !syncManager.isOnline.value) {
            syncManager.enqueuePoiView(pointId)
            return
        }
        try {
            api.recordPoiView(pointId)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                syncManager.enqueuePoiView(pointId)
            }
        }
    }

    fun rankRecommendations(
        points: List<QuestPoint>,
        interests: Set<String>,
        userLocation: GeoPoint?
    ): List<ScoredPoi> {
        return points.map { point ->
            val interestScore = if (point.questId in interests) 40.0 else 0.0
            val unvisitedScore = if (!point.visited) 25.0 else 0.0
            val distance = userLocation?.let {
                haversineDistanceMeters(it.latitude, it.longitude, point.latitude, point.longitude)
            }
            val proximityScore = when {
                distance == null -> 0.0
                distance < 1000.0 -> 30.0
                distance < 3000.0 -> 18.0
                distance < 6000.0 -> 8.0
                else -> 0.0
            }
            val rewardScore = point.pointsReward.coerceAtMost(30).toDouble()
            ScoredPoi(
                point = point,
                score = interestScore + unvisitedScore + proximityScore + rewardScore,
                distanceMeters = distance
            )
        }.sortedByDescending { it.score }
    }

    fun curatedCollections(quests: List<Quest>): List<Quest> =
        quests.sortedByDescending { it.totalPoints }

    companion object {
        private const val DEFAULT_FEED_CACHE_KEY = "__default__"
    }
}
