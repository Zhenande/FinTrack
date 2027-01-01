package com.lieumanh.fintracking.data.repository

import androidx.room.withTransaction
import com.lieumanh.fintracking.data.review.AiBackup
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CombinedOrderEntity
import com.lieumanh.fintracking.data.local.ShopeeOrderItemEntity
import com.lieumanh.fintracking.data.mapper.withCombinedOrders
import com.lieumanh.fintracking.domain.model.AllocationStatus
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.SHOPEE_CATEGORY_KEY
import com.lieumanh.fintracking.domain.model.supportsCombinedOrders
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.CategorySetupEntity
import com.lieumanh.fintracking.domain.model.CategorySetup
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.UUID


import com.lieumanh.fintracking.data.mapper.toColumns
import com.lieumanh.fintracking.domain.insights.ExpenseClassification
import com.lieumanh.fintracking.domain.insights.ExpenseSnapshot
import com.lieumanh.fintracking.domain.insights.InsightSettings
import com.lieumanh.fintracking.domain.insights.SpendingNature

data class LedgerSnapshot(
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val settings: AppSettings,
    val ai: AiBackup? = null,
    val categorySetup: CategorySetup? = null,
    val insightSettings: InsightSettings? = null,
    val combinedOrders: List<CombinedOrderEntity> = emptyList(),
    val orderItems: List<ShopeeOrderItemEntity> = emptyList()
)

