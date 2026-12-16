package com.example.myvoronesh.features.goals.models

import androidx.compose.ui.graphics.Color

data class Goal(
    val id: String,
    val name: String,
    val completed: Int,
    val total: Int,
    val color: Color
)

data class GoalStatistic(
    val label: String,
    val value: String,
    val color: Color
)

data class AchievementItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconName: String,
    val featured: Boolean,
    val unlocked: Boolean,
    val current: Int,
    val target: Int,
    val pointsReward: Int = 0,
    val earnedAt: String? = null
) {
    val progress: Float
        get() = if (target > 0) (current.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
}
