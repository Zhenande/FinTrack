package com.lieumanh.fintracking.domain.repository

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CategorySetup
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {
    val wallets: Flow<List<Wallet>>
    val categories: Flow<List<Category>>
    val transactions: Flow<List<Transaction>>

    val categorySetup: Flow<CategorySetup?>

    suspend fun initializeCategories(choice: CategorySetup)
    suspend fun reorderCategories(id: String, targetId: String)
    suspend fun deleteCategory(id: String, replacementId: String?, expectedTransactionCount: Int)
    suspend fun saveWallet(wallet: Wallet)
    suspend fun saveCategory(category: Category)
    suspend fun saveTransaction(transaction: Transaction)
    suspend fun saveTransactionRemovingAllocations(transaction: Transaction) = saveTransaction(transaction)
    suspend fun deleteTransaction(transaction: Transaction)
    suspend fun moveWallet(wallet: Wallet, direction: Int)
    suspend fun moveCategory(category: Category, direction: Int)
}
