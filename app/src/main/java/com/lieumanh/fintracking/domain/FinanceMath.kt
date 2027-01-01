package com.lieumanh.fintracking.domain

import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.insights.ExpenseSnapshot
import java.math.BigInteger

data class Totals(val income: Long = 0, val expense: Long = 0) {
    val net: Long get() = Math.subtractExact(income, expense)
}

data class ExactTotals(val income: BigInteger = BigInteger.ZERO, val expense: BigInteger = BigInteger.ZERO) {
    val net: BigInteger get() = income - expense
}

internal data class ExpenseAttribution(
    val amount: Long,
    val categoryId: String?,
    val transactionDate: Long,
    val expense: ExpenseSnapshot?
)

object FinanceMath {
    fun balance(wallet: Wallet, transactions: List<Transaction>): Long =
        transactions.fold(wallet.initialBalance) { sum, transaction ->
            Math.addExact(sum, effect(wallet.id, transaction))
        }

    fun effect(walletId: String, transaction: Transaction): Long = when (transaction.type) {
        LedgerType.INCOME -> if (transaction.destinationWalletId == walletId) transaction.amount else 0
        LedgerType.EXPENSE -> if (transaction.sourceWalletId == walletId) -transaction.amount else 0
        LedgerType.TRANSFER -> when (walletId) {
            transaction.sourceWalletId -> -transaction.amount
            transaction.destinationWalletId -> transaction.amount
            else -> 0
        }
        else -> 0
    }

    fun totalBalance(wallets: List<Wallet>, transactions: List<Transaction>): Long =
        wallets.asSequence().filter { it.includeInTotal }
            .fold(0L) { total, wallet -> Math.addExact(total, balance(wallet, transactions)) }

    fun visible(transaction: Transaction, walletId: String?, includedIds: Set<String>): Boolean {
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
        transactions: List<Transaction>,
        walletId: String?,
        includedIds: Set<String>,
        fromInclusive: Long,
        toExclusive: Long
    ): List<Transaction> = transactions.filter {
        it.transactionDate >= fromInclusive && it.transactionDate < toExclusive &&
            visible(it, walletId, includedIds)
    }

    fun totals(transactions: List<Transaction>): Totals =
        exactTotals(transactions).let { Totals(it.income.longValueExact(), it.expense.longValueExact()) }

    fun exactTotals(transactions: List<Transaction>): ExactTotals {
        var income = BigInteger.ZERO
        var expense = BigInteger.ZERO
        transactions.forEach { row ->
            when (row.type) {
                LedgerType.INCOME -> income += BigInteger.valueOf(row.amount)
                LedgerType.EXPENSE -> expense += BigInteger.valueOf(row.amount)
            }
        }
        return ExactTotals(income, expense)
    }

    /**
     * Net expense attribution for classification and sub-category analysis.
     * The caller supplies wallet-posting rows. These projected amounts must never feed wallet balances.
     */
    internal fun expenseAttributions(payments: List<Transaction>): List<ExpenseAttribution> = buildList {
        payments.filter { it.type == LedgerType.EXPENSE }.forEach { payment ->
            val order = payment.combinedOrder
            if (order == null) {
                add(ExpenseAttribution(payment.amount, payment.categoryId, payment.transactionDate, payment.expense))
            } else {
                val remaining = order.allocation(payment.amount).remaining.longValueExact()
                if (remaining > 0) {
                    add(ExpenseAttribution(remaining, payment.categoryId, payment.transactionDate, payment.expense))
                }
                order.items.forEach { item ->
                    add(ExpenseAttribution(item.amount, item.subcategoryId, payment.transactionDate, item.expense))
                }
            }
        }
    }

    fun categoryTotals(
        transactions: List<Transaction>,
        type: String,
        parentById: Map<String, String?>
    ): Map<String, Long> = exactCategoryTotals(transactions, type, parentById)
        .mapValues { (_, amount) -> amount.longValueExact() }

    fun exactCategoryTotals(
        transactions: List<Transaction>,
        type: String,
        parentById: Map<String, String?>
    ): Map<String, BigInteger> = transactions.asSequence()
        .filter { it.type == type && it.categoryId != null }
        .groupingBy { transaction -> requireNotNull(reportCategoryId(transaction.categoryId, parentById)) }
        .fold(BigInteger.ZERO) { sum, row -> sum + BigInteger.valueOf(row.amount) }

    internal fun reportCategoryId(categoryId: String?, parentById: Map<String, String?>): String? =
        parentById[categoryId] ?: categoryId
}
