package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface BookDao {
    @Insert
    suspend fun insert(book: BookEntity)

    @Update
    suspend fun update(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: String): BookEntity?

    @Query("SELECT * FROM books WHERE nameKey = :nameKey")
    suspend fun byKey(nameKey: String): BookEntity?

    @Query("SELECT COUNT(*) FROM books")
    suspend fun count(): Int

    @Query("UPDATE books SET lastUsedAt = :at WHERE id = :id")
    suspend fun touch(
        id: String,
        at: Long,
    )

    @Query("SELECT * FROM books ORDER BY lastUsedAt DESC, rowid DESC")
    fun observe(): Flow<List<BookEntity>>
}
