package com.lieumanh.fintracking.domain

import com.lieumanh.fintracking.data.local.LedgerType
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity

data class Totals(val income: Long = 0, val expense: Long = 0) {
    val net: Long get() = Math.subtractExact(income, expense)
}

object FinanceMath {
    fun balance(wallet: WalletEntity, transactions: List<TransactionEntity>): Long =
        transactions.fold(wallet.initialBalance) { sum, transaction ->
            Math.addExact(sum, effect(wallet.id, transaction))
        }

    fun effect(walletId: String, transaction: TransactionEntity): Long = when (transaction.type) {
        LedgerType.INCOME -> if (transaction.destinationWalletId == walletId) transaction.amount else 0
        LedgerType.EXPENSE -> if (transaction.sourceWalletId == walletId) -transaction.amount else 0
        LedgerType.TRANSFER -> when (walletId) {
            transaction.sourceWalletId -> -transaction.amount
            transaction.destinationWalletId -> transaction.amount
            else -> 0
        }
        else -> 0
    }

    fun totalBalance(wallets: List<WalletEntity>, transactions: List<TransactionEntity>): Long =
        wallets.asSequence().filter { it.includeInTotal }
            .fold(0L) { total, wallet -> Math.addExact(total, balance(wallet, transactions)) }

    fun visible(transaction: TransactionEntity, walletId: String?, includedIds: Set<String>): Boolean {
        if (walletId != null) return transaction.sourceWalletId == walletId ||
            transaction.destinationWalletId == walletId
        return when (transaction.type) {
            LedgerType.INCOME -> transaction.destinationWalletId in includedIds
            LedgerType.EXPENSE -> transaction.sourceWalletId in includedIds
            LedgerType.TRANSFER -> transaction.sourceWalletId in includedIds ||
                transaction.destinationWalletId in includedIds
            else -> false
        }
    }

    fun filtered(
        transactions: List<TransactionEntity>,
        walletId: String?,
        includedIds: Set<String>,
        fromInclusive: Long,
        toExclusive: Long
    ): List<TransactionEntity> = transactions.filter {
        it.transactionDate >= fromInclusive && it.transactionDate < toExclusive &&
            visible(it, walletId, includedIds)
    }

    fun totals(transactions: List<TransactionEntity>): Totals = Totals(
        income = transactions.asSequence().filter { it.type == LedgerType.INCOME }
            .fold(0L) { sum, row -> Math.addExact(sum, row.amount) },
        expense = transactions.asSequence().filter { it.type == LedgerType.EXPENSE }
            .fold(0L) { sum, row -> Math.addExact(sum, row.amount) }
    )

    fun categoryTotals(
        transactions: List<TransactionEntity>,
        type: String,
        parentById: Map<String, String?>
    ): Map<String, Long> = transactions.asSequence()
        .filter { it.type == type && it.categoryId != null }
        .groupBy { transaction -> parentById[transaction.categoryId] ?: transaction.categoryId!! }
        .mapValues { (_, rows) -> rows.fold(0L) { sum, row -> Math.addExact(sum, row.amount) } }
}
