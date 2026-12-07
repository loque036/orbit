package com.orbit.app.ui.gym

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Exercise
import com.orbit.app.data.ExerciseCategory
import com.orbit.app.data.TopWeight
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import com.orbit.app.ui.money.ChartColors
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun ExerciseEditorScreen(exerciseId: Long, onClose: () -> Unit) {
    val app = LocalContext.current.container
    var loaded by remember { mutableStateOf(exerciseId == 0L) }
    var original by remember { mutableStateOf<Exercise?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("strength") }
    var intensity by rememberSaveable { mutableIntStateOf(2) }
    var objective by rememberSaveable { mutableStateOf("") }
    var material by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableStateOf("3") }
    var reps by rememberSaveable { mutableStateOf("10") }
    var rest by rememberSaveable { mutableStateOf("90") }
    var usesWeight by rememberSaveable { mutableStateOf(false) }
    var weight by rememberSaveable { mutableStateOf("") }
    var nameError by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(exerciseId) {
        if (exerciseId != 0L && !loaded) {
            app.gym.getExercise(exerciseId)?.let { e ->
                original = e
                name = e.name; category = e.category; intensity = e.intensity
                objective = e.objective; material = e.material; description = e.description
                sets = e.sets.toString(); reps = e.reps.toString(); rest = e.restSeconds.toString()
                usesWeight = e.usesWeight; weight = e.weightKg?.let { formatKg(it).removeSuffix(" kg") } ?: ""
            }
            loaded = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (exerciseId == 0L) R.string.gym_new_exercise else R.string.gym_edit_exercise)) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.close)) } },
                actions = {
                    if (exerciseId != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                    Button(
                        enabled = loaded,
                        onClick = {
                            if (name.isBlank()) { nameError = true; return@Button }
                            val e = (original ?: Exercise(name = "")).copy(
                                name = name.trim(), category = category, intensity = intensity,
                                objective = objective.trim(), material = material.trim(), description = description.trim(),
                                sets = sets.toIntOrNull()?.coerceIn(1, 50) ?: 3,
                                reps = reps.toIntOrNull()?.coerceIn(0, 999) ?: 10,
                                restSeconds = rest.toIntOrNull()?.coerceIn(0, 3600) ?: 90,
                                usesWeight = usesWeight,
                                weightKg = if (usesWeight) parseKg(weight) else null,
                            )
                            app.appScope.launch { app.gym.saveExercise(e) }
                            onClose()
                        },
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name, onValueChange = { name = it; nameError = false },
                label = { Text(stringResource(R.string.tag_name)) }, singleLine = true,
                isError = nameError, supportingText = if (nameError) {{ Text(stringResource(R.string.title_required)) }} else null,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.gym_category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExerciseCategory.ALL.forEach { c ->
                    FilterChip(
                        selected = c == category, onClick = { category = c },
                        label = { Text(stringResource(categoryRes(c))) },
                        leadingIcon = { Icon(categoryIcon(c), null) },
                    )
                }
            }
            Text(stringResource(R.string.gym_intensity), style = MaterialTheme.typography.labelLarge)
            com.orbit.app.ui.components.ConnectedSelector(
                options = listOf(1, 2, 3), selected = intensity,
                label = { stringResource(intensityRes(it)) }, onSelect = { intensity = it },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(stringResource(R.string.gym_sets), sets, { sets = it }, Modifier.weight(1f))
                NumberField(stringResource(R.string.gym_reps), reps, { reps = it }, Modifier.weight(1f))
                NumberField(stringResource(R.string.gym_rest_label), rest, { rest = it }, Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.gym_uses_weight), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.gym_uses_weight_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = usesWeight, onCheckedChange = { usesWeight = it })
            }
            if (usesWeight) OutlinedTextField(
                value = weight, onValueChange = { weight = it },
                label = { Text(stringResource(R.string.gym_weight)) }, suffix = { Text("kg") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = objective, onValueChange = { objective = it },
                label = { Text(stringResource(R.string.gym_objective)) },
                placeholder = { Text(stringResource(R.string.gym_objective_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = material, onValueChange = { material = it },
                label = { Text(stringResource(R.string.gym_material)) },
                placeholder = { Text(stringResource(R.string.gym_material_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text(stringResource(R.string.description)) }, minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.gym_delete_exercise_title)) },
        text = { Text(stringResource(R.string.gym_delete_exercise_message)) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                original?.let { e -> app.appScope.launch { app.gym.deleteExercise(e) } }
                onClose()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(4)) },
        label = { Text(label, maxLines = 1) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun ExerciseDetailScreen(exerciseId: Long, onBack: () -> Unit, onEdit: () -> Unit, onOpenWorkout: () -> Unit) {
    val app = LocalContext.current.container
    val exercise by app.gym.exercise(exerciseId).collectAsStateWithLifecycle(initialValue = null)
    val recent by app.gym.recentSets(exerciseId).collectAsStateWithLifecycle(initialValue = emptyList())
    val tops by app.gym.topWeights(exerciseId).collectAsStateWithLifecycle(initialValue = emptyList())
    val active by app.workout.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(exercise?.name ?: "", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = { IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.gym_edit_exercise)) } },
            )
        },
    ) { padding ->
        val e = exercise ?: return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(stringResource(categoryRes(e.category))) }, leadingIcon = { Icon(categoryIcon(e.category), null) })
                AssistChip(onClick = {}, label = { Text(stringResource(R.string.gym_intensity_value, stringResource(intensityRes(e.intensity)))) })
            }
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(exercisePlan(e), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (active == null) app.workout.start(e.name, null, listOf(e))
                            onOpenWorkout()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text(
                            stringResource(if (active == null) R.string.gym_start else R.string.gym_resume),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            listOf(
                R.string.gym_objective to e.objective,
                R.string.gym_material to e.material,
                R.string.description to e.description,
            ).filter { it.second.isNotBlank() }.forEach { (label, value) ->
                ListItem(overlineContent = { Text(stringResource(label)) }, headlineContent = { Text(value) })
            }
            if (e.usesWeight && tops.size >= 2) {
                SectionTitle(stringResource(R.string.gym_progress))
                WeightChart(tops, Modifier.padding(horizontal = 16.dp))
            }
            SectionTitle(stringResource(R.string.gym_recent_sets))
            if (recent.isEmpty()) EmptyText(stringResource(R.string.gym_no_sets_yet))
            recent.groupBy { java.time.Instant.ofEpochMilli(it.completedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
                .forEach { (day, sets) ->
                    ListItem(
                        headlineContent = { Text(Fmt.relativeDay(context, day)) },
                        supportingContent = {
                            Text(sets.sortedBy { it.setNumber }.joinToString("  ·  ") { s ->
                                (s.weightKg?.let { formatKg(it) + " × " } ?: "") + s.reps
                            })
                        },
                    )
                }
            Spacer(Modifier.height(32.dp))
        }
    }
}

/** Best weight per workout: one series, so no legend; tap a point to read it. */
@Composable
private fun WeightChart(points: List<TopWeight>, modifier: Modifier) {
    val line = ChartColors.income()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    val axis = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    var selected by remember(points) { mutableIntStateOf(points.lastIndex) }
    val minW = points.minOf { it.weightKg }
    val maxW = points.maxOf { it.weightKg }
    val range = (maxW - minW).takeIf { it > 0 } ?: 1.0
    val sel = points[selected.coerceIn(0, points.lastIndex)]
    Column(modifier) {
        Text(
            "${Fmt.mediumDate(LocalDate.ofEpochDay(sel.date))}: ${formatKg(sel.weightKg)}",
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        val description = points.joinToString("; ") { "${Fmt.mediumDate(LocalDate.ofEpochDay(it.date))}: ${formatKg(it.weightKg)}" }
        Canvas(
            Modifier.fillMaxWidth().height(160.dp)
                .semantics { contentDescription = description }
                .pointerInput(points) {
                    detectTapGestures { pos ->
                        val left = 56.dp.toPx()
                        val step = (size.width - left - 8.dp.toPx()) / (points.size - 1)
                        selected = ((pos.x - left) / step).let { kotlin.math.round(it).toInt() }.coerceIn(0, points.lastIndex)
                    }
                }
        ) {
            val left = 56.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 8.dp.toPx()
            val bottom = size.height - 8.dp.toPx()
            listOf(minW, maxW).distinct().forEach { v ->
                val y = bottom - ((v - minW) / range * (bottom - top)).toFloat()
                drawLine(grid, Offset(left, y), Offset(right, y), 1f)
                val t = measurer.measure(formatKg(v), axis)
                drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y - t.size.height / 2f))
            }
            val step = (right - left) / (points.size - 1)
            val pts = points.mapIndexed { i, p -> Offset(left + step * i, bottom - ((p.weightKg - minW) / range * (bottom - top)).toFloat()) }
            pts.zipWithNext().forEach { (a, b) -> drawLine(line, a, b, 2.dp.toPx(), StrokeCap.Round) }
            pts.forEachIndexed { i, p ->
                val r = if (i == selected) 6.dp.toPx() else 4.dp.toPx()
                drawCircle(surface, r + 2.dp.toPx(), p)
                drawCircle(line, r, p)
            }
            if (selected in pts.indices) drawCircle(line, 9.dp.toPx(), pts[selected], style = Stroke(2.dp.toPx()))
        }
    }
}
