package com.example.myvoronesh.features.quests

import com.example.myvoronesh.R
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.SetQuestEnabledRequest
import com.example.myvoronesh.features.quests.models.Quest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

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
                    imageRes = getImageRes(dto.id)
                )
            }

            _selectedQuestIds.value = questDtos
                .filter { it.isSelected == 1 }
                .map { it.id }
                .toSet()
        } catch (e: Exception) {
            e.printStackTrace()
            if (_allQuests.value.isEmpty()) {
                loadLocalQuests()
            }
        }
    }

    private fun loadLocalQuests() {
        _allQuests.value = listOf(
            Quest("literature", "Литература", false, R.drawable.vor),
            Quest("architecture", "Архитектура", false, R.drawable.vor2),
            Quest("parks", "Парки и скверы", false, R.drawable.vor3),
            Quest("street_art", "Уличное искусство", false, R.drawable.vor4),
            Quest("music", "Музыкальный квест", false, R.drawable.vor5),
            Quest("literary", "Литературный квест", false, R.drawable.vor6)
        )
    }

    private fun getImageRes(questId: String): Int {
        return when (questId) {
            "literature" -> R.drawable.vor
            "architecture" -> R.drawable.vor2
            "parks" -> R.drawable.vor3
            "street_art" -> R.drawable.vor4
            "music" -> R.drawable.vor5
            "literary" -> R.drawable.vor6
            else -> R.drawable.vor
        }
    }

    suspend fun toggleQuestSelection(questId: String) {
        try {
            val response = apiService.toggleQuest(questId)
            if (response.success) {
                loadQuests()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            val current = _selectedQuestIds.value
            _selectedQuestIds.value = if (questId in current) {
                current - questId
            } else {
                current + questId
            }
        }
    }

    fun isQuestSelected(questId: String): Boolean {
        return _selectedQuestIds.value.contains(questId)
    }

    suspend fun setQuestEnabled(questId: String, enabled: Boolean) {
        try {
            apiService.setQuestEnabled(
                questId = questId,
                request = SetQuestEnabledRequest(enabled = enabled)
            )
        } catch (e: Exception) {
            e.printStackTrace()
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
