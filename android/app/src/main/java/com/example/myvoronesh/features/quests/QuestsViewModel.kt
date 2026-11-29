package com.example.myvoronesh.features.quests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.features.quests.models.Quest
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class QuestsViewModel(
    private val questsRepository: QuestsRepository
) : ViewModel() {

    val allQuests: StateFlow<List<Quest>> = questsRepository.allQuests
    val selectedQuestIds: StateFlow<Set<String>> = questsRepository.selectedQuestIds

    val questsForDialog: StateFlow<List<Quest>> = combine(allQuests, selectedQuestIds) { quests, selectedIds ->
        quests.filter { selectedIds.contains(it.id) }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    init {
        loadQuests()
    }

    private fun loadQuests() {
        viewModelScope.launch {
            questsRepository.loadQuests()
        }
    }

    fun toggleQuestSelection(questId: String) {
        viewModelScope.launch {
            questsRepository.toggleQuestSelection(questId)
        }
    }

    fun isQuestSelected(questId: String): Boolean {
        return questsRepository.isQuestSelected(questId)
    }

    fun toggleQuestInDialog(questId: String, enabled: Boolean) {
        viewModelScope.launch {
            questsRepository.setQuestEnabled(questId, enabled)
        }
    }
}
