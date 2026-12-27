package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class DuplicateRoute(
    val questionId: String,
    val savedQuestion: Boolean = false,
)
