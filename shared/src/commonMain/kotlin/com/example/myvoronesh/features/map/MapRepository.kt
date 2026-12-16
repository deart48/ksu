package com.example.myvoronesh.features.map

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.utils.currentIsoUtcTimestamp
import com.example.myvoronesh.data.local.OfflineCacheStore
import com.example.myvoronesh.data.local.OfflineSyncManager
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.data.remote.PointRatingRequest
import com.example.myvoronesh.data.remote.PointReviewsResponse
import com.example.myvoronesh.data.remote.VisitToggleRequest
import com.example.myvoronesh.data.remote.VisitToggleResponse
import com.example.myvoronesh.data.remote.isNetworkOrTransientError
import com.example.myvoronesh.features.map.models.QuestPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class MapRepository(
    private val apiService: ApiService,
    private val cacheStore: OfflineCacheStore? = null,
    private val syncManager: OfflineSyncManager? = null
) {

    fun getQuestPoints(): Flow<List<QuestPoint>> = flow {
        val cached = cacheStore?.getCachedPoints().orEmpty()
        if (cached.isNotEmpty()) {
            emit(cached)
        }

        try {
            val pointsDto = apiService.getPoints()
            cacheStore?.upsertPois(pointsDto)
            val refreshed = cacheStore?.getCachedPoints()?.takeIf { it.isNotEmpty() }
                ?: pointsDto.map { it.toQuestPoint() }
            emit(refreshed)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (cached.isEmpty()) {
                emit(getLocalPoints())
            }
        }
    }

    suspend fun getVisiblePoints(): List<QuestPoint> {
        return try {
            val remote = apiService.getVisiblePoints()
            cacheStore?.upsertPois(remote)
            remote.map { it.toQuestPoint() }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            cacheStore?.getCachedVisiblePoints().orEmpty()
        }
    }

    suspend fun togglePointVisited(pointId: String): Boolean {
        return try {
            apiService.togglePointVisited(pointId).success
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            false
        }
    }

    suspend fun togglePointVisitedWithGeo(
        pointId: String,
        visited: Boolean,
        location: GeoPoint?
    ): Result<VisitToggleResponse> {
        val recordedAt = currentIsoUtcTimestamp()
        val request = VisitToggleRequest(
            latitude = location?.latitude,
            longitude = location?.longitude,
            accuracyMeters = location?.accuracyMeters,
            visited = visited,
            clientRecordedAt = recordedAt
        )

        if (syncManager != null && !syncManager.isOnline.value) {
            cacheStore?.setLocalPointVisited(pointId, visited = visited, visitedAt = recordedAt)
            syncManager.enqueueCheckIn(
                pointId = pointId,
                visited = visited,
                location = location,
                clientRecordedAt = recordedAt
            )
            return Result.success(
                VisitToggleResponse(
                    visited = visited,
                    geoVerified = false,
                    plausibilityStatus = "OFFLINE_QUEUED",
                    recordedAt = recordedAt
                )
            )
        }

        return try {
            val response = apiService.togglePointVisitedWithGeo(pointId, request)
            val data = response.data ?: VisitToggleResponse(visited = visited)
            if (response.success && !data.anomalyDetected) {
                cacheStore?.setLocalPointVisited(
                    pointId = pointId,
                    visited = data.visited,
                    visitedAt = data.recordedAt ?: recordedAt,
                    geoVerified = data.geoVerified
                )
                Result.success(data)
            } else {
                Result.success(
                    data.copy(
                        anomalyDetected = true,
                        anomalyReason = data.anomalyReason ?: response.message
                    )
                )
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                cacheStore?.setLocalPointVisited(pointId, visited = visited, visitedAt = recordedAt)
                syncManager.enqueueCheckIn(
                    pointId = pointId,
                    visited = visited,
                    location = location,
                    clientRecordedAt = recordedAt
                )
                Result.success(
                    VisitToggleResponse(
                        visited = visited,
                        geoVerified = false,
                        plausibilityStatus = "OFFLINE_QUEUED",
                        recordedAt = recordedAt
                    )
                )
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun getPointReviews(pointId: String): Result<PointReviewsResponse> {
        return try {
            val res = apiService.getPointReviews(pointId)
            if (res.success && res.data != null) {
                cacheStore?.upsertPointReviews(res.data)
                Result.success(res.data)
            } else {
                val cached = cacheStore?.getCachedPointReviews(pointId)
                if (cached != null) Result.success(cached)
                else Result.failure(Exception(res.message ?: "Failed to load reviews"))
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            val cached = cacheStore?.getCachedPointReviews(pointId)
            if (cached != null) Result.success(cached) else Result.failure(e)
        }
    }

    suspend fun ratePoint(pointId: String, rating: Int, notes: String?): Result<PointReviewsResponse> {
        if (syncManager != null && !syncManager.isOnline.value) {
            val optimistic = cacheStore?.recordLocalPointRating(pointId, rating, notes)
                ?: PointReviewsResponse(pointId, rating.toDouble(), 1, emptyList())
            syncManager.enqueueRatePoint(pointId, rating, notes)
            return Result.success(optimistic)
        }

        return try {
            val res = apiService.ratePoint(pointId, PointRatingRequest(rating = rating, notes = notes))
            if (res.success && res.data != null) {
                cacheStore?.upsertPointReviews(res.data)
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to rate point"))
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                val optimistic = cacheStore?.recordLocalPointRating(pointId, rating, notes)
                    ?: PointReviewsResponse(pointId, rating.toDouble(), 1, emptyList())
                syncManager.enqueueRatePoint(pointId, rating, notes)
                Result.success(optimistic)
            } else {
                Result.failure(e)
            }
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
