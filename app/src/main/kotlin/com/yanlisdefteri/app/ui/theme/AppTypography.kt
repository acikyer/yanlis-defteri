package com.yanlisdefteri.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R

val Lexend =
    FontFamily(
        Font(R.font.lexend_regular, FontWeight.Normal),
        Font(R.font.lexend_medium, FontWeight.Medium),
        Font(R.font.lexend_semibold, FontWeight.SemiBold),
        Font(R.font.lexend_bold, FontWeight.Bold),
    )

private fun lexend(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(fontFamily = Lexend, fontSize = size.sp, fontWeight = weight, lineHeight = 1.4.em)

private fun title(size: Int) = lexend(size, FontWeight.Bold).copy(lineHeight = 1.15.em, letterSpacing = (-0.02).em)

val AppTypography =
    Typography(
        displayLarge = title(48),
        displayMedium = title(40),
        displaySmall = title(34),
        headlineLarge = title(28),
        headlineMedium = title(28),
        headlineSmall = title(22),
        titleLarge = lexend(18, FontWeight.SemiBold),
        titleMedium = lexend(16, FontWeight.SemiBold),
        titleSmall = lexend(15, FontWeight.SemiBold),
        bodyLarge = lexend(16),
        bodyMedium = lexend(14),
        bodySmall = lexend(13),
        labelLarge = lexend(16, FontWeight.SemiBold),
        labelMedium = lexend(14),
        labelSmall = lexend(13),
    )
