package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.core.model.Subject

data class TopicOption(
    val id: String,
    val name: String,
    val unit: String?,
)

data class BookOption(
    val id: String,
    val name: String,
    val subject: Subject?,
    val lastUsed: Boolean,
    val colorIndex: Int = 0,
)
