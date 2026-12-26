package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.notebook.EntrySearch
import com.yanlisdefteri.core.notebook.FieldMatch
import com.yanlisdefteri.core.text.TurkishText

data class NotebookHit(
    val question: NotebookQuestion,
    val matches: List<FieldMatch>,
)

/** Boş sorgu sonuç vermez; sorular verilen sırayla döner. */
fun searchNotebook(
    questions: List<NotebookQuestion>,
    curriculum: Curriculum,
    query: String,
): List<NotebookHit> {
    if (TurkishText.matchKey(query).isEmpty()) return emptyList()
    val byId = questions.associateBy { it.id }
    return EntrySearch(curriculum)
        .search(questions.map { it.entry }, query)
        .mapNotNull { hit -> byId[hit.entry.id]?.let { NotebookHit(it, hit.matches) } }
}
