package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Seçici günleri UTC gece yarısı olarak verir; yerel saat dilimiyle çevrilirse gün kayar. */
fun pickerMillis(day: LocalDate): Long = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun pickerDay(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(
    current: DateFilter,
    onPick: (DateFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val range = current as? DateFilter.Range
    val state =
        rememberDateRangePickerState(
            initialSelectedStartDateMillis = range?.let { pickerMillis(it.start) },
            initialSelectedEndDateMillis = range?.let { pickerMillis(it.end) },
        )
    val start = state.selectedStartDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = start != null,
                onClick = {
                    if (start != null) {
                        val first = pickerDay(start)
                        onPick(DateFilter.Range(first, state.selectedEndDateMillis?.let(::pickerDay) ?: first))
                    }
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.date_picker_apply))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.date_picker_cancel)) } },
    ) {
        DateRangePicker(
            state = state,
            title = { Text(stringResource(R.string.date_picker_title), Modifier.padding(start = 24.dp, top = 16.dp)) },
            colors = DatePickerDefaults.colors(),
            modifier = Modifier.weight(1f),
        )
    }
}
