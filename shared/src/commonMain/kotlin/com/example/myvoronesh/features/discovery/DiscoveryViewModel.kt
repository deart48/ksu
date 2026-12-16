package com.example.myvoronesh.features.discovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.LocationProvider
import com.example.myvoronesh.core.utils.totalRouteDistanceMeters
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.local.FavoritesRepository
import com.example.myvoronesh.data.local.InterestTheme
import com.example.myvoronesh.data.local.InterestsRepository
import com.example.myvoronesh.data.local.QuestThemeCatalog
import com.example.myvoronesh.data.local.RouteRepository
import com.example.myvoronesh.data.local.SavedRoute
import com.example.myvoronesh.data.local.ScoredPoi
import com.example.myvoronesh.data.remote.FeedResponse
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.OptimizeRouteResponse
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.data.remote.PointReviewsResponse
import com.example.myvoronesh.features.map.MapRepository
import com.example.myvoronesh.features.map.models.QuestPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DiscoveryViewModel(
    private val interestsRepository: InterestsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val routeRepository: RouteRepository,
    private val discoveryRepository: DiscoveryRepository,
    private val locationProvider: LocationProvider,
    private val mapRepository: MapRepository? = null
) : ViewModel() {

    val selectedInterests: StateFlow<Set<String>> = interestsRepository.selectedInterests
    val hasCompletedInterests: StateFlow<Boolean> = interestsRepository.hasCompletedOnboarding
    val favoritePointIds: StateFlow<Set<String>> = favoritesRepository.favoritePointIds
    val basketPointIds: StateFlow<List<String>> = routeRepository.basketPointIds
    val savedRoutes: StateFlow<List<SavedRoute>> = routeRepository.savedRoutes
    val activityStreakDays: StateFlow<Int> = routeRepository.activityStreakDays

    val availableThemes: StateFlow<List<InterestTheme>> = interestsRepository.availableTags
        .map { tags ->
            if (tags.isEmpty()) {
                QuestThemeCatalog.themes
            } else {
                tags.map { tag ->
                    InterestTheme(
                        id = tag.slug,
                        title = tag.name,
                        subtitle = QuestThemeCatalog.subtitleForSlug(tag.slug),
                        poiCount = tag.poiCount
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, QuestThemeCatalog.themes)

    val userLocation: StateFlow<GeoPoint?> = locationProvider.currentLocation

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedThemeFilter = MutableStateFlow<String?>(null)
    val selectedThemeFilter: StateFlow<String?> = _selectedThemeFilter.asStateFlow()

    private val _maxDistanceMeters = MutableStateFlow<Int?>(null)
    val maxDistanceMeters: StateFlow<Int?> = _maxDistanceMeters.asStateFlow()

    private val _catalogMapMode = MutableStateFlow(false)
    val catalogMapMode: StateFlow<Boolean> = _catalogMapMode.asStateFlow()

    private val _activeNavIndex = MutableStateFlow(0)
    val activeNavIndex: StateFlow<Int> = _activeNavIndex.asStateFlow()

    private val _feedResponse = MutableStateFlow<FeedResponse?>(null)
    val feedResponse: StateFlow<FeedResponse?> = _feedResponse.asStateFlow()

    private val _isFeedLoading = MutableStateFlow(false)
    val isFeedLoading: StateFlow<Boolean> = _isFeedLoading.asStateFlow()

    private val _selectedTspAlgorithm = MutableStateFlow("2-opt")
    val selectedTspAlgorithm: StateFlow<String> = _selectedTspAlgorithm.asStateFlow()

    private val _optimizationResult = MutableStateFlow<OptimizeRouteResponse?>(null)
    val optimizationResult: StateFlow<OptimizeRouteResponse?> = _optimizationResult.asStateFlow()

    private val _isOptimizing = MutableStateFlow(false)
    val isOptimizing: StateFlow<Boolean> = _isOptimizing.asStateFlow()

    private val _isSavingRoute = MutableStateFlow(false)
    val isSavingRoute: StateFlow<Boolean> = _isSavingRoute.asStateFlow()

    private val _pointReviews = MutableStateFlow<Map<String, PointReviewsResponse>>(emptyMap())
    val pointReviews: StateFlow<Map<String, PointReviewsResponse>> = _pointReviews.asStateFlow()

    private val _isSubmittingReview = MutableStateFlow(false)
    val isSubmittingReview: StateFlow<Boolean> = _isSubmittingReview.asStateFlow()

    private val _reviewError = MutableStateFlow<String?>(null)
    val reviewError: StateFlow<String?> = _reviewError.asStateFlow()

    fun loadTagsAndInterests() {
        viewModelScope.launch {
            interestsRepository.syncTagsFromServer()
            interestsRepository.syncUserInterestsFromServer()
        }
    }

    fun syncFavoritesAndRoutes() {
        viewModelScope.launch {
            favoritesRepository.syncFavoritesFromServer()
            routeRepository.syncSavedRoutesFromServer()
        }
    }

    fun toggleInterest(themeId: String) = interestsRepository.toggleInterest(themeId)

    fun completeInterestsOnboarding(onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            interestsRepository.saveInterestsToServer(selectedInterests.value)
            onDone?.invoke()
        }
    }

    fun toggleFavorite(pointId: String) {
        viewModelScope.launch {
            favoritesRepository.toggleFavoriteRemote(pointId)
        }
    }

    fun isFavorite(pointId: String): Boolean = favoritesRepository.isFavorite(pointId)

    fun addToRoute(pointId: String) {
        routeRepository.addToRoute(pointId)
        _optimizationResult.value = null
    }

    fun removeFromRoute(pointId: String) {
        routeRepository.removeFromRoute(pointId)
        _optimizationResult.value = null
    }

    fun moveRoutePoint(from: Int, to: Int) {
        routeRepository.movePoint(from, to)
        _optimizationResult.value = null
    }

    fun clearRouteBasket() {
        routeRepository.clearBasket()
        _optimizationResult.value = null
    }

    fun setTspAlgorithm(algorithm: String) {
        _selectedTspAlgorithm.value = algorithm
    }

    fun optimizeRoute(allPoints: List<QuestPoint>): List<QuestPoint> =
        routeRepository.optimizeBasket(allPoints, userLocation.value)

    fun optimizeRouteWithServer(allPoints: List<QuestPoint>) {
        if (basketPointIds.value.size < 2 || _isOptimizing.value) return
        viewModelScope.launch {
            _isOptimizing.value = true
            val result = routeRepository.optimizeBasketRemote(
                allPoints = allPoints,
                algorithm = _selectedTspAlgorithm.value,
                start = userLocation.value
            )
            _optimizationResult.value = result
            _isOptimizing.value = false
        }
    }

    fun saveCurrentRoute(title: String, points: List<QuestPoint>, onSaved: (() -> Unit)? = null) {
        if (points.isEmpty() || _isSavingRoute.value) return
        viewModelScope.launch {
            _isSavingRoute.value = true
            val algo = _optimizationResult.value?.algorithmUsed ?: _selectedTspAlgorithm.value
            val dist = _optimizationResult.value?.totalDistanceMeters
            routeRepository.saveRouteToServer(
                title = title,
                points = points,
                algorithm = algo,
                totalDistanceMeters = dist
            )
            _isSavingRoute.value = false
            onSaved?.invoke()
        }
    }

    fun deleteSavedRoute(routeId: String) {
        viewModelScope.launch {
            routeRepository.deleteSavedRouteRemote(routeId)
        }
    }

    fun buildRouteWithQuestPoints(questPoints: List<QuestPoint>) {
        routeRepository.setRouteOrder(questPoints.sortedBy { it.orderIndex }.map { it.id })
        _optimizationResult.value = null
        _activeNavIndex.value = 0
    }

    fun startNavigation() {
        _activeNavIndex.value = 0
    }

    fun setActiveNavStep(index: Int) {
        _activeNavIndex.value = index.coerceAtLeast(0)
    }

    fun completeActiveRoute(title: String, points: List<QuestPoint>) {
        viewModelScope.launch {
            val algo = _optimizationResult.value?.algorithmUsed ?: _selectedTspAlgorithm.value
            routeRepository.saveRouteToServer(
                title = title,
                points = points,
                algorithm = algo,
                totalDistanceMeters = null
            )
            routeRepository.clearBasket()
            _optimizationResult.value = null
            _activeNavIndex.value = 0
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setThemeFilter(themeId: String?) {
        _selectedThemeFilter.value = themeId
    }

    fun setMaxDistanceMeters(meters: Int?) {
        _maxDistanceMeters.value = meters
    }

    fun setCatalogMapMode(isMap: Boolean) {
        _catalogMapMode.value = isMap
    }

    fun refreshLocation() {
        locationProvider.requestLocationUpdate()
    }

    fun loadFeed(tagFilter: String? = null) {
        viewModelScope.launch {
            _isFeedLoading.value = true
            val remoteFeed = discoveryRepository.fetchFeedFromServer(
                location = userLocation.value,
                tagFilter = tagFilter,
                limit = 40
            )
            if (remoteFeed != null) {
                _feedResponse.value = remoteFeed
            }
            _isFeedLoading.value = false
        }
    }

    fun recordPoiView(pointId: String) {
        viewModelScope.launch {
            discoveryRepository.recordPoiView(pointId)
        }
    }

    fun loadPointReviews(pointId: String) {
        val repo = mapRepository ?: return
        viewModelScope.launch {
            repo.getPointReviews(pointId).onSuccess { reviews ->
                _pointReviews.value = _pointReviews.value + (pointId to reviews)
            }
        }
    }

    fun submitPointRating(
        pointId: String,
        rating: Int,
        notes: String?,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val repo = mapRepository ?: return
        viewModelScope.launch {
            _isSubmittingReview.value = true
            _reviewError.value = null
            repo.ratePoint(pointId, rating, notes?.trim()?.takeIf { it.isNotEmpty() })
                .onSuccess { updated ->
                    _pointReviews.value = _pointReviews.value + (pointId to updated)
                    _isSubmittingReview.value = false
                    onResult(true, null)
                }
                .onFailure { err ->
                    _reviewError.value = err.message
                    _isSubmittingReview.value = false
                    onResult(false, err.message)
                }
        }
    }

    fun rankFeed(points: List<QuestPoint>): List<ScoredPoi> {
        val remote = _feedResponse.value
        val byId = points.associateBy { it.id }
        if (remote != null && remote.items.isNotEmpty()) {
            return remote.items.map { item ->
                val localOrMapped = byId[item.poi.id] ?: item.poi.toQuestPoint()
                ScoredPoi(
                    point = localOrMapped,
                    score = item.score,
                    distanceMeters = item.distanceMeters,
                    reason = item.reason,
                    tags = item.tags,
                    averageRating = item.averageRating,
                    ratingsCount = item.ratingsCount
                )
            }
        }
        return discoveryRepository.rankRecommendations(
            points = points,
            interests = selectedInterests.value,
            userLocation = userLocation.value
        )
    }

    fun basketPoints(allPoints: List<QuestPoint>): List<QuestPoint> {
        val byId = allPoints.associateBy { it.id }
        return basketPointIds.value.mapNotNull { byId[it] }
    }

    fun basketTotalDistanceMeters(allPoints: List<QuestPoint>): Double {
        val points = basketPoints(allPoints)
        return totalRouteDistanceMeters(points, userLocation.value)
    }

    private fun PointDto.toQuestPoint(): QuestPoint = QuestPoint(
        id = id,
        questId = questId,
        title = title,
        description = description,
        latitude = latitude,
        longitude = longitude,
        address = address,
        imageUrl = MediaUrlResolver.resolve(imageFullUrl, imageUrl),
        audioUrl = MediaUrlResolver.resolve(audioUrl, null),
        shortDescription = shortDescription,
        visitDurationMin = visitDurationMin,
        pointsReward = pointsReward,
        orderIndex = orderIndex,
        visited = visited == 1
    )
}
