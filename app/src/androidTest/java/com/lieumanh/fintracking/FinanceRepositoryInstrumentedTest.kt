package com.lieumanh.fintracking

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.CategorySetup
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.repository.LedgerSnapshot
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.repository.RoomReportSnapshotSource
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ExcelReport
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSection
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinanceRepositoryInstrumentedTest {
    @Test fun debugStyleSampleSeedPopulatesEmptyLedgerOnce() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withMemoryDatabase { db ->
            val repository = FinanceRepository(db, AppPreferences(context))
            repository.initializeCategories(CategorySetup.SUGGESTED)

            repository.seedSampleDataIfEmpty()
            val first = db.financeDao()
            assertEquals(4, first.allWallets().size)
            assertEquals(13, first.allTransactions().size)
            assertEquals(CategorySetup.SUGGESTED, repository.categorySetup.first())

            repository.seedSampleDataIfEmpty()
            assertEquals(4, first.allWallets().size)
            assertEquals(13, first.allTransactions().size)
        }
    }

    @Test fun reportSnapshotUsesLocalRangeAndWalletScopeWithoutWriting() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.financeDao()
            val preferences = AppPreferences(context)
            val settings = preferences.settings.first()
            val bank = wallet("bank", 50_000).copy(isArchived = true)
            val card = wallet("card", 0, "CREDIT").copy(includeInTotal = false)
            val food = category("food").copy(isArchived = true)
            val zone = ZoneId.of("Asia/Ho_Chi_Minh")
            val day = LocalDate.of(2026, 12, 31)
            val date = DateRange(day, day)
            val start = date.fromMillis(zone)
            val end = date.toExclusiveMillis(zone)
            val purchase = transaction("purchase", LedgerType.EXPENSE, 900, bank.id, null, food.id)
                .copy(transactionDate = end - 1)
            val excluded = purchase.copy(id = "card-expense", sourceWalletId = card.id)
            val repayment = transaction("repayment", LedgerType.TRANSFER, 200, bank.id, card.id, null)
                .copy(transactionDate = start)
            dao.putWallets(listOf(bank, card))
            dao.putCategory(food)
            dao.putTransactions(listOf(purchase, excluded, repayment, purchase.copy(id = "next", transactionDate = end)))
            val before = Triple(dao.allWallets(), dao.allCategories(), dao.allTransactions())
            val source = RoomReportSnapshotSource(db)
            val aggregate = ReportExportRequest(null, date, CalendarPeriod.CUSTOM, zone)
            val standard = source.read(aggregate)
            assertEquals(listOf("purchase"), standard.transactions.map { it.id })
            assertEquals(food.name, ExcelReport.calculate(aggregate, standard).categories.single().slice.category?.name)
            val individual = aggregate.copy(walletId = card.id, sections = aggregate.sections + ReportSection.TRANSFERS)
            val data = ExcelReport.calculate(individual, source.read(individual))
            assertEquals(listOf("card-expense"), data.transactions.map { it.id })
            assertEquals(listOf("repayment"), data.transfers.map { it.id })
            assertEquals(900.toBigInteger(), data.totals.expense)
            assertEquals(before, Triple(dao.allWallets(), dao.allCategories(), dao.allTransactions()))
            assertEquals(settings, preferences.settings.first())
        } finally {
            db.close()
        }
    }

    @Test fun failedRestorePreservesExistingRows() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = FinanceRepository(db, AppPreferences(context))
            val bank = wallet("bank", 10_000_000)
            val food = category("food")
            val purchase = transaction("purchase", LedgerType.EXPENSE, 500_000,
                bank.id, null, food.id)
            repository.saveWallet(bank)
            repository.saveCategory(food)
            repository.saveTransaction(purchase)
            val before = Triple(db.financeDao().allWallets(), db.financeDao().allCategories(),
                db.financeDao().allTransactions())
            val invalid = LedgerSnapshot(listOf(bank), listOf(food),
                listOf(purchase.copy(sourceWalletId = "missing")), AppSettings())
            var rejected = false
            try {
                repository.restore(invalid)
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(before.first, db.financeDao().allWallets())
            assertEquals(before.second, db.financeDao().allCategories())
            assertEquals(before.third, db.financeDao().allTransactions())
        } finally {
            db.close()
        }
    }

    @Test fun transferEditAndDeleteRecalculatePersistedBalances() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = FinanceRepository(db, AppPreferences(context))
            val bank = wallet("bank", 10_000_000)
            val card = wallet("card", 0, "CREDIT")
            val food = category("food")
            repository.saveWallet(bank)
            repository.saveWallet(card)
            repository.saveCategory(food)
            repository.saveTransaction(transaction("purchase", LedgerType.EXPENSE, 500_000,
                card.id, null, food.id))
            val repayment = transaction("repayment", LedgerType.TRANSFER, 500_000,
                bank.id, card.id, null)
            repository.saveTransaction(repayment)
            suspend fun balances(): Pair<Long, Long> {
                val rows = db.financeDao().allTransactions()
                return FinanceMath.balance(bank.toDomain(), rows.map { it.toDomain() }) to
                    FinanceMath.balance(card.toDomain(), rows.map { it.toDomain() })
            }
            assertEquals(9_500_000L to 0L, balances())
            repository.saveTransaction(repayment.copy(amount = 300_000))
            assertEquals(9_700_000L to -200_000L, balances())
            repository.deleteTransaction(repayment)
            assertEquals(10_000_000L to -500_000L, balances())
        } finally {
            db.close()
        }
    }

    @Test fun ledgerSurvivesDatabaseReopenAndRepeatedStartup() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "persistence-${UUID.randomUUID()}.db"
        suspend fun <T> withDatabase(block: suspend (AppDatabase) -> T): T {
            val db = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
            try {
                return block(db)
            } finally {
                db.close()
            }
        }

        val bank = wallet("persistence-bank", 10_000_000)
        val cash = wallet("persistence-cash", 100_000, "CASH")
        val food = category("persistence-category")
        val purchase = transaction("purchase", LedgerType.EXPENSE, 500_000, bank.id, null, food.id)
        val repayment = transaction("transfer", LedgerType.TRANSFER, 300_000, bank.id, cash.id, null)
        try {
            val before = withDatabase { db ->
                val repository = FinanceRepository(db, AppPreferences(context))
                repository.initializeCategories(CategorySetup.SUGGESTED)
                val defaults = db.financeDao().allCategories()
                assertTrue(defaults.isNotEmpty())
                repository.initializeCategories(CategorySetup.SUGGESTED)
                assertEquals(defaults, db.financeDao().allCategories())
                assertTrue(db.financeDao().allWallets().isEmpty())

                val salary = defaults.first { it.type == LedgerType.INCOME }
                val income = transaction("income", LedgerType.INCOME, 1_000_000, null, bank.id, salary.id)
                repository.saveWallet(bank)
                repository.saveWallet(cash)
                repository.saveCategory(food)
                repository.saveTransaction(income)
                repository.saveTransaction(purchase)
                repository.saveTransaction(purchase.copy(amount = 400_000))
                repository.saveTransaction(repayment)
                repository.snapshot()
            }

            withDatabase { db ->
                val repository = FinanceRepository(db, AppPreferences(context))
                repository.initializeCategories(CategorySetup.SUGGESTED)
                val reopened = repository.snapshot()
                assertEquals(before, reopened)
                assertEquals(setOf(bank.id, cash.id), reopened.wallets.map { it.id }.toSet())
                assertTrue(reopened.categories.any { it.id == food.id })
                assertEquals(
                    mapOf("income" to 1_000_000L, "purchase" to 400_000L, "transfer" to 300_000L),
                    reopened.transactions.associate { it.id to it.amount }
                )
                val rows = reopened.transactions.map { it.toDomain() }
                assertEquals(10_300_000L, FinanceMath.balance(bank.toDomain(), rows))
                assertEquals(400_000L, FinanceMath.balance(cash.toDomain(), rows))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun storedPreferencesSurviveRepositoryRecreationAndSeeding() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = AppPreferences(context)
        val previous = preferences.settings.first()
        val saved = previous.copy(
            theme = "DARK",
            language = "VI",
            currencyStyle = "CODE",
            lastWalletId = "persistence-wallet",
            groupTransactionsByCategory = true
        )

        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            preferences.update(saved)
            preferences.setTransactionGrouping(saved.groupTransactionsByCategory)
            val repository = FinanceRepository(db, AppPreferences(context.applicationContext))
            repeat(2) { repository.initializeCategories(CategorySetup.SUGGESTED) }
            assertEquals(saved, repository.settings.first())
        } finally {
            db.close()
            preferences.update(previous)
            preferences.setTransactionGrouping(previous.groupTransactionsByCategory)
        }
    }

    @Test fun emptySetupRemainsEmptyAndSuggestedCategoriesAreDeletable() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withMemoryDatabase { db ->
            val repository = FinanceRepository(db, AppPreferences(context))
            repository.initializeCategories(CategorySetup.EMPTY)
            repository.initializeCategories(CategorySetup.SUGGESTED)
            assertEquals(CategorySetup.EMPTY, repository.categorySetup.first())
            assertTrue(db.financeDao().allCategories().isEmpty())
        }
        withMemoryDatabase { db ->
            val repository = FinanceRepository(db, AppPreferences(context))
            repository.initializeCategories(CategorySetup.SUGGESTED)
            val starter = db.financeDao().allCategories().first()
            repository.deleteCategory(starter.id, null, 0)
            repository.initializeCategories(CategorySetup.SUGGESTED)
            assertTrue(db.financeDao().allCategories().none { it.id == starter.id })
            assertTrue(db.financeDao().allCategories().none { it.systemKey == starter.systemKey })
            db.financeDao().allCategories().forEach { repository.deleteCategory(it.id, null, 0) }
            repository.initializeCategories(CategorySetup.SUGGESTED)
            assertTrue(db.financeDao().allCategories().isEmpty())
        }
    }

    @Test fun reorderAndReassignmentPreserveLedgerAndOtherCategoryTypes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withMemoryDatabase { db ->
            val repository = FinanceRepository(db, AppPreferences(context))
            val first = category("first")
            val second = category("second")
            val income = category("income").copy(type = LedgerType.INCOME)
            repository.saveCategory(first)
            repository.saveCategory(second)
            repository.saveCategory(income)
            repository.reorderCategories(second.id, first.id)
            val ordered = db.financeDao().allCategories()
            assertEquals(listOf(second.id, first.id, income.id), ordered.map { it.id })
            val bank = wallet("bank", 1000)
            repository.saveWallet(bank)
            repository.saveTransaction(transaction("expense", LedgerType.EXPENSE, 100, bank.id, null, first.id))
            val before = db.financeDao().allTransactions().single()
            repository.deleteCategory(first.id, second.id, 1)
            val after = db.financeDao().allTransactions().single()
            assertEquals(before.copy(categoryId = second.id), after)
            assertEquals(FinanceMath.totals(listOf(before.toDomain())), FinanceMath.totals(listOf(after.toDomain())))
            assertTrue(db.financeDao().allCategories().none { it.id == first.id })
        }
    }

    private suspend fun withMemoryDatabase(block: suspend (AppDatabase) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            block(db)
        } finally {
            db.close()
        }
    }

    private fun wallet(id: String, opening: Long, type: String = "BANK") = WalletEntity(
        id, id, type, "wallet", 0xFF219653, opening, null, true, 0, false, 1, 1
    )

    private fun category(id: String) = CategoryEntity(
        id, id, LedgerType.EXPENSE, null, "more", 0xFF219653, 0, false, null, 1, 1
    )

    private fun transaction(
        id: String, type: String, amount: Long, source: String?, destination: String?,
        category: String?
    ) = TransactionEntity(id, type, amount, source, destination, category, "", 1, 1, 1)
}
