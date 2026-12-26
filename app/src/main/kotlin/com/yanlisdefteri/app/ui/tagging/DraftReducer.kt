package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.core.model.Subject

internal fun TaggingGateway.reduce(
    draft: TaggingDraft,
    state: TaggingUiState,
    event: TaggingEvent.Edit,
): TaggingDraft =
    when (event) {
        is TaggingEvent.OpenPage -> draft.copy(page = event.page, pageEdits = TagEdits(), parkedTopics = emptyMap())
        TaggingEvent.ClosePage -> draft.copy(page = TagPage.INFO, pageEdits = TagEdits(), newBookName = null)
        TaggingEvent.ConfirmPage -> draft.confirmed(state.tags, state.info.needsReview)
        is TaggingEvent.SelectSubject -> withSubject(draft, state.tags, event.subject)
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
            onPage(setOf(TagField.SUBJECT, TagField.TOPIC), current.copy(topicId = event.topicId))
        }

        is TaggingEvent.SelectType -> {
            onPage(setOf(TagField.TYPE), current.copy(type = event.type))
        }

        is TaggingEvent.SelectDifficulty -> {
            onPage(setOf(TagField.DIFFICULTY), current.copy(difficulty = event.difficulty))
        }

        is TaggingEvent.ToggleBook -> {
            onPage(setOf(TagField.BOOK), current.copy(bookId = event.bookId.takeIf { it != current.bookId }))
        }

        is TaggingEvent.SetTest -> {
            onPage(setOf(TagField.TEST), current.copy(test = event.test))
        }

        is TaggingEvent.SetQuestionNumber -> {
            onPage(setOf(TagField.QUESTION_NUMBER), current.copy(questionNumber = event.number))
        }

        else -> {
            this
        }
    }

internal fun TaggingDraft.onPage(
    fields: Set<TagField>,
    values: QuestionTags,
): TaggingDraft = copy(pageEdits = pageEdits.with(fields, values))

private fun TaggingDraft.withReason(
    current: QuestionTags,
    reason: MistakeReason,
): TaggingDraft {
    val values = current.copy(mistakeReason = reason.takeIf { it != current.mistakeReason })
    return copy(edits = edits.with(setOf(TagField.MISTAKE_REASON), values))
}

private fun TaggingGateway.withSubject(
    draft: TaggingDraft,
    current: QuestionTags,
    subject: Subject,
): TaggingDraft {
    val left = current.subject?.let { old -> current.topicId?.let { old to it } }
    val parked = if (left == null) draft.parkedTopics else draft.parkedTopics + left
    val topic = current.topicId?.takeIf { id -> topics(subject).any { it.id == id } } ?: parked[subject]
    val fields = if (topic == current.topicId) setOf(TagField.SUBJECT) else setOf(TagField.SUBJECT, TagField.TOPIC)
    return draft.onPage(fields, current.copy(subject = subject, topicId = topic)).copy(parkedTopics = parked)
}

/** "Tamam": sayfadaki değişiklikler taslağa geçer, kontrol bekleyen alanlar onaylanmış sayılır. */
private fun TaggingDraft.confirmed(
    current: QuestionTags,
    needsReview: Set<TagField>,
): TaggingDraft {
    var approved = needsReview intersect page.fields
    // Konu ders olmadan anlamsız; onaylanan konunun dersi de sabitlenir.
    if (TagField.TOPIC in approved) approved = approved + TagField.SUBJECT
    return copy(page = TagPage.INFO, edits = allEdits.with(approved, current), pageEdits = TagEdits())
}
