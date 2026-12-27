package com.yanlisdefteri.app.ui.share

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.image.PhotoState
import com.yanlisdefteri.app.ui.image.rememberPhoto
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val MAX_CARDS = 3
private const val MAX_SIDE_PX = 800
private const val DESIGN_WIDTH = 350f
private const val DESIGN_HEIGHT = 330f

private data class Slot(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val angle: Float,
)

private val FRONT = Slot(x = 72f, y = 40f, width = 206f, height = 274f, angle = -1f)
private val LEFT = Slot(x = 4f, y = 26f, width = 190f, height = 250f, angle = -5f)
private val RIGHT = Slot(x = 156f, y = 18f, width = 190f, height = 250f, angle = 4f)

/** İlk fotoğraf önde durur; arkadakiler önce çizilir. */
@Composable
internal fun PhotoFan(
    uris: List<Uri>,
    modifier: Modifier = Modifier,
) {
    val cards =
        uris
            .take(MAX_CARDS)
            .zip(listOf(FRONT, LEFT, RIGHT))
            .withIndex()
            .reversed()
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val scale = minOf(1f, maxWidth.value / DESIGN_WIDTH)
        Box(Modifier.size((DESIGN_WIDTH * scale).dp, (DESIGN_HEIGHT * scale).dp)) {
            cards.forEach { (index, card) ->
                val (uri, slot) = card
                PhotoCard(uri, index + 1, slot, scale)
            }
        }
    }
}

@Composable
private fun PhotoCard(
    uri: Uri,
    number: Int,
    slot: Slot,
    scale: Float,
) {
    val photo by rememberPhoto(uri, MAX_SIDE_PX)
    val state = photo
    val description =
        stringResource(
            if (state == PhotoState.Unreadable) R.string.share_photo_unreadable else R.string.share_photo_description,
            number,
        )
    val shape = RoundedCornerShape(10.dp)

    fun scaled(value: Float): Dp = (value * scale).dp
    Box(
        modifier =
            Modifier
                .offset(scaled(slot.x), scaled(slot.y))
                .size(scaled(slot.width), scaled(slot.height))
                .rotate(slot.angle)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(AppTheme.colors.tint)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            is PhotoState.Ready -> {
                Image(state.image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }

            PhotoState.Unreadable -> {
                Icon(AppIcons.Picture, contentDescription = null, Modifier.size(48.dp), tint = AppTheme.colors.muted)
            }

            PhotoState.Loading -> {
                Unit
            }
        }
    }
}
