package com.yanlisdefteri.app.ui.tagging

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Kullanıcı düzenlemeleri uygulanmadan önceki etiketler; yeni soruda son kitap ve test hazır gelir. */
private fun Loaded.baseTags(info: QuestionInfo): QuestionTags {
    val tags = info.tags
    val empty = tags.bookId == null && tags.test.isBlank()
    if (!info.isNew || !empty || last == null) return tags
    return tags.copy(bookId = last.bookId, test = last.test)
}

/** Başka dersin konusu hiçbir zaman gösterilmez ya da kaydedilmez. */
private fun TaggingGateway.consistent(tags: QuestionTags): QuestionTags {
    val valid = tags.subject?.let { subject -> topics(subject).any { it.id == tags.topicId } } == true
    return if (valid) tags else tags.copy(topicId = null)
}

internal fun TaggingGateway.uiState(
    loaded: Loaded,
    draft: TaggingDraft,
    today: LocalDate,
): TaggingUiState {
    val info = loaded.info ?: return TaggingUiState(status = LoadStatus.MISSING)
    val base = loaded.baseTags(info)
    val tags = consistent(draft.allEdits.applyTo(base))
    val askTeacher = draft.askTeacher ?: info.askTeacher
    val topics = tags.subject?.let { topics(it) }.orEmpty()
    val prefilled = if (base == info.tags) emptySet() else setOf(TagField.BOOK, TagField.TEST)
    var touched = draft.allEdits.touched + prefilled
    // Ders değişince geçersiz kalan kayıtlı konu da silinsin.
    if (TagField.SUBJECT in touched && info.tags.topicId != tags.topicId) touched = touched + TagField.TOPIC
    val approved = info.needsReview intersect draft.edits.touched
    val changed = consistent(draft.edits.applyTo(base)) != consistent(base) || askTeacher != info.askTeacher
    val next = info.reviewStatus as? ReviewStatus.NextReview
    return TaggingUiState(
        status = LoadStatus.READY,
        info = info,
        page = draft.page,
        tags = tags,
        review = info.needsReview - draft.allEdits.touched,
        topics = topics,
        topicName = topics.firstOrNull { it.id == tags.topicId }?.name,
        books = loaded.books,
        askTeacher = askTeacher,
        daysToReview = next?.let { ChronoUnit.DAYS.between(today, it.date) },
        newBookName = draft.newBookName,
        dirty = changed || approved.isNotEmpty(),
        touched = touched,
    )
}
