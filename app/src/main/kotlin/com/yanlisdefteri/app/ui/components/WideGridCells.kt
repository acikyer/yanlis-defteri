package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Dikey telefonların ızgara alanı bu genişliğin altında kalır.
private val WIDE_FROM = 500.dp

/** Dar ekranda [columns] sütun; geniş ekranda hücre [wideCell] genişliğini aşmayacak kadar sütun. */
data class WideGridCells(
    private val columns: Int,
    private val wideCell: Dp,
) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(
        availableSize: Int,
        spacing: Int,
    ): List<Int> {
        val cell = wideCell.roundToPx() + spacing
        val count =
            if (availableSize < WIDE_FROM.roundToPx()) columns else maxOf(columns, (availableSize + spacing + cell - 1) / cell)
        val cells = GridCells.Fixed(count)
        return with(cells) { calculateCrossAxisCellSizes(availableSize, spacing) }
    }
}
