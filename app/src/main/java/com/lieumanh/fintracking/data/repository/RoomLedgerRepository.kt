package com.lieumanh.fintracking.data.repository

import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.mapper.toEntity
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.repository.LedgerRepository
import kotlinx.coroutines.flow.map

class RoomLedgerRepository(private val delegate: FinanceRepository) : LedgerRepository {
    override val wallets = delegate.wallets.map { rows -> rows.map { it.toDomain() } }
    override val categories = delegate.categories.map { rows -> rows.map { it.toDomain() } }
    override val transactions = delegate.transactions.map { rows -> rows.map { it.toDomain() } }

    override suspend fun seedCategories() = delegate.seedCategories()
    override suspend fun saveWallet(wallet: Wallet) = delegate.saveWallet(wallet.toEntity())
    override suspend fun saveCategory(category: Category) = delegate.saveCategory(category.toEntity())
    override suspend fun saveTransaction(transaction: Transaction) =
        delegate.saveTransaction(transaction.toEntity())
    override suspend fun deleteTransaction(transaction: Transaction) =
        delegate.deleteTransaction(transaction.toEntity())
    override suspend fun moveWallet(wallet: Wallet, direction: Int) =
        delegate.moveWallet(wallet.toEntity(), direction)
    override suspend fun moveCategory(category: Category, direction: Int) =
        delegate.moveCategory(category.toEntity(), direction)
}
