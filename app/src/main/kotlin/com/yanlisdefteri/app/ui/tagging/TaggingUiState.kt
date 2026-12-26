package com.yanlisdefteri.app.ui.tagging

import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import com.yanlisdefteri.core.model.Subject

enum class LoadStatus { LOADING, FAILED, MISSING, READY }

enum class TaggingError(
    @param:StringRes val messageRes: Int,
) {
    SAVE(R.string.tagging_error_save),
    DELETE(R.string.tagging_error_delete),
    SOLUTION(R.string.tagging_error_solution),
    BROKEN_PHOTO(R.string.tagging_error_broken_photo),
    NO_SPACE(R.string.tagging_error_no_space),
    PHOTO_MISSING(R.string.tagging_error_photo_missing),
    GALLERY(R.string.tagging_error_gallery),
    SOLUTION_REMOVE(R.string.tagging_error_solution_remove),
    BOOK(R.string.tagging_error_book),
    SHARE_MISSING(R.string.tagging_error_share_missing),
    SHARE_COPY(R.string.tagging_error_share_copy),
    SHARE_APP(R.string.tagging_error_share_app),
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
    val review: Set<InfoField> = emptySet(),
    val topics: List<TopicOption> = emptyList(),
    val allTopics: Map<Subject, List<TopicOption>> = emptyMap(),
    val topicName: String? = null,
    val books: List<BookOption> = emptyList(),
    val askTeacher: Boolean = false,
    val daysToReview: Long? = null,
    val newBookName: String? = null,
    val dirty: Boolean = false,
    /** Kaydederken geçide yazılacak alanlar. */
    val touched: Set<InfoField> = emptySet(),
    /** Bekleyen çözüm fotoğrafı eklenemedi; yeniden denenebilir ya da vazgeçilebilir. */
    val solutionError: TaggingError? = null,
    val busy: TaggingBusy = TaggingBusy(),
    val error: TaggingError? = null,
    val finished: Boolean = false,
)

/** Geçitten gelen ham veri. */
internal data class Loaded(
    val info: QuestionInfo?,
    val books: List<BookOption>,
    val last: LastBookAndTest?,
    val topics: Map<Subject, List<TopicOption>>,
)
