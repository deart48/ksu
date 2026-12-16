package com.example.myvoronesh.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.bodoni_titul
import myvoronesh.shared.generated.resources.golos_text_bold
import myvoronesh.shared.generated.resources.golos_text_medium
import myvoronesh.shared.generated.resources.golos_text_regular
import myvoronesh.shared.generated.resources.golos_text_semibold
import org.jetbrains.compose.resources.Font

@Composable
fun rememberBodoniTitulFontFamily(): FontFamily {
    val bodoni = Font(Res.font.bodoni_titul, FontWeight.Normal)
    return remember(bodoni) { FontFamily(bodoni) }
}

@Composable
fun rememberGolosTextFontFamily(): FontFamily {
    val regular = Font(Res.font.golos_text_regular, FontWeight.Normal)
    val medium = Font(Res.font.golos_text_medium, FontWeight.Medium)
    val semiBold = Font(Res.font.golos_text_semibold, FontWeight.SemiBold)
    val bold = Font(Res.font.golos_text_bold, FontWeight.Bold)
    return remember(regular, medium, semiBold, bold) {
        FontFamily(regular, medium, semiBold, bold)
    }
}

@Composable
fun rememberMyVoroneshTypography(): Typography {
    val display = rememberBodoniTitulFontFamily()
    val body = rememberGolosTextFontFamily()

    return remember(display, body) {
        Typography(
            displayLarge = TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Normal,
                fontSize = 40.sp,
                lineHeight = 40.sp,
                letterSpacing = (-0.8).sp
            ),
            headlineLarge = TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Normal,
                fontSize = 32.sp,
                lineHeight = 35.sp,
                letterSpacing = (-0.5).sp
            ),
            headlineMedium = TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Normal,
                fontSize = 24.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.3).sp
            ),
            titleLarge = TextStyle(
                fontFamily = body,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 24.sp
            ),
            titleMedium = TextStyle(
                fontFamily = body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                lineHeight = 22.sp
            ),
            bodyLarge = TextStyle(
                fontFamily = body,
                fontWeight = FontWeight.Normal,
                fontSize = 14.5.sp,
                lineHeight = 22.sp
            ),
            bodyMedium = TextStyle(
                fontFamily = body,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                lineHeight = 19.sp
            ),
            labelLarge = TextStyle(
                fontFamily = body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 18.sp
            ),
            labelMedium = TextStyle(
                fontFamily = body,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp
            ),
            labelSmall = TextStyle(
                fontFamily = body,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.8.sp
            )
        )
    }
}
