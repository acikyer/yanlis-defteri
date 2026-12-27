package com.yanlisdefteri.app.ui.pdf

import com.yanlisdefteri.app.pdf.PdfProblem

enum class PdfFailure { NOT_PREPARED, ALL_UNREADABLE }

sealed interface PdfImport {
    data object Idle : PdfImport

    data class Preparing(
        val current: Int,
        val total: Int,
    ) : PdfImport

    data object Adding : PdfImport

    data class Finished(
        val unreadable: Int,
    ) : PdfImport
}

data class PdfPagesUiState(
    val loading: Boolean = true,
    val problem: PdfProblem? = null,
    val name: String = "",
    val pageCount: Int = 0,
    val selected: Set<Int> = emptySet(),
    val import: PdfImport = PdfImport.Idle,
    val failure: PdfFailure? = null,
)
