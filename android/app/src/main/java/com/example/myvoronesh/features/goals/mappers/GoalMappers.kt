package com.example.myvoronesh.features.goals.mappers

import androidx.compose.ui.graphics.Color
import com.example.myvoronesh.data.remote.QuestProgressDto
import com.example.myvoronesh.features.goals.models.Goal

fun QuestProgressDto.toGoal(): Goal {
    return Goal(
        id = id,
        name = title,
        completed = completed,
        total = total,
        color = parseHexColor(color)
    )
}

internal fun parseHexColor(hex: String?, fallback: Color = Color(0xFFCCCCCC)): Color {
    if (hex.isNullOrBlank()) return fallback
    val clean = hex.trim().removePrefix("#")
    val argb = when (clean.length) {
        6 -> clean.toLongOrNull(16)?.or(0xFF000000L)
        8 -> clean.toLongOrNull(16)
        else -> null
    } ?: return fallback
    return Color(argb)
}
