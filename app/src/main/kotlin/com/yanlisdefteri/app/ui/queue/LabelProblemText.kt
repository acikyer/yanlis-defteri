package com.yanlisdefteri.app.ui.queue

import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.processing.LabelProblem

/** Sorun yoksa null; telefon çevrimdışıyken kuyruk ekranları bunu kullanmaz. */
@StringRes
internal fun LabelProblem?.reasonRes(): Int? =
    when (this) {
        null -> null
        LabelProblem.OFFLINE -> R.string.label_problem_unreachable
        LabelProblem.REJECTED -> R.string.label_problem_rejected
        LabelProblem.SERVER -> R.string.label_problem_server
        LabelProblem.UNREADABLE -> R.string.label_problem_unreadable
    }
