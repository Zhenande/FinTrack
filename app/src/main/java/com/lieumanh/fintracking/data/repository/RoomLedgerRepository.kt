package com.lieumanh.fintracking.data.repository

import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.mapper.toEntity
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CategorySetup
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.repository.LedgerRepository
import kotlinx.coroutines.flow.map

class RoomLedgerRepository(private val delegate: FinanceRepository) : LedgerRepository {
    override val wallets = delegate.wallets.map { rows -> rows.map { it.toDomain() } }
    override val categories = delegate.categories.map { rows -> rows.map { it.toDomain() } }
    override val transactions = delegate.ledgerTransactions

    override val categorySetup = delegate.categorySetup

    override suspend fun initializeCategories(choice: CategorySetup) = delegate.initializeCategories(choice)
    override suspend fun reorderCategories(id: String, targetId: String) =
        delegate.reorderCategories(id, targetId)
    override suspend fun deleteCategory(id: String, replacementId: String?, expectedTransactionCount: Int) =
        delegate.deleteCategory(id, replacementId, expectedTransactionCount)
    override suspend fun saveWallet(wallet: Wallet) = delegate.saveWallet(wallet.toEntity())
    override suspend fun saveCategory(category: Category) = delegate.saveCategory(category.toEntity())
    override suspend fun saveTransaction(transaction: Transaction) =
        delegate.saveTransaction(transaction.toEntity(), transaction.combinedOrder)
    override suspend fun saveTransactionRemovingAllocations(transaction: Transaction) =
        delegate.saveTransaction(transaction.toEntity(), transaction.combinedOrder, confirmAllocationRemoval = true)
    override suspend fun deleteTransaction(transaction: Transaction) =
        delegate.deleteTransaction(transaction.toEntity())
    override suspend fun moveWallet(wallet: Wallet, direction: Int) =
        delegate.moveWallet(wallet.toEntity(), direction)
    override suspend fun moveCategory(category: Category, direction: Int) =
        delegate.moveCategory(category.toEntity(), direction)
}
