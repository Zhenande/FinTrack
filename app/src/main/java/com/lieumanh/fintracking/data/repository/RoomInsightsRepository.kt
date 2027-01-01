package com.lieumanh.fintracking.data.repository

import androidx.room.withTransaction
import com.lieumanh.fintracking.data.local.*
import com.lieumanh.fintracking.data.mapper.toColumns
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.mapper.withCombinedOrders
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.domain.model.LedgerType
import java.time.YearMonth
import kotlinx.coroutines.flow.map

internal class RoomInsightsRepository(private val db: AppDatabase) : InsightsRepository {
    private val dao = db.insightsDao()
    private val finance = db.financeDao()

    override val ledger = db.invalidationTracker.createFlow(
        "transactions", "combined_orders", "shopee_order_items", "categories", "wallets",
        "financial_groups", "expense_category_policy",
        "budget_rules", "monthly_insight_reviews", "insight_preferences"
    ).map {
        db.withTransaction {
            InsightLedger(
                finance.allTransactions().withCombinedOrders(db.combinedOrderDao()),
                finance.allCategories().map { it.toDomain() },
                finance.allWallets().map { it.toDomain() }, dao.readSettings()
            )
        }
    }

    override suspend fun saveGroup(group: FinancialGroup) = db.withTransaction {
        require(group.id.isNotBlank() && group.name.isNotBlank() && group.name.length <= 120)
        val groups = dao.groups()
        val position = groups.firstOrNull { it.id == group.id }?.position ?: groups.size
        dao.putGroups(listOf(group.copy(name = group.name.trim(), position = position).toRow()))
    }

    override suspend fun moveGroup(id: String, direction: Int) = db.withTransaction {
        require(direction == -1 || direction == 1)
        val groups = dao.groups()
        val from = groups.indexOfFirst { it.id == id }
        val to = from + direction
        if (from in groups.indices && to in groups.indices) {
            dao.putGroups(listOf(groups[from].copy(position = groups[to].position), groups[to].copy(position = groups[from].position)))
        }
    }

    override suspend fun savePolicy(policy: CategoryPolicy) = db.withTransaction {
        require(finance.allCategories().any { it.id == policy.categoryId && it.type == LedgerType.EXPENSE })
        require(policy.groupId == null || dao.group(policy.groupId)?.archived == false ||
            dao.policy(policy.categoryId)?.groupId == policy.groupId)
        dao.putPolicies(listOf(policy.toRow()))
    }

    override suspend fun saveBudget(rule: BudgetRule) = db.withTransaction {
        require(rule.amount == null || rule.amount > 0)
        val category = finance.allCategories().firstOrNull { it.id == rule.categoryId && it.type == LedgerType.EXPENSE }
        val historical = dao.budgets().lastOrNull { it.categoryId == rule.categoryId }
        val categoryName = requireNotNull(category?.name ?: historical?.categoryName)
        dao.putBudgets(listOf(rule.copy(categoryName = categoryName).toRow()))
    }

    override suspend fun clearMonthOverride(categoryId: String, month: YearMonth) =
        dao.clearMonthOverride(categoryId, month.toString())

    override suspend fun saveReview(review: MonthlyReview) = db.withTransaction {
        require(review.notes.length <= 8_000 && review.exceptions.length <= 8_000)
        require(review.confirmation == null || isReviewSignature(review.confirmation))
        dao.putReviews(listOf(review.toRow()))
    }

    override suspend fun saveSmallThreshold(amount: Long) {
        require(amount >= 0)
        dao.putPreference(InsightPreferenceEntity(smallThreshold = amount))
    }

    override suspend fun classify(ids: Set<String>, classification: ExpenseClassification) = db.withTransaction {
        val categories = finance.allCategories().associateBy { it.id }
        val rows = finance.allTransactions().filter { it.id in ids && it.type == LedgerType.EXPENSE }
        require(rows.size == ids.size)
        finance.putTransactions(rows.map { row ->
            val expense = row.expense?.toDomain() ?: ExpenseSnapshot(
                categoryId = row.categoryId, categoryName = categories[row.categoryId]?.name
            )
            row.copy(
                expense = expense.copy(classification = classification.copy(
                    nature = classification.nature ?: expense.classification.nature,
                    recurrence = classification.recurrence.takeUnless { it == ExpenseRecurrence.UNCLASSIFIED }
                        ?: expense.classification.recurrence,
                    intent = classification.intent.takeUnless { it == PurchaseIntent.UNCLASSIFIED }
                        ?: expense.classification.intent
                )).toColumns(),
                updatedAt = System.currentTimeMillis()
            )
        })
    }
}

internal suspend fun InsightsDao.readSettings() = InsightSettings(
    groups().map { FinancialGroup(it.id, it.name, it.position, it.archived) },
    policies().map { CategoryPolicy(it.categoryId, it.nature?.let(SpendingNature::valueOf), it.groupId) },
    budgets().map { BudgetRule(it.categoryId, it.categoryName, YearMonth.parse(it.month), BudgetRuleKind.valueOf(it.kind), it.amount) },
    reviews().map { MonthlyReview(YearMonth.parse(it.month), it.notes, it.exceptions, it.confirmation) },
    smallThreshold() ?: AnalysisRules.DEFAULT_SMALL_THRESHOLD
)

internal suspend fun InsightsDao.replaceSettings(settings: InsightSettings) {
    clearPolicies()
    clearGroups()
    clearBudgets()
    clearReviews()
    clearPreferences()
    putGroups(settings.groups.map { it.toRow() })
    putPolicies(settings.policies.map { it.toRow() })
    putBudgets(settings.budgets.map { it.toRow() })
    putReviews(settings.reviews.map { it.toRow() })
    putPreference(InsightPreferenceEntity(smallThreshold = settings.smallThreshold))
}

private fun FinancialGroup.toRow() = FinancialGroupEntity(id, name, position, archived)
private fun CategoryPolicy.toRow() = CategoryPolicyEntity(categoryId, nature?.name, groupId)
private fun BudgetRule.toRow() = BudgetRuleEntity(categoryId, month.toString(), kind.name, categoryName, amount)
private fun MonthlyReview.toRow() = MonthlyInsightReviewEntity(month.toString(), notes, exceptions, confirmation)
internal fun isReviewSignature(value: String) = value.matches(Regex("[0-9a-f]{64}"))
