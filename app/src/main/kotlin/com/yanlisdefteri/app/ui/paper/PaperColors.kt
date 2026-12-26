package com.yanlisdefteri.app.ui.paper

import androidx.compose.ui.graphics.Color

// Kâğıt koyu temada da beyaz ve koyu mürekkeplidir.
private const val INK = 0xFF111111
private const val BORDER = 0xFFB9BFDC
private const val TEXT_BLOCK = 0xFFA9B0D6
private const val PICTURE_BLOCK = 0xFFD5D9F0
private const val CUT = 0xFF6B73A8

internal object PaperColors {
    val paper = Color.White
    val ink = Color(INK)
    val border = Color(BORDER)
    val textBlock = Color(TEXT_BLOCK)
    val pictureBlock = Color(PICTURE_BLOCK)
    val cut = Color(CUT)
}
