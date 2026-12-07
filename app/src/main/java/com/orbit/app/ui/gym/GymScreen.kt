package com.orbit.app.ui.gym

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.orbit.app.data.Exercise
import com.orbit.app.ui.components.ConnectedSelector
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import kotlinx.coroutines.launch

private enum class GymTab { EXERCISES, ROUTINES, HISTORY }

@Composable
fun GymScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onEditExercise: (Long) -> Unit,
    onEditRoutine: (Long) -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenWorkout: () -> Unit,
) {
    val app = LocalContext.current.container
    val exercises by app.gym.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val routines by app.gym.routines.collectAsStateWithLifecycle(initialValue = emptyList())
    val links by app.gym.routineLinks.collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by app.gym.sessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val active by app.workout.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(GymTab.EXERCISES) }

    fun quickStart(e: Exercise) {
        app.workout.start(e.name, null, listOf(e))
        onOpenWorkout()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.module_gym), fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
        floatingActionButton = {
            when (tab) {
                GymTab.EXERCISES -> ExtendedFloatingActionButton(
                    onClick = { onEditExercise(0) },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text(stringResource(R.string.gym_new_exercise)) },
                )
                GymTab.ROUTINES -> ExtendedFloatingActionButton(
                    onClick = { onEditRoutine(0) },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text(stringResource(R.string.gym_new_routine)) },
                )
                GymTab.HISTORY -> Unit
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            active?.let { s ->
                Card(
                    onClick = onOpenWorkout,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Timer, null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.gym_in_progress), style = MaterialTheme.typography.titleMedium)
                            Text(s.name, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(stringResource(R.string.gym_resume), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
            ConnectedSelector(
                options = GymTab.entries,
                selected = tab,
                label = {
                    stringResource(
                        when (it) {
                            GymTab.EXERCISES -> R.string.gym_exercises
                            GymTab.ROUTINES -> R.string.gym_routines
                            GymTab.HISTORY -> R.string.gym_history
                        }
                    )
                },
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 96.dp)) {
                when (tab) {
                    GymTab.EXERCISES -> {
                        if (exercises.isEmpty()) item { EmptyText(stringResource(R.string.gym_no_exercises)) }
                        exercises.groupBy { it.category }.toSortedMap(compareBy { com.orbit.app.data.ExerciseCategory.ALL.indexOf(it) })
                            .forEach { (cat, list) ->
                                item(key = "c$cat") { SectionTitle(stringResource(categoryRes(cat))) }
                                items(list, key = { it.id }) { e ->
                                    ListItem(
                                        headlineContent = { Text(e.name) },
                                        supportingContent = { Text(exercisePlan(e)) },
                                        leadingContent = { Icon(categoryIcon(e.category), null, tint = MaterialTheme.colorScheme.primary) },
                                        trailingContent = {
                                            FilledIconButton(onClick = { quickStart(e) }, enabled = active == null) {
                                                Icon(Icons.Filled.PlayArrow, stringResource(R.string.gym_start))
                                            }
                                        },
                                        modifier = Modifier.clickable { onOpenExercise(e.id) },
                                    )
                                }
                            }
                    }
                    GymTab.ROUTINES -> {
                        if (routines.isEmpty()) item { EmptyText(stringResource(R.string.gym_no_routines)) }
                        items(routines, key = { it.id }) { r ->
                            val count = links.count { it.routineId == r.id }
                            ListItem(
                                headlineContent = { Text(r.name) },
                                supportingContent = { Text(pluralStringResource(R.plurals.gym_exercise_count, count, count)) },
                                trailingContent = {
                                    FilledIconButton(
                                        onClick = {
                                            app.appScope.launch {
                                                val list = app.gym.routineExercises(r.id)
                                                app.workout.start(r.name, r.id, list)
                                            }
                                            onOpenWorkout()
                                        },
                                        enabled = active == null && count > 0,
                                    ) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.gym_start)) }
                                },
                                modifier = Modifier.clickable { onEditRoutine(r.id) },
                            )
                        }
                    }
                    GymTab.HISTORY -> {
                        if (sessions.isEmpty()) item { EmptyText(stringResource(R.string.gym_no_history)) }
                        items(sessions, key = { it.id }) { s ->
                            val minutes = ((s.endedAt ?: System.currentTimeMillis()) - s.startedAt) / 60_000
                            val parts = buildList {
                                add(pluralStringResource(R.plurals.gym_set_count, s.setCount, s.setCount))
                                add(stringResource(R.string.gym_minutes, minutes))
                                s.volumeKg?.takeIf { it > 0 }?.let { add(stringResource(R.string.gym_volume, formatKg(it))) }
                            }
                            ListItem(
                                overlineContent = { Text(Fmt.fullDate(s.localDate)) },
                                headlineContent = { Text(s.name) },
                                supportingContent = { Text(parts.joinToString(" · ")) },
                                modifier = Modifier.clickable { onOpenSession(s.id) },
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}
