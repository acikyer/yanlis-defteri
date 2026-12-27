package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject

internal fun reduce(
    draft: TaggingDraft,
    state: TaggingUiState,
    event: TaggingEvent.Edit,
): TaggingDraft =
    when (event) {
        is TaggingEvent.OpenPage -> draft.copy(page = event.page, pageEdits = TagEdits(), parkedTopics = emptyMap())
        TaggingEvent.ClosePage -> draft.copy(page = TagPage.INFO, pageEdits = TagEdits(), newBookName = null)
        TaggingEvent.ConfirmPage -> draft.confirmed(state.tags, state.info.needsReview)
        is TaggingEvent.SelectSubject -> withSubject(draft, state, event.subject)
        is TaggingEvent.ToggleReason -> draft.withReason(state.tags, event.reason)
        TaggingEvent.ToggleAskTeacher -> draft.copy(askTeacher = !state.askTeacher)
        is TaggingEvent.SetNewBookName -> draft.copy(newBookName = event.name)
        else -> draft.editedOnPage(state.tags, event)
    }

private fun TaggingDraft.editedOnPage(
    current: QuestionTags,
    event: TaggingEvent.Edit,
): TaggingDraft =
    when (event) {
        // Konu seçmek dersi de sabitler; sonradan gelen başka ders konuyu geçersiz kılmasın.
        is TaggingEvent.SelectTopic -> {
            onPage(setOf(InfoField.SUBJECT, InfoField.TOPIC), current.copy(topicId = event.topicId))
        }

        is TaggingEvent.SelectType -> {
            onPage(setOf(InfoField.TYPE), current.copy(type = event.type))
        }

        is TaggingEvent.SelectDifficulty -> {
            onPage(setOf(InfoField.DIFFICULTY), current.copy(difficulty = event.difficulty))
        }

        is TaggingEvent.ToggleBook -> {
            onPage(setOf(InfoField.BOOK), current.copy(bookId = event.bookId.takeIf { it != current.bookId }))
        }

        is TaggingEvent.SetTest -> {
            onPage(setOf(InfoField.TEST), current.copy(test = event.test))
        }

        is TaggingEvent.SetQuestionNumber -> {
            onPage(setOf(InfoField.QUESTION_NUMBER), current.copy(questionNumber = event.number))
        }

        else -> {
            this
        }
    }

internal fun TaggingDraft.onPage(
    fields: Set<InfoField>,
    values: QuestionTags,
): TaggingDraft = copy(pageEdits = pageEdits.with(fields, values))

private fun TaggingDraft.withReason(
    current: QuestionTags,
    reason: MistakeReason,
): TaggingDraft {
    val values = current.copy(mistakeReason = reason.takeIf { it != current.mistakeReason })
    return copy(edits = edits.with(setOf(InfoField.MISTAKE_REASON), values))
}

private fun withSubject(
    draft: TaggingDraft,
    state: TaggingUiState,
    subject: Subject,
): TaggingDraft {
    val current = state.tags
    val left = current.subject?.let { old -> current.topicId?.let { old to it } }
    val parked = if (left == null) draft.parkedTopics else draft.parkedTopics + left
    val topic = current.topicId?.takeIf { id -> state.allTopics[subject].orEmpty().any { it.id == id } } ?: parked[subject]
    val fields = if (topic == current.topicId) setOf(InfoField.SUBJECT) else setOf(InfoField.SUBJECT, InfoField.TOPIC)
    return draft.onPage(fields, current.copy(subject = subject, topicId = topic)).copy(parkedTopics = parked)
}

/** "Tamam": sayfadaki değişiklikler taslağa geçer, kontrol bekleyen alanlar onaylanmış sayılır. */
private fun TaggingDraft.confirmed(
    current: QuestionTags,
    needsReview: Set<InfoField>,
): TaggingDraft {
    var approved = needsReview intersect page.fields
    // Konu ders olmadan anlamsız; onaylanan konunun dersi de sabitlenir.
    if (InfoField.TOPIC in approved) approved = approved + InfoField.SUBJECT
    return copy(page = TagPage.INFO, edits = allEdits.with(approved, current), pageEdits = TagEdits())
}
