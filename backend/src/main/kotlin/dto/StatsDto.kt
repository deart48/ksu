package dto

data class StatsDto(
    val completedQuests: Int,
    val totalQuests: Int,
    val visitedPoints: Int,
    val totalPoints: Int,
    val photosCount: Int,
    val questsProgress: List<QuestProgressDto>,
    val streakDays: Int = 1,
    val longestStreakDays: Int = 1
)

data class QuestProgressDto(
    val id: String,
    val title: String,
    val color: String?,
    val total: Int,
    val completed: Int
)
