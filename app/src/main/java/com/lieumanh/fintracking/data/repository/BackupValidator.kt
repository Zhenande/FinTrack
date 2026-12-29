package com.lieumanh.fintracking.data.repository

import com.lieumanh.fintracking.data.local.LedgerType
import com.lieumanh.fintracking.domain.FinanceMath

object BackupValidator {
    fun validate(snapshot: LedgerSnapshot) {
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
        snapshot.wallets.forEach { FinanceMath.balance(it, snapshot.transactions) }
        FinanceMath.totalBalance(snapshot.wallets, snapshot.transactions)
        FinanceMath.totals(snapshot.transactions)
        val parents = snapshot.categories.associate { it.id to it.parentId }
        FinanceMath.categoryTotals(snapshot.transactions, LedgerType.INCOME, parents)
        FinanceMath.categoryTotals(snapshot.transactions, LedgerType.EXPENSE, parents)
        require(snapshot.settings.theme in setOf("SYSTEM", "LIGHT", "DARK"))
        require(snapshot.settings.language in setOf("SYSTEM", "EN", "VI"))
        require(snapshot.settings.currencyStyle in setOf("SYMBOL", "CODE"))
        require(snapshot.settings.lastWalletId == null ||
            snapshot.wallets.any { it.id == snapshot.settings.lastWalletId })
    }
}
