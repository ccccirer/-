package ru.tlab.tasks

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ru = Locale.forLanguageTag("ru")
private val dayFmt = DateTimeFormatter.ofPattern("d MMM", ru)
private val dayYearFmt = DateTimeFormatter.ofPattern("d MMM yyyy", ru)

fun formatDue(epochDay: Long, today: LocalDate = LocalDate.now()): String {
    val d = LocalDate.ofEpochDay(epochDay)
    return when (epochDay - today.toEpochDay()) {
        0L -> "Сегодня"
        1L -> "Завтра"
        -1L -> "Вчера"
        else -> if (d.year == today.year) d.format(dayFmt) else d.format(dayYearFmt)
    }
}

private val activeOrder = compareBy<Task> { it.dueEpochDay ?: Long.MAX_VALUE }
    .thenByDescending { it.priority }
    .thenByDescending { it.createdAt }

private fun sameName(a: String, b: String?) = b != null && a.trim().equals(b.trim(), ignoreCase = true)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskApp(vm: TaskViewModel) {
    val tasks by vm.tasks.collectAsState()
    var statusFilter by rememberSaveable { mutableStateOf(0) } // 0 активные, 1 выполненные, 2 все
    var assignee by rememberSaveable { mutableStateOf<String?>(null) }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val people = remember(tasks) {
        tasks.map { it.assignee.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }
    LaunchedEffect(people) {
        val a = assignee
        if (a != null && people.none { sameName(it, a) }) assignee = null
    }

    val byPerson = remember(tasks, assignee) {
        if (assignee == null) tasks else tasks.filter { sameName(it.assignee, assignee) }
    }
    val activeCount = byPerson.count { !it.done }
    val doneCount = byPerson.size - activeCount
    val allDoneCount = tasks.count { it.done }

    val visible = remember(byPerson, statusFilter) {
        when (statusFilter) {
            0 -> byPerson.filter { !it.done }.sortedWith(activeOrder)
            1 -> byPerson.filter { it.done }.sortedByDescending { it.completedAt ?: 0L }
            else -> byPerson.sortedWith(compareBy<Task> { it.done }.then(activeOrder))
        }
    }

    fun deleteWithUndo(task: Task) {
        vm.delete(task)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = "Задача удалена",
                actionLabel = "Отменить",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) vm.restore(task)
        }
    }

    if (editorOpen) {
        BackHandler { editorOpen = false }
        val editing = editingId?.let { id -> tasks.firstOrNull { it.id == id } }
        TaskEditor(
            initial = editing,
            people = people,
            defaultAssignee = assignee,
            onClose = { editorOpen = false },
            onSave = {
                vm.upsert(it)
                editorOpen = false
            },
            onDelete = editing?.let { t ->
                {
                    editorOpen = false
                    deleteWithUndo(t)
                }
            },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Задачи", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(
                        enabled = visible.any { !it.done },
                        onClick = { shareList(context, assignee, visible.filter { !it.done }) },
                    ) { Icon(Icons.Default.Share, contentDescription = "Поделиться списком") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Меню")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Удалить выполненные ($allDoneCount)") },
                                enabled = allDoneCount > 0,
                                onClick = {
                                    menuOpen = false
                                    confirmClear = true
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingId = null
                    editorOpen = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Задача") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = statusFilter) {
                Tab(selected = statusFilter == 0, onClick = { statusFilter = 0 },
                    text = { Text("Активные ($activeCount)") })
                Tab(selected = statusFilter == 1, onClick = { statusFilter = 1 },
                    text = { Text("Готово ($doneCount)") })
                Tab(selected = statusFilter == 2, onClick = { statusFilter = 2 },
                    text = { Text("Все") })
            }

            if (people.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = assignee == null,
                            onClick = { assignee = null },
                            label = { Text("Все коллеги") },
                        )
                    }
                    items(people, key = { it.lowercase() }) { p ->
                        val n = tasks.count { !it.done && sameName(it.assignee, p) }
                        FilterChip(
                            selected = sameName(p, assignee),
                            onClick = { assignee = p },
                            label = { Text("$p · $n") },
                        )
                    }
                }
            }

            if (visible.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            tasks.isEmpty() -> "Пока нет задач.\nНажмите «Задача», чтобы добавить первую."
                            statusFilter == 1 -> "Выполненных задач пока нет."
                            else -> "Здесь пусто — всё сделано 🎉"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visible, key = { it.id }) { task ->
                        SwipeTaskCard(
                            task = task,
                            modifier = Modifier.animateItem(),
                            onToggle = { vm.toggle(task.id) },
                            onClick = {
                                editingId = task.id
                                editorOpen = true
                            },
                            onDelete = { deleteWithUndo(task) },
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Удалить выполненные?") },
            text = { Text("Будут удалены все выполненные задачи ($allDoneCount). Это нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearDone()
                    confirmClear = false
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Отмена") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeTaskCard(
    task: Task,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else false
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Удалить",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        TaskCard(task, onToggle, onClick)
    }
}

@Composable
private fun TaskCard(task: Task, onToggle: () -> Unit, onClick: () -> Unit) {
    val today = LocalDate.now().toEpochDay()
    val overdue = !task.done && task.dueEpochDay != null && task.dueEpochDay < today
    val stripe = when (task.priority) {
        Priority.HIGH -> Color(0xFFD32F2F)
        Priority.LOW -> MaterialTheme.colorScheme.outlineVariant
        else -> MaterialTheme.colorScheme.primary
    }
    Card(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(stripe))
            Checkbox(checked = task.done, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f).padding(top = 12.dp, bottom = 12.dp, end = 14.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                )
                if (task.note.isNotBlank()) {
                    Text(
                        text = task.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (task.assignee.isNotBlank() || task.dueEpochDay != null) {
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (task.assignee.isNotBlank()) {
                            Meta(Icons.Default.Person, task.assignee.trim(), MaterialTheme.colorScheme.secondary)
                        }
                        if (task.dueEpochDay != null) {
                            val label = formatDue(task.dueEpochDay)
                            Meta(
                                Icons.Default.DateRange,
                                if (overdue) "Просрочено · $label" else label,
                                if (overdue) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Meta(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

private fun shareList(context: android.content.Context, person: String?, tasks: List<Task>) {
    val text = buildString {
        append(if (person != null) "Задачи — $person:" else "Мои задачи:")
        tasks.forEach { t ->
            append("\n• ").append(t.title)
            if (person == null && t.assignee.isNotBlank()) append(" (${t.assignee.trim()})")
            if (t.dueEpochDay != null) append(" — до ${formatDue(t.dueEpochDay)}")
        }
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Поделиться списком"))
}
