package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class A4Route(
    val questionIds: List<String> = emptyList(),
)
