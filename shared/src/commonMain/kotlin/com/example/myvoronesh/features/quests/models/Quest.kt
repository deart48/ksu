package com.example.myvoronesh.features.quests.models

import org.jetbrains.compose.resources.DrawableResource

data class Quest(
    val id: String,
    val title: String,
    val isEnabled: Boolean,
    val imageRes: DrawableResource,
    val description: String = "",
    val difficulty: String = "medium",
    val estimatedTimeMinutes: Int = 60,
    val totalPoints: Int = 0,
    val completedPoints: Int = 0,
    val imageUrl: String? = null
)
