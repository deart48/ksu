package com.example.myvoronesh

import androidx.compose.ui.graphics.Color
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.data.remote.StatsDto
import com.example.myvoronesh.features.goals.GoalsViewModel
import com.example.myvoronesh.features.goals.models.Goal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AchievementsAndDonutTest {

    @Test
    fun computeAchievements_unlocksExpectedCardsAndComputesProgress() {
        val goals = listOf(
            Goal("architecture", "Архитектура", completed = 3, total = 3, color = QuestPalette.accentFor("architecture", true)),
            Goal("literature", "Литература", completed = 1, total = 2, color = QuestPalette.accentFor("literature", true)),
            Goal("music", "Музыкальный квест", completed = 0, total = 2, color = QuestPalette.accentFor("music", true)),
            Goal("parks", "Парки и скверы", completed = 2, total = 2, color = QuestPalette.accentFor("parks", true)),
            Goal("street_art", "Уличное искусство", completed = 0, total = 1, color = QuestPalette.accentFor("street_art", true)),
            Goal("memory", "Память", completed = 0, total = 2, color = QuestPalette.accentFor("memory", true))
        )
        val stats = StatsDto(
            completedQuests = 2,
            totalQuests = 6,
            visitedPoints = 6,
            totalPoints = 12,
            photosCount = 3,
            questsProgress = emptyList()
        )

        val achievements = GoalsViewModel.computeAchievements(stats, goals)
        assertEquals(10, achievements.size)
        assertEquals(3, achievements.count { it.featured })

        val byId = achievements.associateBy { it.id }
        assertTrue(byId.getValue("first").unlocked)
        assertTrue(byId.getValue("historian").unlocked)
        assertTrue(byId.getValue("explorer").unlocked)
        assertTrue(byId.getValue("photo").unlocked)
        assertTrue(byId.getValue("nature").unlocked)

        assertFalse(byId.getValue("expert").unlocked)
        assertEquals(0.5f, byId.getValue("expert").progress, 0.001f)
        assertFalse(byId.getValue("master").unlocked)
        assertFalse(byId.getValue("book").unlocked)
        assertFalse(byId.getValue("music").unlocked)
        assertFalse(byId.getValue("art").unlocked)
    }

    @Test
    fun questPalette_returnsDistinctHexColorsForDarkAndLight() {
        val archDark = QuestPalette.accentHexFor("architecture", isDark = true)
        val archLight = QuestPalette.accentHexFor("architecture", isDark = false)
        assertTrue(archDark.startsWith("#"))
        assertTrue(archLight.startsWith("#"))
        assertTrue(archDark != archLight)
        assertEquals(Color(0xFFFF9898), QuestPalette.accentFor("architecture", isDark = true))
    }
}
