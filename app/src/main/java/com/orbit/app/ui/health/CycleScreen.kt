package com.orbit.app.ui.health

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.CycleDayKind
import com.orbit.app.data.CycleInfo
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.ConnectedSelector
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

@Composable
fun CycleScreen(onBack: () -> Unit) {
    val app = LocalContext.current.container
    val vm = appViewModel { HealthViewModel(it) }
    val cycle by vm.cycle.collectAsStateWithLifecycle()
    val periodDays by app.health.periodDays.collectAsStateWithLifecycle(initialValue = emptyList())
    val today = remember { LocalDate.now() }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    var selectedText by rememberSaveable { mutableStateOf(today.toString()) }
    val selected = LocalDate.parse(selectedText)
    val selectedDay by app.health.day(selected).collectAsStateWithLifecycle(initialValue = null)
    val flow = periodDays.firstOrNull { it.date == selected.toEpochDay() }?.flow

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.health_cycle)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
    ) { padding ->
        val c = cycle
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (c != null && c.periods.isNotEmpty()) item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(cycleHeadline(c, today), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    cycleDetail(c, today)?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { monthText = month.minusMonths(1).toString() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.health_prev_month))
                    }
                    Text(Fmt.monthYear(month), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { monthText = month.plusMonths(1).toString() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.health_next_month))
                    }
                }
            }
            item { CycleMonth(month, c, today, selected) { selectedText = it.toString() } }
            item { CycleLegend() }

            item { SectionTitle(Fmt.weekdayDayMonth(selected)) }
            item {
                val logged = flow != null
                ListItem(
                    headlineContent = { Text(stringResource(R.string.health_period_on_day)) },
                    supportingContent = when (c?.kindOf(selected)) {
                        CycleDayKind.PREDICTED_PERIOD -> ({ Text(stringResource(R.string.health_period_expected)) })
                        CycleDayKind.FERTILE -> ({ Text(stringResource(R.string.health_fertile_day)) })
                        CycleDayKind.OVULATION -> ({ Text(stringResource(R.string.health_ovulation_day)) })
                        else -> null
                    },
                    trailingContent = {
                        Switch(
                            checked = logged,
                            enabled = !selected.isAfter(today),
                            onCheckedChange = { app.appScope.launch { app.health.togglePeriodDay(selected, logged) } },
                        )
                    },
                )
            }
            if (flow != null) item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.health_flow), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    ConnectedSelector(
                        options = listOf(1, 2, 3),
                        selected = flow,
                        label = { stringResource(when (it) { 1 -> R.string.health_flow_light; 2 -> R.string.health_flow_medium; else -> R.string.health_flow_heavy }) },
                        onSelect = { f -> app.appScope.launch { app.health.setFlow(selected, f) } },
                    )
                }
            }
            if (!selected.isAfter(today)) item {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.health_symptoms), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    SymptomChips(selectedDay?.symptomSet.orEmpty()) { key -> app.appScope.launch { app.health.toggleSymptom(selected, key) } }
                }
            }

            if (c != null && c.periods.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.health_cycle_stats)) }
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat(pluralStringResource(R.plurals.health_days, c.averageCycle, c.averageCycle), stringResource(R.string.health_avg_cycle), Modifier.weight(1f))
                        Stat(pluralStringResource(R.plurals.health_days, c.averagePeriod, c.averagePeriod), stringResource(R.string.health_avg_period), Modifier.weight(1f))
                    }
                    if (!c.personal) {
                        Text(
                            stringResource(R.string.health_cycle_default_note),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                item { SectionTitle(stringResource(R.string.health_cycle_history)) }
                val history = c.periods.reversed().take(12)
                items(history, key = { it.start.toString() }) { p ->
                    val index = c.periods.indexOf(p)
                    val next = c.periods.getOrNull(index + 1)
                    val length = (p.endInclusive.toEpochDay() - p.start.toEpochDay() + 1).toInt()
                    ListItem(
                        headlineContent = { Text(if (p.start == p.endInclusive) Fmt.mediumDate(p.start) else Fmt.mediumDate(p.start) + " – " + Fmt.mediumDate(p.endInclusive)) },
                        supportingContent = {
                            Text(
                                listOfNotNull(
                                    pluralStringResource(R.plurals.health_period_length, length, length),
                                    next?.let {
                                        val n = (it.start.toEpochDay() - p.start.toEpochDay()).toInt()
                                        pluralStringResource(R.plurals.health_cycle_length, n, n)
                                    },
                                ).joinToString(" · ")
                            )
                        },
                        leadingContent = { Box(Modifier.size(12.dp).background(CycleColors.period(), CircleShape)) },
                    )
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(16.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CycleMonth(month: YearMonth, cycle: CycleInfo?, today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val first = Fmt.firstDayOfWeek()
    val start = month.atDay(1).let { d -> d.minusDays(((d.dayOfWeek.value - first.value + 7) % 7).toLong()) }
    val period = CycleColors.period()
    val fertile = CycleColors.fertile()
    Column(Modifier.padding(horizontal = 12.dp)) {
        Row {
            for (i in 0 until 7) {
                Text(
                    Fmt.weekdayShort(first.plus(i.toLong())),
                    style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        for (week in 0 until 6) {
            Row {
                for (i in 0 until 7) {
                    val date = start.plusDays((week * 7 + i).toLong())
                    val inMonth = YearMonth.from(date) == month
                    val kind = cycle?.kindOf(date)
                    val isSel = date == selected
                    val bg = when (kind) {
                        CycleDayKind.PERIOD -> period
                        CycleDayKind.FERTILE, CycleDayKind.OVULATION -> fertile.copy(alpha = 0.18f)
                        else -> Color.Transparent
                    }
                    val fg = when (kind) {
                        CycleDayKind.PERIOD -> Color.White
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).padding(3.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .then(
                                when (kind) {
                                    CycleDayKind.PREDICTED_PERIOD -> Modifier.border(2.dp, period, CircleShape)
                                    CycleDayKind.OVULATION -> Modifier.border(2.dp, fertile, CircleShape)
                                    else -> Modifier
                                }
                            )
                            .then(if (isSel) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { onSelect(date) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (date == today) FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (inMonth) fg else fg.copy(alpha = 0.4f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleLegend() {
    val period = CycleColors.period()
    val fertile = CycleColors.fertile()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LegendItem(Modifier.background(period, CircleShape), stringResource(R.string.health_legend_period))
        LegendItem(Modifier.border(2.dp, period, CircleShape), stringResource(R.string.health_legend_expected))
        LegendItem(Modifier.background(fertile.copy(alpha = 0.18f), CircleShape).border(2.dp, fertile, CircleShape), stringResource(R.string.health_legend_fertile))
    }
}

@Composable
private fun LegendItem(swatch: Modifier, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).then(swatch))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
