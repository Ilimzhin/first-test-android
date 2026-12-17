package com.example.firsttest.calendar

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.firsttest.R
import com.example.firsttest.data.Event
import com.example.firsttest.ui.HoursMinutes
import com.example.firsttest.ui.short
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class Reminder(val minutes: Int?, @param:StringRes val label: Int) {
    None(null, R.string.remind_none),
    Start(0, R.string.remind_start),
    Minutes10(10, R.string.remind_10),
    Minutes30(30, R.string.remind_30),
    Hour(60, R.string.remind_60),
    Day(1440, R.string.remind_1440),
}

private const val MILLIS_IN_DAY = 86_400_000L

/** Заготовка плана: на сегодня — ближайший целый час, на другой день — 10 утра. */
fun newEvent(date: LocalDate): Event {
    val hour = LocalTime.now().hour + 1
    val time = if (date == LocalDate.now() && hour < 24) hour else 10
    return Event(title = "", day = date.toEpochDay(), minute = time * 60, remindBefore = Reminder.Minutes30.minutes)
}

/** Создание и изменение плана. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventSheet(event: Event, onSave: (Event) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(event.title) }
    var day by rememberSaveable { mutableLongStateOf(event.day) }
    var minute by rememberSaveable { mutableIntStateOf(event.minute) }
    var remind by rememberSaveable { mutableStateOf(event.remindBefore) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val changed = event.copy(title = title.trim(), day = day, minute = minute, remindBefore = remind)
    val isNew = event.id == 0L

    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(if (isNew) R.string.event_new else R.string.event_edit),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.event_title)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ValueButton(
                    stringResource(R.string.event_date), changed.date.short(), { pickDate = true }, Modifier.weight(3f)
                )
                ValueButton(
                    stringResource(R.string.event_time),
                    changed.time.format(HoursMinutes),
                    { pickTime = true },
                    Modifier.weight(2f),
                )
            }
            Text(stringResource(R.string.event_remind), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Reminder.entries.forEach { option ->
                    FilterChip(
                        selected = remind == option.minutes,
                        onClick = { remind = option.minutes },
                        label = { Text(stringResource(option.label)) },
                    )
                }
            }
            if (remind != null && changed.start.isBefore(LocalDateTime.now())) {
                Text(
                    text = stringResource(R.string.event_past),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row {
                if (!isNew) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = { onSave(changed) }, enabled = changed.title.isNotEmpty()) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = day * MILLIS_IN_DAY)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { day = Math.floorDiv(it, MILLIS_IN_DAY) }
                    pickDate = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(minute / 60, minute % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    minute = state.hour * 60 + state.minute
                    pickTime = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton({ pickTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
private fun ValueButton(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick, modifier, shape = RoundedCornerShape(20.dp), color = colors.surfaceContainerHighest) {
        Column(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}
