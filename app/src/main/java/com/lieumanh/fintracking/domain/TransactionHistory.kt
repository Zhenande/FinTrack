package com.lieumanh.fintracking.domain

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import java.math.BigInteger
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class CategoryGroupKey(val type: String, val categoryId: String?) {
    val stableKey: String get() = "$type:${categoryId.orEmpty()}"
}

data class DayGroup(val date: LocalDate, val net: BigInteger, val rows: List<Transaction>)

data class CategoryGroup(
    val key: CategoryGroupKey,
    val total: BigInteger,
    val rows: List<Transaction>
)

object TransactionHistory {
    fun filter(
        transactions: List<Transaction>,
        walletId: String?,
        includedWalletIds: Set<String>,
        range: DateRange,
        zone: ZoneId,
        categories: Map<String, Category>,
        wallets: Map<String, Wallet>,
        type: String,
        categoryId: String?,
        uncategorized: Boolean,
        search: String,
        categoryLabel: (Category) -> String
    ): List<Transaction> = FinanceMath.filtered(
        transactions, walletId, includedWalletIds, range.fromMillis(zone), range.toExclusiveMillis(zone)
    ).filter { row ->
        val category = categories[row.categoryId]
        (type == "ALL" || row.type == type) &&
            (!uncategorized || category == null) &&
            (categoryId == null || row.categoryId == categoryId || category?.parentId == categoryId ||
                row.combinedOrder?.items?.any { it.subcategoryId == categoryId } == true) &&
            (search.isBlank() || row.note.contains(search, ignoreCase = true) ||
                row.combinedOrder?.items?.any { childMatches(it, search, categories) } == true ||
                wallets[row.sourceWalletId]?.name?.contains(search, ignoreCase = true) == true ||
                wallets[row.destinationWalletId]?.name?.contains(search, ignoreCase = true) == true ||
                (category != null && (category.name.contains(search, ignoreCase = true) ||
                    categoryLabel(category).contains(search, ignoreCase = true))))
    }.sortedWith(compareByDescending<Transaction> { it.transactionDate }
        .thenByDescending { it.createdAt }.thenBy { it.id })

    fun childMatches(item: ShopeeOrderItem, search: String, categories: Map<String, Category>): Boolean =
        search.isNotBlank() && listOfNotNull(
            item.description, item.note, item.reference, item.expense?.categoryName,
            categories[item.subcategoryId]?.name
        ).any { it.contains(search, ignoreCase = true) }

    fun byDate(rows: List<Transaction>, zone: ZoneId): List<DayGroup> =
        rows.groupBy { Instant.ofEpochMilli(it.transactionDate).atZone(zone).toLocalDate() }
            .map { (date, dayRows) -> DayGroup(date, FinanceMath.exactTotals(dayRows).net, dayRows) }

    fun byCategory(
        rows: List<Transaction>,
        shopeeCategory: Category? = null,
        categories: Map<String, Category> = emptyMap()
    ): List<CategoryGroup> =
        rows.groupBy { row ->
            val categoryId = row.categoryId.takeUnless { row.type == LedgerType.TRANSFER }
            val categoryParent = categories[categoryId]?.parentId
            val groupId = categoryParent?.takeIf { it == shopeeCategory?.id && row.type == LedgerType.EXPENSE }
                ?: categoryId
            CategoryGroupKey(row.type, groupId)
        }.map { (key, entries) ->
            // Transfer volume can exceed Long even when all wallet balances remain valid.
            CategoryGroup(key, entries.fold(BigInteger.ZERO) { sum, row ->
                sum + BigInteger.valueOf(row.amount)
            }, entries)
        }.sortedWith(compareBy<CategoryGroup> {
            when (it.key.type) {
                LedgerType.EXPENSE -> 0
                LedgerType.INCOME -> 1
                else -> 2
            }
        }.thenByDescending { it.total }.thenBy { it.key.stableKey })
}
