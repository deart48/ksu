package com.example.myvoronesh.features.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.LocationProvider
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.QuestsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BottomNavScreen {
    MAP, PROFILE, GALLERY, QUESTS, GOALS
}

data class GeoCheckInFeedback(
    val pointId: String,
    val accepted: Boolean,
    val visited: Boolean,
    val geoVerified: Boolean,
    val plausibilityStatus: String,
    val distanceToPointMeters: Double? = null,
    val effectiveRadiusMeters: Double? = null,
    val speedFromPreviousMps: Double? = null,
    val accuracyMeters: Double? = null,
    val serverMessage: String? = null,
    val queuedOffline: Boolean = false
)

data class MapUiState(
    val selectedScreen: BottomNavScreen = BottomNavScreen.MAP,
    val currentZoom: Float = 12f,
    val questPoints: List<QuestPoint> = emptyList(),
    val visiblePoints: List<QuestPoint> = emptyList(),
    val isLoading: Boolean = false,
    val selectedPoint: QuestPoint? = null,
    val activeRoutePoints: List<GeoPoint> = emptyList(),
    val focusTarget: GeoPoint? = null,
    val geoFeedback: GeoCheckInFeedback? = null
)

class MapViewModel(
    private val mapRepository: MapRepository,
    private val questsRepository: QuestsRepository,
    private val locationProvider: LocationProvider? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    val userLocation: StateFlow<GeoPoint?> =
        locationProvider?.currentLocation ?: MutableStateFlow(null)

    init {
        locationProvider?.requestLocationUpdate()
        loadQuestPoints()
        observeActiveQuests()
    }

    private fun loadQuestPoints() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            mapRepository.getQuestPoints().collect { points ->
                _uiState.update {
                    it.copy(
                        questPoints = points,
                        isLoading = false
                    )
                }
                updateVisiblePoints()
            }
        }
    }

    private fun observeActiveQuests() {
        viewModelScope.launch {
            combine(
                questsRepository.allQuests,
                questsRepository.selectedQuestIds
            ) { quests, selectedIds ->
                quests.filter { quest ->
                    selectedIds.contains(quest.id) && quest.isEnabled
                }
            }.collect {
                updateVisiblePoints()
            }
        }
    }

    private fun updateVisiblePoints() {
        viewModelScope.launch {
            val serverPoints = mapRepository.getVisiblePoints()

            if (serverPoints.isNotEmpty()) {
                _uiState.update { state -> state.copy(visiblePoints = serverPoints) }
            } else {
                val activeQuestIds = questsRepository.getActiveQuestIds()
                _uiState.update { state ->
                    state.copy(
                        visiblePoints = state.questPoints.filter { point ->
                            activeQuestIds.contains(point.questId)
                        }
                    )
                }
            }
        }
    }

    fun toggleVisited(pointId: String, visited: Boolean) {
        locationProvider?.requestLocationUpdate()
        val liveLoc = locationProvider?.currentLocation?.value

        viewModelScope.launch {
            val result = mapRepository.togglePointVisitedWithGeo(
                pointId = pointId,
                visited = visited,
                location = liveLoc
            )

            result.onSuccess { response ->
                if (response.anomalyDetected) {
                    _uiState.update { state ->
                        state.copy(
                            geoFeedback = GeoCheckInFeedback(
                                pointId = pointId,
                                accepted = false,
                                visited = false,
                                geoVerified = false,
                                plausibilityStatus = response.plausibilityStatus,
                                distanceToPointMeters = response.distanceToPointMeters,
                                effectiveRadiusMeters = response.effectiveRadiusMeters,
                                speedFromPreviousMps = response.speedFromPreviousMps,
                                accuracyMeters = liveLoc?.accuracyMeters,
                                serverMessage = response.anomalyReason
                            )
                        )
                    }
                    return@onSuccess
                }

                val nextVisited = response.visited
                _uiState.update { state ->
                    state.copy(
                        questPoints = state.questPoints.map { point ->
                            if (point.id == pointId) point.copy(visited = nextVisited) else point
                        },
                        visiblePoints = state.visiblePoints.map { point ->
                            if (point.id == pointId) point.copy(visited = nextVisited) else point
                        },
                        selectedPoint = state.selectedPoint?.let { selected ->
                            if (selected.id == pointId) selected.copy(visited = nextVisited) else selected
                        },
                        geoFeedback = GeoCheckInFeedback(
                            pointId = pointId,
                            accepted = true,
                            visited = nextVisited,
                            geoVerified = response.geoVerified,
                            plausibilityStatus = response.plausibilityStatus,
                            distanceToPointMeters = response.distanceToPointMeters,
                            effectiveRadiusMeters = response.effectiveRadiusMeters,
                            speedFromPreviousMps = response.speedFromPreviousMps,
                            accuracyMeters = liveLoc?.accuracyMeters,
                            serverMessage = null,
                            queuedOffline = response.plausibilityStatus == "OFFLINE_QUEUED"
                        )
                    )
                }
            }.onFailure {
                // Offline fallback preserves UX while keeping manual state locally
                _uiState.update { state ->
                    state.copy(
                        questPoints = state.questPoints.map { point ->
                            if (point.id == pointId) point.copy(visited = visited) else point
                        },
                        visiblePoints = state.visiblePoints.map { point ->
                            if (point.id == pointId) point.copy(visited = visited) else point
                        },
                        selectedPoint = state.selectedPoint?.let { selected ->
                            if (selected.id == pointId) selected.copy(visited = visited) else selected
                        }
                    )
                }
            }
        }
    }

    fun clearGeoFeedback() {
        _uiState.update { it.copy(geoFeedback = null) }
    }

    fun selectScreen(screen: BottomNavScreen) {
        _uiState.value = _uiState.value.copy(selectedScreen = screen)
    }

    fun onPointClick(point: QuestPoint) {
        val actualPoint = _uiState.value.visiblePoints.find { it.id == point.id }
            ?: _uiState.value.questPoints.find { it.id == point.id }
            ?: point

        _uiState.update {
            it.copy(
                selectedPoint = actualPoint,
                focusTarget = GeoPoint(actualPoint.latitude, actualPoint.longitude)
            )
        }
    }

    fun onPinSelected(pointId: String) {
        val point = _uiState.value.visiblePoints.find { it.id == pointId }
            ?: _uiState.value.questPoints.find { it.id == pointId }
            ?: return
        onPointClick(point)
    }

    fun dismissBottomSheet() {
        _uiState.update { it.copy(selectedPoint = null) }
    }
}
