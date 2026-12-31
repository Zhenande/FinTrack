package com.lieumanh.fintracking.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("SELECT * FROM wallets ORDER BY sortOrder, createdAt")
    fun wallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM categories ORDER BY type, sortOrder, createdAt")
    fun categories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM transactions ORDER BY transactionDate DESC, createdAt DESC")
    fun transactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM wallets ORDER BY sortOrder, createdAt")
    suspend fun allWallets(): List<WalletEntity>

    @Query("SELECT * FROM categories ORDER BY type, sortOrder, createdAt")
    suspend fun allCategories(): List<CategoryEntity>

    @Query("SELECT * FROM transactions ORDER BY transactionDate DESC, createdAt DESC")
    suspend fun allTransactions(): List<TransactionEntity>

    @Query("""
        SELECT t.* FROM transactions AS t
        WHERE t.transactionDate >= :start AND t.transactionDate < :end
          AND (:includeTransfers OR t.type != 'TRANSFER')
          AND (
              (:walletId IS NOT NULL AND (t.sourceWalletId = :walletId OR t.destinationWalletId = :walletId))
              OR (:walletId IS NULL AND (
                  (t.type IN ('EXPENSE', 'TRANSFER') AND t.sourceWalletId IN
                      (SELECT id FROM wallets WHERE includeInTotal = 1))
                  OR (t.type IN ('INCOME', 'TRANSFER') AND t.destinationWalletId IN
                      (SELECT id FROM wallets WHERE includeInTotal = 1))
              ))
          )
    """)
    suspend fun reportTransactions(start: Long, end: Long, walletId: String?, includeTransfers: Boolean):
        List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Upsert
    suspend fun putWallet(wallet: WalletEntity)

    @Upsert
    suspend fun putCategory(category: CategoryEntity)

    @Upsert
    suspend fun putTransaction(transaction: TransactionEntity)

    @Upsert
    suspend fun putWallets(wallets: List<WalletEntity>)

    @Upsert
    suspend fun putCategories(categories: List<CategoryEntity>)

    @Upsert
    suspend fun putTransactions(transactions: List<TransactionEntity>)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM wallets")
    suspend fun clearWallets()
}
