package com.lieumanh.fintracking.domain

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.ZoneId

data class CategoryExpenseSelection(
    val days: List<DayGroup>,
    val amounts: Map<String, BigInteger>
)

data class SubcategoryExpense(
    val category: Category?,
    val amount: BigInteger,
    val fraction: BigDecimal,
    val percentage: BigDecimal,
    private val payments: List<Pair<Transaction, BigInteger>>
) {
    val key: String get() = category?.id.orEmpty()
    val transactionCount: Int get() = payments.size

    fun selection(zone: ZoneId): CategoryExpenseSelection {
        val amounts = payments.associate { (row, amount) -> row.id to amount }
        val days = TransactionHistory.byDate(payments.map { it.first }, zone).map { day ->
            day.copy(net = -day.rows.sumOf { amounts.getValue(it.id) })
        }
        return CategoryExpenseSelection(days, amounts)
    }
}

data class CategoryExpenseReport(
    val total: BigInteger,
    val transactionCount: Int,
    val slices: List<SubcategoryExpense>
) {
    companion object {
        // Scoped rows come from transaction history, using the same wallet, period and type rules as Reports.
        fun calculate(
            rows: List<Transaction>,
            parentId: String?,
            categories: Map<String, Category>
        ): CategoryExpenseReport {
            val expenses = rows.filter { it.type == LedgerType.EXPENSE }
            val total = FinanceMath.exactTotals(expenses).expense
            if (total.signum() <= 0 || categories[parentId]?.let { it.parentId == null } != true) {
                return CategoryExpenseReport(total, expenses.size, emptyList())
            }

            val paymentsByCategory = mutableMapOf<Category?, MutableList<Pair<Transaction, BigInteger>>>()
            expenses.forEach { payment ->
                FinanceMath.expenseAttributions(listOf(payment))
                    .groupingBy { subcategoryKey(it.categoryId, parentId, categories) }
                    .fold(BigInteger.ZERO) { sum, attribution -> sum + attribution.amount.toBigInteger() }
                    .forEach { (key, amount) ->
                        if (amount.signum() > 0) {
                            paymentsByCategory.getOrPut(categories[key]) { mutableListOf() }.add(payment to amount)
                        }
                    }
            }
            if (paymentsByCategory.keys.none { it != null }) {
                return CategoryExpenseReport(total, expenses.size, emptyList())
            }
            val slices = paymentsByCategory.map { (category, payments) ->
                val amount = payments.sumOf { it.second }
                val fraction = amount.toBigDecimal().divide(total.toBigDecimal(), 24, RoundingMode.HALF_UP)
                val percentage = amount.toBigDecimal().movePointRight(2)
                    .divide(total.toBigDecimal(), 1, RoundingMode.HALF_UP)
                SubcategoryExpense(category, amount, fraction, percentage, payments.toList())
            }.sortedWith(compareByDescending<SubcategoryExpense> { it.amount }.thenBy { it.key })
            return CategoryExpenseReport(total, expenses.size, slices)
        }
    }
}

internal fun subcategoryKey(categoryId: String?, parentId: String?, categories: Map<String, Category>): String =
    categories[categoryId]?.takeIf { parentId != null && it.parentId == parentId }?.id.orEmpty()
