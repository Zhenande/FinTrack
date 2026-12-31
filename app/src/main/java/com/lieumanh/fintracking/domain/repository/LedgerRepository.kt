package com.lieumanh.fintracking.domain.repository

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {
    val wallets: Flow<List<Wallet>>
    val categories: Flow<List<Category>>
    val transactions: Flow<List<Transaction>>

    suspend fun seedCategories()
    suspend fun saveWallet(wallet: Wallet)
    suspend fun saveCategory(category: Category)
    suspend fun saveTransaction(transaction: Transaction)
    suspend fun deleteTransaction(transaction: Transaction)
    suspend fun moveWallet(wallet: Wallet, direction: Int)
    suspend fun moveCategory(category: Category, direction: Int)
}
