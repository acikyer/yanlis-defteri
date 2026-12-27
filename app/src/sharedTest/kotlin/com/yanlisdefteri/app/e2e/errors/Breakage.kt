package com.yanlisdefteri.app.e2e.errors

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.YanlisDefteriApplication
import java.io.File

private fun context() = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()

/** Bozuk ayar dosyası gerçek bir okuma hatasıdır; dönen işlev depoyu onarır. */
internal fun breakSettings(): () -> Unit {
    val file = File(context().filesDir, "datastore/settings.preferences_pb")
    file.parentFile?.mkdirs()
    file.writeBytes(byteArrayOf(-1, -1, -1, -1))
    return { check(file.delete()) }
}

/** Soru tablosu yerinde yokken her yeni sorgu gerçekten düşer. */
internal fun breakQuestionTable(): () -> Unit {
    sql("ALTER TABLE questions RENAME TO questions_broken")
    return { sql("ALTER TABLE questions_broken RENAME TO questions") }
}

/** Kaydın görsel tarifi okunamaz olur; açık sorgular bunu bir sonraki yazmada görür. */
internal fun breakQuestionRow(id: String): () -> Unit {
    val original =
        openDatabase().use { db ->
            db.rawQuery("SELECT recipe FROM questions WHERE id = ?", arrayOf(id)).use {
                check(it.moveToFirst())
                it.getString(0)
            }
        }
    sql("UPDATE questions SET recipe = ? WHERE id = ?", "bozuk", id)
    return { sql("UPDATE questions SET recipe = ? WHERE id = ?", original, id) }
}

private fun openDatabase(): SQLiteDatabase =
    SQLiteDatabase.openDatabase(
        context().getDatabasePath("notebook.db").path,
        null,
        SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING,
    )

private fun sql(
    statement: String,
    vararg args: String,
) = openDatabase().use { it.execSQL(statement, args) }
