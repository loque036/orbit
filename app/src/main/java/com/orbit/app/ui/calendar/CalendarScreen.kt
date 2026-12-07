package com.orbit.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.data.Todo
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.AddMenuFab
import com.orbit.app.ui.components.ColorDot
import com.orbit.app.ui.components.ConnectedSelector
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.EventRow
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.TodoRow
import com.orbit.app.ui.todo.TodoEditorSheet
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.launch

private const val START_PAGE = 10_000
private const val PAGE_COUNT = 20_000

fun startOfWeek(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(Fmt.firstDayOfWeek()))

@Composable
fun CalendarScreen(onOpenEvent: (Long, LocalDate) -> Unit, onOpenTags: () -> Unit, onOpenDiary: (LocalDate) -> Unit, onOpenWorkoutSession: (Long) -> Unit, onOpenCycle: () -> Unit = {}) {
    val vm = appViewModel { CalendarViewModel(it) }
    val mode by vm.mode.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val cycle by vm.cycle.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val scope = rememberCoroutineScope()

    var editingTodo by remember { mutableStateOf<Todo?>(null) }
    var newTodo by rememberSaveable { mutableStateOf(false) }

    // Page index <-> date, per view mode. Today is START_PAGE.
    fun pageOf(date: LocalDate, m: CalendarMode): Int = START_PAGE + when (m) {
        CalendarMode.MONTH -> ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(date)).toInt()
        CalendarMode.WEEK -> ChronoUnit.WEEKS.between(startOfWeek(today), startOfWeek(date)).toInt()
        CalendarMode.DAY -> ChronoUnit.DAYS.between(today, date).toInt()
    }

    val pager = rememberPagerState(initialPage = pageOf(selected, mode)) { PAGE_COUNT }
    LaunchedEffect(mode) {
        pager.scrollToPage(pageOf(vm.selected.value, mode))
        snapshotSettled(pager) { page ->
            val offset = (page - START_PAGE).toLong()
            val current = vm.selected.value
            vm.selected.value = when (mode) {
                CalendarMode.MONTH -> {
                    val month = YearMonth.from(today).plusMonths(offset)
                    if (YearMonth.from(current) == month) current
                    else if (month == YearMonth.from(today)) today else month.atDay(1)
                }
                CalendarMode.WEEK -> {
                    val start = startOfWeek(today).plusWeeks(offset)
                    if (startOfWeek(current) == start) current
                    else start.plusDays(ChronoUnit.DAYS.between(startOfWeek(current), current))
                }
                CalendarMode.DAY -> today.plusDays(offset)
            }
        }
    }

    val title = when (mode) {
        CalendarMode.MONTH -> Fmt.monthYear(YearMonth.from(today).plusMonths((pager.currentPage - START_PAGE).toLong()))
        CalendarMode.WEEK -> Fmt.monthYear(YearMonth.from(startOfWeek(today).plusWeeks((pager.currentPage - START_PAGE).toLong()).plusDays(3)))
        CalendarMode.DAY -> Fmt.monthYear(YearMonth.from(selected))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = {
                        vm.selected.value = today
                        scope.launch { pager.animateScrollToPage(START_PAGE) }
                    }) { Icon(Icons.Outlined.Today, stringResource(R.string.go_to_today)) }
                    IconButton(onClick = onOpenTags) {
                        Icon(Icons.AutoMirrored.Outlined.Label, stringResource(R.string.manage_tags))
                    }
                },
            )
        },
        floatingActionButton = {
            AddMenuFab(onNewEvent = { onOpenEvent(0, selected) }, onNewTodo = { newTodo = true })
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ConnectedSelector(
                options = CalendarMode.entries,
                selected = mode,
                label = {
                    stringResource(
                        when (it) {
                            CalendarMode.MONTH -> R.string.mode_month
                            CalendarMode.WEEK -> R.string.mode_week
                            CalendarMode.DAY -> R.string.mode_day
                        }
                    )
                },
                onSelect = { vm.mode.value = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            when (mode) {
                CalendarMode.MONTH -> {
                    HorizontalPager(state = pager, beyondViewportPageCount = 1, verticalAlignment = Alignment.Top) { page ->
                        val month = YearMonth.from(today).plusMonths((page - START_PAGE).toLong())
                        LaunchedEffect(month) { vm.ensureLoaded(month.atDay(1).minusDays(7), month.atEndOfMonth().plusDays(7)) }
                        MonthGrid(month, selected, today, items, cycle, onSelect = { vm.selected.value = it })
                    }
                    HorizontalDivider(Modifier.padding(top = 4.dp))
                    DayAgenda(
                        date = selected,
                        day = items[selected] ?: DayItems(),
                        onOpenEvent = { onOpenEvent(it, selected) },
                        onToggleTodo = vm::toggleTodo,
                        onOpenTodo = { editingTodo = it },
                        onOpenDiary = { onOpenDiary(selected) },
                        onOpenWorkout = onOpenWorkoutSession,
                        cycleKind = cycle?.kindOf(selected),
                        onOpenCycle = onOpenCycle,
                        modifier = Modifier.weight(1f),
                    )
                }
                CalendarMode.WEEK -> HorizontalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.weight(1f)) { page ->
                    val start = startOfWeek(today).plusWeeks((page - START_PAGE).toLong())
                    val days = (0L until 7L).map { start.plusDays(it) }
                    LaunchedEffect(start) { vm.ensureLoaded(days.first(), days.last()) }
                    TimelineView(
                        days = days,
                        today = today,
                        items = items,
                        onDayHeaderClick = { vm.selected.value = it; vm.mode.value = CalendarMode.DAY },
                        onOpenEvent = { id, date -> onOpenEvent(id, date) },
                        onToggleTodo = vm::toggleTodo,
                        onOpenTodo = { editingTodo = it },
                    )
                }
                CalendarMode.DAY -> HorizontalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.weight(1f)) { page ->
                    val day = today.plusDays((page - START_PAGE).toLong())
                    LaunchedEffect(day) { vm.ensureLoaded(day, day) }
                    TimelineView(
                        days = listOf(day),
                        today = today,
                        items = items,
                        onDayHeaderClick = {},
                        onOpenEvent = { id, date -> onOpenEvent(id, date) },
                        onToggleTodo = vm::toggleTodo,
                        onOpenTodo = { editingTodo = it },
                    )
                }
            }
        }
    }

    if (newTodo || editingTodo != null) {
        TodoEditorSheet(
            todo = editingTodo,
            defaultDate = selected,
            onDismiss = { newTodo = false; editingTodo = null },
        )
    }
}

