package com.yanlisdefteri.app.scan

import java.io.File
import java.time.LocalDate

data class ScannedQuestion(
    val id: Long,
    val title: String,
    val source: String,
    val addedOn: LocalDate,
    val image: File,
)

/** Karekodla bulunan soru ve tekrar sonucu; kayıt başka telefondaysa soru bulunmaz. */
interface ScannedQuestions {
    suspend fun find(id: Long): ScannedQuestion?

    suspend fun record(
        id: Long,
        solved: Boolean,
    )
}