class FinanceRepository(
    private val database: AppDatabase,
    private val preferences: AppPreferences
) {
    private val dao = database.financeDao()
    val wallets: Flow<List<WalletEntity>> = dao.wallets()
    val categories: Flow<List<CategoryEntity>> = dao.categories()
    val transactions: Flow<List<TransactionEntity>> = dao.transactions()
    private val orders = database.combinedOrderDao()
    internal val ledgerTransactions = database.invalidationTracker.createFlow(
        "transactions", "combined_orders", "shopee_order_items"
    ).map { database.withTransaction { dao.allTransactions().withCombinedOrders(orders) } }
    val settings: Flow<AppSettings> = preferences.settings

    val categorySetup = dao.categorySetup().map { it?.let(CategorySetup::valueOf) }

    suspend fun initializeCategories(choice: CategorySetup) = database.withTransaction {
        require(choice != CategorySetup.EXISTING)
        if (dao.readCategorySetup() != null) return@withTransaction
        if (choice == CategorySetup.SUGGESTED && dao.allCategories().isEmpty()) putStarterCategories()
        dao.putCategorySetup(CategorySetupEntity(choice.name))
    }

    suspend fun seedSampleDataIfEmpty() = database.withTransaction {
        val wallets = dao.allWallets()
        val transactions = dao.allTransactions()
        if (wallets.isNotEmpty() || transactions.isNotEmpty()) return@withTransaction

        var categories = dao.allCategories()
        if (categories.isEmpty()) {
            putStarterCategories()
            categories = dao.allCategories()
        }
        if (dao.readCategorySetup() == null) {
            dao.putCategorySetup(CategorySetupEntity(CategorySetup.EXISTING.name))
        }

        val now = System.currentTimeMillis()
        val sampleWallets = listOf(
            WalletEntity("sample-cash", "Cash", "CASH", "wallet", 0xFFE79A47, 5_000_000L, null, true, 0, false, now, now),
            WalletEntity("sample-bank", "Bank account", "BANK", "bank", 0xFF6299D5, 20_000_000L, null, true, 1, false, now, now),
            WalletEntity("sample-ewallet", "E-wallet", "EWALLET", "phone", 0xFF65B987, 2_000_000L, null, true, 2, false, now, now),
            WalletEntity("sample-credit", "Credit card", "CREDIT", "card", 0xFFDC7F9A, 0L, 15_000_000L, true, 3, false, now, now)
        )
        dao.putWallets(sampleWallets)

        fun categoryKey(key: String, fallbackType: String): String? =
            categories.firstOrNull { it.systemKey == key }?.id
                ?: categories.firstOrNull { it.type == fallbackType }?.id

        val salary = categoryKey("salary", LedgerType.INCOME)
        val bonus = categoryKey("bonus", LedgerType.INCOME)
        val food = categoryKey("food", LedgerType.EXPENSE)
        val groceries = categoryKey("groceries", LedgerType.EXPENSE)
        val transport = categoryKey("transport", LedgerType.EXPENSE)
        val housing = categoryKey("housing", LedgerType.EXPENSE)
        val utilities = categoryKey("utilities", LedgerType.EXPENSE)
        val entertainment = categoryKey("entertainment", LedgerType.EXPENSE)

        val sampleTransactions = buildSampleTransactions(
            now = now,
            salaryCategoryId = salary,
            bonusCategoryId = bonus,
            foodCategoryId = food,
            groceriesCategoryId = groceries,
            transportCategoryId = transport,
            housingCategoryId = housing,
            utilitiesCategoryId = utilities,
            entertainmentCategoryId = entertainment
        )
        dao.putTransactions(sampleTransactions)
    }

    private suspend fun putStarterCategories() {
        val now = System.currentTimeMillis()
        val defaults = listOf(
            DefaultCategory("food", "Food and drinks", LedgerType.EXPENSE, "restaurant", 0xFFE79A47),
            DefaultCategory("groceries", "Groceries", LedgerType.EXPENSE, "cart", 0xFF65B987),
            DefaultCategory("transport", "Transportation", LedgerType.EXPENSE, "car", 0xFF6299D5),
            DefaultCategory("shopping", "Shopping", LedgerType.EXPENSE, "bag", 0xFFDC7F9A),
            DefaultCategory(SHOPEE_CATEGORY_KEY, "Shopee", LedgerType.EXPENSE, "bag", 0xFFDC7F9A),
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
        if (category.systemKey == SHOPEE_CATEGORY_KEY || existing?.systemKey == SHOPEE_CATEGORY_KEY) {
            require(category.toDomain().supportsCombinedOrders &&
                all.none { it.id != category.id && it.systemKey == SHOPEE_CATEGORY_KEY }) {
                "Choose one top-level expense category for combined Shopee orders"
            }
        }
        if (existing != null && existing.parentId != category.parentId) {
            require(orders.subcategoryReferences(category.id) == 0) {
                "Archive a sub-category referenced by Shopee orders"
            }
        }
        if (existing != null && existing.type != category.type) {
            require(dao.allTransactions().none { it.categoryId == category.id }) {
                "A category used by transactions cannot change type"
            }
            require(all.none { it.parentId == category.id }) {
                "Move subcategories before changing this category type"
            }
            if (existing.type == LedgerType.EXPENSE) database.insightsDao().clearPolicy(category.id)
        }
        if (category.parentId != null) {
            require(all.none { it.parentId == category.id }) { "A parent category cannot become a subcategory" }
        }
        require(existing == null || existing.createdAt == category.createdAt) {
            "Category identity cannot change"
        }
        val siblings = all.filter {
            it.id != category.id && it.type == category.type && it.parentId == category.parentId
        }
        val order = if (existing != null && existing.sharesOrderWith(category)) {
            existing.sortOrder
        } else {
            val lastOrder = siblings.lastOrNull()?.sortOrder ?: -1
            if (lastOrder == Int.MAX_VALUE) {
                dao.putCategories(siblings.mapIndexed { index, row -> row.copy(sortOrder = index) })
                siblings.size
            } else lastOrder + 1
        }
        dao.putCategory(category.copy(sortOrder = order, updatedAt = System.currentTimeMillis()))
        if (dao.readCategorySetup() == null) {
            dao.putCategorySetup(CategorySetupEntity(CategorySetup.EMPTY.name))
        }
    }

    suspend fun saveTransaction(
        transaction: TransactionEntity,
        combinedOrder: CombinedOrder? = null,
        confirmAllocationRemoval: Boolean = false
    ) = database.withTransaction {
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
        val updated = transaction.copy(
            updatedAt = System.currentTimeMillis(),
            expense = if (transaction.type == LedgerType.EXPENSE) {
                val category = categories.first { it.id == transaction.categoryId }
                val policy = database.insightsDao().policy(category.id)
                val group = policy?.groupId?.let { database.insightsDao().group(it) }
                    ?.takeUnless { it.archived }
                val oldSnapshot = existing?.takeIf { it.categoryId == category.id }?.expense?.toDomain()
                val incoming = transaction.expense?.toDomain()?.classification
                val classification = incoming ?: oldSnapshot?.classification ?: ExpenseClassification()
                val nature = classification.nature ?: oldSnapshot?.classification?.nature
                    ?: policy?.nature?.takeIf { oldSnapshot == null }?.let(SpendingNature::valueOf)
                (oldSnapshot ?: ExpenseSnapshot(category.id, category.name, group?.id, group?.name))
                    .copy(classification = classification.copy(nature = nature)).toColumns()
            } else null
        )
        val prospective = transactions.filterNot { it.id == transaction.id } + updated
        val prospectiveDomain = prospective.map { it.toDomain() }
        wallets.forEach { FinanceMath.balance(it.toDomain(), prospectiveDomain) }
        FinanceMath.totalBalance(wallets.map { it.toDomain() }, prospectiveDomain)
        val previousItems = orders.itemsFor(updated.id).associateBy { it.id }
        val newItems = if (combinedOrder != null) {
            require(updated.type == LedgerType.EXPENSE &&
                categories.firstOrNull { it.id == updated.categoryId }?.toDomain()?.supportsCombinedOrders == true)
            require(combinedOrder.allocation(updated.amount).status != AllocationStatus.INVALID)
            require(combinedOrder.items.map { it.id }.distinct().size == combinedOrder.items.size)
            val paymentIds = prospective.mapTo(HashSet()) { it.id }
            val categoriesById = categories.associateBy { it.id }
            combinedOrder.items.mapIndexed { position, item ->
                val sub = requireNotNull(categoriesById[item.subcategoryId])
                val old = previousItems[item.id]?.takeIf { it.subcategoryId == sub.id }
                require(sub.type == LedgerType.EXPENSE && sub.parentId == updated.categoryId &&
                    (!sub.isArchived || old != null))
                val currentParent = orders.parentOfItem(item.id)
                require(item.id.isNotBlank() && (currentParent == null || currentParent == updated.id) &&
                    item.id !in paymentIds && item.description.isNotBlank())
                val policy = database.insightsDao().policy(sub.id)
                val group = policy?.groupId?.let { database.insightsDao().group(it) }?.takeUnless { it.archived }
                val snapshot = old?.expense?.toDomain()
                    ?: ExpenseSnapshot(sub.id, sub.name, group?.id, group?.name)
                val classification = item.expense?.classification ?: snapshot.classification
                val nature = classification.nature ?: snapshot.classification.nature
                    ?: policy?.nature?.takeIf { old == null }?.let(SpendingNature::valueOf)
                ShopeeOrderItemEntity(
                    item.id, updated.id, item.amount, sub.id, item.description.trim(), item.note,
                    item.reference, position,
                    snapshot.copy(classification = classification.copy(nature = nature)).toColumns()
                )
            }
        } else {
            require(previousItems.isEmpty() || confirmAllocationRemoval) {
                "Confirm removal of order allocations"
            }
            emptyList()
        }
        require(orders.parentOfItem(updated.id) == null)
        dao.putTransaction(updated)
        if (combinedOrder == null) {
            orders.deleteOrder(updated.id)
        } else {
            orders.putOrders(listOf(CombinedOrderEntity(updated.id)))
            orders.clearItems(updated.id)
            orders.putItems(newItems)
        }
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
        val all = dao.allCategories()
        val current = all.firstOrNull { it.id == category.id } ?: return@withTransaction
        val siblings = all.filter { it.sharesOrderWith(current) && it.isArchived == current.isArchived }
        val target = siblings.getOrNull(siblings.indexOf(current) + direction) ?: return@withTransaction
        reorderCategoryGroup(all, current, target)
    }

    suspend fun reorderCategories(id: String, targetId: String) = database.withTransaction {
        val all = dao.allCategories()
        val source = all.firstOrNull { it.id == id } ?: return@withTransaction
        val target = all.firstOrNull { it.id == targetId } ?: return@withTransaction
        if (source.id != target.id && source.sharesOrderWith(target) &&
            source.isArchived == target.isArchived) {
            reorderCategoryGroup(all, source, target)
        }
    }

    private suspend fun reorderCategoryGroup(
        all: List<CategoryEntity>, source: CategoryEntity, target: CategoryEntity
    ) {
        val siblings = all.filter { it.sharesOrderWith(source) }
        val movable = siblings.filter { it.isArchived == source.isArchived }.toMutableList()
        val targetIndex = movable.indexOf(target)
        movable.remove(source)
        movable.add(targetIndex, source)
        val reordered = movable.iterator()
        dao.putCategories(siblings.mapIndexed { index, row ->
            val replacement = if (row.isArchived == source.isArchived) reordered.next() else row
            replacement.copy(sortOrder = index)
        })
    }

    private fun CategoryEntity.sharesOrderWith(other: CategoryEntity): Boolean =
        type == other.type && parentId == other.parentId

    suspend fun deleteCategory(id: String, replacementId: String?, expectedTransactionCount: Int) =
        database.withTransaction {
            val categories = dao.allCategories()
            val category = categories.firstOrNull { it.id == id } ?: return@withTransaction
            requireLedger(categories.none { it.parentId == id }, LedgerValidationReason.CATEGORY_HAS_CHILDREN)
            require(orders.subcategoryReferences(id) == 0 &&
                (category.systemKey != SHOPEE_CATEGORY_KEY || orders.orders().isEmpty())) {
                "Archive a category referenced by Shopee orders"
            }
            val count = dao.categoryTransactionCount(id)
            requireLedger(count == expectedTransactionCount, LedgerValidationReason.CATEGORY_DELETE_CHANGED)
            if (count > 0) {
                val replacement = categories.firstOrNull { it.id == replacementId }
                requireLedger(
                    replacement != null && replacement.id != id && replacement.type == category.type &&
                        !replacement.isArchived && categories.none { it.id == replacement.parentId && it.isArchived },
                    LedgerValidationReason.CATEGORY_REPLACEMENT_REQUIRED
                )
                dao.reassignCategory(id, checkNotNull(replacement).id)
            }
            dao.deleteCategory(id)
        }

    suspend fun setQuickEnabled(enabled: Boolean) = preferences.setQuickEnabled(enabled)
    suspend fun setQuickWallet(id: String, selected: Boolean) = preferences.setQuickWallet(id, selected)
    suspend fun moveQuickWallet(id: String, targetId: String) = preferences.moveQuickWallet(id, targetId)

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
            val transactions = dao.allTransactions().sortedWith(
                compareByDescending(TransactionEntity::transactionDate)
                    .thenByDescending(TransactionEntity::createdAt)
                    .thenBy(TransactionEntity::id)
            )
            LedgerSnapshot(dao.allWallets(), dao.allCategories(), transactions,
                preferences.settings.first(), AiBackup(ai.allExports(), ai.allReviews()),
                dao.readCategorySetup()?.let(CategorySetup::valueOf), database.insightsDao().readSettings(),
                orders.orders().sortedBy { it.transactionId }, orders.items().sortedWith(
                    compareBy(ShopeeOrderItemEntity::parentId, ShopeeOrderItemEntity::position)
                ))
        }

    suspend fun restore(snapshot: LedgerSnapshot) {
        BackupValidator.validate(snapshot)
        val previousSettings = preferences.settings.first()
        try {
            database.withTransaction {
                val insights = database.insightsDao()
                val oldPolicies = if (snapshot.insightSettings == null) insights.policies() else emptyList()
                dao.clearTransactions()
                dao.clearSubcategories()
                dao.clearCategories()
                dao.clearWallets()
                dao.putWallets(snapshot.wallets)
                dao.putCategories(snapshot.categories.sortedWith(
                    compareBy<CategoryEntity> { it.parentId != null }.thenBy { it.sortOrder }
                ))
                val categories = snapshot.categories.associateBy { it.id }
                dao.putTransactions(snapshot.transactions.map { row ->
                    if (row.type != LedgerType.EXPENSE || row.expense != null) row
                    else row.copy(expense = ExpenseSnapshot(
                        categoryId = row.categoryId, categoryName = categories[row.categoryId]?.name
                    ).toColumns())
                })
                orders.putOrders(snapshot.combinedOrders)
                orders.putItems(snapshot.orderItems)
                val restoredInsights = snapshot.insightSettings
                if (restoredInsights != null) insights.replaceSettings(restoredInsights)
                else insights.putPolicies(oldPolicies.filter { categories[it.categoryId]?.type == LedgerType.EXPENSE })
                dao.putCategorySetup(CategorySetupEntity((snapshot.categorySetup ?: CategorySetup.EXISTING).name))
                snapshot.ai?.let { backup ->
                    val ai = database.aiReviewDao()
                    ai.clearExports()
                    ai.insertExports(backup.exports)
                    ai.insertReviews(backup.reviews)
                }
                preferences.update(snapshot.settings, restoreGrouping = snapshot.ai != null, restoreQuick = true)
            }
        } catch (error: Exception) {
            try {
                withContext(NonCancellable) {
                    preferences.update(previousSettings, restoreGrouping = snapshot.ai != null, restoreQuick = true)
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

private fun buildSampleTransactions(
    now: Long,
    salaryCategoryId: String?,
    bonusCategoryId: String?,
    foodCategoryId: String?,
    groceriesCategoryId: String?,
    transportCategoryId: String?,
    housingCategoryId: String?,
    utilitiesCategoryId: String?,
    entertainmentCategoryId: String?
): List<TransactionEntity> {
    fun dateDaysAgo(days: Int): Long = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -days)
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun income(id: String, amount: Long, categoryId: String?, days: Int, note: String) =
        if (categoryId == null) null else TransactionEntity(
            id, LedgerType.INCOME, amount, null, "sample-bank", categoryId, note,
            dateDaysAgo(days), now, now
        )

    fun expense(id: String, amount: Long, source: String, categoryId: String?, days: Int, note: String) =
        if (categoryId == null) null else TransactionEntity(
            id, LedgerType.EXPENSE, amount, source, null, categoryId, note,
            dateDaysAgo(days), now, now
        )

    fun transfer(id: String, amount: Long, source: String, destination: String, days: Int, note: String) =
        TransactionEntity(
            id, LedgerType.TRANSFER, amount, source, destination, null, note,
            dateDaysAgo(days), now, now
        )

    return listOfNotNull(
        income("sample-income-salary-1", 18_000_000L, salaryCategoryId, 28, "Monthly salary"),
        income("sample-income-bonus", 3_000_000L, bonusCategoryId, 21, "Project bonus"),
        expense("sample-expense-rent", 6_000_000L, "sample-bank", housingCategoryId, 26, "Apartment rent"),
        expense("sample-expense-groceries-1", 850_000L, "sample-ewallet", groceriesCategoryId, 18, "Weekly groceries"),
        expense("sample-expense-transport", 240_000L, "sample-cash", transportCategoryId, 16, "Fuel and bus"),
        expense("sample-expense-food-1", 320_000L, "sample-ewallet", foodCategoryId, 12, "Lunch with friends"),
        expense("sample-expense-utilities", 1_200_000L, "sample-bank", utilitiesCategoryId, 10, "Electricity and internet"),
        transfer("sample-transfer-cash", 2_000_000L, "sample-bank", "sample-cash", 8, "Cash withdrawal"),
        expense("sample-expense-entertainment", 450_000L, "sample-credit", entertainmentCategoryId, 6, "Movie and dinner"),
        expense("sample-expense-food-2", 180_000L, "sample-ewallet", foodCategoryId, 4, "Coffee"),
        transfer("sample-transfer-ewallet", 1_500_000L, "sample-bank", "sample-ewallet", 3, "Top up e-wallet"),
        transfer("sample-transfer-card", 500_000L, "sample-bank", "sample-credit", 2, "Credit card repayment"),
        expense("sample-expense-groceries-2", 620_000L, "sample-cash", groceriesCategoryId, 1, "Groceries")
    )
}
