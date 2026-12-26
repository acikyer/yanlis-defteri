package com.yanlisdefteri.app.scan

sealed interface ScanState {
    data class Searching(
        val notice: ScanNotice? = null,
    ) : ScanState

    data class Found(
        val question: ScannedQuestion,
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
    ) : ScanState
}

enum class ScanNotice { FOREIGN_CODE, NEWER_VERSION, MISSING_QUESTION, LOOKUP_FAILED, SOLVED, UNSOLVED }
