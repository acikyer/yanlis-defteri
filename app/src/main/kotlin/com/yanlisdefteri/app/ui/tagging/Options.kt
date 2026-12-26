package com.yanlisdefteri.app.ui.tagging

import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import com.yanlisdefteri.core.model.Subject

data class TopicOption(
    val id: String,
    val name: String,
    val unit: String?,
)

data class BookOption(
    val id: Long,
    val name: String,
    val subject: Subject?,
    val lastUsed: Boolean,
)

enum class MistakeReason(
    @param:StringRes val labelRes: Int,
) {
    KNOWLEDGE(R.string.tagging_reason_knowledge),
    CALCULATION(R.string.tagging_reason_calculation),
    CARELESSNESS(R.string.tagging_reason_carelessness),
    MISREADING(R.string.tagging_reason_misreading),
    TIME(R.string.tagging_reason_time),
}
