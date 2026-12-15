package com.example.myvoronesh.data.local

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.KeyValueStorage
import com.example.myvoronesh.core.utils.haversineDistanceMeters
import com.example.myvoronesh.core.utils.optimizeRouteNearestNeighbor2Opt
import com.example.myvoronesh.core.utils.totalRouteDistanceMeters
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
    val subtitle: String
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
}

@Serializable
data class SavedRoute(
    val id: String,
    val title: String,
    val pointIds: List<String>,
    val distanceMeters: Int,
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
    fun toggleInterest(themeId: String)
    fun saveInterests(themeIds: Set<String>)
    fun markOnboardingCompleted()
}

class LocalInterestsRepository(
    private val storage: KeyValueStore
) : InterestsRepository {
    constructor(storage: KeyValueStorage) : this(PlatformKeyValueStore(storage))

    private val _selectedInterests = MutableStateFlow(readSet(KEY_INTERESTS))
    override val selectedInterests: StateFlow<Set<String>> = _selectedInterests.asStateFlow()

    private val _hasCompletedOnboarding = MutableStateFlow(
        storage.getBoolean(KEY_INTERESTS_DONE, false)
    )
    override val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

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
}

class LocalFavoritesRepository(
    private val storage: KeyValueStore
) : FavoritesRepository {
    constructor(storage: KeyValueStorage) : this(PlatformKeyValueStore(storage))

    private val _favoritePointIds = MutableStateFlow(readSet())
    override val favoritePointIds: StateFlow<Set<String>> = _favoritePointIds.asStateFlow()

    override fun toggleFavorite(pointId: String) {
        val next = _favoritePointIds.value.let { current ->
            if (pointId in current) current - pointId else current + pointId
        }
        _favoritePointIds.value = next
        storage.putString(KEY_FAVORITES, next.joinToString(","))
    }

    override fun isFavorite(pointId: String): Boolean = pointId in _favoritePointIds.value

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
}

class LocalRouteRepository(
    private val storage: KeyValueStore
) : RouteRepository {
    constructor(storage: KeyValueStorage) : this(PlatformKeyValueStore(storage))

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
        val updated = listOf(entry) + _savedRoutes.value
        _savedRoutes.value = updated
        storage.putString(KEY_SAVED_ROUTES, json.encodeToString(updated))
        val nextStreak = _activityStreakDays.value + 1
        _activityStreakDays.value = nextStreak
        storage.putString(KEY_STREAK, nextStreak.toString())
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
    val distanceMeters: Double?
)

class DiscoveryRepository {

    /**
     * Local content-based recommendation scoring until Phase 4 `/api/v1/feed` lands:
     * weights matching user interest tags, unvisited status, proximity, and pointsReward.
     */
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
