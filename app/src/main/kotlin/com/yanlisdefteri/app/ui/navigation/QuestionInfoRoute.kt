package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class QuestionInfoRoute(
    val questionId: String,
    val openLesson: Boolean = false,
)
