package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class NotebookRoute(
    val topicId: String? = null,
    val bookName: String? = null,
    val testName: String? = null,
)
