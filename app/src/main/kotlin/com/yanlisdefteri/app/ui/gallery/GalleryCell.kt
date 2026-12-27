package com.yanlisdefteri.app.ui.gallery

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.image.PhotoState
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val THUMBNAIL_PX = 384
private const val CELL_RATIO = 0.78f
private const val BADGE_SCRIM = 0.35f

@Composable
internal fun GalleryCell(
    photo: GalleryPhoto,
    position: Int,
    selectionNumber: Int?,
    blurry: Boolean,
    enabled: Boolean,
    loadThumbnail: suspend (Uri, Int) -> Bitmap?,
    onToggle: () -> Unit,
) {
    val selected = selectionNumber != null
    val label = stringResource(R.string.gallery_photo, position)
    val selectionState =
        if (selectionNumber == null) {
            stringResource(R.string.gallery_not_selected)
        } else {
            stringResource(R.string.gallery_selected_at, selectionNumber)
        }
    val description =
        if (selected && blurry) stringResource(R.string.gallery_state_blurry, selectionState) else selectionState
    val thumbnail by
        produceState<PhotoState>(PhotoState.Loading, photo.uri) {
            val bitmap = loadThumbnail(photo.uri, THUMBNAIL_PX)
            value = bitmap?.let { PhotoState.Ready(it.asImageBitmap()) } ?: PhotoState.Unreadable
        }
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .aspectRatio(CELL_RATIO)
            .clip(shape)
            .background(AppTheme.colors.tint)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox) { onToggle() }
            .semantics {
                contentDescription = label
                stateDescription = description
            },
    ) {
        Thumbnail(thumbnail)
        if (selected) Box(Modifier.fillMaxSize().border(3.dp, AppTheme.colors.brand, shape))
        SelectionBadge(selectionNumber)
        if (selected && blurry) BlurryMark()
    }
}

@Composable
private fun BoxScope.Thumbnail(state: PhotoState) {
    when (state) {
        is PhotoState.Ready -> {
            Image(state.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }

        PhotoState.Unreadable -> {
            Icon(
                imageVector = AppIcons.Picture,
                contentDescription = stringResource(R.string.gallery_unreadable),
                modifier = Modifier.align(Alignment.Center).size(32.dp),
                tint = AppTheme.colors.muted,
            )
        }

        PhotoState.Loading -> {
            Unit
        }
    }
}

@Composable
private fun BoxScope.SelectionBadge(number: Int?) {
    val base = Modifier.align(Alignment.TopEnd).padding(8.dp)
    if (number == null) {
        Box(
            base
                .size(
                    28.dp,
                ).background(Color.Black.copy(alpha = BADGE_SCRIM), CircleShape)
                .border(2.dp, Color.White, CircleShape),
        )
        return
    }
    Box(
        base.heightIn(min = 28.dp).widthIn(min = 28.dp).background(AppTheme.colors.brand, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number.toString(),
            style = AppTheme.typography.titleSmall,
            color = AppTheme.colors.onBrand,
            modifier = Modifier.padding(horizontal = 4.dp).clearAndSetSemantics {},
        )
    }
}

@Composable
private fun BoxScope.BlurryMark() {
    Text(
        text = stringResource(R.string.gallery_blurry_mark),
        style = AppTheme.typography.bodySmall,
        color = AppTheme.colors.ink,
        modifier =
            Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(AppTheme.colors.warningSurface, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .clearAndSetSemantics {},
    )
}
