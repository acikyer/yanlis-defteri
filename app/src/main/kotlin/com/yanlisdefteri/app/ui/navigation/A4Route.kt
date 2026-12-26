package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

/** Gelen sorular hazırlanan kâğıda eklenir; boş liste sekmeden açılış demektir. */
@Serializable
data class A4Route(
    val questionIds: List<String> = emptyList(),
)
