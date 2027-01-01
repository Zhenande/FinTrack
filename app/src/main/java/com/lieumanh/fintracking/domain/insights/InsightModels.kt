package com.lieumanh.fintracking.domain.insights

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

enum class SpendingNature { NEED, WANT, UNCLASSIFIED }
enum class ExpenseRecurrence { FIXED, VARIABLE, UNCLASSIFIED }
enum class PurchaseIntent { PLANNED, UNPLANNED, IMPULSIVE, UNCLASSIFIED }

data class ExpenseClassification(
    val nature: SpendingNature? = null,
    val recurrence: ExpenseRecurrence = ExpenseRecurrence.UNCLASSIFIED,
    val intent: PurchaseIntent = PurchaseIntent.UNCLASSIFIED
)

data class ExpenseSnapshot(
    val categoryId: String? = null,
    val categoryName: String? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val classification: ExpenseClassification = ExpenseClassification()
)

data class FinancialGroup(
    val id: String,
    val name: String,
    val position: Int,
    val archived: Boolean = false
)

data class CategoryPolicy(
    val categoryId: String,
    val nature: SpendingNature?,
    val groupId: String?
)

enum class BudgetRuleKind { RECURRING, MONTH_ONLY }

data class BudgetRule(
    val categoryId: String,
    val categoryName: String,
    val month: YearMonth,
    val kind: BudgetRuleKind,
    val amount: Long?
)

internal enum class ReviewStatus { NOT_REVIEWED, IN_PROGRESS, COMPLETED, NEEDS_REVIEW }

data class MonthlyReview(
    val month: YearMonth,
    val notes: String,
    val exceptions: String,
    val confirmation: String?
)

data class InsightSettings(
    val groups: List<FinancialGroup> = emptyList(),
    val policies: List<CategoryPolicy> = emptyList(),
    val budgets: List<BudgetRule> = emptyList(),
    val reviews: List<MonthlyReview> = emptyList(),
    val smallThreshold: Long = AnalysisRules.DEFAULT_SMALL_THRESHOLD
)

internal data class InsightLedger(
    val transactions: List<Transaction>,
    val categories: List<Category>,
    val wallets: List<Wallet>,
    val settings: InsightSettings = InsightSettings()
)

internal interface InsightsRepository {
    val ledger: Flow<InsightLedger>
    suspend fun saveGroup(group: FinancialGroup)
    suspend fun moveGroup(id: String, direction: Int)
    suspend fun savePolicy(policy: CategoryPolicy)
    suspend fun saveBudget(rule: BudgetRule)
    suspend fun clearMonthOverride(categoryId: String, month: YearMonth)
    suspend fun saveReview(review: MonthlyReview)
    suspend fun saveSmallThreshold(amount: Long)
    suspend fun classify(ids: Set<String>, classification: ExpenseClassification)
}

internal fun effectiveBudgets(rules: List<BudgetRule>, month: YearMonth): List<BudgetRule> =
    rules.filter { it.month <= month }.groupBy { it.categoryId }.values.mapNotNull { categoryRules ->
        val override = categoryRules.firstOrNull { it.kind == BudgetRuleKind.MONTH_ONLY && it.month == month }
        val recurring = categoryRules.filter { it.kind == BudgetRuleKind.RECURRING }.maxByOrNull { it.month }
        (override ?: recurring)?.takeIf { it.amount != null }
    }.sortedBy { it.categoryId }
