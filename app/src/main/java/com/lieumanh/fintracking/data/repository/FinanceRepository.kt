package com.lieumanh.fintracking.data.repository

import androidx.room.withTransaction
import com.lieumanh.fintracking.data.review.AiBackup
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.LedgerValidationReason
import com.lieumanh.fintracking.domain.requireLedger
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

data class LedgerSnapshot(
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val settings: AppSettings,
    val ai: AiBackup? = null
)

class FinanceRepository(
    private val database: AppDatabase,
    private val preferences: AppPreferences
) {
    private val dao = database.financeDao()
    val wallets: Flow<List<WalletEntity>> = dao.wallets()
    val categories: Flow<List<CategoryEntity>> = dao.categories()
    val transactions: Flow<List<TransactionEntity>> = dao.transactions()
    val settings: Flow<AppSettings> = preferences.settings

    suspend fun seedCategories() = database.withTransaction {
        if (dao.categoryCount() != 0) return@withTransaction
        val now = System.currentTimeMillis()
        val defaults = listOf(
            DefaultCategory("food", "Food and drinks", LedgerType.EXPENSE, "restaurant", 0xFFE79A47),
            DefaultCategory("groceries", "Groceries", LedgerType.EXPENSE, "cart", 0xFF65B987),
            DefaultCategory("transport", "Transportation", LedgerType.EXPENSE, "car", 0xFF6299D5),
            DefaultCategory("shopping", "Shopping", LedgerType.EXPENSE, "bag", 0xFFDC7F9A),
            DefaultCategory("housing", "Housing", LedgerType.EXPENSE, "home", 0xFF9D84CC),
            DefaultCategory("utilities", "Utilities", LedgerType.EXPENSE, "bolt", 0xFFE6B55C),
            DefaultCategory("health", "Healthcare", LedgerType.EXPENSE, "health", 0xFFE27C81),
            DefaultCategory("family", "Family", LedgerType.EXPENSE, "family", 0xFFB18ACB),
            DefaultCategory("entertainment", "Entertainment", LedgerType.EXPENSE, "movie", 0xFF719BD0),
            DefaultCategory("education", "Education", LedgerType.EXPENSE, "school", 0xFF8A92C4),
            DefaultCategory("pets", "Pets", LedgerType.EXPENSE, "pet", 0xFFCF9D72),
            DefaultCategory("other_expense", "Other expenses", LedgerType.EXPENSE, "more", 0xFF8B9A95),
            DefaultCategory("salary", "Salary", LedgerType.INCOME, "work", 0xFF45A976),
            DefaultCategory("bonus", "Bonus", LedgerType.INCOME, "gift", 0xFF70B488),
            DefaultCategory("interest", "Interest", LedgerType.INCOME, "bank", 0xFF68A7A3),
            DefaultCategory("gifts", "Gifts", LedgerType.INCOME, "gift", 0xFFE7A77D),
            DefaultCategory("other_income", "Other income", LedgerType.INCOME, "more", 0xFF89AD82)
        ).mapIndexed { order, item ->
            CategoryEntity(
                UUID.randomUUID().toString(), item.name, item.type, null, item.icon,
                item.color, order, false, item.key, now, now
            )
        }
        dao.putCategories(defaults)
    }

    suspend fun saveWallet(wallet: WalletEntity) = database.withTransaction {
        require(wallet.id.isNotBlank() && wallet.name.isNotBlank()) { "Wallet needs a name" }
        require(wallet.type in WALLET_TYPES) { "Invalid wallet type" }
        require(wallet.creditLimit == null || wallet.creditLimit > 0) { "Credit limit must be positive" }
        require(wallet.type == "CREDIT" || wallet.creditLimit == null) { "Only credit cards have a credit limit" }
        val wallets = dao.allWallets()
        val existing = wallets.firstOrNull { it.id == wallet.id }
        require(existing == null || existing.createdAt == wallet.createdAt) { "Wallet identity cannot change" }
        val updated = wallet.copy(updatedAt = System.currentTimeMillis())
        val transactions = dao.allTransactions()
        FinanceMath.balance(updated.toDomain(), transactions.map { it.toDomain() })
        FinanceMath.totalBalance((wallets.filterNot { it.id == wallet.id } + updated).map { it.toDomain() }, transactions.map { it.toDomain() })
        dao.putWallet(updated)
    }

    suspend fun saveCategory(category: CategoryEntity) = database.withTransaction {
        require(category.id.isNotBlank() && category.name.isNotBlank()) { "Category needs a name" }
        require(category.type == LedgerType.INCOME || category.type == LedgerType.EXPENSE) { "Invalid category type" }
        val all = dao.allCategories()
        val parent = all.firstOrNull { it.id == category.parentId }
        require(category.parentId == null || (parent != null &&
            parent.id != category.id && parent.parentId == null && parent.type == category.type)) {
            "Choose a top-level category of the same type"
        }
        val existing = all.firstOrNull { it.id == category.id }
        if (existing != null && existing.type != category.type) {
            require(dao.allTransactions().none { it.categoryId == category.id }) {
                "A category used by transactions cannot change type"
            }
            require(all.none { it.parentId == category.id }) {
                "Move subcategories before changing this category type"
            }
        }
        if (category.parentId != null) {
            require(all.none { it.parentId == category.id }) { "A parent category cannot become a subcategory" }
        }
        dao.putCategory(category.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveTransaction(transaction: TransactionEntity) = database.withTransaction {
        val wallets = dao.allWallets()
        val categories = dao.allCategories()
        val transactions = dao.allTransactions()
        val existing = transactions.firstOrNull { it.id == transaction.id }
        require(existing == null || existing.createdAt == transaction.createdAt) {
            "Transaction identity cannot change"
        }
        validateTransaction(transaction, wallets, categories)
        listOfNotNull(transaction.sourceWalletId, transaction.destinationWalletId).forEach { id ->
            require(wallets.first { it.id == id }.let { !it.isArchived ||
                id == existing?.sourceWalletId || id == existing?.destinationWalletId }) {
                "Restore the archived wallet before using it in a new transaction"
            }
        }
        transaction.categoryId?.let { id ->
            val category = categories.first { it.id == id }
            val parentArchived = categories.firstOrNull { it.id == category.parentId }?.isArchived == true
            require((!category.isArchived && !parentArchived) || id == existing?.categoryId) {
                "Restore the archived category before using it in a new transaction"
            }
        }
        val updated = transaction.copy(updatedAt = System.currentTimeMillis())
        val prospective = transactions.filterNot { it.id == transaction.id } + updated
        val prospectiveDomain = prospective.map { it.toDomain() }
        wallets.forEach { FinanceMath.balance(it.toDomain(), prospectiveDomain) }
        FinanceMath.totalBalance(wallets.map { it.toDomain() }, prospectiveDomain)
        dao.putTransaction(updated)
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) = database.withTransaction {
        val remaining = dao.allTransactions().filterNot { it.id == transaction.id }
        val wallets = dao.allWallets()
        val remainingDomain = remaining.map { it.toDomain() }
        wallets.forEach { FinanceMath.balance(it.toDomain(), remainingDomain) }
        FinanceMath.totalBalance(wallets.map { it.toDomain() }, remainingDomain)
        dao.deleteTransaction(transaction)
    }

    suspend fun moveWallet(wallet: WalletEntity, direction: Int) = database.withTransaction {
        val ordered = dao.allWallets().filter { it.isArchived == wallet.isArchived }
            .sortedWith(compareBy<WalletEntity> { it.sortOrder }.thenBy { it.createdAt })
        val index = ordered.indexOfFirst { it.id == wallet.id }
        val other = ordered.getOrNull(index + direction)
        if (index >= 0 && other != null) {
            val now = System.currentTimeMillis()
            ordered.toMutableList().apply {
                set(index, other)
                set(index + direction, wallet)
            }.forEachIndexed { order, row ->
                dao.putWallet(row.copy(sortOrder = order, updatedAt = now))
            }
        }
    }

    suspend fun moveCategory(category: CategoryEntity, direction: Int) = database.withTransaction {
        val ordered = dao.allCategories()
            .filter { it.type == category.type && it.parentId == category.parentId &&
                it.isArchived == category.isArchived }
            .sortedWith(compareBy<CategoryEntity> { it.sortOrder }.thenBy { it.createdAt })
        val index = ordered.indexOfFirst { it.id == category.id }
        val other = ordered.getOrNull(index + direction)
        if (index >= 0 && other != null) {
            val now = System.currentTimeMillis()
            ordered.toMutableList().apply {
                set(index, other)
                set(index + direction, category)
            }.forEachIndexed { order, row ->
                dao.putCategory(row.copy(sortOrder = order, updatedAt = now))
            }
        }
    }

    suspend fun setTransactionGrouping(byCategory: Boolean) {
        preferences.setTransactionGrouping(byCategory)
    }

    suspend fun updateSettings(value: AppSettings) {
        require(value.theme in setOf("SYSTEM", "LIGHT", "DARK"))
        require(value.language in setOf("SYSTEM", "EN", "VI"))
        require(value.currencyStyle in setOf("SYMBOL", "CODE"))
        preferences.update(value)
    }

    suspend fun snapshot(): LedgerSnapshot =
        database.withTransaction {
            val ai = database.aiReviewDao()
            LedgerSnapshot(dao.allWallets(), dao.allCategories(), dao.allTransactions(),
                preferences.settings.first(), AiBackup(ai.allExports(), ai.allReviews()))
        }

    suspend fun restore(snapshot: LedgerSnapshot) {
        BackupValidator.validate(snapshot)
        val previousSettings = preferences.settings.first()
        try {
            database.withTransaction {
                dao.clearTransactions()
                dao.clearCategories()
                dao.clearWallets()
                dao.putWallets(snapshot.wallets)
                dao.putCategories(snapshot.categories.sortedWith(
                    compareBy<CategoryEntity> { it.parentId != null }.thenBy { it.sortOrder }
                ))
                dao.putTransactions(snapshot.transactions)
                snapshot.ai?.let { backup ->
                    val ai = database.aiReviewDao()
                    ai.clearExports()
                    ai.insertExports(backup.exports)
                    ai.insertReviews(backup.reviews)
                }
                preferences.update(snapshot.settings, restoreGrouping = snapshot.ai != null)
            }
        } catch (error: Exception) {
            try {
                withContext(NonCancellable) {
                    preferences.update(previousSettings, restoreGrouping = snapshot.ai != null)
                }
            } catch (rollback: Exception) {
                error.addSuppressed(rollback)
            }
            throw error
        }
    }

    companion object {
        private val WALLET_TYPES = setOf("CASH", "BANK", "CREDIT", "EWALLET", "OTHER")

        fun validateTransaction(
            transaction: TransactionEntity,
            wallets: List<WalletEntity>,
            categories: List<CategoryEntity>
        ) {
            requireLedger(
                transaction.amount > 0,
                LedgerValidationReason.AMOUNT_NOT_POSITIVE,
                "Amount must be positive",
            )
            require(transaction.id.isNotBlank()) { "Transaction ID is required" }
            val walletIds = wallets.map { it.id }.toSet()
            val category = categories.firstOrNull { it.id == transaction.categoryId }
            when (transaction.type) {
                LedgerType.INCOME -> require(
                    transaction.sourceWalletId == null &&
                        transaction.destinationWalletId in walletIds &&
                        category?.type == LedgerType.INCOME
                ) { "Income needs a destination wallet and income category" }
                LedgerType.EXPENSE -> require(
                    transaction.destinationWalletId == null &&
                        transaction.sourceWalletId in walletIds &&
                        category?.type == LedgerType.EXPENSE
                ) { "Expense needs a source wallet and expense category" }
                LedgerType.TRANSFER -> require(
                    transaction.sourceWalletId in walletIds &&
                        transaction.destinationWalletId in walletIds &&
                        transaction.sourceWalletId != transaction.destinationWalletId &&
                        transaction.categoryId == null
                ) { "Transfer needs two different wallets and no category" }
                else -> throw IllegalArgumentException("Invalid transaction type")
            }
        }
    }
}

private data class DefaultCategory(
    val key: String,
    val name: String,
    val type: String,
    val icon: String,
    val color: Long
)
