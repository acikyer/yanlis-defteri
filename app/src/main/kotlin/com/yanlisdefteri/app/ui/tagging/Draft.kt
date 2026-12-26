package com.yanlisdefteri.app.ui.tagging

import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.core.model.Subject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val DRAFT_KEY = "tagging_draft"

internal fun decodeDraft(json: String): TaggingDraft = if (json.isEmpty()) TaggingDraft() else Json.decodeFromString(json)

internal fun SavedStateHandle.draft(): TaggingDraft = decodeDraft(get<String>(DRAFT_KEY).orEmpty())

/** Süreç ölümüne dayanması için taslak metin olarak saklanır. */
internal fun SavedStateHandle.put(draft: TaggingDraft) {
    set(DRAFT_KEY, Json.encodeToString(draft))
}

enum class TagPage(
    val fields: Set<InfoField>,
) {
    INFO(emptySet()),
    LESSON(setOf(InfoField.SUBJECT, InfoField.TOPIC, InfoField.TYPE, InfoField.DIFFICULTY)),
    BOOK(setOf(InfoField.BOOK, InfoField.TEST, InfoField.QUESTION_NUMBER)),
}

/** Yalnız kullanıcının dokunduğu alanlar; dışarıdan gelen etiket diğerlerinde görünmeye devam eder. */
@Serializable
data class TagEdits(
    val touched: Set<InfoField> = emptySet(),
    val values: QuestionTags = QuestionTags(),
) {
    fun applyTo(base: QuestionTags): QuestionTags = base.copyFields(values, touched)

    fun with(
        fields: Set<InfoField>,
        source: QuestionTags,
    ): TagEdits = TagEdits(touched + fields, values.copyFields(source, fields))

    fun merge(other: TagEdits): TagEdits = with(other.touched, other.values)
}

@Serializable
data class TaggingDraft(
    val page: TagPage = TagPage.INFO,
    val edits: TagEdits = TagEdits(),
    val pageEdits: TagEdits = TagEdits(),
    val askTeacher: Boolean? = null,
    val newBookName: String? = null,
    /** Açık sayfada ders değiştirilince bırakılan konular; derse dönülünce geri gelir. */
    val parkedTopics: Map<Subject, String> = emptyMap(),
) {
    val allEdits: TagEdits get() = edits.merge(pageEdits)

    /** Soru henüz okunamadıysa kaybedilecek bir giriş olup olmadığı yalnız taslaktan bilinir. */
    val hasInput: Boolean get() = allEdits.touched.isNotEmpty() || askTeacher != null
}

private fun QuestionTags.copyFields(
    source: QuestionTags,
    fields: Set<InfoField>,
): QuestionTags =
    fields.fold(this) { tags, field ->
        when (field) {
            InfoField.SUBJECT -> tags.copy(subject = source.subject)
            InfoField.TOPIC -> tags.copy(topicId = source.topicId)
            InfoField.TYPE -> tags.copy(type = source.type)
            InfoField.DIFFICULTY -> tags.copy(difficulty = source.difficulty)
            InfoField.BOOK -> tags.copy(bookId = source.bookId)
            InfoField.TEST -> tags.copy(test = source.test)
            InfoField.QUESTION_NUMBER -> tags.copy(questionNumber = source.questionNumber)
            InfoField.MISTAKE_REASON -> tags.copy(mistakeReason = source.mistakeReason)
        }
    }
