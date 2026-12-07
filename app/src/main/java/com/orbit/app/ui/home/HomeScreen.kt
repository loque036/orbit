package com.orbit.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.EventWithTags
import com.orbit.app.data.Todo
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.AddMenuFab
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.EventRow
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.TodoRow
import com.orbit.app.ui.todo.TodoEditorSheet
import com.orbit.app.ui.money.LocalCurrency
import com.orbit.app.ui.money.MoneyFmt
import com.orbit.app.ui.money.totalsOf
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import androidx.compose.material.icons.filled.Add
import kotlinx.coroutines.launch

class HomeViewModel(private val app: AppContainer) : ViewModel() {
    val today: LocalDate = LocalDate.now()
    val events = app.repo.eventsBetween(today, today.plusDays(7))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val todos = app.repo.todos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val money = app.money.transactionsBetween(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun toggle(todo: Todo) {
        app.appScope.launch { app.repo.setTodoDone(todo, !todo.done) }
    }
}

@Composable
fun HomeScreen(onOpenEvent: (Long, LocalDate) -> Unit, onOpenTodos: () -> Unit, onOpenCalendar: () -> Unit, onOpenMoney: () -> Unit, onOpenWorkout: () -> Unit, onOpenHealth: () -> Unit = {}) {
    val vm = appViewModel { HomeViewModel(it) }
    val events by vm.events.collectAsStateWithLifecycle()
    val todos by vm.todos.collectAsStateWithLifecycle()
    val money by vm.money.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current
    val activeWorkout by androidx.compose.ui.platform.LocalContext.current.container.workout.state.collectAsStateWithLifecycle()
    val today = vm.today
    var editingTodo by remember { mutableStateOf<Todo?>(null) }
    var newTodo by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val greeting = stringResource(
        when (LocalTime.now().hour) {
            in 5..11 -> R.string.greeting_morning
            in 12..19 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    )
    val todayEvents = events.filter { it.event.localDate == today }
    val upcoming = events.filter { it.event.localDate.isAfter(today) }
    val pending = todos.filter { !it.done && (it.localDueDate == null || !it.localDueDate!!.isAfter(today)) }
        .sortedWith(compareBy<Todo>({ it.dueDate == null }, { it.dueDate }, { it.dueMinute }))

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(greeting, fontWeight = FontWeight.Bold) },
                subtitle = { Text(Fmt.fullDate(today)) },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = { AddMenuFab(onNewEvent = { onOpenEvent(0, today) }, onNewTodo = { newTodo = true }) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            activeWorkout?.let { w ->
                item {
                    androidx.compose.material3.Card(
                        onClick = onOpenWorkout,
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text(stringResource(R.string.gym_in_progress), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text(w.name + " · " + stringResource(R.string.gym_set_of, w.setNumber, w.current.sets), style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(R.string.gym_resume), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            item {
                HomeCard(stringResource(R.string.home_today), stringResource(R.string.nav_calendar), onOpenCalendar) {
                    if (todayEvents.isEmpty()) EmptyText(stringResource(R.string.home_nothing_today))
                    todayEvents.forEach { EventRow(it, onClick = { onOpenEvent(it.event.id, today) }) }
                }
            }
            item {
                HomeCard(stringResource(R.string.home_pending_todos), stringResource(R.string.see_all), onOpenTodos) {
                    if (pending.isEmpty()) EmptyText(stringResource(R.string.home_no_todos))
                    pending.take(6).forEach { TodoRow(it, onToggle = { vm.toggle(it) }, onClick = { editingTodo = it }) }
                }
            }
            item {
                val totals = totalsOf(money)
                HomeCard(stringResource(R.string.home_money), stringResource(R.string.see_all), onOpenMoney) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.money_saved), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MoneyFmt.format(totals.saved, currency), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFmt.format(totals.income, currency, signed = true), style = MaterialTheme.typography.bodyMedium)
                            Text(MoneyFmt.format(-totals.expense, currency), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item { HealthHomeCard(today, onOpenHealth) }
            item {
                HomeCard(stringResource(R.string.home_upcoming), null, null) {
                    if (upcoming.isEmpty()) EmptyText(stringResource(R.string.home_no_upcoming))
                    upcoming.take(8).forEach { e: EventWithTags ->
                        EventRow(e, onClick = { onOpenEvent(e.event.id, e.event.localDate) }, showDate = true)
                    }
                }
            }
        }
    }

    if (newTodo || editingTodo != null) {
        TodoEditorSheet(todo = editingTodo, defaultDate = today, onDismiss = { newTodo = false; editingTodo = null })
    }
}

@Composable
private fun HomeCard(title: String, action: String?, onAction: (() -> Unit)?, content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                )
                if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
            }
            content()
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun HealthHomeCard(today: LocalDate, onOpenHealth: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.container
    val day by app.health.day(today).collectAsStateWithLifecycle(initialValue = null)
    val goal by app.prefs.waterGoalMl.collectAsStateWithLifecycle()
    val glass by app.prefs.glassMl.collectAsStateWithLifecycle()
    val cycle by app.health.cycle.collectAsStateWithLifecycle(initialValue = null)
    val meds by app.health.medications.collectAsStateWithLifecycle(initialValue = emptyList())
    val doses by app.health.doses(today).collectAsStateWithLifecycle(initialValue = emptyList())
    val water = day?.waterMl ?: 0
    val due = meds.filter { it.active }.sumOf { it.minutes.size } - doses.size
    HomeCard(stringResource(R.string.home_health), stringResource(R.string.see_all), onOpenHealth) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.health_water), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(R.string.health_water_of, com.orbit.app.ui.health.formatLitres(water), com.orbit.app.ui.health.formatLitres(goal)),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                )
            }
            androidx.compose.material3.FilledTonalIconButton(onClick = { app.appScope.launch { app.health.addWater(today, glass) } }) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Add, stringResource(R.string.health_water_more, glass))
            }
        }
        val lines = buildList {
            cycle?.takeIf { it.periods.isNotEmpty() }?.let { add(com.orbit.app.ui.health.cycleHeadline(it, today)) }
            if (due > 0) add(androidx.compose.ui.res.pluralStringResource(R.plurals.home_meds_due, due, due))
        }
        lines.forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
    }
}
