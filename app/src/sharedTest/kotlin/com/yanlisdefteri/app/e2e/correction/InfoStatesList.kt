@file:Suppress("TooManyFunctions") // Her işlev bir ekran durumudur.

package com.yanlisdefteri.app.e2e.correction

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import com.yanlisdefteri.app.ui.tagging.QuestionInfo
import com.yanlisdefteri.app.ui.tagging.SAMPLE_INFO

/** Denetim ve ölü düğme taramasının ortak ekran durumları. */
internal fun ComposeContentTestRule.plainInfo() = InfoScreens(this)

internal fun ComposeContentTestRule.solvedInfo() = InfoScreens(this, info = withSolution)

internal fun ComposeContentTestRule.duplicateInfo() =
    InfoScreens(this, info = { SAMPLE_INFO.copy(duplicateInNotebook = true) })

internal fun ComposeContentTestRule.deleteDialog() = InfoScreens(this) { scrollAndTap("Soruyu sil") }

internal fun ComposeContentTestRule.discardDialog() =
    InfoScreens(this) {
        scrollAndTap("İşlem hatası")
        tapDescribed("Geri")
    }

internal fun ComposeContentTestRule.sourceDialog() = InfoScreens(this) { scrollAndTap("Çözümü ekle") }

internal fun ComposeContentTestRule.solutionViewer() =
    InfoScreens(this, info = withSolution) { scrollAndTap("Çözümü gör") }

internal fun ComposeContentTestRule.removeSolutionDialog() =
    InfoScreens(this, info = withSolution) {
        scrollAndTap("Çözümü gör")
        tap("Çözümü sil")
    }

internal fun ComposeContentTestRule.failedSolution() =
    InfoScreens(this, arrange = { writeFails = true }) {
        returnPhoto("/yok/cozum.jpg")
        recover()
    }

internal fun ComposeContentTestRule.failedSave() =
    InfoScreens(this, arrange = { writeFails = true }) {
        tap("Kaydet")
        recover()
    }

internal fun ComposeContentTestRule.failedLoad() = InfoScreens(this, arrange = { loadFails = true }) { recover() }

internal fun ComposeContentTestRule.lessonPage() = InfoScreens(this) { tap("Ders") }

internal fun ComposeContentTestRule.fullTopicList() =
    InfoScreens(this) {
        tap("Konu")
        scrollAndTap("6 konunun hepsini göster")
    }

internal fun ComposeContentTestRule.unchosenLesson() =
    InfoScreens(this, info = { QuestionInfo() }) { scrollAndTap("Ders") }

internal fun ComposeContentTestRule.bookPage() = InfoScreens(this) { scrollAndTap("Kitap") }

internal fun ComposeContentTestRule.newBookDialog(name: String = "") =
    InfoScreens(this) {
        scrollAndTap("Kitap")
        scrollAndTap("Yeni kitap ekle")
        if (name.isNotEmpty()) type("Kitap adı", name)
    }
