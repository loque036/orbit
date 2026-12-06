package com.orbit.app.ui.event

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.R
import com.orbit.app.data.Event
import com.orbit.app.data.Tag
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.ColorDot
import com.orbit.app.ui.components.DatePickerModal
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.TimePickerModal
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf as state

val REMINDER_OPTIONS = listOf<Int?>(null, 0, 5, 10, 15, 30, 60, 120, 1440)

@Composable
fun reminderLabel(minutes: Int?): String = when {
    minutes == null -> stringResource(R.string.reminder_none)
    minutes == 0 -> stringResource(R.string.reminder_at_start)
    minutes == 1440 -> stringResource(R.string.reminder_day_before)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.reminder_hours_before, minutes / 60, minutes / 60)
    else -> stringResource(R.string.reminder_minutes_before, minutes)
}

data class EventForm(
    val id: Long = 0,
    val title: String = "",
    val description: String = "",
    val date: LocalDate,
    val allDay: Boolean = false,
    val start: Int,
    val end: Int,
    val tagIds: Set<Long> = emptySet(),
    val reminder: Int? = 15,
    val evaluationEnabled: Boolean = false,
    val score: Int? = null,
    val evaluationNotes: String = "",
)

class EventEditorViewModel(private val app: AppContainer, eventId: Long, date: LocalDate) : ViewModel() {
    var form by state(defaultForm(date))
        private set
    var loaded by state(eventId == 0L)
        private set
    private var original: Event? = null

    val tags = app.repo.tags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (eventId != 0L) viewModelScope.launch {
            app.repo.getEvent(eventId)?.let { ewt ->
                val e = ewt.event
                original = e
                form = EventForm(
                    id = e.id,
                    title = e.title,
                    description = e.description,
                    date = e.localDate,
                    allDay = e.allDay || e.startMinute == null,
                    start = e.startMinute ?: form.start,
                    end = e.endMinute ?: ((e.startMinute ?: form.start) + 60).coerceAtMost(23 * 60 + 59),
                    tagIds = ewt.tags.map { it.id }.toSet(),
                    reminder = e.reminderMinutes,
                    evaluationEnabled = e.evaluationEnabled,
                    score = e.score,
                    evaluationNotes = e.evaluationNotes,
                )
            }
            loaded = true
        }
    }

    fun update(f: (EventForm) -> EventForm) { form = f(form) }

    fun save() {
        val f = form
        val event = Event(
            id = f.id,
            title = f.title.trim(),
            description = f.description.trim(),
            date = f.date.toEpochDay(),
            allDay = f.allDay,
            startMinute = if (f.allDay) null else f.start,
            endMinute = if (f.allDay) null else f.end,
            reminderMinutes = f.reminder,
            evaluationEnabled = f.evaluationEnabled,
            score = if (f.evaluationEnabled) f.score else null,
            evaluationNotes = if (f.evaluationEnabled) f.evaluationNotes.trim() else "",
        )
        app.appScope.launch { app.repo.saveEvent(event, f.tagIds) }
    }

    fun delete() {
        val e = original ?: return
        app.appScope.launch { app.repo.deleteEvent(e) }
    }

    companion object {
        fun defaultForm(date: LocalDate): EventForm {
            val nextHour = (LocalTime.now().hour + 1).coerceAtMost(22)
            return EventForm(date = date, start = nextHour * 60, end = (nextHour + 1) * 60)
        }
    }
}

