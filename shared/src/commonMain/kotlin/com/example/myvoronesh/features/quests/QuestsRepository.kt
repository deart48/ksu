package com.example.myvoronesh.features.quests

import com.example.myvoronesh.core.platform.MediaPrefetcher
import com.example.myvoronesh.data.local.OfflineCacheStore
import com.example.myvoronesh.data.local.OfflineSyncManager
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.SetQuestEnabledRequest
import com.example.myvoronesh.data.remote.isNetworkOrTransientError
import com.example.myvoronesh.features.quests.models.Quest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.vor
import myvoronesh.shared.generated.resources.vor2
import myvoronesh.shared.generated.resources.vor3
import myvoronesh.shared.generated.resources.vor4
import myvoronesh.shared.generated.resources.vor5
import myvoronesh.shared.generated.resources.vor6
import org.jetbrains.compose.resources.DrawableResource

data class OfflineQuestDownloadResult(
    val questId: String,
    val pointsCached: Int,
    val reviewsCached: Int,
    val imagesPrefetched: Int,
    val success: Boolean,
    val errorMessage: String? = null
)

class QuestsRepository(
    private val apiService: ApiService,
    private val cacheStore: OfflineCacheStore? = null,
    private val syncManager: OfflineSyncManager? = null,
    private val mediaPrefetcher: MediaPrefetcher? = null
) {

    private val _allQuests = MutableStateFlow(
        cacheStore?.getCachedQuests()?.first ?: emptyList()
    )
    val allQuests: StateFlow<List<Quest>> = _allQuests.asStateFlow()

    private val _selectedQuestIds = MutableStateFlow(
        cacheStore?.getCachedQuests()?.second ?: emptySet()
    )
    val selectedQuestIds: StateFlow<Set<String>> = _selectedQuestIds.asStateFlow()

    val offlineDownloadedQuestIds: StateFlow<Set<String>> =
        cacheStore?.offlineDownloadedQuestIds ?: MutableStateFlow(emptySet())

    suspend fun loadQuests() {
        if (_allQuests.value.isEmpty()) {
            val cached = cacheStore?.getCachedQuests()
            if (cached != null && cached.first.isNotEmpty()) {
                _allQuests.value = cached.first
                _selectedQuestIds.value = cached.second
            }
        }

        try {
            val questDtos = apiService.getQuests()
            cacheStore?.upsertQuests(questDtos)

            val cachedAfter = cacheStore?.getCachedQuests()
            if (cachedAfter != null && cachedAfter.first.isNotEmpty()) {
                _allQuests.value = cachedAfter.first
                _selectedQuestIds.value = cachedAfter.second
            } else {
                _allQuests.value = questDtos.map { dto ->
                    Quest(
                        id = dto.id,
                        title = dto.title,
                        isEnabled = dto.isEnabled == 1,
                        imageRes = getImageRes(dto.id),
                        description = dto.description.orEmpty(),
                        difficulty = dto.difficulty,
                        estimatedTimeMinutes = dto.estimatedTimeMinutes,
                        totalPoints = dto.totalPoints,
                        completedPoints = dto.completedPoints,
                        imageUrl = MediaUrlResolver.resolve(dto.imageUrl, null)
                    )
                }

                _selectedQuestIds.value = questDtos
                    .filter { it.isSelected == 1 }
                    .map { it.id }
                    .toSet()
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (_allQuests.value.isEmpty()) {
                loadLocalQuests()
            }
        }
    }

    suspend fun downloadQuestOffline(questId: String): OfflineQuestDownloadResult {
        return try {
            val points = apiService.getPoints(questId)
            cacheStore?.upsertPois(points, collectionIdOverride = questId)

            var reviewsCount = 0
            points.forEach { pt ->
                val reviewRes = runCatching { apiService.getPointReviews(pt.id) }.getOrNull()
                val data = reviewRes?.takeIf { it.success }?.data
                if (data != null) {
                    cacheStore?.upsertPointReviews(data)
                    reviewsCount++
                }
            }

            val questImage = _allQuests.value.firstOrNull { it.id == questId }?.imageUrl
            val imageUrls = buildList {
                questImage?.let { add(it) }
                points.forEach { pt ->
                    MediaUrlResolver.resolve(pt.imageFullUrl, pt.imageUrl)?.let { add(it) }
                }
            }
            val prefetchedImages = mediaPrefetcher?.prefetchImages(imageUrls) ?: 0

            cacheStore?.markCollectionOfflineDownloaded(questId, downloaded = true)
            OfflineQuestDownloadResult(
                questId = questId,
                pointsCached = points.size,
                reviewsCached = reviewsCount,
                imagesPrefetched = prefetchedImages,
                success = true
            )
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            val existingCached = cacheStore?.getCachedPoints(questId).orEmpty()
            OfflineQuestDownloadResult(
                questId = questId,
                pointsCached = existingCached.size,
                reviewsCached = 0,
                imagesPrefetched = 0,
                success = existingCached.isNotEmpty(),
                errorMessage = if (existingCached.isNotEmpty()) null else (e.message ?: "Offline")
            )
        }
    }

    private fun loadLocalQuests() {
        _allQuests.value = listOf(
            Quest("literature", "Литература", false, Res.drawable.vor),
            Quest("architecture", "Архитектура", false, Res.drawable.vor2),
            Quest("parks", "Парки и скверы", false, Res.drawable.vor3),
            Quest("street_art", "Уличное искусство", false, Res.drawable.vor4),
            Quest("music", "Музыкальный квест", false, Res.drawable.vor5),
            Quest("memory", "Память", false, Res.drawable.vor6)
        )
    }

    private fun getImageRes(questId: String): DrawableResource {
        return when (questId) {
            "literature", "literary" -> Res.drawable.vor
            "architecture" -> Res.drawable.vor2
            "parks" -> Res.drawable.vor3
            "street_art" -> Res.drawable.vor4
            "music" -> Res.drawable.vor5
            "memory" -> Res.drawable.vor6
            else -> Res.drawable.vor
        }
    }

    suspend fun toggleQuestSelection(questId: String) {
        val current = _selectedQuestIds.value
        val nextSelected = questId !in current
        _selectedQuestIds.value = if (nextSelected) current + questId else current - questId
        val currentlyEnabled = _allQuests.value.firstOrNull { it.id == questId }?.isEnabled ?: false
        cacheStore?.updateLocalCollectionFlags(questId, isSelected = nextSelected, isEnabled = currentlyEnabled)

        if (syncManager != null && !syncManager.isOnline.value) {
            syncManager.enqueueQuestToggle(questId)
            return
        }

        try {
            val response = apiService.toggleQuest(questId)
            if (response.success) {
                loadQuests()
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                syncManager.enqueueQuestToggle(questId)
            }
        }
    }

    fun isQuestSelected(questId: String): Boolean = _selectedQuestIds.value.contains(questId)

    suspend fun setQuestEnabled(questId: String, enabled: Boolean) {
        _allQuests.value = _allQuests.value.map { quest ->
            if (quest.id == questId) quest.copy(isEnabled = enabled) else quest
        }
        cacheStore?.updateLocalCollectionFlags(
            questId = questId,
            isSelected = questId in _selectedQuestIds.value,
            isEnabled = enabled
        )

        if (syncManager != null && !syncManager.isOnline.value) {
            syncManager.enqueueQuestEnabled(questId, enabled)
            return
        }

        try {
            apiService.setQuestEnabled(
                questId = questId,
                request = SetQuestEnabledRequest(enabled = enabled)
            )
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (syncManager != null && isNetworkOrTransientError(e)) {
                syncManager.enqueueQuestEnabled(questId, enabled)
            }
        }
    }

    fun getActiveQuestIds(): Set<String> {
        return _allQuests.value
            .filter { it.isEnabled }
            .map { it.id }
            .toSet()
    }
}
