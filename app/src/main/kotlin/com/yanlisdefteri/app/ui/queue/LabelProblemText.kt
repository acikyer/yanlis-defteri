package com.yanlisdefteri.app.ui.queue

import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.processing.LabelProblem

/** Sorun yoksa ya da bağlantı yoksa null: ekran kendi "internet bekliyor" metnini gösterir. */
@StringRes
internal fun LabelProblem?.reasonRes(): Int? =
    when (this) {
        null, LabelProblem.OFFLINE -> null
        LabelProblem.REJECTED -> R.string.label_problem_rejected
        LabelProblem.SERVER -> R.string.label_problem_server
        LabelProblem.UNREADABLE -> R.string.label_problem_unreadable
    }
