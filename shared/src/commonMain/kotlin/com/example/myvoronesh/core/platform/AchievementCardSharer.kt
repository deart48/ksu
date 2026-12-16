package com.example.myvoronesh.core.platform

import androidx.compose.runtime.Composable

data class AchievementShareCardData(
    val id: String,
    val title: String,
    val subtitle: String,
    val progressLabel: String,
    val unlocked: Boolean,
    val explorerName: String,
    val streakDays: Int,
    val pointsReward: Int,
    val unlockedBadgeLabel: String,
    val streakBadgeLabel: String,
    val rewardBadgeLabel: String,
    val chooserTitle: String,
    val shareMessage: String
)

@Composable
expect fun rememberAchievementCardSharer(): (AchievementShareCardData) -> Boolean
