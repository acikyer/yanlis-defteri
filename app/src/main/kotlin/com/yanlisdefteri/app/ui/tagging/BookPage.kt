package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppTextField
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val SHORT_TEXT = 20
private const val NUMBER_DIGITS = 4

@Composable
internal fun ColumnScope.BookPage(
    state: TaggingUiState,
    onEvent: (TaggingEvent) -> Unit,
    onBack: () -> Unit,
) {
    TopHeader(
        title = stringResource(R.string.tagging_book_title),
        subtitle = stringResource(R.string.tagging_book_subtitle),
        onBack = onBack,
    )
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        SectionTitle(stringResource(R.string.tagging_label_book), InfoField.BOOK in state.review)
        BookList(state.books, state.tags.bookId, { onEvent(TaggingEvent.ToggleBook(it)) })
        AddBookRow { onEvent(TaggingEvent.SetNewBookName("")) }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShortField(
                R.string.tagging_label_test,
                state.tags.test,
                // Harfli test adları ("12A") silinmesin diye yalnız uzunluk sınırlanır.
                { onEvent(TaggingEvent.SetTest(it.take(SHORT_TEXT))) },
                KeyboardType.Text,
                Modifier.weight(1f),
            )
            ShortField(
                R.string.tagging_label_number,
                state.tags.questionNumber,
                { text -> onEvent(TaggingEvent.SetQuestionNumber(text.filter { it in '0'..'9' }.take(NUMBER_DIGITS))) },
                KeyboardType.Number,
                Modifier.weight(1f),
            )
        }
        if (InfoField.TEST in state.review || InfoField.QUESTION_NUMBER in state.review) {
            Row(Modifier.padding(top = 8.dp)) { ReviewBadge() }
        }
        Text(
            text = stringResource(R.string.tagging_book_hint),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
            modifier = Modifier.padding(vertical = 14.dp),
        )
    }
    BottomActionBar {
        AppButton(
            text = stringResource(R.string.tagging_done),
            onClick = { onEvent(TaggingEvent.ConfirmPage) },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Check,
            enabled = !state.busy.book,
        )
    }
    state.newBookName?.let { NewBookDialog(it, state, onEvent) }
}

@Composable
private fun ShortField(
    label: Int,
    value: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType,
    modifier: Modifier,
) {
    AppTextField(
        value = value,
        onValueChange = onChange,
        label = stringResource(label),
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

@Composable
private fun AddBookRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(AppIcons.Plus, contentDescription = null, modifier = Modifier.size(21.dp), tint = AppTheme.colors.accent)
        Text(
            text = stringResource(R.string.tagging_add_book),
            style = AppTheme.typography.labelLarge,
            color = AppTheme.colors.accent,
        )
    }
}

@Composable
private fun NewBookDialog(
    name: String,
    state: TaggingUiState,
    onEvent: (TaggingEvent) -> Unit,
) {
    val close = { onEvent(TaggingEvent.SetNewBookName(null)) }
    TaggingDialog(stringResource(R.string.tagging_add_book), close, dismissEnabled = !state.busy.book) {
        AppTextField(
            value = name,
            onValueChange = { onEvent(TaggingEvent.SetNewBookName(it)) },
            label = stringResource(R.string.tagging_book_name),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        if (isDuplicateBookName(name, state.books) && !state.busy.book) {
            Text(
                text = stringResource(R.string.tagging_book_exists),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.danger,
            )
        }
        ErrorText(state.error)
        AppButton(
            text = stringResource(R.string.tagging_add),
            onClick = { onEvent(TaggingEvent.AddBook) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy.book && isNewBookName(name, state.books),
        )
    }
}
