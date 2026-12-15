package com.example.myvoronesh.features.map

import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.features.map.models.QuestPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class MapRepository(
    private val apiService: ApiService
) {

    fun getQuestPoints(): Flow<List<QuestPoint>> = flow {
        try {
            val pointsDto = apiService.getPoints()
            emit(pointsDto.map { it.toQuestPoint() })
        } catch (_: Exception) {
            emit(getLocalPoints())
        }
    }

    suspend fun getVisiblePoints(): List<QuestPoint> {
        return try {
            apiService.getVisiblePoints().map { it.toQuestPoint() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun togglePointVisited(pointId: String): Boolean {
        return try {
            apiService.togglePointVisited(pointId).success
        } catch (_: Exception) {
            false
        }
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

    private fun getLocalPoints(): List<QuestPoint> {
        return listOf(
            QuestPoint("1", "literature", "Памятник Пушкину", "Памятник великому русскому поэту", 51.673362, 39.208631),
            QuestPoint("2", "literature", "Библиотека им. Никитина", "Главная библиотека города", 51.671782, 39.210547),
            QuestPoint("3", "architecture", "Успенский храм", "Адмиралтейская площадь", 51.673858, 39.211716),
            QuestPoint("4", "architecture", "Каменный мост", "Исторический мост", 51.672585, 39.210892),
            QuestPoint("5", "parks", "Кольцовский сквер", "Центральный сквер города", 51.665946, 39.202068),
            QuestPoint("6", "parks", "Петровский сквер", "Памятник Петру I", 51.672200, 39.213400),
            QuestPoint("7", "street_art", "Граффити на Плехановской", "Стрит-арт", 51.668123, 39.199456),
            QuestPoint("8", "music", "Театр оперы и балета", "Главный театр города", 51.659756, 39.200711),
            QuestPoint("9", "music", "Филармония", "Концертный зал", 51.667834, 39.205623)
        )
    }
}
