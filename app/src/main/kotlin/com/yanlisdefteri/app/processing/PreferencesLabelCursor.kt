package com.yanlisdefteri.app.processing

import android.content.Context
import androidx.core.content.edit

private const val KEY = "lastSkippedId"

/** Süreç ölse de sıra kaldığı yerden döner. */
internal class PreferencesLabelCursor(
    private val context: Context,
) : LabelCursor {
    private val preferences by lazy { context.getSharedPreferences("label_queue", Context.MODE_PRIVATE) }

    override var lastSkippedId: String?
        get() = preferences.getString(KEY, null)
        set(value) = preferences.edit { putString(KEY, value) }
}
