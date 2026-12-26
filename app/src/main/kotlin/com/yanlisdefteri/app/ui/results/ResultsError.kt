package com.yanlisdefteri.app.ui.results

import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteFullException
import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import java.io.IOException

enum class ResultsError(
    @param:StringRes val message: Int,
) {
    STORAGE(R.string.results_error_storage),
    PHOTO(R.string.results_error_photo),
    UNKNOWN(R.string.results_error_unknown),
    ;

    companion object {
        fun of(error: Throwable): ResultsError =
            when (error) {
                is IOException,
                is SQLiteFullException,
                is SQLiteDiskIOException,
                is SQLiteCantOpenDatabaseException,
                -> STORAGE

                is PhotoActionRejectedException -> PHOTO

                else -> UNKNOWN
            }
    }
}
