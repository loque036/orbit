package com.orbit.app.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.SleepLog
import com.orbit.app.data.WeightEntry
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.DatePickerModal
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import com.orbit.app.ui.components.TimePickerModal
import com.orbit.app.ui.diary.MOODS
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@Composable
fun SleepScreen(onBack: () -> Unit, onOpenConnect: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val vm = appViewModel { HealthViewModel(it) }
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    val hc by vm.hc.collectAsStateWithLifecycle()
    val nights by vm.nights.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Long?>(null) }
    val today = remember { LocalDate.now() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.health_sleep)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.health_sleep_log)) },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (!hc.connected && hc.loaded) item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.health_sleep_hc_hint)) },
                    supportingContent = {
                        OutlinedButton(onClick = onOpenConnect, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.health_connect_button)) }
                    },
                )
            }
            val perDay = HealthViewModel.sleepPerDay(nights)
            if (perDay.isNotEmpty()) item {
                val days = (13 downTo 0).map { today.minusDays(it.toLong()) }
                val avg = days.mapNotNull { perDay[it] }.takeIf { it.isNotEmpty() }?.average()?.toInt()
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.health_sleep_14), style = MaterialTheme.typography.titleMedium)
                    avg?.let {
                        Text(
                            stringResource(R.string.health_sleep_avg, formatMinutes(context, it)),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    DailyBarChart(
                        days = days,
                        values = days.mapNotNull { d -> perDay[d]?.let { d to it / 60.0 } }.toMap(),
                        format = { formatMinutes(context, Math.round(it * 60).toInt()) },
                        dayLabel = { it.dayOfMonth.toString() },
                        goal = 8.0,
                        readoutLabel = { Fmt.weekdayDayMonth(it) },
                    )
                }
            }
            item { SectionTitle(stringResource(R.string.health_sleep_nights)) }
            if (nights.isEmpty()) item { EmptyText(stringResource(R.string.health_sleep_none)) }
            items(nights, key = { (if (it.fromHealthConnect) "hc" else "log") + it.start.toEpochMilli() }) { n ->
                val zone = ZoneId.systemDefault()
                val from = n.start.atZone(zone).toLocalTime()
                val to = n.end.atZone(zone).toLocalTime()
                ListItem(
                    headlineContent = { Text(formatMinutes(context, n.minutesAsleep)) },
                    overlineContent = { Text(Fmt.relativeDay(context, n.date)) },
                    supportingContent = {
                        Text(
                            listOfNotNull(
                                Fmt.time(context, from.hour * 60 + from.minute) + " – " + Fmt.time(context, to.hour * 60 + to.minute),
                                stringResource(if (n.fromHealthConnect) R.string.health_source_hc else R.string.health_source_manual),
                                n.quality?.let { MOODS[it - 1] },
                            ).joinToString(" · ")
                        )
                    },
                    trailingContent = n.logId?.let { id ->
                        { IconButton(onClick = { deleting = id }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) } }
                    },
                )
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }

    if (adding) SleepDialog(onDismiss = { adding = false }) { log ->
        adding = false
        app.appScope.launch { app.health.addSleep(log) }
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.health_sleep_delete)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    app.appScope.launch { app.health.deleteSleep(SleepLog(id = id, start = 0, end = 0)) }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SleepDialog(onDismiss: () -> Unit, onSave: (SleepLog) -> Unit) {
    val context = LocalContext.current
    var wakeDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var bed by rememberSaveable { mutableIntStateOf(23 * 60) }
    var wake by rememberSaveable { mutableIntStateOf(7 * 60) }
    var quality by rememberSaveable { mutableStateOf<Int?>(null) }
    var picking by rememberSaveable { mutableStateOf("") }
    val date = LocalDate.parse(wakeDate)
    // Bedtime after the wake-up time means it was the evening before.
    val bedDate = if (bed > wake) date.minusDays(1) else date
    val zone = ZoneId.systemDefault()
    val start = bedDate.atStartOfDay(zone).plusMinutes(bed.toLong()).toInstant().toEpochMilli()
    val end = date.atStartOfDay(zone).plusMinutes(wake.toLong()).toInstant().toEpochMilli()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.health_sleep_log)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { picking = "date" }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.health_sleep_woke_on, Fmt.mediumDate(date)))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { picking = "bed" }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.health_sleep_bed, Fmt.time(context, bed)))
                    }
                    OutlinedButton(onClick = { picking = "wake" }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.health_sleep_wake, Fmt.time(context, wake)))
                    }
                }
                Text(formatMinutes(context, ((end - start) / 60_000).toInt()), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.health_sleep_quality), style = MaterialTheme.typography.labelLarge)
                ScalePicker(quality, stringArrayResource(R.array.health_sleep_quality_labels).toList(), emoji = true) { quality = it }
            }
        },
        confirmButton = {
            TextButton(enabled = end > start, onClick = { onSave(SleepLog(start = start, end = end, quality = quality)) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    when (picking) {
        "date" -> DatePickerModal(date, onDismiss = { picking = "" }) { wakeDate = it.toString(); picking = "" }
        "bed" -> TimePickerModal(bed, onDismiss = { picking = "" }) { bed = it; picking = "" }
        "wake" -> TimePickerModal(wake, onDismiss = { picking = "" }) { wake = it; picking = "" }
    }
}

@Composable
fun WeightScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val weights by app.health.weights.collectAsStateWithLifecycle(initialValue = emptyList())
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WeightEntry?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.health_weight)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.health_weight_log)) },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (weights.size >= 2) item {
                WeightLineChart(
                    points = weights.takeLast(60).map { LocalDate.ofEpochDay(it.date) to it.kg },
                    dateLabel = { Fmt.mediumDate(it) },
                    modifier = Modifier.padding(16.dp),
                )
            }
            item { SectionTitle(stringResource(R.string.health_weight_history)) }
            if (weights.isEmpty()) item { EmptyText(stringResource(R.string.health_weight_none)) }
            items(weights.reversed(), key = { it.id }) { w ->
                ListItem(
                    headlineContent = { Text(formatKg(w.kg)) },
                    supportingContent = { Text(Fmt.relativeDay(context, LocalDate.ofEpochDay(w.date))) },
                    trailingContent = { IconButton(onClick = { deleting = w }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) } },
                )
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }

    if (adding) {
        var text by rememberSaveable { mutableStateOf(weights.lastOrNull()?.kg?.toString() ?: "") }
        var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
        var pickDate by rememberSaveable { mutableStateOf(false) }
        val kg = text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.health_weight_log)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.health_weight_kg)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(Fmt.mediumDate(LocalDate.parse(dateText)))
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = kg != null, onClick = {
                    adding = false
                    app.appScope.launch { app.health.addWeight(LocalDate.parse(dateText), kg!!) }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
        )
        if (pickDate) DatePickerModal(LocalDate.parse(dateText), onDismiss = { pickDate = false }) { dateText = it.toString(); pickDate = false }
    }
    deleting?.let { w ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.health_weight_delete)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    app.appScope.launch { app.health.deleteWeight(w) }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
