package com.lieumanh.fintracking.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WalletEntity::class, CategoryEntity::class, TransactionEntity::class,
        AiExportEntity::class, AiReviewEntity::class, CategorySetupEntity::class,
        FinancialGroupEntity::class, CategoryPolicyEntity::class, BudgetRuleEntity::class,
        MonthlyInsightReviewEntity::class, InsightPreferenceEntity::class,
        CombinedOrderEntity::class, ShopeeOrderItemEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
    abstract fun aiReviewDao(): AiReviewDao
    abstract fun insightsDao(): InsightsDao
    abstract fun combinedOrderDao(): CombinedOrderDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "fintracking.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build().also { instance = it }
        }
    }
}
