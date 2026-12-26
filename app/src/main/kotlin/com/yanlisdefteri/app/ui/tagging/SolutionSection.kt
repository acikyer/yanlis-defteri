package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val THUMBNAIL_PIXELS = 160

@Composable
internal fun AskTeacherButton(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedSlot(
        modifier = modifier.toggleable(value = checked, role = Role.Switch) { onToggle() },
        highlighted = checked,
    ) {
        SlotContent(if (checked) AppIcons.Check else AppIcons.AskTeacher, stringResource(R.string.tagging_ask_teacher))
    }
}

/** Çözüm yoksa ekleme düğmesi, varsa küçük görsel; görüntüleyici ve pencereler de burada açılır. */
@Composable
internal fun SolutionSection(
    state: TaggingUiState,
    onEvent: (TaggingEvent) -> Unit,
    exits: TaggingExits,
    modifier: Modifier = Modifier,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var viewing by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val path = state.info.solutionPath
    val enabled = !state.busy.writing
    if (path == null) {
        val label = if (state.busy.solution) R.string.tagging_solution_saving else R.string.tagging_add_solution
        OutlinedSlot(modifier.clickable(enabled, role = Role.Button) { choosing = true }) {
            SlotContent(AppIcons.Camera, stringResource(label))
        }
    } else {
        OutlinedSlot(modifier.clickable(enabled, role = Role.Button) { viewing = true }) {
            SolutionThumbnail(path)
            Text(
                text = stringResource(R.string.tagging_view_solution),
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onTint,
            )
        }
    }
    if (choosing) SourceDialog(exits) { choosing = false }
    if (viewing && path != null) {
        SolutionViewer(
            path = path,
            onClose = { viewing = false },
            onReplace = {
                viewing = false
                choosing = true
            },
            onRemove = { removing = true },
        )
    }
    if (removing) {
        ConfirmDialog(
            title = stringResource(R.string.tagging_remove_solution_title),
            message = stringResource(R.string.tagging_remove_solution_message),
            confirmText = stringResource(R.string.tagging_delete_confirm),
            dismissText = stringResource(R.string.tagging_cancel),
            onConfirm = {
                removing = false
                viewing = false
                onEvent(TaggingEvent.RemoveSolution)
            },
            onDismiss = { removing = false },
            destructive = true,
        )
    }
}

@Composable
private fun SourceDialog(
    exits: TaggingExits,
    onDismiss: () -> Unit,
) {
    TaggingDialog(stringResource(R.string.tagging_solution_source_title), onDismiss) {
        AppButton(
            text = stringResource(R.string.tagging_take_photo),
            onClick = {
                onDismiss()
                exits.onTakePhoto()
            },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Camera,
        )
        AppButton(
            text = stringResource(R.string.tagging_pick_photo),
            onClick = {
                onDismiss()
                exits.onPickPhoto()
            },
            modifier = Modifier.fillMaxWidth(),
            kind = ButtonKind.OUTLINED,
            icon = AppIcons.Picture,
        )
    }
}

@Composable
private fun OutlinedSlot(
    modifier: Modifier,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .clip(shape)
            .border(if (highlighted) 2.dp else 1.5.dp, if (highlighted) colors.accent else colors.line, shape)
            .then(modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

@Composable
private fun SlotContent(
    icon: ImageVector,
    text: String,
) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = AppTheme.colors.onTint)
    Text(text, style = AppTheme.typography.titleSmall, color = AppTheme.colors.onTint)
}

@Composable
private fun SolutionThumbnail(path: String) {
    val photo by rememberPhoto(path, THUMBNAIL_PIXELS)
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
        val bitmap = photo.bitmap
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(AppIcons.Picture, contentDescription = null, modifier = Modifier.size(24.dp), tint = AppTheme.colors.muted)
        }
    }
}
