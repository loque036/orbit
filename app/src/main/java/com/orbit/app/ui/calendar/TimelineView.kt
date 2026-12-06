package com.orbit.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbit.app.R
import com.orbit.app.data.EventWithTags
import com.orbit.app.data.Todo
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.contentColorFor
import com.orbit.app.ui.components.eventColor
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay

private val HOUR_HEIGHT = 56.dp
private val GUTTER = 48.dp
private const val TODO_MINUTES = 30

/** One block in the time grid: an event or a timed to-do, with its column inside an overlap group. */
private class Placed(val item: Any, val start: Int, val end: Int) {
    var col = 0
    var cols = 1
}

/** Splits overlapping blocks into side-by-side columns. */
private fun layoutDay(blocks: List<Placed>): List<Placed> {
    val sorted = blocks.sortedWith(compareBy({ it.start }, { -it.end }))
    val group = mutableListOf<Placed>()
    val colEnds = mutableListOf<Int>()
    var groupEnd = -1
    fun flush() {
        group.forEach { it.cols = colEnds.size }
        group.clear(); colEnds.clear()
    }
    for (p in sorted) {
        if (group.isNotEmpty() && p.start >= groupEnd) flush()
        val free = colEnds.indexOfFirst { it <= p.start }
        if (free >= 0) { p.col = free; colEnds[free] = p.end } else { p.col = colEnds.size; colEnds += p.end }
        group += p
        groupEnd = maxOf(groupEnd, p.end)
    }
    flush()
    return sorted
}

@Composable
fun TimelineView(
    days: List<LocalDate>,
    today: LocalDate,
    items: Map<LocalDate, DayItems>,
    onDayHeaderClick: (LocalDate) -> Unit,
    onOpenEvent: (Long, LocalDate) -> Unit,
    onToggleTodo: (Todo) -> Unit,
    onOpenTodo: (Todo) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) {
        val startHour = if (today in days) (LocalTime.now().hour - 1).coerceIn(0, 16) else 7
        scroll.scrollTo(with(density) { (HOUR_HEIGHT * startHour).roundToPx() })
    }
    var nowMinute by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Day headers
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Box(Modifier.width(GUTTER))
            days.forEach { date ->
                val isToday = date == today
                Column(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = days.size > 1) { onDayHeaderClick(date) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        Fmt.weekdayShort(date.dayOfWeek),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isToday) colors.primary else colors.onSurfaceVariant,
                    )
                    Box(
                        Modifier
                            .size(32.dp)
                            .then(if (isToday) Modifier.background(colors.primary, MaterialShapes.Cookie9Sided.toShape()) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) colors.onPrimary else colors.onSurface,
                        )
                    }
                }
            }
        }

        // All-day strip: all-day events and to-dos without a time
        val anyAllDay = days.any { d ->
            val di = items[d] ?: return@any false
            di.events.any { it.event.allDay || it.event.startMinute == null } || di.todos.any { it.dueMinute == null }
        }
        if (anyAllDay) {
            Row(Modifier.fillMaxWidth().heightIn(max = 112.dp).verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(R.string.all_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(GUTTER).padding(top = 4.dp),
                )
                days.forEach { date ->
                    val di = items[date] ?: DayItems()
                    Column(Modifier.weight(1f).padding(horizontal = 1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        di.events.filter { it.event.allDay || it.event.startMinute == null }.forEach { ev ->
                            EventBlock(ev, compact = true, onClick = { onOpenEvent(ev.event.id, date) }, modifier = Modifier.fillMaxWidth().height(24.dp))
                        }
                        di.todos.filter { it.dueMinute == null }.forEach { todo ->
                            TodoBlock(todo, onToggle = { onToggleTodo(todo) }, onClick = { onOpenTodo(todo) }, modifier = Modifier.fillMaxWidth().height(24.dp))
                        }
                    }
                }
            }
        }
        HorizontalDivider()

        // Time grid
        Row(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)) {
            Column(Modifier.width(GUTTER)) {
                repeat(24) { h ->
                    Box(Modifier.height(HOUR_HEIGHT).fillMaxWidth()) {
                        if (h > 0) Text(
                            Fmt.time(context, h * 60),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().offset(y = (-8).dp),
                        )
                    }
                }
            }
            val lineColor = colors.outlineVariant
            days.forEach { date ->
                val di = items[date] ?: DayItems()
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .height(HOUR_HEIGHT * 24)
                        .drawBehind {
                            val hourPx = HOUR_HEIGHT.toPx()
                            for (h in 1 until 24) drawLine(lineColor, Offset(0f, h * hourPx), Offset(size.width, h * hourPx), 1f)
                            drawLine(lineColor, Offset(0f, 0f), Offset(0f, size.height), 1f)
                        }
                ) {
                    val colWidth = maxWidth
                    val blocks = buildList {
                        di.events.filter { !it.event.allDay && it.event.startMinute != null }.forEach { ev ->
                            val s = ev.event.startMinute!!
                            var e = ev.event.endMinute ?: (s + 60)
                            if (e <= s) e = minOf(s + 30, 24 * 60)
                            add(Placed(ev, s, e))
                        }
                        di.todos.filter { it.dueMinute != null }.forEach { t ->
                            add(Placed(t, t.dueMinute!!, minOf(t.dueMinute + TODO_MINUTES, 24 * 60)))
                        }
                    }
                    layoutDay(blocks).forEach { p ->
                        val w = colWidth / p.cols
                        val mod = Modifier
                            .offset(x = w * p.col, y = HOUR_HEIGHT * (p.start / 60f))
                            .width(w)
                            .height(maxOf(HOUR_HEIGHT * ((p.end - p.start) / 60f), 22.dp))
                            .padding(1.dp)
                        when (val item = p.item) {
                            is EventWithTags -> EventBlock(item, compact = false, onClick = { onOpenEvent(item.event.id, date) }, modifier = mod)
                            is Todo -> TodoBlock(item, onToggle = { onToggleTodo(item) }, onClick = { onOpenTodo(item) }, modifier = mod)
                        }
                    }
                    if (date == today) {
                        val y = HOUR_HEIGHT * (nowMinute / 60f)
                        Box(Modifier.offset(y = y - 1.dp).fillMaxWidth().height(2.dp).background(colors.error))
                        Box(Modifier.offset(x = (-4).dp, y = y - 5.dp).size(10.dp).background(colors.error, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun EventBlock(item: EventWithTags, compact: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val bg = eventColor(item)
    val fg = contentColorFor(bg)
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text(
            item.event.title,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!compact && item.event.startMinute != null) {
            Text(
                Fmt.timeRange(context, item.event.startMinute, item.event.endMinute),
                color = fg.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TodoBlock(todo: Todo, onToggle: () -> Unit, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.tertiaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            if (todo.done) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
            contentDescription = null,
            tint = colors.onTertiaryContainer,
            modifier = Modifier.padding(top = 3.dp).size(16.dp).clip(CircleShape).clickable(onClick = onToggle),
        )
        Text(
            todo.title,
            color = colors.onTertiaryContainer,
            style = MaterialTheme.typography.labelMedium,
            textDecoration = if (todo.done) TextDecoration.LineThrough else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, top = 2.dp),
        )
    }
}
