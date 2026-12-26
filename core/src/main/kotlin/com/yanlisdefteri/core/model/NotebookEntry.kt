package com.yanlisdefteri.core.model

import java.time.LocalDate

/** Süzme, arama, istatistik ve karne hesaplarının gördüğü defter kaydı. */
data class NotebookEntry(
    val id: String,
    val createdOn: LocalDate,
    val subject: Subject?,
    val topicId: String?,
    val book: String = "",
    val test: String = "",
    val mistakeReason: MistakeReason? = null,
    val learned: Boolean = false,
)

data class ReviewEvent(
    val entryId: String,
    val date: LocalDate,
    val solved: Boolean,
)
