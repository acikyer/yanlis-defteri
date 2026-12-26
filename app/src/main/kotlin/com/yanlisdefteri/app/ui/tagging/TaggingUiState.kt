package com.yanlisdefteri.app.ui.tagging

import androidx.annotation.StringRes
import com.yanlisdefteri.app.R

enum class LoadStatus { LOADING, FAILED, MISSING, READY }

enum class TaggingError(
    @param:StringRes val messageRes: Int,
) {
    SAVE(R.string.tagging_error_save),
    DELETE(R.string.tagging_error_delete),
    SOLUTION(R.string.tagging_error_solution),
    BOOK(R.string.tagging_error_book),
}

data class TaggingBusy(
    val saving: Boolean = false,
    val deleting: Boolean = false,
    val solution: Boolean = false,
    val book: Boolean = false,
) {
    /** Ekran kapanırsa yarıda kalacak bir yazma sürüyor. */
    val writing: Boolean get() = saving || deleting || solution || book
}

data class TaggingUiState(
    val status: LoadStatus = LoadStatus.LOADING,
    val info: QuestionInfo = QuestionInfo(),
    val page: TagPage = TagPage.INFO,
    val tags: QuestionTags = QuestionTags(),
    val review: Set<TagField> = emptySet(),
    val topics: List<TopicOption> = emptyList(),
    val topicName: String? = null,
    val books: List<BookOption> = emptyList(),
    val askTeacher: Boolean = false,
    val daysToReview: Long? = null,
    val newBookName: String? = null,
    val dirty: Boolean = false,
    val busy: TaggingBusy = TaggingBusy(),
    val error: TaggingError? = null,
    val finished: Boolean = false,
)

/** Geçitten gelen ham veri. */
internal data class Loaded(
    val info: QuestionInfo?,
    val books: List<BookOption>,
    val last: LastBookAndTest?,
)
