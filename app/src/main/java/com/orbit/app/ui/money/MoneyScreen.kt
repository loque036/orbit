package com.orbit.app.ui.money

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.data.MoneyCategory
import com.orbit.app.data.MoneyTransaction
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import java.time.YearMonth

@Composable
fun MoneyScreen(onBack: () -> Unit, onCompare: () -> Unit, onRecurring: () -> Unit, onCategories: () -> Unit) {
    val vm = appViewModel { MoneyViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current
    val catById = remember(categories) { categories.associateBy { it.id } }

    var editing by remember { mutableStateOf<MoneyTransaction?>(null) }
    var creating by rememberSaveable { mutableStateOf<Boolean?>(null) } // true = income, false = expense

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.module_money), fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    IconButton(onClick = onCompare) { Icon(Icons.Outlined.BarChart, stringResource(R.string.money_compare)) }
                    IconButton(onClick = onRecurring) { Icon(Icons.Outlined.Repeat, stringResource(R.string.money_recurring)) }
                    IconButton(onClick = onCategories) { Icon(Icons.Outlined.Category, stringResource(R.string.money_categories)) }
                },
            )
        },
        floatingActionButton = { MoneyFab(onAdd = { creating = it }) },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
        ) {
            item { MonthSwitcher(month, onChange = { vm.month.value = it }) }
            val s = state ?: return@LazyColumn
            item { SummaryCard(s, currency) }
            if (s.expenseByCategory.isNotEmpty()) item { CategoryBreakdown(s, catById, currency) }
            item { SectionTitle(stringResource(R.string.money_movements)) }
            if (s.transactions.isEmpty()) item { EmptyText(stringResource(R.string.money_empty)) }
            val byDay = s.transactions.groupBy { it.localDate }
            byDay.forEach { (day, list) ->
                item(key = "d$day") {
                    Text(
                        Fmt.weekdayDayMonth(day),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                items(list, key = { it.id }) { t -> TransactionRow(t, catById[t.categoryId], currency) { editing = t } }
            }
        }
    }

    if (creating != null || editing != null) {
        MoneyEditorSheet(
            transaction = editing,
            defaultIncome = creating ?: false,
            defaultMonth = month,
            onDismiss = { creating = null; editing = null },
        )
    }
}

@Composable
private fun MoneyFab(onAdd: (Boolean) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(expanded) { expanded = false }
    FloatingActionButtonMenu(
        expanded = expanded,
        button = {
            ToggleFloatingActionButton(checked = expanded, onCheckedChange = { expanded = !expanded }) {
                Icon(
                    if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add, null,
                    tint = if (checkedProgress > 0.5f) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
    ) {
        FloatingActionButtonMenuItem(
            onClick = { expanded = false; onAdd(false) },
            icon = { Icon(Icons.Outlined.TrendingDown, null) },
            text = { Text(stringResource(R.string.money_add_expense)) },
        )
        FloatingActionButtonMenuItem(
            onClick = { expanded = false; onAdd(true) },
            icon = { Icon(Icons.Outlined.TrendingUp, null) },
            text = { Text(stringResource(R.string.money_add_income)) },
        )
    }
}

@Composable
fun MonthSwitcher(
    month: YearMonth,
    onChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    allowFuture: Boolean = false,
    compact: Boolean = false,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = if (compact) 0.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month))
        }
        Text(
            if (compact) Fmt.shortMonthYear(month) else Fmt.monthYear(month),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onChange(month.plusMonths(1)) },
            enabled = allowFuture || month < YearMonth.now(),
        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month)) }
    }
}

@Composable
private fun SummaryCard(s: MoneyState, currency: String) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.money_saved_this_month), style = MaterialTheme.typography.labelLarge)
            Text(
                MoneyFmt.format(s.totals.saved, currency),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Amount(stringResource(R.string.money_income), s.totals.income, ChartColors.income(), currency)
                Amount(stringResource(R.string.money_expenses), s.totals.expense, ChartColors.expense(), currency)
            }
        }
    }
    s.projection?.let { p ->
        InfoCard(
            title = stringResource(R.string.money_projected),
            value = MoneyFmt.format(p.saved, currency),
            detail = stringResource(
                if (p.fromHistory) R.string.money_projected_hint_history else R.string.money_projected_hint_pace,
                MoneyFmt.format(p.income, currency),
                MoneyFmt.format(p.expense, currency),
            ),
        )
    }
    s.average?.let { a ->
        InfoCard(
            title = pluralStringResource(R.plurals.money_average_saved, s.averageMonths, s.averageMonths),
            value = MoneyFmt.format(a.saved, currency),
            detail = stringResource(R.string.money_average_hint, MoneyFmt.format(a.income, currency), MoneyFmt.format(a.expense, currency)),
        )
    }
}

@Composable
private fun Amount(label: String, cents: Long, color: Color, currency: String) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
        Text(MoneyFmt.format(cents, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InfoCard(title: String, value: String, detail: String) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CategoryBreakdown(s: MoneyState, catById: Map<Long, MoneyCategory>, currency: String) {
    val max = s.expenseByCategory.maxOf { it.second }.coerceAtLeast(1)
    val bar = ChartColors.expense()
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.money_by_category), style = MaterialTheme.typography.titleSmall)
            s.expenseByCategory.forEach { (catId, cents) ->
                val cat = catId?.let { catById[it] }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(categoryIcon(cat), null, Modifier.size(18.dp), tint = cat?.let { Color(it.color) } ?: MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(8.dp))
                        Text(cat.label(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            "${MoneyFmt.format(cents, currency)} · ${cents * 100 / s.totals.expense.coerceAtLeast(1)}%",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp))) {
                        Box(Modifier.fillMaxWidth(cents.toFloat() / max).fillMaxHeight().background(bar, RoundedCornerShape(4.dp)))
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionRow(t: MoneyTransaction, cat: MoneyCategory?, currency: String, onClick: () -> Unit) {
    val color = cat?.let { Color(it.color) } ?: MaterialTheme.colorScheme.outline
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(color.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(categoryIcon(cat), null, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.place.ifBlank { cat.label() },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = listOfNotNull(
                if (t.place.isNotBlank()) cat.label() else null,
                t.note.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (sub.isNotEmpty()) Text(
                sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (t.recurringId != null) Icon(
            Icons.Outlined.Repeat, stringResource(R.string.money_recurring),
            Modifier.padding(end = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            MoneyFmt.format(if (t.isIncome) t.amountCents else -t.amountCents, currency, signed = true),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
