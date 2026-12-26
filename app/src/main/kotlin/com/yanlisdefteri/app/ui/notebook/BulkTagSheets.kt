package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppTextField
import com.yanlisdefteri.core.curriculum.Topic

@Composable
fun BulkTopicSheet(
    topics: List<Topic>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    SelectionSheet(stringResource(R.string.filter_topic), onDismiss) {
        items(topics, key = { it.id }) { topic ->
            ChoiceRow(topic.name, topic.id == selectedId) {
                onSelect(topic.id.takeIf { it != selectedId })
                onDismiss()
            }
        }
    }
}

/** Var olanlardan seçilir ya da yenisi yazılır; boş bırakılırsa alan değişmez. */
@Composable
fun NameSheet(
    title: String,
    fieldLabel: String,
    initial: String?,
    suggestions: List<String>,
    onDone: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial.orEmpty()) }
    val done = stringResource(R.string.filter_done)
    val finish = { value: String ->
        onDone(value.trim().ifEmpty { null })
        onDismiss()
    }
    SelectionSheet(title, onDismiss) {
        item { AppTextField(text, { text = it }, fieldLabel) }
        item { AppButton(done, { finish(text) }, Modifier.fillMaxWidth().padding(vertical = 10.dp)) }
        items(suggestions) { option -> ChoiceRow(option, option == initial) { finish(option) } }
    }
}
