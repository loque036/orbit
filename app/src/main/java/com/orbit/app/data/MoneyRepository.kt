package com.orbit.app.data

import androidx.room.withTransaction
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

class MoneyRepository(private val db: AppDatabase) {
    private val dao = db.moneyDao()

    val categories: Flow<List<MoneyCategory>> = dao.observeCategories()
    val rules: Flow<List<RecurringRule>> = dao.observeRules()

    fun transactionsBetween(from: LocalDate, to: LocalDate): Flow<List<MoneyTransaction>> =
        dao.observeBetween(from.toEpochDay(), to.toEpochDay())

    suspend fun ensureDefaultCategories() {
        if (dao.countCategories() == 0) dao.insertCategories(DEFAULT_CATEGORIES)
    }

    /** Saves a transaction. With [repeatMonthly], it also becomes the first month of a new recurring rule. */
    suspend fun saveTransaction(t: MoneyTransaction, repeatMonthly: Boolean = false) = db.withTransaction {
        if (repeatMonthly && t.recurringId == null) {
            val month = YearMonth.from(t.localDate).index()
            val ruleId = dao.insertRule(
                RecurringRule(
                    isIncome = t.isIncome, amountCents = t.amountCents, categoryId = t.categoryId,
                    place = t.place, note = t.note, dayOfMonth = t.localDate.dayOfMonth,
                    startMonth = month, lastGeneratedMonth = month,
                )
            )
            val withRule = t.copy(recurringId = ruleId)
            if (t.id == 0L) dao.insert(withRule) else dao.update(withRule)
        } else {
            if (t.id == 0L) dao.insert(t) else dao.update(t)
        }
    }

    suspend fun deleteTransaction(t: MoneyTransaction) = dao.delete(t)

    suspend fun updateRule(rule: RecurringRule) = dao.updateRule(rule)
    suspend fun deleteRule(rule: RecurringRule) = dao.deleteRule(rule)

    suspend fun saveCategory(c: MoneyCategory) {
        if (c.id == 0L) dao.insertCategory(c) else dao.updateCategory(c)
    }

    suspend fun deleteCategory(c: MoneyCategory) = dao.deleteCategory(c)

    /** Creates the transactions of recurring rules for every month that has reached its day. */
    suspend fun generateRecurring(today: LocalDate = LocalDate.now()) = db.withTransaction {
        val current = YearMonth.from(today).index()
        for (rule in dao.activeRules()) {
            var month = maxOf(rule.lastGeneratedMonth + 1, rule.startMonth)
            var last = rule.lastGeneratedMonth
            while (month <= current) {
                val ym = monthOf(month)
                val date = ym.atDay(minOf(rule.dayOfMonth, ym.lengthOfMonth()))
                if (date.isAfter(today)) break
                dao.insert(
                    MoneyTransaction(
                        isIncome = rule.isIncome, amountCents = rule.amountCents, date = date.toEpochDay(),
                        categoryId = rule.categoryId, place = rule.place, note = rule.note, recurringId = rule.id,
                    )
                )
                last = month
                month++
            }
            if (last != rule.lastGeneratedMonth) dao.updateRule(rule.copy(lastGeneratedMonth = last))
        }
    }

    companion object {
        private fun c(key: String, income: Boolean, color: Long) =
            MoneyCategory(builtInKey = key, isIncome = income, color = color.toInt())

        val DEFAULT_CATEGORIES = listOf(
            c("groceries", false, 0xFF43A047), c("eating_out", false, 0xFFFB8C00), c("transport", false, 0xFF1E88E5),
            c("housing", false, 0xFF6D4C41), c("leisure", false, 0xFF8E24AA), c("shopping", false, 0xFFD81B60),
            c("health", false, 0xFFE53935), c("education", false, 0xFF3949AB), c("subscriptions", false, 0xFF00ACC1),
            c("gifts", false, 0xFFFFB300), c("other", false, 0xFF757575),
            c("salary", true, 0xFF00897B), c("family", true, 0xFF5E35B1), c("grant", true, 0xFF039BE5),
            c("sales", true, 0xFF7CB342), c("gift_in", true, 0xFFF4511E), c("other_in", true, 0xFF757575),
        )
    }
}