private suspend fun snapshotSettled(pager: PagerState, onPage: (Int) -> Unit) {
    androidx.compose.runtime.snapshotFlow { pager.settledPage }.collect { onPage(it) }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    items: Map<LocalDate, DayItems>,
    cycle: com.orbit.app.data.CycleInfo?,
    onSelect: (LocalDate) -> Unit,
) {
    val firstDow = Fmt.firstDayOfWeek()
    val first = month.atDay(1)
    val offset = (first.dayOfWeek.value - firstDow.value + 7) % 7
    val gridStart = first.minusDays(offset.toLong())
    val weeks = ((offset + month.lengthOfMonth()) + 6) / 7

    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            repeat(7) { i ->
                Text(
                    Fmt.weekdayShort(firstDow.plus(i.toLong())),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        repeat(weeks) { w ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { d ->
                    val date = gridStart.plusDays((w * 7 + d).toLong())
                    DayCell(
                        date = date,
                        inMonth = YearMonth.from(date) == month,
                        isToday = date == today,
                        isSelected = date == selected,
                        day = items[date],
                        cycleKind = cycle?.kindOf(date),
                        onClick = { onSelect(date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    day: DayItems?,
    cycleKind: com.orbit.app.data.CycleDayKind?,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val cookie = MaterialShapes.Cookie9Sided.toShape()
    Column(
        modifier
            .height(46.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier
                .size(32.dp)
                .then(
                    when {
                        isToday -> Modifier.background(colors.primary, cookie)
                        isSelected -> Modifier.background(colors.secondaryContainer, CircleShape)
                        else -> Modifier
                    }
                )
                .then(if (isToday && isSelected) Modifier.border(2.dp, colors.onSurface, cookie) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isToday -> colors.onPrimary
                    isSelected -> colors.onSecondaryContainer
                    !inMonth -> colors.onSurfaceVariant.copy(alpha = 0.45f)
                    else -> colors.onSurface
                },
            )
        }
        CycleMarker(cycleKind, inMonth)
        if (day != null && !day.isEmpty) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val dots = day.events.take(3).map { ev -> ev.tags.firstOrNull()?.let { Color(it.color) } ?: colors.primary }
                dots.forEach { ColorDot(it.copy(alpha = if (inMonth) 1f else 0.4f), size = 6.dp) }
                if (day.todos.isNotEmpty() && dots.size < 4) {
                    val allDone = day.todos.all { it.done }
                    Box(
                        Modifier
                            .size(6.dp)
                            .border(1.5.dp, if (allDone) colors.outline else colors.tertiary, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun DayAgenda(
    date: LocalDate,
    day: DayItems,
    onOpenEvent: (Long) -> Unit,
    onToggleTodo: (Todo) -> Unit,
    onOpenTodo: (Todo) -> Unit,
    onOpenDiary: () -> Unit,
    onOpenWorkout: (Long) -> Unit = {},
    cycleKind: com.orbit.app.data.CycleDayKind? = null,
    onOpenCycle: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxWidth()) {
        item {
            Text(
                Fmt.weekdayDayMonth(date),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            )
        }
        cycleKind?.let { kind ->
            item(key = "cycle") {
                val color = if (kind == com.orbit.app.data.CycleDayKind.PERIOD || kind == com.orbit.app.data.CycleDayKind.PREDICTED_PERIOD) com.orbit.app.ui.health.CycleColors.period() else com.orbit.app.ui.health.CycleColors.fertile()
                androidx.compose.material3.ListItem(
                    headlineContent = {
                        Text(stringResource(when (kind) {
                            com.orbit.app.data.CycleDayKind.PERIOD -> R.string.calendar_cycle_period
                            com.orbit.app.data.CycleDayKind.PREDICTED_PERIOD -> R.string.calendar_cycle_expected
                            com.orbit.app.data.CycleDayKind.FERTILE -> R.string.calendar_cycle_fertile
                            com.orbit.app.data.CycleDayKind.OVULATION -> R.string.calendar_cycle_ovulation
                        }))
                    },
                    leadingContent = { Icon(Icons.Outlined.WaterDrop, null, tint = color) },
                    modifier = Modifier.clickable(onClick = onOpenCycle),
                )
            }
        }
        if (day.isEmpty && cycleKind == null) item { EmptyText(stringResource(R.string.nothing_planned)) }
        items(day.events, key = { "e" + it.event.id }) { EventRow(it, onClick = { onOpenEvent(it.event.id) }) }
        items(day.todos, key = { "t" + it.id }) {
            TodoRow(it, onToggle = { onToggleTodo(it) }, onClick = { onOpenTodo(it) }, showDate = false)
        }
        items(day.workouts, key = { "w" + it.id }) { w ->
            androidx.compose.material3.ListItem(
                headlineContent = { Text(w.name) },
                supportingContent = {
                    Text(stringResource(R.string.calendar_workout, ((w.endedAt ?: System.currentTimeMillis()) - w.startedAt) / 60_000))
                },
                leadingContent = { Icon(Icons.Outlined.FitnessCenter, null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.clickable { onOpenWorkout(w.id) },
            )
        }
        if (day.diary != null) item(key = "diary") {
            androidx.compose.material3.ListItem(
                headlineContent = { Text(stringResource(R.string.calendar_diary_entry)) },
                leadingContent = { Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.clickable(onClick = onOpenDiary),
            )
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

/** A short bar under the day number: solid for a logged period, faint for an expected one, teal when fertile. */
@Composable
private fun CycleMarker(kind: com.orbit.app.data.CycleDayKind?, inMonth: Boolean) {
    val period = com.orbit.app.ui.health.CycleColors.period()
    val fertile = com.orbit.app.ui.health.CycleColors.fertile()
    val color = when (kind) {
        com.orbit.app.data.CycleDayKind.PERIOD -> period
        com.orbit.app.data.CycleDayKind.PREDICTED_PERIOD -> period.copy(alpha = 0.4f)
        com.orbit.app.data.CycleDayKind.FERTILE, com.orbit.app.data.CycleDayKind.OVULATION -> fertile
        null -> Color.Transparent
    }
    Box(
        Modifier
            .padding(vertical = 1.dp)
            .size(width = 16.dp, height = 3.dp)
            .background(if (inMonth) color else color.copy(alpha = color.alpha * 0.4f), RoundedCornerShape(2.dp))
    )
}
