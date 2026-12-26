package com.yanlisdefteri.core.notebook

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.text.TurkishText

enum class SearchField { SUBJECT, TOPIC, BOOK, TEST, REASON }

/** [ranges] [text] içindeki vurgulanacak parçalardır. */
data class FieldMatch(
    val field: SearchField,
    val text: String,
    val ranges: List<IntRange>,
)

data class SearchHit(
    val entry: NotebookEntry,
    val matches: List<FieldMatch>,
)

class EntrySearch(
    private val curriculum: Curriculum,
) {
    /** Sorgudaki her sözcük alanlardan birinde geçmelidir. Boş sorgu her kaydı eşleşmesiz döner. */
    fun search(
        entries: List<NotebookEntry>,
        query: String,
    ): List<SearchHit> {
        val words = TurkishText.matchKey(query).split(' ').filter { it.isNotEmpty() }
        return entries.mapNotNull { hit(it, words) }
    }

    private fun hit(
        entry: NotebookEntry,
        words: List<String>,
    ): SearchHit? {
        val fields = fields(entry).map { (field, text) -> Triple(field, text, TurkishText.fold(text)) }
        if (!words.all { word -> fields.any { it.third.contains(word) } }) return null
        val matches =
            fields.mapNotNull { (field, text, folded) ->
                val ranges = ranges(folded, words)
                if (ranges.isEmpty()) null else FieldMatch(field, text, ranges)
            }
        return SearchHit(entry, matches)
    }

    private fun fields(entry: NotebookEntry): List<Pair<SearchField, String>> =
        listOfNotNull(
            entry.subject?.let { SearchField.SUBJECT to it.displayName },
            entry.topicId?.let { curriculum.topic(it) }?.let { SearchField.TOPIC to it.topic.name },
            (SearchField.BOOK to entry.book).takeIf { entry.book.isNotBlank() },
            (SearchField.TEST to entry.test).takeIf { entry.test.isNotBlank() },
            entry.mistakeReason?.let { SearchField.REASON to it.displayName },
        )

    private fun ranges(
        folded: String,
        words: List<String>,
    ): List<IntRange> {
        val found =
            words
                .flatMap { word ->
                    generateSequence(folded.indexOf(word)) { folded.indexOf(word, it + word.length) }
                        .takeWhile { it >= 0 }
                        .map { it until it + word.length }
                        .toList()
                }.sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        for (range in found) {
            val last = merged.lastOrNull()
            if (last != null && range.first <= last.last + 1) {
                merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
            } else {
                merged.add(range)
            }
        }
        return merged
    }
}
