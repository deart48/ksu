package com.example.myvoronesh.features.map

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.QuestsRepository
import kotlinx.coroutines.flow.*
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
    val selectedPoint: QuestPoint? = null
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
        Log.d("MapViewModel", "Point clicked: ${point.title}")

        val actualPoint = _uiState.value.visiblePoints.find { it.id == point.id }
            ?: _uiState.value.questPoints.find { it.id == point.id }
            ?: point

        _uiState.update { it.copy(selectedPoint = actualPoint) }
    }

    fun dismissBottomSheet() {
        _uiState.update { it.copy(selectedPoint = null) }
    }
}
