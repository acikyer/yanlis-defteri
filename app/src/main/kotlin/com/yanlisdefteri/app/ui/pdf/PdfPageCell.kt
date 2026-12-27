package com.yanlisdefteri.app.ui.pdf

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.CheckMark
import com.yanlisdefteri.app.ui.image.PhotoState
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.LightAppColors

private const val PREVIEW_WIDTH_PX = 540
private const val A4_RATIO = 0.707f

@Composable
internal fun PdfPageCell(
    page: Int,
    selected: Boolean,
    enabled: Boolean,
    loadPreview: suspend (Int, Int) -> Bitmap?,
    onToggle: () -> Unit,
) {
    val label = stringResource(R.string.pdf_page, page + 1)
    val preview by
        produceState<PhotoState>(PhotoState.Loading, page) {
            val bitmap = loadPreview(page, PREVIEW_WIDTH_PX)
            value = bitmap?.let { PhotoState.Ready(it.asImageBitmap()) } ?: PhotoState.Unreadable
        }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier =
            Modifier
                .toggleable(value = selected, enabled = enabled, role = Role.Checkbox) { onToggle() }
                .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Sayfa kâğıttır; koyu temada da beyaz kalır.
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(A4_RATIO)
                .clip(shape)
                .background(Color.White),
        ) {
            PagePreview(preview)
            val width = if (selected) 3.dp else 1.dp
            val color = if (selected) AppTheme.colors.brand else AppTheme.colors.fieldBorder
            Box(Modifier.fillMaxSize().border(width, color, shape))
            CheckMark(selected, Modifier.align(Alignment.BottomEnd).padding(10.dp))
        }
        Text(
            text = label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = AppTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        )
    }
}

@Composable
private fun PagePreview(state: PhotoState) {
    when (state) {
        is PhotoState.Ready -> {
            Image(state.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }

        PhotoState.Unreadable -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.pdf_preview_failed),
                    style = AppTheme.typography.bodyMedium,
                    color = LightAppColors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }

        PhotoState.Loading -> {
            Unit
        }
    }
}
