package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.notebook.SearchField
import com.yanlisdefteri.core.text.TurkishText
import java.time.LocalDate

@Composable
fun SearchScreen(
    questions: List<NotebookQuestion>,
    curriculum: Curriculum,
    today: LocalDate,
    onOpenQuestion: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
) {
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialQuery, TextRange(initialQuery.length)))
    }
    val query = field.text
    val results = remember(questions, curriculum, query) { searchNotebook(questions, curriculum, query) }
    Column(modifier.fillMaxSize()) {
        SearchField(field, { field = it }, onBack)
        val info =
            when {
                TurkishText.matchKey(query).isEmpty() -> stringResource(R.string.search_hint)
                results.isEmpty() -> stringResource(R.string.search_none)
                else -> stringResource(R.string.search_count, results.size)
            }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            item {
                Text(info, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
            }
            items(results, key = { it.question.id }) { hit ->
                SearchResult(hit, today) { onOpenQuestion(hit.question.id) }
            }
        }
    }
}

@Composable
private fun SearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onBack: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val label = stringResource(R.string.search_field)
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = Modifier.statusBarsPadding().padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(AppIcons.Back, stringResource(R.string.action_back), onBack)
        // İmleç konumu korunsun diye `TextFieldValue` alan bir alan kullanılır.
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(label) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = label },
        )
    }
}

@Composable
private fun SearchResult(
    hit: NotebookHit,
    today: LocalDate,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val question = hit.question
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(colors.line)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Thumbnail(question.imagePath)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = highlighted(questionTitle(question), hit.ranges(SearchField.TOPIC)),
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Text(details(hit, today), style = AppTheme.typography.bodyMedium, color = colors.muted)
        }
    }
}

private fun NotebookHit.ranges(field: SearchField): List<IntRange> = matches.firstOrNull { it.field == field }?.ranges.orEmpty()

/** Ders ve neden yalnız eşleştiğinde yazılır ki sonucun neden geldiği görülsün. */
@Composable
private fun details(
    hit: NotebookHit,
    today: LocalDate,
): AnnotatedString {
    val question = hit.question
    val subject = hit.matches.firstOrNull { it.field == SearchField.SUBJECT }
    val reason = hit.matches.firstOrNull { it.field == SearchField.REASON }
    val parts =
        listOfNotNull(
            subject?.let { highlighted(it.text, it.ranges) },
            question.bookName?.let { highlighted(it, hit.ranges(SearchField.BOOK)) },
            question.testName?.let { highlighted(it, hit.ranges(SearchField.TEST)) },
            AnnotatedString(formatDay(question.addedOn, today)),
            reason?.let { highlighted(it.text, it.ranges) },
        )
    return buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            if (index > 0) append(", ")
            append(part)
        }
    }
}

@Composable
private fun highlighted(
    text: String,
    ranges: List<IntRange>,
): AnnotatedString {
    val style = SpanStyle(background = AppTheme.colors.highlight, color = AppTheme.colors.onHighlight)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { addStyle(style, it.first, it.last + 1) }
    }
}
