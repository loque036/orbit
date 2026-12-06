package com.orbit.app.ui.money

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.data.MoneyTransaction
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MonthTotals(val income: Long = 0, val expense: Long = 0) {
    val saved get() = income - expense
}

/** Where the current month is heading if spending continues as usual. */
data class Projection(val income: Long, val expense: Long, val fromHistory: Boolean) {
    val saved get() = income - expense
}

data class MoneyState(
    val month: YearMonth,
    val transactions: List<MoneyTransaction>,
    val totals: MonthTotals,
    val projection: Projection?,
    /** Average monthly totals over the up to 3 previous months that have data. */
    val average: MonthTotals?,
    val averageMonths: Int,
    val expenseByCategory: List<Pair<Long?, Long>>,
    /** Totals of the 12 months up to [month], oldest first. */
    val history: List<Pair<YearMonth, MonthTotals>>,
)

fun totalsOf(list: List<MoneyTransaction>) = MonthTotals(
    income = list.filter { it.isIncome }.sumOf { it.amountCents },
    expense = list.filter { !it.isIncome }.sumOf { it.amountCents },
)

class MoneyViewModel(private val app: AppContainer) : ViewModel() {
    val month = MutableStateFlow(YearMonth.now())
    val categories = app.money.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        app.appScope.launch { app.money.generateRecurring() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<MoneyState?> = month.flatMapLatest { ym ->
        app.money.transactionsBetween(ym.minusMonths(11).atDay(1), ym.atEndOfMonth()).map { compute(ym, it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun compute(ym: YearMonth, all: List<MoneyTransaction>): MoneyState {
        val byMonth = all.groupBy { YearMonth.from(it.localDate) }
        val current = byMonth[ym].orEmpty()
        val totals = totalsOf(current)
        val history = (11 downTo 0).map { ym.minusMonths(it.toLong()) }.map { it to totalsOf(byMonth[it].orEmpty()) }

        val previous = (1L..3L).map { ym.minusMonths(it) }.filter { byMonth[it]?.isNotEmpty() == true }
        val average = if (previous.isEmpty()) null else MonthTotals(
            income = previous.sumOf { totalsOf(byMonth[it]!!).income } / previous.size,
            expense = previous.sumOf { totalsOf(byMonth[it]!!).expense } / previous.size,
        )

        val today = LocalDate.now()
        val projection = if (ym == YearMonth.from(today) && current.isNotEmpty()) {
            val daysLeft = ym.lengthOfMonth() - today.dayOfMonth
            val dailySpend = if (average != null) average.expense / 30.44 else totals.expense.toDouble() / today.dayOfMonth
            Projection(
                income = maxOf(totals.income, average?.income ?: 0),
                expense = totals.expense + (dailySpend * daysLeft).toLong(),
                fromHistory = average != null,
            )
        } else null

        val byCategory = current.filter { !it.isIncome }.groupBy { it.categoryId }
            .map { (cat, list) -> cat to list.sumOf { it.amountCents } }
            .sortedByDescending { it.second }

        return MoneyState(ym, current, totals, projection, average, previous.size, byCategory, history)
    }
}
