package com.example.myvoronesh.features.quests

import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.SetQuestEnabledRequest
import com.example.myvoronesh.features.quests.models.Quest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.vor
import myvoronesh.shared.generated.resources.vor2
import myvoronesh.shared.generated.resources.vor3
import myvoronesh.shared.generated.resources.vor4
import myvoronesh.shared.generated.resources.vor5
import myvoronesh.shared.generated.resources.vor6
import org.jetbrains.compose.resources.DrawableResource

class QuestsRepository(
    private val apiService: ApiService
) {

    private val _allQuests = MutableStateFlow<List<Quest>>(emptyList())
    val allQuests: StateFlow<List<Quest>> = _allQuests

    private val _selectedQuestIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedQuestIds: StateFlow<Set<String>> = _selectedQuestIds

    suspend fun loadQuests() {
        try {
            val questDtos = apiService.getQuests()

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
        } catch (_: Exception) {
            if (_allQuests.value.isEmpty()) {
                loadLocalQuests()
            }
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
        try {
            val response = apiService.toggleQuest(questId)
            if (response.success) {
                loadQuests()
            }
        } catch (_: Exception) {
            val current = _selectedQuestIds.value
            _selectedQuestIds.value = if (questId in current) {
                current - questId
            } else {
                current + questId
            }
        }
    }

    fun isQuestSelected(questId: String): Boolean = _selectedQuestIds.value.contains(questId)

    suspend fun setQuestEnabled(questId: String, enabled: Boolean) {
        try {
            apiService.setQuestEnabled(
                questId = questId,
                request = SetQuestEnabledRequest(enabled = enabled)
            )
        } catch (_: Exception) {
            // Keep optimistic update below
        }

        _allQuests.value = _allQuests.value.map { quest ->
            if (quest.id == questId) quest.copy(isEnabled = enabled) else quest
        }
    }

    fun getActiveQuestIds(): Set<String> {
        return _allQuests.value
            .filter { it.isEnabled }
            .map { it.id }
            .toSet()
    }
}
