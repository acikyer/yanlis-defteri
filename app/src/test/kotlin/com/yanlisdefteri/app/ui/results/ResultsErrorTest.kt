package com.yanlisdefteri.app.ui.results

import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteFullException
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class ResultsErrorTest {
    @Test
    fun diskFailuresAreStorageErrors() {
        val disk = listOf(IOException(), SQLiteFullException(), SQLiteDiskIOException(), SQLiteCantOpenDatabaseException())

        assertEquals(List(disk.size) { ResultsError.STORAGE }, disk.map(ResultsError::of))
        assertEquals(ResultsError.UNKNOWN, ResultsError.of(SQLiteConstraintException()))
    }
}
