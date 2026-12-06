package com.orbit.app.ui.money

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.R
import com.orbit.app.data.MoneyCategory
import com.orbit.app.data.MoneyTransaction
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.Fmt
import java.text.NumberFormat
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

class CompareViewModel(app: AppContainer) : ViewModel() {
    val monthA = MutableStateFlow(YearMonth.now())
    val monthB = MutableStateFlow(YearMonth.now().minusMonths(1))
    val categories = app.money.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val data = combine(monthA, monthB) { a, b -> a to b }.flatMapLatest { (a, b) ->
        val from = minOf(a, b, a.minusMonths(5))
        app.money.transactionsBetween(from.atDay(1), maxOf(a, b).atEndOfMonth())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun CompareScreen(onBack: () -> Unit) {
    val vm = appViewModel { CompareViewModel(it) }
    val a by vm.monthA.collectAsStateWithLifecycle()
    val b by vm.monthB.collectAsStateWithLifecycle()
    val all by vm.data.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current
    val byMonth = remember(all) { all.groupBy { YearMonth.from(it.localDate) } }
    val history = (5 downTo 0).map { a.minusMonths(it.toLong()) }.map { it to totalsOf(byMonth[it].orEmpty()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.money_compare)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.money_last_6_months), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    IncomeExpenseChart(history, currency)
                }
            }
            Text(
                stringResource(R.string.money_compare_two),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                MonthSwitcher(a, onChange = { vm.monthA.value = it }, modifier = Modifier.weight(1f), compact = true)
                MonthSwitcher(b, onChange = { vm.monthB.value = it }, modifier = Modifier.weight(1f), compact = true)
            }
            CompareTable(byMonth[a].orEmpty(), byMonth[b].orEmpty(), categories, currency)
            Spacer(Modifier.height(32.dp))
        }
    }
}

private fun wholeCurrency(currency: String) = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
    runCatching { this.currency = Currency.getInstance(currency) }
    maximumFractionDigits = 0
}

/** Grouped bars, one pair per month. Tap a month to read its values. */
@Composable
private fun IncomeExpenseChart(history: List<Pair<YearMonth, MonthTotals>>, currency: String) {
    val incomeColor = ChartColors.income()
    val expenseColor = ChartColors.expense()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val axisText = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    var selected by rememberSaveable { mutableIntStateOf(history.lastIndex) }
    val fmt = remember(currency) { wholeCurrency(currency) }
    val monthFmt = remember { DateTimeFormatter.ofPattern("LLL", Locale.getDefault()) }
    val maxValue = history.maxOf { maxOf(it.second.income, it.second.expense) }.coerceAtLeast(100)

    // Legend (two series)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LegendDot(incomeColor, stringResource(R.string.money_income))
        LegendDot(expenseColor, stringResource(R.string.money_expenses))
    }
    Spacer(Modifier.height(8.dp))

    // Readout for the selected month (the chart's tooltip)
    val (selMonth, selTotals) = history[selected.coerceIn(0, history.lastIndex)]
    Text(
        "${Fmt.monthYear(selMonth)}:  ${MoneyFmt.format(selTotals.income, currency, signed = true)}  ·  ${MoneyFmt.format(-selTotals.expense, currency)}  ·  ${MoneyFmt.format(selTotals.saved, currency)}",
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(8.dp))

    val description = history.joinToString("; ") { (m, t) ->
        "${Fmt.monthYear(m)}: ${MoneyFmt.format(t.income, currency)} / ${MoneyFmt.format(t.expense, currency)}"
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics { contentDescription = description }
            .pointerInput(history.size) {
                detectTapGestures { pos ->
                    val left = 56.dp.toPx()
                    val group = (size.width - left) / history.size
                    selected = ((pos.x - left) / group).toInt().coerceIn(0, history.lastIndex)
                }
            }
    ) {
        val left = 56.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        val top = 8.dp.toPx()
        val plotH = bottom - top
        // Recessive grid with three value labels
        listOf(0f, 0.5f, 1f).forEach { f ->
            val y = bottom - plotH * f
            drawLine(grid, Offset(left, y), Offset(size.width, y), 1f)
            val label = fmt.format((maxValue * f / 100).toLong())
            val layout = measurer.measure(label, axisText)
            drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2f))
        }
        val group = (size.width - left) / history.size
        val barW = minOf(14.dp.toPx(), group / 3f)
        val gap = 2.dp.toPx()
        history.forEachIndexed { i, (month, t) ->
            val cx = left + group * i + group / 2
            if (i == selected) drawRect(grid.copy(alpha = 0.35f), Offset(left + group * i, top), Size(group, plotH))
            roundedTopBar(incomeColor, cx - gap / 2 - barW, bottom, barW, plotH * t.income / maxValue)
            roundedTopBar(expenseColor, cx + gap / 2, bottom, barW, plotH * t.expense / maxValue)
            val label = measurer.measure(month.format(monthFmt), axisText.copy(textAlign = TextAlign.Center))
            drawText(label, topLeft = Offset(cx - label.size.width / 2f, bottom + 4.dp.toPx()))
        }
    }
}

/** A bar anchored to the baseline with a 4dp rounded top. */
private fun DrawScope.roundedTopBar(color: Color, x: Float, bottom: Float, w: Float, h: Float) {
    if (h <= 0f) return
    val r = minOf(4.dp.toPx(), h, w / 2)
    val path = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = x, top = bottom - h, right = x + w, bottom = bottom,
                topLeftCornerRadius = CornerRadius(r), topRightCornerRadius = CornerRadius(r),
            )
        )
    }
    drawPath(path, color)
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun CompareTable(a: List<MoneyTransaction>, b: List<MoneyTransaction>, categories: List<MoneyCategory>, currency: String) {
    val ta = totalsOf(a)
    val tb = totalsOf(b)
    val catA = a.filter { !it.isIncome }.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountCents } }
    val catB = b.filter { !it.isIncome }.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountCents } }
    val catIds = (catA.keys + catB.keys).sortedByDescending { maxOf(catA[it] ?: 0, catB[it] ?: 0) }
    val byId = categories.associateBy { it.id }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            CompareRow(stringResource(R.string.money_income), ta.income, tb.income, currency, bold = true)
            CompareRow(stringResource(R.string.money_expenses), ta.expense, tb.expense, currency, bold = true)
            CompareRow(stringResource(R.string.money_saved), ta.saved, tb.saved, currency, bold = true)
            if (catIds.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(
                    stringResource(R.string.money_by_category),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                catIds.forEach { id ->
                    CompareRow(id?.let { byId[it] }.label(), catA[id] ?: 0, catB[id] ?: 0, currency)
                }
            }
        }
    }
}

@Composable
private fun CompareRow(label: String, a: Long, b: Long, currency: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.SemiBold else FontWeight.Normal
    val diff = a - b
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1.3f), style = MaterialTheme.typography.bodyMedium, fontWeight = weight)
        Text(MoneyFmt.format(a, currency), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = weight, textAlign = TextAlign.End)
        Text(MoneyFmt.format(b, currency), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = weight, textAlign = TextAlign.End)
        Text(
            when {
                diff > 0 -> "▲ " + MoneyFmt.format(diff, currency)
                diff < 0 -> "▼ " + MoneyFmt.format(-diff, currency)
                else -> "="
            },
            Modifier.weight(1.1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}

