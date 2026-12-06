package com.orbit.app.ui.todo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Todo
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.ConnectedSelector
import com.orbit.app.ui.components.DatePickerModal
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import com.orbit.app.ui.components.TimePickerModal
import com.orbit.app.ui.components.TodoRow
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TodoViewModel(private val app: AppContainer) : ViewModel() {
    val todos = app.repo.todos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun toggle(todo: Todo) {
        app.appScope.launch { app.repo.setTodoDone(todo, !todo.done) }
    }
}

private enum class TodoFilter { PENDING, COMPLETED }

@Composable
fun TodoScreen() {
    val vm = appViewModel { TodoViewModel(it) }
    val todos by vm.todos.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(TodoFilter.PENDING) }
    var editing by remember { mutableStateOf<Todo?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_todo), fontWeight = FontWeight.SemiBold) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.new_todo)) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ConnectedSelector(
                options = TodoFilter.entries,
                selected = filter,
                label = { stringResource(if (it == TodoFilter.PENDING) R.string.todo_pending else R.string.todo_completed) },
                onSelect = { filter = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LazyColumn(Modifier.weight(1f)) {
                if (filter == TodoFilter.PENDING) {
                    val pending = todos.filter { !it.done }
                    val groups = listOf(
                        R.string.todo_overdue to pending.filter { it.localDueDate?.isBefore(today) == true },
                        R.string.today to pending.filter { it.localDueDate == today },
                        R.string.todo_upcoming to pending.filter { it.localDueDate?.isAfter(today) == true },
                        R.string.todo_no_date to pending.filter { it.dueDate == null },
                    )
                    if (pending.isEmpty()) item { EmptyText(stringResource(R.string.todo_empty_pending)) }
                    groups.forEach { (title, list) ->
                        if (list.isNotEmpty()) {
                            item(key = "h$title") { SectionTitle(stringResource(title)) }
                            items(list, key = { it.id }) { TodoRow(it, onToggle = { vm.toggle(it) }, onClick = { editing = it }) }
                        }
                    }
                } else {
                    val done = todos.filter { it.done }.sortedByDescending { it.completedAt ?: 0 }
                    if (done.isEmpty()) item { EmptyText(stringResource(R.string.todo_empty_completed)) }
                    items(done, key = { it.id }) { TodoRow(it, onToggle = { vm.toggle(it) }, onClick = { editing = it }) }
                }
                item {
                    Text(
                        stringResource(R.string.todo_calendar_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                    Spacer(Modifier.height(80.dp))
                }
            }
        }
    }

    if (creating || editing != null) {
        TodoEditorSheet(todo = editing, defaultDate = null, onDismiss = { creating = false; editing = null })
    }
}

/** Bottom sheet to create or edit a to-do. Used from the to-do list, calendar and home screen. */
@Composable
fun TodoEditorSheet(todo: Todo?, defaultDate: LocalDate?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by rememberSaveable { mutableStateOf(todo?.title ?: "") }
    var notes by rememberSaveable { mutableStateOf(todo?.notes ?: "") }
    var date by rememberSaveable { mutableStateOf(todo?.dueDate ?: defaultDate?.toEpochDay()) }
    var minute by rememberSaveable { mutableStateOf(todo?.dueMinute) }
    var remind by rememberSaveable { mutableStateOf(todo?.remind ?: true) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var titleError by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (todo == null) R.string.new_todo else R.string.edit_todo),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; titleError = false },
                label = { Text(stringResource(R.string.title)) },
                isError = titleError,
                supportingText = if (titleError) {{ Text(stringResource(R.string.title_required)) }} else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.notes)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val d = date?.let { LocalDate.ofEpochDay(it) }
                InputChip(
                    selected = d != null,
                    onClick = { pickDate = true },
                    label = { Text(if (d == null) stringResource(R.string.add_date) else Fmt.relativeDay(context, d)) },
                    leadingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
                )
                if (d != null) InputChip(
                    selected = minute != null,
                    onClick = { pickTime = true },
                    label = { Text(minute?.let { Fmt.time(context, it) } ?: stringResource(R.string.add_time)) },
                    leadingIcon = { Icon(Icons.Outlined.Schedule, null) },
                )
            }
            if (date != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { date = null; minute = null }) { Text(stringResource(R.string.remove_date)) }
                if (minute != null) TextButton(onClick = { minute = null }) { Text(stringResource(R.string.remove_time)) }
            }
            if (date != null && minute != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.remind_me), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = remind, onCheckedChange = { remind = it })
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (todo != null) OutlinedButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.delete)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    if (title.isBlank()) { titleError = true; return@Button }
                    val updated = (todo ?: Todo(title = "")).copy(
                        title = title.trim(),
                        notes = notes.trim(),
                        dueDate = date,
                        dueMinute = if (date == null) null else minute,
                        remind = remind,
                    )
                    app.appScope.launch { app.repo.saveTodo(updated) }
                    onDismiss()
                }) { Text(stringResource(R.string.save)) }
                Spacer(Modifier.width(0.dp))
            }
        }
    }

    if (pickDate) DatePickerModal(date?.let { LocalDate.ofEpochDay(it) }, onDismiss = { pickDate = false }) { date = it.toEpochDay() }
    if (pickTime) TimePickerModal(minute ?: ((LocalTime.now().hour + 1).coerceAtMost(23) * 60), onDismiss = { pickTime = false }) { minute = it }
    if (confirmDelete && todo != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.delete_todo_title)) },
        text = { Text(stringResource(R.string.cant_undo)) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                app.appScope.launch { app.repo.deleteTodo(todo) }
                onDismiss()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
