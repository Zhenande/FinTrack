package com.lieumanh.fintracking.domain

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.supportsCombinedOrders
import java.math.BigInteger

data class ShopeeSubcategorySpending(
    val category: Category,
    val amount: BigInteger,
    val childCount: Int
)

data class ShopeeSpending(
    val category: Category,
    val total: BigInteger,
    val unallocated: BigInteger,
    val payments: Int,
    val combinedPayments: Int,
    val pendingOrders: Int,
    val childCount: Int,
    val childAmount: BigInteger,
    val subcategories: List<ShopeeSubcategorySpending>
) {
    val averagePayment: BigInteger? get() = average(total, payments)
    val averageChild: BigInteger? get() = average(childAmount, childCount)

    private fun average(amount: BigInteger, count: Int): BigInteger? =
        if (count == 0) null else amount.toBigDecimal()
            .divide(count.toBigDecimal(), 0, java.math.RoundingMode.HALF_UP).toBigIntegerExact()
}

internal fun summarizeShopee(rows: List<Transaction>, categories: List<Category>): ShopeeSpending? {
    val parent = categories.firstOrNull { it.supportsCombinedOrders } ?: return null
    val children = categories.filter { it.parentId == parent.id }.associateBy { it.id }
    val payments = rows.filter {
        it.type == LedgerType.EXPENSE && (it.categoryId == parent.id || it.categoryId in children)
    }
    if (payments.isEmpty()) return null
    val combined = payments.filter { it.combinedOrder != null }
    val items = combined.flatMap { it.combinedOrder?.items.orEmpty() }
    val detail = FinanceMath.expenseAttributions(payments).filter { it.categoryId in children }
    val counts = items.groupingBy { it.subcategoryId }.eachCount()
    val buckets = detail.groupingBy { requireNotNull(it.categoryId) }
        .fold(BigInteger.ZERO) { amount, row -> amount + row.amount.toBigInteger() }
        .map { (id, amount) -> ShopeeSubcategorySpending(children.getValue(id), amount, counts[id] ?: 0) }
        .sortedWith(compareBy<ShopeeSubcategorySpending> { it.category.sortOrder }.thenBy { it.category.id })
    val total = FinanceMath.exactTotals(payments).expense
    return ShopeeSpending(
        parent, total, total - buckets.fold(BigInteger.ZERO) { sum, bucket -> sum + bucket.amount },
        payments.size, combined.size,
        combined.count { it.combinedOrder?.allocation(it.amount)?.needsAllocation == true },
        items.size, items.fold(BigInteger.ZERO) { sum, item -> sum + item.amount.toBigInteger() }, buckets
    )
}
