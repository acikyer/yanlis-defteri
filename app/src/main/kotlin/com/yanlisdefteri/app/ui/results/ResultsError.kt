package com.yanlisdefteri.app.ui.results

import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import java.io.IOException

enum class ResultsError(
    @param:StringRes val message: Int,
) {
    STORAGE(R.string.results_error_storage),
    UNKNOWN(R.string.results_error_unknown),
    ;

    companion object {
        fun of(error: Throwable): ResultsError = if (error is IOException) STORAGE else UNKNOWN
    }
}
