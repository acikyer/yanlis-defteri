package com.yanlisdefteri.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Yeni şema sürümünde buraya "eski sürümü kur, geçişi çalıştır, veriyi denetle" testi eklenir. */
@RunWith(RobolectricTestRunner::class)
class SchemaTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun aDatabaseBuiltFromTheExportedSchemaOpensWithItsData() =
        runBlocking {
            val name = "migration.db"
            helper.createDatabase(name, 1).use {
                it.execSQL("INSERT INTO books VALUES ('b1', 'Kitap', 'kitap', 'MATH', 0, 5)")
            }
            helper.runMigrationsAndValidate(name, AppDatabase.VERSION, true).close()

            val database = AppDatabase.open(InstrumentationRegistry.getInstrumentation().targetContext, name)
            assertEquals("Kitap", database.books().get("b1")?.name)
            database.close()
        }
}
