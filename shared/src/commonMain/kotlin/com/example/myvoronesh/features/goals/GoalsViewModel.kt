package com.example.myvoronesh.features.goals

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.data.remote.AchievementDto
import com.example.myvoronesh.data.remote.LeaderboardEntryDto
import com.example.myvoronesh.data.remote.StatsDto
import com.example.myvoronesh.features.goals.data.GoalsRepository
import com.example.myvoronesh.features.goals.mappers.toGoal
import com.example.myvoronesh.features.goals.models.AchievementItem
import com.example.myvoronesh.features.goals.models.Goal
import com.example.myvoronesh.features.goals.models.GoalStatistic
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.common_unknown_error
import myvoronesh.shared.generated.resources.goals_error_with_reason
import myvoronesh.shared.generated.resources.goals_stat_photos
import myvoronesh.shared.generated.resources.goals_stat_points
import myvoronesh.shared.generated.resources.goals_stat_quests

data class GoalsUiState(
    val completedQuests: Int = 0,
    val totalQuests: Int = 0,
    val completedPoints: Int = 0,
    val totalPoints: Int = 0,
    val photosTaken: Int = 0,
    val streakDays: Int = 1,
    val longestStreakDays: Int = 1,
    val questsProgress: List<Goal> = emptyList(),
    val statistics: List<GoalStatistic> = emptyList(),
    val achievements: List<AchievementItem> = emptyList(),
    val leaderboard: List<LeaderboardEntryDto> = emptyList(),
    val currentUserRank: LeaderboardEntryDto? = null,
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

            coroutineScope {
                val statsDeferred = async { repository.getStats() }
                val achievementsDeferred = async { runCatching { repository.getAchievements() }.getOrElse { Result.failure(it) } }
                val leaderboardDeferred = async { runCatching { repository.getLeaderboard() }.getOrElse { Result.failure(it) } }

                val statsResult = statsDeferred.await()
                val remoteAchievements = achievementsDeferred.await().getOrNull()
                val leaderboardResult = leaderboardDeferred.await().getOrNull()

                statsResult.fold(
                    onSuccess = { stats: StatsDto ->
                        val goals = stats.questsProgress
                            .orEmpty()
                            .map { it.toGoal() }
                            .sortedByDescending {
                                if (it.total > 0) it.completed.toFloat() / it.total else 0f
                            }
                            .map { goal ->
                                goal.copy(
                                    color = QuestPalette.accentFor(
                                        questId = goal.id,
                                        isDark = true
                                    )
                                )
                            }

                        val statistics = listOf(
                            GoalStatistic(
                                label = stringProvider.getString(Res.string.goals_stat_quests),
                                value = "${stats.completedQuests}/${stats.totalQuests}",
                                color = Color(0xFFFFEA5C)
                            ),
                            GoalStatistic(
                                label = stringProvider.getString(Res.string.goals_stat_points),
                                value = "${stats.visitedPoints}/${stats.totalPoints}",
                                color = Color(0xFFA8FFA6)
                            ),
                            GoalStatistic(
                                label = stringProvider.getString(Res.string.goals_stat_photos),
                                value = stats.photosCount.toString(),
                                color = Color(0xFFDDA8FF)
                            )
                        )

                        val overallProgress = if (stats.totalPoints > 0) {
                            stats.visitedPoints * 100 / stats.totalPoints
                        } else {
                            0
                        }

                        val achievements = if (!remoteAchievements.isNullOrEmpty()) {
                            remoteAchievements.map { it.toAchievementItem() }
                        } else {
                            computeAchievements(stats = stats, goals = goals)
                        }

                        _uiState.value = GoalsUiState(
                            completedQuests = stats.completedQuests,
                            totalQuests = stats.totalQuests,
                            completedPoints = stats.visitedPoints,
                            totalPoints = stats.totalPoints,
                            photosTaken = stats.photosCount,
                            streakDays = stats.streakDays,
                            longestStreakDays = stats.longestStreakDays,
                            questsProgress = goals,
                            statistics = statistics,
                            achievements = achievements,
                            leaderboard = leaderboardResult?.entries.orEmpty(),
                            currentUserRank = leaderboardResult?.currentUserEntry,
                            overallProgress = overallProgress,
                            isLoading = false,
                            error = null
                        )
                    },
                    onFailure = { error: Throwable ->
                        val reason = error.message
                            ?.takeIf { it.isNotBlank() }
                            ?: stringProvider.getString(Res.string.common_unknown_error)
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            leaderboard = leaderboardResult?.entries ?: _uiState.value.leaderboard,
                            currentUserRank = leaderboardResult?.currentUserEntry ?: _uiState.value.currentUserRank,
                            error = stringProvider.getString(Res.string.goals_error_with_reason, reason)
                        )
                    }
                )
            }
        }
    }

    private fun AchievementDto.toAchievementItem(): AchievementItem {
        val icon = when (id) {
            "first", "first_step" -> "footprints"
            "historian", "arch_master" -> "landmark"
            "expert", "voronezh_expert" -> "trophy"
            "explorer" -> "compass"
            "photo", "photographer" -> "camera"
            "master", "quest_master" -> "award"
            "book", "bookworm" -> "book"
            "music", "music_lover" -> "music"
            "nature", "nature_lover" -> "trees"
            "art", "art_lover" -> "palette"
            else -> "star"
        }
        val isFeatured = id in setOf("first", "first_step", "historian", "arch_master", "expert", "voronezh_expert")
        return AchievementItem(
            id = id,
            title = title,
            subtitle = description ?: "",
            iconName = icon,
            featured = isFeatured,
            unlocked = unlocked,
            current = current,
            target = target.coerceAtLeast(1),
            pointsReward = pointsReward,
            earnedAt = earnedAt
        )
    }

    companion object {
        fun computeAchievements(stats: StatsDto, goals: List<Goal>): List<AchievementItem> {
            val byId = goals.associateBy { it.id }

            fun questAchievement(
                id: String,
                questIds: List<String>,
                title: String,
                subtitle: String,
                icon: String,
                featured: Boolean
            ): AchievementItem {
                val goal = questIds.firstNotNullOfOrNull { byId[it] }
                val current = goal?.completed ?: 0
                val target = (goal?.total ?: 0).coerceAtLeast(1)
                val unlocked = goal != null && goal.total > 0 && goal.completed >= goal.total
                return AchievementItem(
                    id = id,
                    title = title,
                    subtitle = subtitle,
                    iconName = icon,
                    featured = featured,
                    unlocked = unlocked,
                    current = current.coerceAtMost(target),
                    target = target
                )
            }

            val totalPoints = stats.totalPoints.coerceAtLeast(1)
            val totalQuestsTarget = 3

            return listOf(
                AchievementItem(
                    id = "first",
                    title = "Первый шаг",
                    subtitle = "Посетить первую точку",
                    iconName = "footprints",
                    featured = true,
                    unlocked = stats.visitedPoints >= 1,
                    current = stats.visitedPoints.coerceAtMost(1),
                    target = 1
                ),
                questAchievement(
                    id = "historian",
                    questIds = listOf("architecture"),
                    title = "Историк",
                    subtitle = "Завершить квест «Архитектура»",
                    icon = "landmark",
                    featured = true
                ),
                AchievementItem(
                    id = "expert",
                    title = "Знаток Воронежа",
                    subtitle = "Посетить все точки",
                    iconName = "trophy",
                    featured = true,
                    unlocked = stats.totalPoints > 0 && stats.visitedPoints >= stats.totalPoints,
                    current = stats.visitedPoints.coerceAtMost(totalPoints),
                    target = totalPoints
                ),
                AchievementItem(
                    id = "explorer",
                    title = "Исследователь",
                    subtitle = "Посетить 5 точек",
                    iconName = "compass",
                    featured = false,
                    unlocked = stats.visitedPoints >= 5,
                    current = stats.visitedPoints.coerceAtMost(5),
                    target = 5
                ),
                AchievementItem(
                    id = "photo",
                    title = "Фотограф",
                    subtitle = "Сделать 3 фото",
                    iconName = "camera",
                    featured = false,
                    unlocked = stats.photosCount >= 3,
                    current = stats.photosCount.coerceAtMost(3),
                    target = 3
                ),
                AchievementItem(
                    id = "master",
                    title = "Мастер",
                    subtitle = "Завершить 3 квеста",
                    iconName = "award",
                    featured = false,
                    unlocked = stats.completedQuests >= totalQuestsTarget,
                    current = stats.completedQuests.coerceAtMost(totalQuestsTarget),
                    target = totalQuestsTarget
                ),
                questAchievement(
                    id = "book",
                    questIds = listOf("literature", "literary"),
                    title = "Книголюб",
                    subtitle = "Завершить «Литературу»",
                    icon = "book",
                    featured = false
                ),
                questAchievement(
                    id = "music",
                    questIds = listOf("music"),
                    title = "Меломан",
                    subtitle = "Завершить «Музыку»",
                    icon = "music",
                    featured = false
                ),
                questAchievement(
                    id = "nature",
                    questIds = listOf("parks"),
                    title = "Любитель природы",
                    subtitle = "Завершить «Парки и скверы»",
                    icon = "trees",
                    featured = false
                ),
                questAchievement(
                    id = "art",
                    questIds = listOf("street_art"),
                    title = "Ценитель искусства",
                    subtitle = "Завершить «Уличное искусство»",
                    icon = "palette",
                    featured = false
                )
            )
        }
    }
}
