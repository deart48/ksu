package com.example.myvoronesh.features.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.GeoPoint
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

data class MapUiState(
    val selectedScreen: BottomNavScreen = BottomNavScreen.MAP,
    val currentZoom: Float = 12f,
    val questPoints: List<QuestPoint> = emptyList(),
    val visiblePoints: List<QuestPoint> = emptyList(),
    val isLoading: Boolean = false,
    val selectedPoint: QuestPoint? = null,
    val activeRoutePoints: List<GeoPoint> = emptyList(),
    val focusTarget: GeoPoint? = null
)

class MapViewModel(
    private val mapRepository: MapRepository,
    private val questsRepository: QuestsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    init {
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
        viewModelScope.launch {
            mapRepository.togglePointVisited(pointId)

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
