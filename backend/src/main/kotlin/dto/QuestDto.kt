package dto

data class QuestDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val iconUrl: String? = null,
    val color: String? = "#FFD54F",
    val difficulty: String = "medium",
    val estimatedTimeMinutes: Int = 60,
    val orderIndex: Int = 0,
    val isSelected: Int = 0,
    val isEnabled: Int = 0,
    val totalPoints: Int = 0,
    val completedPoints: Int = 0
)
