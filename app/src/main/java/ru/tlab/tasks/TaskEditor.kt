package ru.tlab.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Экран создания / редактирования задачи. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditor(
    initial: Task?,
    people: List<String>,
    defaultAssignee: String?,
    onClose: () -> Unit,
    onSave: (Task) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var title by rememberSaveable(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var person by rememberSaveable(initial?.id) { mutableStateOf(initial?.assignee ?: defaultAssignee ?: "") }
    var note by rememberSaveable(initial?.id) { mutableStateOf(initial?.note ?: "") }
    var due by rememberSaveable(initial?.id) { mutableStateOf(initial?.dueEpochDay) }
    var priority by rememberSaveable(initial?.id) { mutableStateOf(initial?.priority ?: Priority.NORMAL) }
    var done by rememberSaveable(initial?.id) { mutableStateOf(initial?.done ?: false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }

    val today = LocalDate.now().toEpochDay()
    val canSave = title.isNotBlank()

    fun save() {
        val now = System.currentTimeMillis()
        val base = initial ?: Task(title = "")
        onSave(
            base.copy(
                title = title.trim(),
                assignee = person.trim(),
                note = note.trim(),
                dueEpochDay = due,
                priority = priority,
                done = done,
                completedAt = when {
                    !done -> null
                    base.done -> base.completedAt ?: now
                    else -> now
                },
            )
        )
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "Новая задача" else "Задача") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    TextButton(enabled = canSave, onClick = ::save) { Text("Сохранить") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Что нужно сделать") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it },
                    label = { Text("Коллега") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                val suggestions = people.filter {
                    !it.equals(person.trim(), ignoreCase = true) &&
                        (person.isBlank() || it.contains(person.trim(), ignoreCase = true))
                }
                if (suggestions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(suggestions, key = { it.lowercase() }) { p ->
                            SuggestionChip(onClick = { person = p }, label = { Text(p) })
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Заметка") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Срок", style = MaterialTheme.typography.labelLarge)
                val d = due
                val custom = d != null && d != today && d != today + 1
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = d == null, onClick = { due = null }, label = { Text("Без срока") }) }
                    item { FilterChip(selected = d == today, onClick = { due = today }, label = { Text("Сегодня") }) }
                    item { FilterChip(selected = d == today + 1, onClick = { due = today + 1 }, label = { Text("Завтра") }) }
                    item {
                        FilterChip(
                            selected = custom,
                            onClick = { showPicker = true },
                            label = { Text(if (custom) formatDue(d!!) else "Выбрать дату…") },
                            leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Приоритет", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(priority == Priority.LOW, { priority = Priority.LOW }, { Text("Низкий") })
                    FilterChip(priority == Priority.NORMAL, { priority = Priority.NORMAL }, { Text("Обычный") })
                    FilterChip(priority == Priority.HIGH, { priority = Priority.HIGH }, { Text("Высокий") })
                }
            }

            if (initial != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Выполнено", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = done, onCheckedChange = { done = it })
                }
            }

            if (onDelete != null) {
                TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        "Удалить задачу",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }

    if (showPicker) {
        val startDay = due ?: today
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(startDay)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        due = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Отмена") } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
