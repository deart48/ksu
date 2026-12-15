package com.example.myvoronesh.features.map.models

import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.dost
import org.jetbrains.compose.resources.DrawableResource

data class QuestPoint(
    val id: String,
    val questId: String,
    val title: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val imageRes: DrawableResource = Res.drawable.dost,
    val imageUrl: String? = null,
    val audioUrl: String? = null,
    val shortDescription: String? = null,
    val visitDurationMin: Int = 30,
    val pointsReward: Int = 10,
    val orderIndex: Int = 0,
    val visited: Boolean = false
)
