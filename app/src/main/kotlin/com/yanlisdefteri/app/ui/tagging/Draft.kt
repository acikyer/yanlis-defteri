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
    val fields: Set<TagField>,
) {
    INFO(emptySet()),
    LESSON(setOf(TagField.SUBJECT, TagField.TOPIC, TagField.TYPE, TagField.DIFFICULTY)),
    BOOK(setOf(TagField.BOOK, TagField.TEST, TagField.QUESTION_NUMBER)),
}

/** Yalnız kullanıcının dokunduğu alanlar; dışarıdan gelen etiket diğerlerinde görünmeye devam eder. */
@Serializable
data class TagEdits(
    val touched: Set<TagField> = emptySet(),
    val values: QuestionTags = QuestionTags(),
) {
    fun applyTo(base: QuestionTags): QuestionTags = base.copyFields(values, touched)

    fun with(
        fields: Set<TagField>,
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
    fields: Set<TagField>,
): QuestionTags =
    fields.fold(this) { tags, field ->
        when (field) {
            TagField.SUBJECT -> tags.copy(subject = source.subject)
            TagField.TOPIC -> tags.copy(topicId = source.topicId)
            TagField.TYPE -> tags.copy(type = source.type)
            TagField.DIFFICULTY -> tags.copy(difficulty = source.difficulty)
            TagField.BOOK -> tags.copy(bookId = source.bookId)
            TagField.TEST -> tags.copy(test = source.test)
            TagField.QUESTION_NUMBER -> tags.copy(questionNumber = source.questionNumber)
            TagField.MISTAKE_REASON -> tags.copy(mistakeReason = source.mistakeReason)
        }
    }
