package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.components.Chip

@Composable
fun MistakeReasonChips(
    selected: Set<MistakeReason>,
    onToggle: (MistakeReason) -> Unit,
    modifier: Modifier = Modifier,
) {
    ReasonChips(selected, onToggle, enabled = true, modifier)
}

@Composable
internal fun ReasonChips(
    selected: Set<MistakeReason>,
    onToggle: (MistakeReason) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    // Ortak Chip'in pasif hali yok; ekran okuyucuya burada bildirilir.
    val state = if (enabled) Modifier else Modifier.semantics { disabled() }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MistakeReason.entries.forEach { reason ->
            Chip(stringResource(reason.labelRes), reason in selected, { if (enabled) onToggle(reason) }, state)
        }
    }
}
