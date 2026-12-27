package com.yanlisdefteri.app.ui.tagging

import java.util.Locale

private val TURKISH = Locale.forLanguageTag("tr-TR")

internal fun isDuplicateBookName(
    name: String,
    books: List<BookOption>,
): Boolean {
    val key = name.trim().lowercase(TURKISH)
    return books.any { it.name.trim().lowercase(TURKISH) == key }
}

internal fun isNewBookName(
    name: String,
    books: List<BookOption>,
): Boolean = name.isNotBlank() && !isDuplicateBookName(name, books)
