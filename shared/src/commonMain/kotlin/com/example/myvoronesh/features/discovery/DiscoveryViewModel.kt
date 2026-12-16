package com.example.myvoronesh.features.discovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.LocationProvider
import com.example.myvoronesh.core.utils.totalRouteDistanceMeters
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.local.FavoritesRepository
import com.example.myvoronesh.data.local.InterestsRepository
import com.example.myvoronesh.data.local.RouteRepository
import com.example.myvoronesh.data.local.SavedRoute
import com.example.myvoronesh.data.local.ScoredPoi
import com.example.myvoronesh.features.map.models.QuestPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DiscoveryViewModel(
    private val interestsRepository: InterestsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val routeRepository: RouteRepository,
    private val discoveryRepository: DiscoveryRepository,
    private val locationProvider: LocationProvider
) : ViewModel() {

    val selectedInterests: StateFlow<Set<String>> = interestsRepository.selectedInterests
    val hasCompletedInterests: StateFlow<Boolean> = interestsRepository.hasCompletedOnboarding
    val favoritePointIds: StateFlow<Set<String>> = favoritesRepository.favoritePointIds
    val basketPointIds: StateFlow<List<String>> = routeRepository.basketPointIds
    val savedRoutes: StateFlow<List<SavedRoute>> = routeRepository.savedRoutes
    val activityStreakDays: StateFlow<Int> = routeRepository.activityStreakDays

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

    fun toggleInterest(themeId: String) = interestsRepository.toggleInterest(themeId)

    fun completeInterestsOnboarding() = interestsRepository.markOnboardingCompleted()

    fun toggleFavorite(pointId: String) = favoritesRepository.toggleFavorite(pointId)

    fun isFavorite(pointId: String): Boolean = favoritesRepository.isFavorite(pointId)

    fun addToRoute(pointId: String) = routeRepository.addToRoute(pointId)

    fun removeFromRoute(pointId: String) = routeRepository.removeFromRoute(pointId)

    fun moveRoutePoint(from: Int, to: Int) = routeRepository.movePoint(from, to)

    fun clearRouteBasket() = routeRepository.clearBasket()

    fun optimizeRoute(allPoints: List<QuestPoint>): List<QuestPoint> =
        routeRepository.optimizeBasket(allPoints, userLocation.value)

    fun buildRouteWithQuestPoints(questPoints: List<QuestPoint>) {
        routeRepository.setRouteOrder(questPoints.sortedBy { it.orderIndex }.map { it.id })
        _activeNavIndex.value = 0
    }

    fun startNavigation() {
        _activeNavIndex.value = 0
    }

    fun setActiveNavStep(index: Int) {
        _activeNavIndex.value = index.coerceAtLeast(0)
    }

    fun completeActiveRoute(title: String, points: List<QuestPoint>) {
        routeRepository.saveCompletedRoute(title = title, points = points)
        routeRepository.clearBasket()
        _activeNavIndex.value = 0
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

    fun rankFeed(points: List<QuestPoint>): List<ScoredPoi> =
        discoveryRepository.rankRecommendations(
            points = points,
            interests = selectedInterests.value,
            userLocation = userLocation.value
        )

    fun basketPoints(allPoints: List<QuestPoint>): List<QuestPoint> {
        val byId = allPoints.associateBy { it.id }
        return basketPointIds.value.mapNotNull { byId[it] }
    }

    fun basketTotalDistanceMeters(allPoints: List<QuestPoint>): Double {
        val points = basketPoints(allPoints)
        return totalRouteDistanceMeters(points, userLocation.value)
    }
}
