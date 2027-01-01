package com.lieumanh.fintracking.data.repository

import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.domain.model.LedgerType
import java.time.YearMonth
import org.json.JSONArray
import org.json.JSONObject

internal object InsightsBackupCodec {
    fun encode(settings: InsightSettings) = JSONObject().apply {
        put("groups", array(settings.groups) {
            put("id", it.id); put("name", it.name); put("position", it.position); put("archived", it.archived)
        })
        put("policies", array(settings.policies) {
            put("categoryId", it.categoryId); put("nature", it.nature?.name); put("groupId", it.groupId)
        })
        put("budgets", array(settings.budgets) {
            put("categoryId", it.categoryId); put("categoryName", it.categoryName)
            put("month", it.month.toString()); put("kind", it.kind.name); put("amount", it.amount)
        })
        put("reviews", array(settings.reviews) {
            put("month", it.month.toString()); put("notes", it.notes); put("exceptions", it.exceptions)
            put("confirmation", it.confirmation)
        })
        put("smallThreshold", settings.smallThreshold)
    }

    fun decode(root: JSONObject) = InsightSettings(
        root.rows("groups") {
            FinancialGroup(get("id") as String, get("name") as String, Math.toIntExact(whole("position")), get("archived") as Boolean)
        },
        root.rows("policies") {
            CategoryPolicy(get("categoryId") as String, optionalText("nature")?.let(SpendingNature::valueOf), optionalText("groupId"))
        },
        root.rows("budgets") {
            BudgetRule(get("categoryId") as String, get("categoryName") as String, month(),
                BudgetRuleKind.valueOf(get("kind") as String), if (isNull("amount")) null else whole("amount"))
        },
        root.rows("reviews") {
            MonthlyReview(month(), get("notes") as String, get("exceptions") as String, optionalText("confirmation"))
        },
        root.whole("smallThreshold")
    )

    fun validate(snapshot: LedgerSnapshot) {
        snapshot.transactions.forEach { row ->
            row.expense?.let { expense ->
                require(row.type == LedgerType.EXPENSE)
                require(expense.categoryId?.isNotBlank() == true && expense.categoryName?.isNotBlank() == true)
                require((expense.groupId == null) == (expense.groupName == null))
                require(expense.groupId?.isNotBlank() != false && expense.groupName?.isNotBlank() != false)
                expense.toDomain()
            }
        }
        val settings = snapshot.insightSettings ?: return
        val expenseIds = snapshot.categories.filter { it.type == LedgerType.EXPENSE }.mapTo(HashSet()) { it.id }
        val groupIds = settings.groups.mapTo(HashSet()) { it.id }
        require(settings.smallThreshold >= 0)
        require(groupIds.size == settings.groups.size)
        require(settings.groups.map { it.position }.sorted() == settings.groups.indices.toList())
        require(settings.groups.all { it.id.isNotBlank() && it.name.isNotBlank() && it.name.length <= 120 && it.position >= 0 })
        require(settings.policies.map { it.categoryId }.toSet().size == settings.policies.size)
        require(settings.policies.all { it.categoryId in expenseIds && (it.groupId == null || it.groupId in groupIds) })
        require(settings.budgets.map { Triple(it.categoryId, it.month, it.kind) }.toSet().size == settings.budgets.size)
        require(settings.budgets.all { it.categoryId.isNotBlank() && it.categoryName.isNotBlank() &&
            (it.amount == null || it.amount > 0) })
        require(settings.reviews.map { it.month }.toSet().size == settings.reviews.size)
        require(settings.reviews.all { it.notes.length <= 8_000 && it.exceptions.length <= 8_000 &&
            (it.confirmation == null || isReviewSignature(it.confirmation)) })
    }

    private fun <T> array(values: List<T>, fields: JSONObject.(T) -> Unit) =
        JSONArray(values.map { JSONObject().apply { fields(it) } })

    private fun <T> JSONObject.rows(key: String, decode: JSONObject.() -> T): List<T> =
        getJSONArray(key).let { rows -> List(rows.length()) { rows.getJSONObject(it).decode() } }

    private fun JSONObject.whole(key: String): Long {
        val value = get(key)
        require(value is Number && value.toString().matches(Regex("-?[0-9]+")))
        return value.toString().toLong()
    }

    private fun JSONObject.optionalText(key: String): String? = if (isNull(key)) null else get(key) as String
    private fun JSONObject.month(): YearMonth = YearMonth.parse(get("month") as String)
}
