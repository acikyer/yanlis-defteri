package com.yanlisdefteri.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val fieldBorder: Color,
    val checkBorder: Color,
    val brand: Color,
    val onBrand: Color,
    val brandDeep: Color,
    val accent: Color,
    val tint: Color,
    val onTint: Color,
    val light: Color,
    val onLight: Color,
    val hero: Color,
    val onHero: Color,
    val danger: Color,
    val dangerFill: Color,
    val onDangerFill: Color,
    val success: Color,
    val successFill: Color,
    val onSuccessFill: Color,
    val highlight: Color,
    val onHighlight: Color,
    val warningSurface: Color,
    val inverse: Color,
    val onInverse: Color,
)

private val Blue = Color(0xFF2436A8)
private val DeepBlue = Color(0xFF17246F)
private val Ink = Color(0xFF151A35)
private val Muted = Color(0xFF565C78)
private val Red = Color(0xFFD3281C)
private val Line = Color(0xFFDADDED)
private val Tint = Color(0xFFEEF0FB)
private val Green = Color(0xFF1A7A49)
private val Yellow = Color(0xFFF5BF1B)

val LightAppColors =
    AppColors(
        background = Color.White,
        surface = Color.White,
        ink = Ink,
        muted = Muted,
        line = Line,
        fieldBorder = Color(0xFF8C93B5),
        checkBorder = Color(0xFF8D93B4),
        brand = Blue,
        onBrand = Color.White,
        brandDeep = DeepBlue,
        accent = Blue,
        tint = Tint,
        onTint = DeepBlue,
        light = Color.White,
        onLight = DeepBlue,
        hero = Blue,
        onHero = Color.White,
        danger = Red,
        dangerFill = Red,
        onDangerFill = Color.White,
        success = Green,
        successFill = Green,
        onSuccessFill = Color.White,
        highlight = Yellow,
        onHighlight = Ink,
        warningSurface = Color(0xFFFDF1CF),
        inverse = Ink,
        onInverse = Color.White,
    )

val DarkAppColors =
    AppColors(
        background = Color(0xFF0E1124),
        surface = Color(0xFF181C36),
        ink = Color(0xFFECEEFB),
        muted = Color(0xFFA9AECB),
        line = Color(0xFF2E3458),
        fieldBorder = Color(0xFF6D749B),
        checkBorder = Color(0xFF7C82A6),
        brand = Color(0xFF4256CF),
        onBrand = Color.White,
        brandDeep = Color(0xFF2A389A),
        accent = Color(0xFFAAB6FF),
        tint = Color(0xFF232A52),
        onTint = Color(0xFFD3D9FF),
        light = Color.White,
        onLight = DeepBlue,
        hero = Color(0xFF1D2A82),
        onHero = Color.White,
        danger = Color(0xFFFF8F85),
        dangerFill = Color(0xFFC4251A),
        onDangerFill = Color.White,
        success = Color(0xFF6FD69F),
        successFill = Green,
        onSuccessFill = Color.White,
        highlight = Yellow,
        onHighlight = Ink,
        warningSurface = Color(0xFF453712),
        inverse = Color(0xFFECEEFB),
        onInverse = Ink,
    )
