package dto

data class PointDto(
    val id: String,
    val questId: String,
    val title: String,
    val description: String,
    val shortDescription: String? = null,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val imageUrl: String? = null,
    val imageFullUrl: String? = null,
    val audioUrl: String? = null,
    val visitDurationMin: Int = 30,
    val orderIndex: Int = 0,
    val pointsReward: Int = 10,
    val visited: Int = 0,
    val questTitle: String? = null,
    val questColor: String? = null
)
