package com.yanlisdefteri.data.book

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.text.TurkishText
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.BookEntity
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID

sealed interface BookSave {
    data class Saved(
        val book: BookEntity,
    ) : BookSave

    /** Aynı ad Türkçe büyük/küçük harf ve boşluk farkıyla zaten var. */
    data class NameTaken(
        val existing: BookEntity,
    ) : BookSave

    data object NotFound : BookSave
}

interface BookRepository {
    /** Son kullanılan önce. */
    fun observe(): Flow<List<BookEntity>>

    suspend fun add(
        name: String,
        subject: Subject?,
    ): BookSave

    suspend fun update(
        bookId: String,
        name: String,
        subject: Subject?,
    ): BookSave

    /** Sorular silinmez, yalnız kitap bilgisi boşalır. */
    suspend fun delete(bookId: String)

    suspend fun touch(bookId: String)
}

internal class RoomBookRepository(
    private val store: NotebookStore,
    private val settings: SettingsRepository,
) : BookRepository {
    private val books = store.db.books()

    override fun observe(): Flow<List<BookEntity>> = books.observe()

    override suspend fun add(
        name: String,
        subject: Subject?,
    ): BookSave {
        val key = keyOf(name)
        return store.transaction {
            val existing = books.byKey(key)
            if (existing != null) {
                BookSave.NameTaken(existing)
            } else {
                val book = BookEntity(UUID.randomUUID().toString(), name.trim(), key, subject, books.count(), store.now())
                books.insert(book)
                BookSave.Saved(book)
            }
        }
    }

    override suspend fun update(
        bookId: String,
        name: String,
        subject: Subject?,
    ): BookSave {
        val key = keyOf(name)
        return store.transaction {
            val book = books.get(bookId)
            val other = books.byKey(key)?.takeIf { it.id != bookId }
            when {
                book == null -> BookSave.NotFound
                other != null -> BookSave.NameTaken(other)
                else -> BookSave.Saved(book.copy(name = name.trim(), nameKey = key, subject = subject).also { books.update(it) })
            }
        }
    }

    override suspend fun delete(bookId: String) {
        books.delete(bookId)
        settings.updatePreferences { if (it.lastBookId == bookId) it.copy(lastBookId = null) else it }
    }

    override suspend fun touch(bookId: String) = books.touch(bookId, store.now())

    private fun keyOf(name: String): String {
        val key = TurkishText.matchKey(name)
        require(key.isNotEmpty()) { "Kitap adı boş olamaz." }
        return key
    }
}
