package com.orbit.app.ui.gym

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Routine
import com.orbit.app.data.WorkoutSession
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import kotlinx.coroutines.launch

@Composable
fun RoutineEditorScreen(routineId: Long, onClose: () -> Unit, onOpenWorkout: () -> Unit) {
    val app = LocalContext.current.container
    val allExercises by app.gym.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val byId = remember(allExercises) { allExercises.associateBy { it.id } }
    val active by app.workout.state.collectAsStateWithLifecycle()
    var original by remember { mutableStateOf<Routine?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    val ids = remember { mutableStateListOf<Long>() }
    var loaded by remember { mutableStateOf(routineId == 0L) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var nameError by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(routineId) {
        if (routineId != 0L && !loaded) {
            original = app.gym.getRoutine(routineId)
            name = original?.name ?: ""
            ids.clear(); ids.addAll(app.gym.routineExercises(routineId).map { it.id })
            loaded = true
        }
    }

    fun save(): Boolean {
        if (name.isBlank()) { nameError = true; return false }
        val r = (original ?: Routine(name = "")).copy(name = name.trim())
        val list = ids.toList()
        app.appScope.launch { app.gym.saveRoutine(r, list) }
        return true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (routineId == 0L) R.string.gym_new_routine else R.string.gym_edit_routine)) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.close)) } },
                actions = {
                    if (routineId != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                    Button(enabled = loaded, onClick = { if (save()) onClose() }, modifier = Modifier.padding(end = 8.dp)) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; nameError = false },
                    label = { Text(stringResource(R.string.tag_name)) },
                    placeholder = { Text(stringResource(R.string.gym_routine_name_hint)) },
                    isError = nameError, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
            item { SectionTitle(stringResource(R.string.gym_exercises)) }
            if (ids.isEmpty()) item { EmptyText(stringResource(R.string.gym_routine_empty)) }
            itemsIndexed(ids.toList(), key = { i, id -> "$i-$id" }) { i, id ->
                val e = byId[id] ?: return@itemsIndexed
                ListItem(
                    headlineContent = { Text("${i + 1}. ${e.name}") },
                    supportingContent = { Text(exercisePlan(e)) },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { if (i > 0) { ids.removeAt(i); ids.add(i - 1, id) } }, enabled = i > 0) {
                                Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.gym_move_up))
                            }
                            IconButton(onClick = { if (i < ids.lastIndex) { ids.removeAt(i); ids.add(i + 1, id) } }, enabled = i < ids.lastIndex) {
                                Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.gym_move_down))
                            }
                            IconButton(onClick = { ids.removeAt(i) }) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
                        }
                    },
                )
            }
            item {
                Column(Modifier.padding(16.dp)) {
                    OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, null)
                        Text(stringResource(R.string.gym_add_exercises), modifier = Modifier.padding(start = 8.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        enabled = ids.isNotEmpty() && active == null && loaded,
                        onClick = {
                            if (save()) {
                                app.workout.start(name.trim(), original?.id, ids.mapNotNull { byId[it] })
                                onOpenWorkout()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text(stringResource(R.string.gym_start_routine), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }

    if (picking) {
        val chosen = remember { mutableStateListOf<Long>() }
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.gym_add_exercises)) },
            text = {
                if (allExercises.isEmpty()) Text(stringResource(R.string.gym_no_exercises))
                else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(allExercises, key = { it.id }) { e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { if (e.id in chosen) chosen.remove(e.id) else chosen.add(e.id) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = e.id in chosen, onCheckedChange = { if (it) chosen.add(e.id) else chosen.remove(e.id) })
                            Text(e.name)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { ids.addAll(chosen); picking = false }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.gym_delete_routine_title)) },
        text = { Text(stringResource(R.string.gym_delete_routine_message)) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                original?.let { r -> app.appScope.launch { app.gym.deleteRoutine(r) } }
                onClose()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun SessionDetailScreen(sessionId: Long, onBack: () -> Unit) {
    val app = LocalContext.current.container
    val sets by app.gym.setsOfSession(sessionId).collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises by app.gym.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    var session by remember { mutableStateOf<WorkoutSession?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(sessionId) { session = app.gym.getSession(sessionId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(session?.name ?: "", fontWeight = FontWeight.SemiBold)
                        session?.let { Text(Fmt.fullDate(it.localDate), style = MaterialTheme.typography.bodySmall) }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = { IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            session?.let { s ->
                item {
                    val minutes = ((s.endedAt ?: System.currentTimeMillis()) - s.startedAt) / 60_000
                    val volume = sets.sumOf { (it.weightKg ?: 0.0) * it.reps }
                    Text(
                        listOfNotNull(
                            pluralStringResource(R.plurals.gym_set_count, sets.size, sets.size),
                            stringResource(R.string.gym_minutes, minutes),
                            volume.takeIf { it > 0 }?.let { stringResource(R.string.gym_volume, formatKg(it)) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            sets.groupBy { it.exerciseId }.forEach { (exId, list) ->
                item(key = "e$exId") {
                    ListItem(
                        headlineContent = { Text(byId[exId]?.name ?: "—", fontWeight = FontWeight.SemiBold) },
                        supportingContent = {
                            Column {
                                list.forEach { s ->
                                    Text(
                                        stringResource(R.string.gym_set_line, s.setNumber, s.reps) +
                                            (s.weightKg?.let { " · " + formatKg(it) } ?: "") +
                                            " · " + formatDuration(s.durationSeconds.toLong()),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.gym_delete_session_title)) },
        text = { Text(stringResource(R.string.cant_undo)) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                app.appScope.launch { app.gym.deleteSession(sessionId) }
                onBack()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
