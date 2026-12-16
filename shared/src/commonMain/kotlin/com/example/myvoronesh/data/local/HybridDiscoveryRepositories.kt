package com.example.myvoronesh.data.local

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.KeyValueStorage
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
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.models.Quest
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
    private val apiService: ApiService? = null
) : InterestsRepository {
    constructor(storage: KeyValueStorage, apiService: ApiService? = null) :
        this(PlatformKeyValueStore(storage), apiService)

    private val _selectedInterests = MutableStateFlow(readSet(KEY_INTERESTS))
    override val selectedInterests: StateFlow<Set<String>> = _selectedInterests.asStateFlow()

    private val _hasCompletedOnboarding = MutableStateFlow(
        storage.getBoolean(KEY_INTERESTS_DONE, false)
    )
    override val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

    private val _availableTags = MutableStateFlow<List<TagDto>>(emptyList())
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
    }

    override fun markOnboardingCompleted() {
        _hasCompletedOnboarding.value = true
        storage.putBoolean(KEY_INTERESTS_DONE, true)
    }

    override suspend fun syncTagsFromServer(): List<TagDto> {
        val api = apiService ?: return _availableTags.value
        val tags = runCatching { api.getTags() }
            .getOrNull()
            ?.takeIf { it.success && it.data != null }
            ?.data
            ?: return _availableTags.value
        _availableTags.value = tags
        return tags
    }

    override suspend fun syncUserInterestsFromServer() {
        val api = apiService ?: return
        val res = runCatching { api.getUserInterests() }.getOrNull()
        val data = res?.takeIf { it.success }?.data ?: return
        if (data.tagIds.isNotEmpty() || _selectedInterests.value.isEmpty()) {
            saveInterests(data.tagIds.toSet())
        }
        if (data.hasCompletedOnboarding) {
            markOnboardingCompleted()
        }
    }

    override suspend fun saveInterestsToServer(themeIds: Set<String>): Boolean {
        saveInterests(themeIds)
        markOnboardingCompleted()
        val api = apiService ?: return false
        return runCatching {
            val response = api.updateUserInterests(UpdateInterestsRequest(themeIds.toList()))
            if (response.success && response.data != null) {
                saveInterests(response.data.tagIds.toSet())
                true
            } else {
                false
            }
        }.getOrDefault(false)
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
    private val apiService: ApiService? = null
) : FavoritesRepository {
    constructor(storage: KeyValueStorage, apiService: ApiService? = null) :
        this(PlatformKeyValueStore(storage), apiService)

    private val _favoritePointIds = MutableStateFlow(readSet())
    override val favoritePointIds: StateFlow<Set<String>> = _favoritePointIds.asStateFlow()

    override fun toggleFavorite(pointId: String) {
        val next = _favoritePointIds.value.let { current ->
            if (pointId in current) current - pointId else current + pointId
        }
        persistSet(next)
    }

    override fun isFavorite(pointId: String): Boolean = pointId in _favoritePointIds.value

    override suspend fun syncFavoritesFromServer() {
        val api = apiService ?: return
        val res = runCatching { api.getFavorites() }.getOrNull()
        val data = res?.takeIf { it.success }?.data ?: return
        persistSet(data.pointIds.toSet())
    }

    override suspend fun toggleFavoriteRemote(pointId: String): Boolean {
        val wasFavorite = isFavorite(pointId)
        toggleFavorite(pointId)
        val api = apiService ?: return !wasFavorite
        runCatching {
            if (wasFavorite) {
                api.removeFavorite(pointId)
            } else {
                api.addFavorite(pointId)
            }
        }.onFailure {
            // Revert if backend rejected? Keep optimistic local state if offline,
            // only revert on explicit HTTP error != network error if needed.
        }
        return !wasFavorite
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
    private val apiService: ApiService? = null
) : RouteRepository {
    constructor(storage: KeyValueStorage, apiService: ApiService? = null) :
        this(PlatformKeyValueStore(storage), apiService)

    private val json = Json { ignoreUnknownKeys = true }

    private val _basketPointIds = MutableStateFlow(readBasket())
    override val basketPointIds: StateFlow<List<String>> = _basketPointIds.asStateFlow()

    private val _savedRoutes = MutableStateFlow(readSavedRoutes())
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
            id = "route_${_savedRoutes.value.size + 1}_${points.first().id}",
            title = title,
            pointIds = points.map { it.id },
            distanceMeters = dist,
            completed = true
        )
        persistSavedRoutes(listOf(entry) + _savedRoutes.value)
        val nextStreak = _activityStreakDays.value + 1
        _activityStreakDays.value = nextStreak
        storage.putString(KEY_STREAK, nextStreak.toString())
    }

    override suspend fun syncSavedRoutesFromServer() {
        val api = apiService ?: return
        val res = runCatching { api.getSavedRoutes() }.getOrNull()
        val list = res?.takeIf { it.success }?.data ?: return
        persistSavedRoutes(list.map { it.toSavedRoute() })
    }

    override suspend fun optimizeBasketRemote(
        allPoints: List<QuestPoint>,
        algorithm: String,
        start: GeoPoint?
    ): OptimizeRouteResponse? {
        val selectedIds = _basketPointIds.value
        if (selectedIds.size < 2) return null

        val api = apiService
        if (api != null) {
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
        val api = apiService
        if (api != null) {
            val created = runCatching {
                api.createSavedRoute(
                    CreateSavedRouteRequest(
                        title = title,
                        poiIds = points.map { it.id },
                        totalDistanceMeters = dist,
                        algorithm = algorithm
                    )
                )
            }.getOrNull()?.takeIf { it.success }?.data

            if (created != null) {
                val model = created.toSavedRoute()
                val filtered = _savedRoutes.value.filterNot { it.id == model.id }
                persistSavedRoutes(listOf(model) + filtered)
                return model
            }
        }
        saveCompletedRoute(title, points)
        return _savedRoutes.value.firstOrNull()
    }

    override suspend fun deleteSavedRouteRemote(routeId: String): Boolean {
        val before = _savedRoutes.value
        persistSavedRoutes(before.filterNot { it.id == routeId })
        val api = apiService ?: return true
        val ok = runCatching { api.deleteSavedRoute(routeId).success }.getOrDefault(false)
        if (!ok && !routeId.startsWith("route_")) {
            persistSavedRoutes(before)
            return false
        }
        return true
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
    private val apiService: ApiService? = null
) {

    suspend fun fetchFeedFromServer(
        location: GeoPoint?,
        tagFilter: String? = null,
        limit: Int = 40
    ): FeedResponse? {
        val api = apiService ?: return null
        return runCatching {
            api.getFeed(
                latitude = location?.latitude,
                longitude = location?.longitude,
                tag = tagFilter,
                excludeVisited = false,
                limit = limit
            )
        }.getOrNull()?.takeIf { it.success }?.data
    }

    suspend fun recordPoiView(pointId: String) {
        val api = apiService ?: return
        runCatching { api.recordPoiView(pointId) }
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
}
