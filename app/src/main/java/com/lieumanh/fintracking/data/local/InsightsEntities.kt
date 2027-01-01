package com.lieumanh.fintracking.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

data class ExpenseSnapshotColumns(
    val categoryId: String?,
    val categoryName: String?,
    val groupId: String?,
    val groupName: String?,
    val nature: String?,
    val recurrence: String?,
    val intent: String?
)

@Entity(tableName = "financial_groups")
data class FinancialGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val position: Int,
    val archived: Boolean
)

@Entity(
    tableName = "expense_category_policy",
    foreignKeys = [
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FinancialGroupEntity::class, parentColumns = ["id"], childColumns = ["groupId"],
            onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("groupId")]
)
data class CategoryPolicyEntity(
    @PrimaryKey val categoryId: String,
    val nature: String?,
    val groupId: String?
)

@Entity(tableName = "budget_rules", primaryKeys = ["categoryId", "month", "kind"])
data class BudgetRuleEntity(
    val categoryId: String,
    val month: String,
    val kind: String,
    val categoryName: String,
    val amount: Long?
)

@Entity(tableName = "monthly_insight_reviews")
data class MonthlyInsightReviewEntity(
    @PrimaryKey val month: String,
    val notes: String,
    val exceptions: String,
    val confirmation: String?
)

@Entity(tableName = "insight_preferences")
data class InsightPreferenceEntity(
    @PrimaryKey val id: Int = 0,
    val smallThreshold: Long
)
