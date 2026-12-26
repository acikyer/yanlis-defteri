package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable
import java.util.UUID

/** Gelen sorular hazırlanan kâğıda eklenir; boş liste sekmeden açılış demektir. */
@Serializable
data class A4Route(
    val questionIds: List<String> = emptyList(),
    // Aynı soruların yeniden gönderilmesi, ekrana geri dönüşten bununla ayrılır.
    val arrivalId: String = UUID.randomUUID().toString(),
)
