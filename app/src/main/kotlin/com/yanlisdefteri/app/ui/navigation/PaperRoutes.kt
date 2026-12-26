package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object PaperSettingsRoute

/** Dolu liste hazırlanan kâğıda dokunmadan yalnız o soruları önizler (öğretmene sor). */
@Serializable
data class PaperPreviewRoute(
    val questionIds: List<String> = emptyList(),
)
