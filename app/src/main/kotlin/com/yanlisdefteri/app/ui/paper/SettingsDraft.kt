package com.yanlisdefteri.app.ui.paper

import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.app.paper.PaperSettings
import java.io.File

private const val TITLE = "title"
private const val DATE = "showDate"
private const val NAME = "showName"
private const val PAGE_NUMBER = "showPageNumber"
private const val SOURCE = "showSource"
private const val GAP = "gapMm"
private const val MARGIN = "marginMm"
private const val LOGO = "logo"

/** Kaydedilmemiş düzenleme; sistem seçici açıkken süreç ölürse geri gelir. */
internal fun SavedStateHandle.keepDraft(
    title: String,
    settings: PaperSettings,
) {
    this[TITLE] = title
    this[DATE] = settings.showDate
    this[NAME] = settings.showName
    this[PAGE_NUMBER] = settings.showPageNumber
    this[SOURCE] = settings.showSource
    this[GAP] = settings.gapMm
    this[MARGIN] = settings.marginMm
    this[LOGO] = settings.logo?.path.orEmpty()
}

internal fun SavedStateHandle.draftTitle(stored: PaperSettings): String = get<String>(TITLE) ?: stored.customTitle.orEmpty()

internal fun SavedStateHandle.draftSettings(stored: PaperSettings): PaperSettings {
    val logo = get<String>(LOGO)
    return stored.copy(
        showDate = get<Boolean>(DATE) ?: stored.showDate,
        showName = get<Boolean>(NAME) ?: stored.showName,
        showPageNumber = get<Boolean>(PAGE_NUMBER) ?: stored.showPageNumber,
        showSource = get<Boolean>(SOURCE) ?: stored.showSource,
        gapMm = get<Int>(GAP) ?: stored.gapMm,
        marginMm = get<Int>(MARGIN) ?: stored.marginMm,
        logo =
            when {
                logo == null -> stored.logo
                logo.isEmpty() -> null
                else -> File(logo).takeIf { it.exists() } ?: stored.logo
            },
    )
}
