package com.example.myvoronesh.features.goals

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.R
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.StatsDto
import com.example.myvoronesh.features.goals.data.GoalsRepository
import com.example.myvoronesh.features.goals.mappers.toGoal
import com.example.myvoronesh.features.goals.models.Goal
import com.example.myvoronesh.features.goals.models.GoalStatistic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GoalsUiState(
    val completedQuests: Int = 0,
    val totalQuests: Int = 0,
    val completedPoints: Int = 0,
    val totalPoints: Int = 0,
    val photosTaken: Int = 0,
    val questsProgress: List<Goal> = emptyList(),
    val statistics: List<GoalStatistic> = emptyList(),
    val overallProgress: Int = 0,
    val isLoading: Boolean = false,
    val error: String? = null
)

class GoalsViewModel(
    private val repository: GoalsRepository,
    private val stringProvider: StringProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(GoalsUiState(isLoading = true))
    val uiState: StateFlow<GoalsUiState> = _uiState.asStateFlow()

    init {
        loadGoals()
    }

    fun loadGoals() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            repository.getStats().fold(
                onSuccess = { stats: StatsDto ->
                    val goals = stats.questsProgress
                        .orEmpty()
                        .map { it.toGoal() }
                        .sortedByDescending {
                            if (it.total > 0) it.completed.toFloat() / it.total else 0f
                        }
                        .take(4)
                        .mapIndexed { index, goal ->
                            goal.copy(color = PastelGoalColors[index % PastelGoalColors.size])
                        }

                    val statistics = listOf(
                        GoalStatistic(
                            label = stringProvider.getString(R.string.goals_stat_quests),
                            value = "${stats.completedQuests}/${stats.totalQuests}",
                            color = Color(0xFFFFD54F)
                        ),
                        GoalStatistic(
                            label = stringProvider.getString(R.string.goals_stat_points),
                            value = "${stats.visitedPoints}/${stats.totalPoints}",
                            color = Color(0xFF4CAF50)
                        ),
                        GoalStatistic(
                            label = stringProvider.getString(R.string.goals_stat_photos),
                            value = stats.photosCount.toString(),
                            color = Color(0xFF2196F3)
                        )
                    )

                    val overallProgress = if (stats.totalPoints > 0) {
                        stats.visitedPoints * 100 / stats.totalPoints
                    } else {
                        0
                    }

                    _uiState.value = GoalsUiState(
                        completedQuests = stats.completedQuests,
                        totalQuests = stats.totalQuests,
                        completedPoints = stats.visitedPoints,
                        totalPoints = stats.totalPoints,
                        photosTaken = stats.photosCount,
                        questsProgress = goals,
                        statistics = statistics,
                        overallProgress = overallProgress,
                        isLoading = false,
                        error = null
                    )
                },
                onFailure = { error: Throwable ->
                    val reason = error.message
                        ?.takeIf { it.isNotBlank() }
                        ?: stringProvider.getString(R.string.common_unknown_error)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = stringProvider.getString(R.string.goals_error_with_reason, reason)
                    )
                }
            )
        }
    }
}
