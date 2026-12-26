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
private fun Loaded.consistent(tags: QuestionTags): QuestionTags {
    val valid = tags.subject?.let { subject -> topics[subject].orEmpty().any { it.id == tags.topicId } } == true
    return if (valid) tags else tags.copy(topicId = null)
}

internal fun uiState(
    loaded: Loaded,
    draft: TaggingDraft,
    today: LocalDate,
): TaggingUiState {
    val info = loaded.info ?: return TaggingUiState(status = LoadStatus.MISSING)
    val base = loaded.baseTags(info)
    val tags = loaded.consistent(draft.allEdits.applyTo(base))
    val askTeacher = draft.askTeacher ?: info.askTeacher
    val topics = loaded.topics[tags.subject].orEmpty()
    val prefilled = if (base == info.tags) emptySet() else setOf(InfoField.BOOK, InfoField.TEST)
    var touched = draft.allEdits.touched + prefilled
    // Ders değişince geçersiz kalan kayıtlı konu da silinsin.
    if (InfoField.SUBJECT in touched && info.tags.topicId != tags.topicId) touched = touched + InfoField.TOPIC
    val approved = info.needsReview intersect draft.edits.touched
    val edited = loaded.consistent(draft.edits.applyTo(base))
    val changed = edited != loaded.consistent(base) || askTeacher != info.askTeacher
    val next = info.reviewStatus as? ReviewStatus.NextReview
    return TaggingUiState(
        status = LoadStatus.READY,
        info = info,
        page = draft.page,
        tags = tags,
        review = info.needsReview - draft.allEdits.touched,
        topics = topics,
        allTopics = loaded.topics,
        topicName = topics.firstOrNull { it.id == tags.topicId }?.name,
        books = loaded.books,
        askTeacher = askTeacher,
        daysToReview = next?.let { ChronoUnit.DAYS.between(today, it.date) },
        newBookName = draft.newBookName,
        dirty = changed || approved.isNotEmpty(),
        touched = touched,
    )
}