@Composable
fun EventEditorScreen(eventId: Long, date: LocalDate, onClose: () -> Unit, onManageTags: () -> Unit) {
    val vm = appViewModel(key = "event-$eventId-$date") { EventEditorViewModel(it, eventId, date) }
    val form = vm.form
    val tags by vm.tags.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showDate by rememberSaveable { mutableStateOf(false) }
    var showStart by rememberSaveable { mutableStateOf(false) }
    var showEnd by rememberSaveable { mutableStateOf(false) }
    var showReminderMenu by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var titleError by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (eventId == 0L) R.string.new_event else R.string.edit_event)) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.close)) }
                },
                actions = {
                    if (eventId != 0L) IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                    }
                    Button(
                        onClick = {
                            if (form.title.isBlank()) titleError = true
                            else { vm.save(); onClose() }
                        },
                        enabled = vm.loaded,
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            TextField(
                value = form.title,
                onValueChange = { v -> titleError = false; vm.update { it.copy(title = v) } },
                placeholder = { Text(stringResource(R.string.title), style = MaterialTheme.typography.headlineSmall) },
                textStyle = MaterialTheme.typography.headlineSmall,
                isError = titleError,
                supportingText = if (titleError) {{ Text(stringResource(R.string.title_required)) }} else null,
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    errorContainerColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
            HorizontalDivider(Modifier.padding(vertical = 4.dp))

            // When
            EditorRow(Icons.Outlined.CalendarMonth, onClick = { showDate = true }) {
                Text(Fmt.fullDate(form.date), style = MaterialTheme.typography.bodyLarge)
            }
            EditorRow(Icons.Outlined.Schedule) {
                Text(stringResource(R.string.all_day), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = form.allDay, onCheckedChange = { v -> vm.update { it.copy(allDay = v) } })
            }
            if (!form.allDay) {
                Row(Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeBox(stringResource(R.string.start), Fmt.time(context, form.start), Modifier.weight(1f)) { showStart = true }
                    TimeBox(stringResource(R.string.end), Fmt.time(context, form.end), Modifier.weight(1f)) { showEnd = true }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Reminder
            EditorRow(Icons.Outlined.Notifications, onClick = { showReminderMenu = true }) {
                Column {
                    Text(reminderLabel(form.reminder), style = MaterialTheme.typography.bodyLarge)
                    if (form.allDay && form.reminder != null) Text(
                        stringResource(R.string.reminder_all_day_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DropdownMenu(expanded = showReminderMenu, onDismissRequest = { showReminderMenu = false }) {
                        REMINDER_OPTIONS.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(reminderLabel(opt)) },
                                onClick = { vm.update { it.copy(reminder = opt) }; showReminderMenu = false },
                            )
                        }
                    }
                }
            }

            // Tags
            EditorRow(Icons.AutoMirrored.Outlined.Label, alignTop = true) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.forEach { tag -> TagChip(tag, tag.id in form.tagIds) { sel ->
                        vm.update { it.copy(tagIds = if (sel) it.tagIds + tag.id else it.tagIds - tag.id) }
                    } }
                    TextButton(onClick = onManageTags) {
                        Text(stringResource(if (tags.isEmpty()) R.string.new_tag else R.string.manage_tags))
                    }
                }
            }

            // Description
            EditorRow(Icons.AutoMirrored.Outlined.Notes, alignTop = true) {
                OutlinedTextField(
                    value = form.description,
                    onValueChange = { v -> vm.update { it.copy(description = v) } },
                    label = { Text(stringResource(R.string.description)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Evaluation
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.StarOutline, null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.evaluate_event), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.evaluate_event_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = form.evaluationEnabled, onCheckedChange = { v -> vm.update { it.copy(evaluationEnabled = v) } })
                }
                if (form.evaluationEnabled) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (form.score == null) stringResource(R.string.score_not_rated)
                                else stringResource(R.string.score_value, form.score),
                                style = if (form.score == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f),
                            )
                            if (form.score != null) TextButton(onClick = { vm.update { it.copy(score = null) } }) {
                                Text(stringResource(R.string.clear))
                            }
                        }
                        Slider(
                            value = (form.score ?: 5).toFloat(),
                            onValueChange = { v -> vm.update { it.copy(score = v.roundToInt()) } },
                            valueRange = 0f..10f,
                            steps = 9,
                        )
                        OutlinedTextField(
                            value = form.evaluationNotes,
                            onValueChange = { v -> vm.update { it.copy(evaluationNotes = v) } },
                            label = { Text(stringResource(R.string.evaluation_notes)) },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showDate) DatePickerModal(form.date, onDismiss = { showDate = false }) { d -> vm.update { it.copy(date = d) } }
    if (showStart) TimePickerModal(form.start, onDismiss = { showStart = false }) { m ->
        vm.update {
            val duration = (it.end - it.start).coerceAtLeast(15)
            it.copy(start = m, end = (m + duration).coerceAtMost(23 * 60 + 59))
        }
    }
    if (showEnd) TimePickerModal(form.end, onDismiss = { showEnd = false }) { m ->
        vm.update { it.copy(end = m.coerceAtLeast(it.start)) }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.delete_event_title)) },
        text = { Text(stringResource(R.string.cant_undo)) },
        confirmButton = {
            TextButton(onClick = { confirmDelete = false; vm.delete(); onClose() }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun EditorRow(
    icon: ImageVector,
    onClick: (() -> Unit)? = null,
    alignTop: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = if (alignTop) Alignment.Top else Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = if (alignTop) 6.dp else 0.dp))
        Spacer(Modifier.width(24.dp))
        content()
    }
}

@Composable
private fun TimeBox(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun TagChip(tag: Tag, selected: Boolean, onSelect: (Boolean) -> Unit) {
    FilterChip(
        selected = selected,
        onClick = { onSelect(!selected) },
        label = { Text(tag.name) },
        leadingIcon = { ColorDot(Color(tag.color), size = 12.dp) },
    )
}
