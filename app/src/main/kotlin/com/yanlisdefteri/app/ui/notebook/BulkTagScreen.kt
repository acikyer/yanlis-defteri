package com.yanlisdefteri.app.ui.notebook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.ValueRow
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject

private enum class BulkSheet { NONE, TOPIC, BOOK, TEST }

private val PatchSaver =
    listSaver<TagPatch, String?>(
        save = { listOf(it.subject?.name, it.topicId, it.bookName, it.testName, it.reason?.name) },
        restore = { saved ->
            TagPatch(
                subject = saved[0]?.let(Subject::valueOf),
                topicId = saved[1],
                bookName = saved[2],
                testName = saved[3],
                reason = saved[4]?.let(MistakeReason::valueOf),
            )
        },
    )

@Composable
fun BulkTagScreen(
    selected: List<NotebookQuestion>,
    all: List<NotebookQuestion>,
    curriculum: Curriculum,
    status: BulkStatus,
    onApply: (TagPatch) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var patch by rememberSaveable(stateSaver = PatchSaver) { mutableStateOf(TagPatch()) }
    var sheet by rememberSaveable { mutableStateOf(BulkSheet.NONE) }
    val saving = status == BulkStatus.SAVING
    // Yazma sürerken geri tuşu yutulur; sonuç görülmeden ekrandan çıkılmasın.
    BackHandler(enabled = saving) {}
    Column(modifier.fillMaxSize()) {
        TopHeader(
            title = stringResource(R.string.bulk_title, selected.size),
            subtitle = stringResource(R.string.bulk_subtitle),
            onBack = onBack,
            backEnabled = !saving,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(selected, key = { it.id }) { Thumbnail(it.imagePath) }
            }
            SubjectSection(patch.subject) { patch = patch.copy(subject = it, topicId = null) }
            BulkRows(patch, curriculum) { sheet = it }
            SectionTitle(stringResource(R.string.bulk_reason))
            ReasonChips(
                isSelected = { it == patch.reason },
                onClick = { patch = patch.copy(reason = if (patch.reason == it) null else it) },
            )
        }
        BottomActionBar {
            if (status == BulkStatus.FAILED) {
                Text(
                    text = stringResource(R.string.bulk_failed),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.danger,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            AppButton(
                text = stringResource(R.string.bulk_apply, selected.size),
                onClick = { onApply(patch) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !patch.isEmpty && selected.isNotEmpty() && !saving,
            )
        }
    }
    BulkSheets(sheet, patch, all, curriculum, { patch = it }) { sheet = BulkSheet.NONE }
}

@Composable
private fun BulkRows(
    patch: TagPatch,
    curriculum: Curriculum,
    onOpen: (BulkSheet) -> Unit,
) {
    val unchanged = stringResource(R.string.bulk_unchanged)
    val topic = patch.topicId?.let { curriculum.topic(it)?.topic?.name }
    Column(Modifier.padding(top = 10.dp)) {
        if (patch.subject != null) {
            ValueRow(stringResource(R.string.filter_topic), topic ?: unchanged, { onOpen(BulkSheet.TOPIC) })
        }
        ValueRow(stringResource(R.string.filter_book), patch.bookName ?: unchanged, { onOpen(BulkSheet.BOOK) })
        ValueRow(stringResource(R.string.filter_test), patch.testName ?: unchanged, { onOpen(BulkSheet.TEST) })
    }
}

@Composable
private fun BulkSheets(
    sheet: BulkSheet,
    patch: TagPatch,
    all: List<NotebookQuestion>,
    curriculum: Curriculum,
    onChange: (TagPatch) -> Unit,
    onClose: () -> Unit,
) {
    when (sheet) {
        BulkSheet.NONE -> {
            Unit
        }

        BulkSheet.TOPIC -> {
            val topics = patch.subject?.let { curriculum.subject(it)?.topics }.orEmpty()
            BulkTopicSheet(topics, patch.topicId, { onChange(patch.copy(topicId = it)) }, onClose)
        }

        BulkSheet.BOOK -> {
            NameSheet(
                title = stringResource(R.string.filter_book),
                fieldLabel = stringResource(R.string.bulk_new_book),
                initial = patch.bookName,
                suggestions = bookOptions(all),
                onDone = { onChange(patch.copy(bookName = it)) },
                onDismiss = onClose,
            )
        }

        BulkSheet.TEST -> {
            NameSheet(
                title = stringResource(R.string.filter_test),
                fieldLabel = stringResource(R.string.bulk_new_test),
                initial = patch.testName,
                suggestions = testOptions(all, patch.bookName),
                onDone = { onChange(patch.copy(testName = it)) },
                onDismiss = onClose,
            )
        }
    }
}
