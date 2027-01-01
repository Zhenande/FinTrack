package com.lieumanh.fintracking.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface InsightsDao {
    @Query("SELECT * FROM financial_groups ORDER BY position, id")
    suspend fun groups(): List<FinancialGroupEntity>

    @Query("SELECT * FROM expense_category_policy ORDER BY categoryId")
    suspend fun policies(): List<CategoryPolicyEntity>

    @Query("SELECT * FROM budget_rules ORDER BY month, categoryId, kind")
    suspend fun budgets(): List<BudgetRuleEntity>

    @Query("SELECT * FROM monthly_insight_reviews ORDER BY month")
    suspend fun reviews(): List<MonthlyInsightReviewEntity>

    @Query("SELECT smallThreshold FROM insight_preferences WHERE id = 0")
    suspend fun smallThreshold(): Long?

    @Query("SELECT * FROM expense_category_policy WHERE categoryId = :id")
    suspend fun policy(id: String): CategoryPolicyEntity?

    @Query("SELECT * FROM financial_groups WHERE id = :id")
    suspend fun group(id: String): FinancialGroupEntity?

    @Upsert suspend fun putGroups(rows: List<FinancialGroupEntity>)
    @Upsert suspend fun putPolicies(rows: List<CategoryPolicyEntity>)
    @Upsert suspend fun putBudgets(rows: List<BudgetRuleEntity>)
    @Upsert suspend fun putReviews(rows: List<MonthlyInsightReviewEntity>)
    @Upsert suspend fun putPreference(row: InsightPreferenceEntity)

    @Query("DELETE FROM budget_rules WHERE categoryId = :id AND month = :month AND kind = 'MONTH_ONLY'")
    suspend fun clearMonthOverride(id: String, month: String)

    @Query("DELETE FROM financial_groups")
    suspend fun clearGroups()

    @Query("DELETE FROM expense_category_policy WHERE categoryId = :id")
    suspend fun clearPolicy(id: String)

    @Query("DELETE FROM expense_category_policy")
    suspend fun clearPolicies()

    @Query("DELETE FROM budget_rules")
    suspend fun clearBudgets()

    @Query("DELETE FROM monthly_insight_reviews")
    suspend fun clearReviews()

    @Query("DELETE FROM insight_preferences")
    suspend fun clearPreferences()
}
