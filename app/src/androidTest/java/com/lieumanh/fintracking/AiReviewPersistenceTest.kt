package com.lieumanh.fintracking

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.MIGRATION_1_2
import com.lieumanh.fintracking.data.local.MIGRATION_2_3
import com.lieumanh.fintracking.data.local.MIGRATION_3_4
import com.lieumanh.fintracking.data.local.MIGRATION_4_5
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.BackupCodec
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.review.AiReviewCodec
import com.lieumanh.fintracking.data.review.AiReviewRepository
import com.lieumanh.fintracking.domain.review.AI_REVIEW_EXAMPLE
import com.lieumanh.fintracking.domain.review.ExportManifest
import java.math.BigInteger
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiReviewPersistenceTest {
    @Test fun migratesV1AndPreservesLedgerPreferencesAndReviewRevisions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.lieumanh.fintracking.instrumented", context.packageName)
        val name = "ai-migration-test.db"
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        context.deleteDatabase(name)
        val preferences = AppPreferences(context)
        val originalSettings = preferences.settings.first()
        suspend fun <T> withDatabase(block: suspend (AppDatabase) -> T): T {
            val database = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
            return try { block(database) } finally { database.close() }
        }
        try {
            preferences.update(
                originalSettings.copy(quickEnabled = true, quickWalletIds = listOf("bank")),
                restoreQuick = true
            )
            preferences.setTransactionGrouping(true)
            SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
                schemaV1.forEach { old.execSQL(it) }
                old.execSQL("INSERT INTO wallets VALUES ('bank', 'Bank', 'BANK', 'bank', 0, 500, NULL, 1, 0, 0, 1, 1)")
                old.execSQL("INSERT INTO categories VALUES ('food', 'Dining', 'EXPENSE', NULL, 'food', 0, 0, 0, NULL, 1, 1)")
                old.execSQL("INSERT INTO transactions VALUES ('expense', 'EXPENSE', 100, 'bank', NULL, 'food', 'Original', 1, 1, 1)")
                old.version = 1
            }
            val review = AiReviewCodec.decode(AI_REVIEW_EXAMPLE)
            val manifest = ExportManifest(review.identity, null, ZoneOffset.UTC, 6,
                "a".repeat(64), Instant.parse("2027-01-01T00:00:00Z"), BigInteger.ZERO, BigInteger.valueOf(100))
            val backup = withDatabase { migrated ->
                assertEquals("EXISTING", migrated.financeDao().readCategorySetup())
                val expense = migrated.financeDao().allTransactions().single()
                assertEquals("Original", expense.note)
                assertTrue(migrated.combinedOrderDao().orders().isEmpty())
                assertTrue(migrated.combinedOrderDao().items().isEmpty())
                assertEquals("food", expense.expense?.categoryId)
                assertEquals("Dining", expense.expense?.categoryName)
                assertNull(expense.expense?.nature)
                assertNull(expense.expense?.recurrence)
                assertNull(expense.expense?.intent)
                assertEquals("Dining", migrated.financeDao().allCategories().single().name)
                assertEquals(500L, migrated.financeDao().allWallets().single().initialBalance)
                val reviews = AiReviewRepository(migrated)
                reviews.recordExport(manifest)
                val first = reviews.preview(AI_REVIEW_EXAMPLE, manifest.month, "total")
                assertTrue(reviews.save(first, "Test assistant", false))
                val update = reviews.preview(AI_REVIEW_EXAMPLE.replace("cash flow this month", "cash flow in December"),
                    manifest.month, "total")
                assertFalse(reviews.save(update, null, false))
                assertTrue(reviews.save(update, null, true))
                assertTrue(reviews.save(update, null, true))
                val earlierPayload = AI_REVIEW_EXAMPLE
                    .replace(review.identity.reportId, "ab345678-1234-4321-9234-1234567890ab")
                    .replace("2026-12-01", "2026-11-01").replace("2026-12-31", "2026-11-30")
                val earlier = AiReviewCodec.decode(earlierPayload)
                val earlierManifest = manifest.copy(identity = earlier.identity, generatedAt = Instant.parse("2026-12-01T00:00:00Z"))
                reviews.recordExport(earlierManifest)
                assertTrue(reviews.save(reviews.preview(earlierPayload, earlierManifest.month, "total"), null, false))
                val data = FinanceRepository(migrated, preferences).snapshot()
                assertEquals(3, data.ai!!.reviews.size)
                assertTrue(data.settings.groupTransactionsByCategory)
                assertEquals(data, BackupCodec.decode(BackupCodec.encode(data)))
                data
            }
            withDatabase { reopened ->
                val reviews = AiReviewRepository(reopened)
                val ledger = FinanceRepository(reopened, preferences)
                val history = reviews.history("total").first()
                assertEquals(3, history.reviews.size)
                assertEquals(2, history.reviews.map { it.manifest.month }.distinct().size)
                val legacy = backup.copy(
                    transactions = backup.transactions.map { it.copy(expense = null) },
                    insightSettings = null
                )
                assertEquals(legacy, BackupCodec.decode(BackupCodec.encode(legacy)))
                val olderBackup = BackupCodec.decode(BackupCodec.encode(legacy.copy(ai = null)))
                assertNull(olderBackup.ai)
                ledger.restore(olderBackup)
                assertEquals(3, reviews.history("total").first().reviews.size)
                assertTrue(preferences.settings.first().groupTransactionsByCategory)
                val id = reviews.history("total").first().reviews.first().id
                reviews.delete(id)
                assertEquals(2, reviews.history("total").first().reviews.size)
                preferences.setTransactionGrouping(false)
                ledger.restore(BackupCodec.decode(BackupCodec.encode(backup)))
                assertEquals(backup, ledger.snapshot())
                assertEquals(
                    originalSettings.copy(
                        groupTransactionsByCategory = true, quickEnabled = true, quickWalletIds = listOf("bank")
                    ),
                    preferences.settings.first()
                )
            }
        } finally {
            preferences.update(originalSettings, restoreGrouping = true, restoreQuick = true)
            context.deleteDatabase(name)
        }
    }

    // Frozen SQL for the published v1 schema, including Room's identity hash.
    private val schemaV1 = listOf(
        "CREATE TABLE IF NOT EXISTS `wallets` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `icon` TEXT NOT NULL, `color` INTEGER NOT NULL, `initialBalance` INTEGER NOT NULL, `creditLimit` INTEGER, `includeInTotal` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_wallets_sortOrder` ON `wallets` (`sortOrder`)",
        "CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `parentId` TEXT, `icon` TEXT NOT NULL, `color` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `systemKey` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`parentId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        "CREATE INDEX IF NOT EXISTS `index_categories_parentId` ON `categories` (`parentId`)",
        "CREATE INDEX IF NOT EXISTS `index_categories_type` ON `categories` (`type`)",
        "CREATE INDEX IF NOT EXISTS `index_categories_sortOrder` ON `categories` (`sortOrder`)",
        "CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` INTEGER NOT NULL, `sourceWalletId` TEXT, `destinationWalletId` TEXT, `categoryId` TEXT, `note` TEXT NOT NULL, `transactionDate` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`sourceWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`destinationWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        "CREATE INDEX IF NOT EXISTS `index_transactions_transactionDate` ON `transactions` (`transactionDate`)",
        "CREATE INDEX IF NOT EXISTS `index_transactions_sourceWalletId` ON `transactions` (`sourceWalletId`)",
        "CREATE INDEX IF NOT EXISTS `index_transactions_destinationWalletId` ON `transactions` (`destinationWalletId`)",
        "CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)",
        "CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)",
        "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
        "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '1d17aad3e7daca0ebc858f810aa69acc')"
    )
}
