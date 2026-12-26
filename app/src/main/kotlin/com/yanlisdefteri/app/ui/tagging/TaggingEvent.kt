package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject

sealed interface TaggingEvent {
    /** Yalnız kaydedilmemiş taslağı değiştirenler. */
    sealed interface Edit : TaggingEvent

    /** Geçide giden ya da yüklemeyi yenileyenler. */
    sealed interface Command : TaggingEvent

    data class OpenPage(
        val page: TagPage,
    ) : Edit

    data object ClosePage : Edit

    data object ConfirmPage : Edit

    data class SelectSubject(
        val subject: Subject,
    ) : Edit

    data class SelectTopic(
        val topicId: String,
    ) : Edit

    data class SelectType(
        val type: QuestionKind,
    ) : Edit

    data class SelectDifficulty(
        val difficulty: Difficulty,
    ) : Edit

    data class ToggleBook(
        val bookId: String,
    ) : Edit

    data class SetTest(
        val test: String,
    ) : Edit

    data class SetQuestionNumber(
        val number: String,
    ) : Edit

    data class ToggleReason(
        val reason: MistakeReason,
    ) : Edit

    data object ToggleAskTeacher : Edit

    /** null pencereyi kapatır. */
    data class SetNewBookName(
        val name: String?,
    ) : Edit

    /** Paylaşma ekranın işidir, yalnız sonucu bildirilir; null önceki hatayı siler. */
    data class ShareResult(
        val error: TaggingError?,
    ) : TaggingEvent

    data object Retry : Command

    data object AddBook : Command

    data object Save : Command

    data object Delete : Command

    data class AttachSolution(
        val source: SolutionSource,
    ) : Command

    data object RemoveSolution : Command

    data object RetrySolution : Command

    data object DropSolution : Command
}
