package com.yanlisdefteri.core

import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import java.time.LocalDate

fun day(text: String): LocalDate = LocalDate.parse(text)

fun entry(
    id: String,
    created: String = "2026-12-21",
    subject: Subject? = Subject.MATH,
    topic: String? = "mat.ucgenler",
    book: String = "",
    test: String = "",
    reason: MistakeReason? = null,
    learned: Boolean = false,
) = NotebookEntry(id, day(created), subject, topic, book, test, reason, learned)
