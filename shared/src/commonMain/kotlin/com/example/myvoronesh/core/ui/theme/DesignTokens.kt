package com.example.myvoronesh.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ColorTokens(
    val bg: Color,
    val bg2: Color,
    val card: Color,
    val card2: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    val yellow: Color,
    val onYellow: Color,
    val glow: Color,
    val nav: Color,
    val input: Color,
    val danger: Color,
    val dangerBg: Color,
    val dangerBorder: Color,
    val success: Color,
    val isDark: Boolean
)

val DarkColorTokens = ColorTokens(
    bg = Color(0xFF0E0F12),
    bg2 = Color(0xFF14161B),
    card = Color(0xFF1A1C21),
    card2 = Color(0xFF22252C),
    line = Color.White.copy(alpha = 0.08f),
    lineStrong = Color.White.copy(alpha = 0.16f),
    text = Color(0xFFF6F3EA),
    muted = Color(0xFFF6F3EA).copy(alpha = 0.64f),
    faint = Color(0xFFF6F3EA).copy(alpha = 0.38f),
    yellow = Color(0xFFFFEA5C),
    onYellow = Color(0xFF1C1B1F),
    glow = Color(0xFFFFEA5C).copy(alpha = 0.22f),
    nav = Color(0xFF0E0F12).copy(alpha = 0.94f),
    input = Color(0xFF101218),
    danger = Color(0xFFFF9B9B),
    dangerBg = Color(0xFFD93025).copy(alpha = 0.14f),
    dangerBorder = Color(0xFFD93025).copy(alpha = 0.34f),
    success = Color(0xFFA8FFA6),
    isDark = true
)

val LightColorTokens = ColorTokens(
    bg = Color(0xFFF3EBDD),
    bg2 = Color(0xFFE7DECE),
    card = Color(0xFFFFFDF8),
    card2 = Color(0xFFF6F0E4),
    line = Color(0xFF1C1B1F).copy(alpha = 0.10f),
    lineStrong = Color(0xFF1C1B1F).copy(alpha = 0.18f),
    text = Color(0xFF1C1B1F),
    muted = Color(0xFF1C1B1F).copy(alpha = 0.64f),
    faint = Color(0xFF1C1B1F).copy(alpha = 0.38f),
    yellow = Color(0xFFFFEA5C),
    onYellow = Color(0xFF1C1B1F),
    glow = Color(0xFFFFD63C).copy(alpha = 0.55f),
    nav = Color(0xFFFFFDF8).copy(alpha = 0.94f),
    input = Color(0xFFFFFFFF),
    danger = Color(0xFF9D1C1C),
    dangerBg = Color(0xFF9D1C1C).copy(alpha = 0.08f),
    dangerBorder = Color(0xFF9D1C1C).copy(alpha = 0.28f),
    success = Color(0xFF2F8A3A),
    isDark = false
)

val LocalColorTokens = staticCompositionLocalOf { DarkColorTokens }

object QuestPalette {
    fun accentFor(questId: String, isDark: Boolean, fallbackHex: String? = null): Color {
        return when (questId.lowercase()) {
            "architecture" -> if (isDark) Color(0xFFFF9898) else Color(0xFFE15B5B)
            "literature", "literary" -> if (isDark) Color(0xFFDDA8FF) else Color(0xFFB56AE0)
            "memory" -> if (isDark) Color(0xFFF0A3A3) else Color(0xFF8B0000)
            "music" -> if (isDark) Color(0xFFFFD188) else Color(0xFFC8881E)
            "parks" -> if (isDark) Color(0xFFA8FFA6) else Color(0xFF2F8A3A)
            "street_art" -> if (isDark) Color(0xFFD2B3FF) else Color(0xFF4B0082)
            else -> parseHexOrNull(fallbackHex)
                ?: if (isDark) DarkColorTokens.yellow else Color(0xFFC8881E)
        }
    }

    fun accentHexFor(questId: String, isDark: Boolean): String {
        return when (questId.lowercase()) {
            "architecture" -> if (isDark) "#FF9898" else "#E15B5B"
            "literature", "literary" -> if (isDark) "#DDA8FF" else "#B56AE0"
            "memory" -> if (isDark) "#F0A3A3" else "#8B0000"
            "music" -> if (isDark) "#FFD188" else "#C8881E"
            "parks" -> if (isDark) "#A8FFA6" else "#2F8A3A"
            "street_art" -> if (isDark) "#D2B3FF" else "#4B0082"
            else -> if (isDark) "#FFEA5C" else "#C8881E"
        }
    }

    fun parseHexOrNull(hex: String?): Color? {
        if (hex.isNullOrBlank()) return null
        val clean = hex.trim().removePrefix("#")
        val argb = when (clean.length) {
            6 -> clean.toLongOrNull(16)?.or(0xFF000000L)
            8 -> clean.toLongOrNull(16)
            else -> null
        } ?: return null
        return Color(argb)
    }
}

val MyVoroneshShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object MyVoroneshTheme {
    val colors: ColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalColorTokens.current
}

@Composable
fun MyVoroneshDesignTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val tokens = if (darkTheme) DarkColorTokens else LightColorTokens
    val typography = rememberMyVoroneshTypography()

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = tokens.yellow,
            onPrimary = tokens.onYellow,
            background = tokens.bg,
            onBackground = tokens.text,
            surface = tokens.card,
            onSurface = tokens.text,
            surfaceVariant = tokens.card2,
            onSurfaceVariant = tokens.muted,
            outline = tokens.line,
            error = tokens.danger,
            onError = tokens.onYellow
        )
    } else {
        lightColorScheme(
            primary = tokens.yellow,
            onPrimary = tokens.onYellow,
            background = tokens.bg,
            onBackground = tokens.text,
            surface = tokens.card,
            onSurface = tokens.text,
            surfaceVariant = tokens.card2,
            onSurfaceVariant = tokens.muted,
            outline = tokens.line,
            error = tokens.danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalColorTokens provides tokens) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = typography,
            shapes = MyVoroneshShapes,
            content = content
        )
    }
}
