package com.example.myvoronesh.features.goals.mappers

import androidx.compose.ui.graphics.Color
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.data.remote.QuestProgressDto
import com.example.myvoronesh.features.goals.models.Goal

fun QuestProgressDto.toGoal(isDark: Boolean = true): Goal {
    return Goal(
        id = id,
        name = title,
        completed = completed,
        total = total,
        color = QuestPalette.accentFor(id, isDark = isDark, fallbackHex = color)
    )
}

internal fun parseHexColor(hex: String?, fallback: Color = Color(0xFFCCCCCC)): Color {
    return QuestPalette.parseHexOrNull(hex) ?: fallback
}
