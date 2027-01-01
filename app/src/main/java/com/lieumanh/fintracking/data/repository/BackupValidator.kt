package com.lieumanh.fintracking.data.repository

import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.AllocationStatus
import com.lieumanh.fintracking.domain.model.SHOPEE_CATEGORY_KEY
import com.lieumanh.fintracking.domain.model.supportsCombinedOrders
import com.lieumanh.fintracking.data.mapper.withCombinedOrders
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.data.review.AiBackupCodec

object BackupValidator {
    fun validate(snapshot: LedgerSnapshot) {
        snapshot.ai?.let(AiBackupCodec::validate)
        InsightsBackupCodec.validate(snapshot)
        require(snapshot.wallets.map { it.id }.toSet().size == snapshot.wallets.size)
        require(snapshot.categories.map { it.id }.toSet().size == snapshot.categories.size)
        require(snapshot.transactions.map { it.id }.toSet().size == snapshot.transactions.size)
        require(snapshot.wallets.all { it.id.isNotBlank() && it.name.isNotBlank() &&
            it.type in setOf("CASH", "BANK", "CREDIT", "EWALLET", "OTHER") &&
            (it.creditLimit == null || (it.type == "CREDIT" && it.creditLimit > 0)) })
        val categoryById = snapshot.categories.associateBy { it.id }
        require(snapshot.categories.all { category ->
            category.id.isNotBlank() && category.name.isNotBlank() &&
                category.type in setOf(LedgerType.INCOME, LedgerType.EXPENSE) &&
                (category.parentId == null || categoryById[category.parentId]?.let {
                    it.parentId == null && it.type == category.type && it.id != category.id
                } == true)
        })
        snapshot.transactions.forEach {
            require(it.id.isNotBlank())
            FinanceRepository.validateTransaction(it, snapshot.wallets, snapshot.categories)
        }
        val shopeeCategories = snapshot.categories.filter { it.systemKey == SHOPEE_CATEGORY_KEY }
        require(shopeeCategories.size <= 1 && shopeeCategories.all { it.toDomain().supportsCombinedOrders })
        val paymentIds = snapshot.transactions.mapTo(HashSet()) { it.id }
        val parentIds = snapshot.combinedOrders.mapTo(HashSet()) { it.transactionId }
        require(parentIds.size == snapshot.combinedOrders.size && parentIds.all { it in paymentIds })
        require(snapshot.orderItems.map { it.id }.distinct().size == snapshot.orderItems.size)
        require(snapshot.orderItems.all { it.parentId in parentIds && it.id !in paymentIds })
        val transactions = snapshot.transactions.withCombinedOrders(snapshot.combinedOrders, snapshot.orderItems)
        transactions.forEach { row ->
            val order = row.combinedOrder ?: return@forEach
            require(row.type == LedgerType.EXPENSE &&
                categoryById[row.categoryId]?.toDomain()?.supportsCombinedOrders == true)
            require(order.allocation(row.amount).status != AllocationStatus.INVALID)
            order.items.forEach { item ->
                val subcategory = categoryById[item.subcategoryId]
                require(item.id.isNotBlank() && item.description.isNotBlank() &&
                    subcategory?.type == LedgerType.EXPENSE && subcategory.parentId == row.categoryId)
                require(item.expense == null || item.expense.categoryId == item.subcategoryId)
            }
        }
        snapshot.orderItems.groupBy { it.parentId }.values.forEach { group ->
            require(group.map { it.position }.sorted() == group.indices.toList())
        }
        val wallets = snapshot.wallets.map { it.toDomain() }
        wallets.forEach { FinanceMath.balance(it, transactions) }
        FinanceMath.totalBalance(wallets, transactions)
        FinanceMath.totals(transactions)
        val parents = snapshot.categories.associate { it.id to it.parentId }
        FinanceMath.categoryTotals(transactions, LedgerType.INCOME, parents)
        FinanceMath.categoryTotals(transactions, LedgerType.EXPENSE, parents)
        val shortcuts = snapshot.settings.quickWalletIds
        require(shortcuts.all(String::isNotBlank) && shortcuts.size == shortcuts.toSet().size)
        require(snapshot.settings.theme in setOf("SYSTEM", "LIGHT", "DARK"))
        require(snapshot.settings.language in setOf("SYSTEM", "EN", "VI"))
        require(snapshot.settings.currencyStyle in setOf("SYMBOL", "CODE"))
        require(snapshot.settings.lastWalletId == null ||
            snapshot.wallets.any { it.id == snapshot.settings.lastWalletId })
    }
}
