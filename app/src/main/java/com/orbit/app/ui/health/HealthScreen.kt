package com.orbit.app.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.CycleInfo
import com.orbit.app.data.HealthDay
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.Fmt
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun HealthScreen(
    onBack: () -> Unit,
    onOpenCycle: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenMedications: () -> Unit,
    onOpenConnect: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.container
    val vm = appViewModel { HealthViewModel(it) }
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    val today = remember { LocalDate.now() }
    val day by app.health.day(today).collectAsStateWithLifecycle(initialValue = null)
    val goal by app.prefs.waterGoalMl.collectAsStateWithLifecycle()
    val glass by app.prefs.glassMl.collectAsStateWithLifecycle()
    val cycle by vm.cycle.collectAsStateWithLifecycle()
    val hc by vm.hc.collectAsStateWithLifecycle()
    val nights by vm.nights.collectAsStateWithLifecycle()
    val weights by app.health.weights.collectAsStateWithLifecycle(initialValue = emptyList())
    val meds by app.health.medications.collectAsStateWithLifecycle(initialValue = emptyList())
    val doses by app.health.doses(today).collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.module_health)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = { IconButton(onClick = onOpenConnect) { Icon(Icons.Outlined.Settings, stringResource(R.string.health_connect_title)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item { TodayCard(today, day, goal, glass) }

            val active = meds.filter { it.active && it.minutes.isNotEmpty() }
            item {
                HealthCard(stringResource(R.string.health_medications), stringResource(R.string.health_manage), onOpenMedications) {
                    if (active.isEmpty()) {
                        Text(stringResource(R.string.health_no_medications), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    active.flatMap { m -> m.minutes.map { m to it } }.sortedBy { it.second }.forEach { (m, minute) ->
                        val taken = doses.any { it.medicationId == m.id && it.minute == minute }
                        ListItem(
                            headlineContent = { Text(m.name) },
                            supportingContent = { Text(listOf(Fmt.time(context, minute), m.dose).filter { it.isNotBlank() }.joinToString(" · ")) },
                            trailingContent = {
                                Checkbox(checked = taken, onCheckedChange = { c ->
                                    app.appScope.launch { app.health.setDoseTaken(m.id, today, minute, c) }
                                })
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }

            item { CycleCard(cycle, today, onOpenCycle) }

            item {
                HealthCard(stringResource(R.string.health_sleep), stringResource(R.string.see_all), onOpenSleep) {
                    val last = nights.firstOrNull()
                    if (last == null) {
                        Text(
                            stringResource(if (hc.connected) R.string.health_sleep_none_connected else R.string.health_sleep_none),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        BigValue(Icons.Outlined.Bedtime, formatMinutes(context, last.minutesAsleep), Fmt.relativeDay(context, last.date))
                        Spacer(Modifier.height(12.dp))
                        val perDay = HealthViewModel.sleepPerDay(nights)
                        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
                        DailyBarChart(
                            days = days,
                            values = days.mapNotNull { d -> perDay[d]?.let { d to it / 60.0 } }.toMap(),
                            format = { formatMinutes(context, Math.round(it * 60).toInt()) },
                            dayLabel = { Fmt.weekdayShort(it.dayOfWeek) },
                        )
                    }
                }
            }

            item {
                HealthCard(stringResource(R.string.health_activity)) {
                    if (!hc.connected) {
                        Text(stringResource(R.string.health_activity_connect), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(onClick = onOpenConnect) { Text(stringResource(R.string.health_connect_button)) }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            BigValue(Icons.AutoMirrored.Outlined.DirectionsWalk, formatCount(hc.steps[today] ?: 0), stringResource(R.string.health_steps_today))
                            hc.heart?.let {
                                BigValue(Icons.Outlined.Favorite, stringResource(R.string.health_bpm, it.avg), stringResource(R.string.health_bpm_range, it.min, it.max))
                            }
                        }
                        if (hc.steps.values.any { it > 0 }) {
                        Spacer(Modifier.height(12.dp))
                        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
                        DailyBarChart(
                            days = days,
                            values = hc.steps.mapValues { it.value.toDouble() },
                            format = { formatCount(it.toLong()) },
                            dayLabel = { Fmt.weekdayShort(it.dayOfWeek) },
                        )
                        }
                    }
                }
            }

            item {
                HealthCard(stringResource(R.string.health_weight), stringResource(R.string.see_all), onOpenWeight) {
                    val last = weights.lastOrNull()
                    if (last == null) {
                        Text(stringResource(R.string.health_weight_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val month = weights.filter { it.date >= today.minusDays(30).toEpochDay() }
                        val change = if (month.size >= 2) month.last().kg - month.first().kg else null
                        Text(formatKg(last.kg), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(
                                Fmt.relativeDay(context, LocalDate.ofEpochDay(last.date)),
                                change?.let { stringResource(R.string.health_weight_change_30, (if (it > 0) "+" else if (it < 0) "−" else "") + formatKg(kotlin.math.abs(it))) },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun BigValue(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TodayCard(today: LocalDate, day: HealthDay?, goal: Int, glass: Int) {
    val app = LocalContext.current.container
    val water = day?.waterMl ?: 0
    HealthCard(stringResource(R.string.health_today)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WaterDrop, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.health_water_of, formatLitres(water), formatLitres(goal)),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                LinearWavyProgressIndicator(progress = { (water.toFloat() / goal).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = { app.appScope.launch { app.health.addWater(today, -glass) } }, enabled = water > 0) {
                Icon(Icons.Filled.Remove, stringResource(R.string.health_water_less))
            }
            FilledTonalIconButton(onClick = { app.appScope.launch { app.health.addWater(today, glass) } }) {
                Icon(Icons.Filled.Add, stringResource(R.string.health_water_more, glass))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.health_mood), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        ScalePicker(day?.mood, stringArrayResource(R.array.health_mood_labels).toList(), emoji = true) { v ->
            app.appScope.launch { app.health.setMood(today, v) }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.health_energy), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        ScalePicker(day?.energy, stringArrayResource(R.array.health_energy_labels).toList(), emoji = false) { v ->
            app.appScope.launch { app.health.setEnergy(today, v) }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.health_symptoms), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        SymptomChips(day?.symptomSet.orEmpty()) { key -> app.appScope.launch { app.health.toggleSymptom(today, key) } }
    }
}

@Composable
private fun CycleCard(cycle: CycleInfo?, today: LocalDate, onOpenCycle: () -> Unit) {
    val app = LocalContext.current.container
    HealthCard(stringResource(R.string.health_cycle), stringResource(R.string.health_open_calendar), onOpenCycle) {
        if (cycle == null) return@HealthCard
        if (cycle.periods.isEmpty()) {
            Text(stringResource(R.string.health_cycle_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(cycleHeadline(cycle, today), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            cycleDetail(cycle, today)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        val loggedToday = cycle?.kindOf(today) == com.orbit.app.data.CycleDayKind.PERIOD
        if (loggedToday) {
            OutlinedButton(onClick = { app.appScope.launch { app.health.togglePeriodDay(today, logged = true) } }) {
                Text(stringResource(R.string.health_period_unlog_today))
            }
        } else {
            Button(onClick = { app.appScope.launch { app.health.togglePeriodDay(today, logged = false) } }) {
                Text(stringResource(R.string.health_period_log_today))
            }
        }
    }
}

@Composable
fun cycleHeadline(cycle: CycleInfo, today: LocalDate): String {
    val kind = cycle.kindOf(today)
    val lastStart = cycle.periods.last().start
    val periodDay = (today.toEpochDay() - lastStart.toEpochDay() + 1).toInt()
    return when {
        kind == com.orbit.app.data.CycleDayKind.PERIOD -> stringResource(R.string.health_period_day, periodDay)
        cycle.lateDays > 0 -> pluralStringResource(R.plurals.health_period_late, cycle.lateDays, cycle.lateDays)
        cycle.nextPeriod != null -> {
            val n = (cycle.nextPeriod.toEpochDay() - today.toEpochDay()).toInt()
            if (n <= 0) stringResource(R.string.health_period_expected_today)
            else pluralStringResource(R.plurals.health_period_in, n, n)
        }
        else -> ""
    }
}

@Composable
fun cycleDetail(cycle: CycleInfo, today: LocalDate): String? {
    val parts = mutableListOf<String>()
    cycle.cycleDay?.let { parts += stringResource(R.string.health_cycle_day, it) }
    val fertile = cycle.fertile
    if (fertile != null) {
        parts += if (today in fertile) stringResource(R.string.health_fertile_now)
        else stringResource(R.string.health_fertile_from, Fmt.weekdayDayMonth(fertile.start))
    }
    return parts.joinToString(" · ").ifEmpty { null }
}
