package com.lieumanh.fintracking.data.export

import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.amount
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.count
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.date
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.percent
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.text
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.review.*
import java.io.OutputStream
import java.math.RoundingMode

internal class AiWorkbookPrivacy(private val options: AiExportOptions, wallets: List<Wallet>) {
    val includeIds get() = options.internalIds
    val includeNotes get() = options.notes
    private val names = wallets.sortedBy { it.id }.mapIndexed { index, wallet ->
        wallet.id to if (options.walletNames) wallet.name else "Wallet ${index + 1}"
    }.toMap()

    private val categoryAliases = mutableMapOf<String, String>()

    fun walletName(id: String) = names[id]
    fun categoryId(id: String) = if (includeIds) id else categoryAliases.getOrPut(id) {
        scopeId(id).replaceFirst("wallet-", "category-")
    }
}

internal class AiWorkbook(
    private val manifest: ExportManifest,
    private val analysis: AiAnalysis,
    private val options: AiExportOptions,
    private val appVersion: String,
    private val incompleteMonth: Boolean
) {
    private val privacy = AiWorkbookPrivacy(options, analysis.current.wallets.map { it.wallet })

    fun write(output: OutputStream, checkCancelled: () -> Unit = {}) {
        val standard = FinancialWorkbook(manifest.request(), analysis.current, { machineLabels.getValue(it) },
            { it.name }, manifest.generatedAt, privacy).sheets()
        val periods = listOfNotNull(analysis.current.shopee?.let { manifest.month.toString() to it }) +
            analysis.history.mapNotNull { month -> month.report.shopee?.let { month.month.toString() to it } }
        val shopee = if (periods.isEmpty()) emptyList() else listOf(shopeeSpendingSheet(periods))
        XlsxWriter.write(output, standard + listOf(historicalSummary(), historicalCategories(), userContext(), metadata()) +
            shopee, checkCancelled)
    }

    private fun historicalSummary() = SheetSpec(
        "HistoricalSummary", listOf(14, 12, 23, 23, 23, 24, 24, 27, 25, 24), 1
    ) {
        machineHeader("month", "currency", "income_vnd", "expenses_vnd", "net_cash_flow_vnd",
            "income_transaction_count", "expense_transaction_count", "net_to_income_ratio",
            "average_daily_expenses_vnd", "data_completeness")
        analysis.history.forEach { history ->
            val report = history.report
            val totals = report.totals
            val available = history.completeness != Completeness.UNAVAILABLE
            val netRatio = ratio(totals.net, totals.income)
            val average = totals.expense.toBigDecimal().divide(history.month.lengthOfMonth().toBigDecimal(),
                0, RoundingMode.HALF_UP).toBigIntegerExact()
            row(text(history.month.toString()), text(AI_CURRENCY),
                totals.income.takeIf { available }?.let { amount(it) },
                totals.expense.takeIf { available }?.let { amount(it) },
                totals.net.takeIf { available }?.let { amount(it) },
                report.incomeCount.takeIf { available }?.let { count(it) },
                report.expenseCount.takeIf { available }?.let { count(it) },
                netRatio?.let(::percent), average.takeIf { available }?.let { amount(it) },
                text(history.completeness.name))
        }
    }

    private fun historicalCategories() = SheetSpec(
        "HistoricalCategories", listOf(14, 35, 30, 18, 24, 24, 23), 1
    ) {
        machineHeader("month", "category_id", "category_name", "category_type", "transaction_count",
            "amount_vnd", "share_of_type")
        analysis.history.forEach { history ->
            history.report.categories.forEach { category ->
                val reference = category.slice.category
                row(text(history.month.toString()), text(reference?.id?.let(privacy::categoryId) ?: "uncategorized"),
                    text(reference?.name ?: "Uncategorized"), text(category.type), count(category.count),
                    amount(category.slice.amount), percent(category.slice.fraction))
            }
        }
    }

    private fun userContext() = SheetSpec("UserContext", listOf(33, 72), 1) {
        machineHeader("field", "user_provided_value")
        if (options.includeContext) options.context.forEach { (key, value) ->
            val cell = if (key in numericContext) amount(value.toLong()) else text(value, CellStyle.NOTE)
            row(text(key), cell)
        }
    }

    private fun metadata() = SheetSpec("Metadata", listOf(34, 86), 1) {
        machineHeader("key", "value")
        val identity = manifest.identity
        val completedStatus = if (analysis.current.transactions.isEmpty()) Completeness.ZERO_IN_LEDGER
            else Completeness.RECORDED
        val values = linkedMapOf(
            "export_schema_version" to count(1),
            "review_schema_version" to count(REVIEW_SCHEMA),
            "scoring_rubric_version" to count(REVIEW_RUBRIC),
            "prompt_version" to count(AI_PROMPT_VERSION),
            "report_id" to text(identity.reportId),
            "generated_at_utc" to text(manifest.generatedAt.toString()),
            "period_start" to text(identity.start.toString()),
            "period_end" to text(identity.end.toString()),
            "wallet_scope_id" to text(identity.scope),
            "wallet_scope_signature" to text(manifest.scopeSignature),
            "currency" to text(identity.currency),
            "review_language" to text(identity.language),
            "time_zone" to text(manifest.zone.id),
            "history_start_month" to text(analysis.history.firstOrNull()?.month?.toString()),
            "history_end_month" to text(analysis.history.lastOrNull()?.month?.toString()),
            "history_month_count" to count(manifest.historyLength),
            "application_version" to text(appVersion),
            "financial_rules" to text("Whole VND; income minus expenses; no opening balances; parent category rollup"),
            "transfer_policy" to text("EXCLUDED"),
            "period_completeness" to text(if (incompleteMonth) Completeness.IN_PROGRESS.name else completedStatus.name),
            "coverage_policy" to text("Recorded local ledger only. Historical months without evidence of earlier activity are UNAVAILABLE."),
            "data_fingerprint_sha256" to text(manifest.fingerprint),
            "include_transaction_notes" to text(options.notes.toString()),
            "shopee_allocation_rule" to text("Count transactions for cash flow. Shopee Order Items has zero wallet posting and breaks down those payments by sub-category."),
            "include_wallet_names" to text(options.walletNames.toString()),
            "include_internal_ids" to text(options.internalIds.toString()),
            "include_user_context" to text(options.includeContext.toString())
        )
        values.forEach { (key, value) -> row(text(key), value) }
    }

    private fun XlsxSheet.machineHeader(vararg keys: String) = row(keys.map { text(it, CellStyle.HEADER) })

    companion object {
        val numericContext = setOf("monthly_savings_target_vnd", "monthly_spending_target_vnd",
            "household_size", "fixed_recurring_expenses_vnd")

        private val machineLabels = mapOf(
            R.string.xlsx_summary to "Summary",
            R.string.app_transactions to "Transactions",
            R.string.xlsx_categories to "Categories",
            R.string.app_wallets to "Wallets",
            R.string.xlsx_timeline to "Timeline",
            R.string.xlsx_report to "financial_report",
            R.string.xlsx_wallet_scope to "wallet_scope_display",
            R.string.app_total_wallet to "Total Wallet",
            R.string.xlsx_start to "period_start",
            R.string.xlsx_end to "period_end_inclusive",
            R.string.xlsx_generated to "generated_local",
            R.string.xlsx_timezone to "time_zone",
            R.string.xlsx_currency to "currency",
            R.string.xlsx_transfers_option to "internal_transfers_included",
            R.string.xlsx_yes to "true",
            R.string.xlsx_no to "false",
            R.string.xlsx_metric to "metric",
            R.string.xlsx_value to "value",
            R.string.app_period_income to "total_income_vnd",
            R.string.app_period_expenses to "total_expenses_vnd",
            R.string.app_net_cash_flow to "net_cash_flow_vnd",
            R.string.xlsx_income_count to "income_transaction_count",
            R.string.xlsx_expense_count to "expense_transaction_count",
            R.string.xlsx_transaction_count to "transaction_count",
            R.string.xlsx_daily_average to "average_daily_expenses_vnd",
            R.string.xlsx_expense_average to "average_expense_transaction_vnd",
            R.string.xlsx_empty to "NO_FINANCIAL_TRANSACTIONS",
            R.string.xlsx_transaction_id to "transaction_id",
            R.string.xlsx_date to "date",
            R.string.xlsx_time to "time",
            R.string.app_type to "transaction_type",
            R.string.app_category to "category_name",
            R.string.xlsx_category_id to "category_id",
            R.string.xlsx_parent_category to "parent_category_name",
            R.string.app_wallet_name to "wallet_name",
            R.string.xlsx_wallet_id to "wallet_id",
            R.string.app_wallet_type to "wallet_type",
            R.string.xlsx_signed_amount to "signed_amount_vnd",
            R.string.app_income to "income_vnd",
            R.string.app_expense to "expenses_vnd",
            R.string.xlsx_note to "note",
            R.string.xlsx_created to "created_local",
            R.string.xlsx_updated to "updated_local",
            R.string.app_uncategorized to "Uncategorized",
            R.string.xlsx_category_type to "category_type",
            R.string.app_category_name to "category_name",
            R.string.xlsx_share_percent to "share_of_type",
            R.string.xlsx_average to "average_amount_vnd",
            R.string.xlsx_wallet_explanation to "Recorded financial cash flow. Includes neither opening balances nor transfer effects.",
            R.string.xlsx_period_start to "interval_start",
            R.string.xlsx_period_end to "interval_end_exclusive",
            R.string.xlsx_cumulative to "cumulative_net_cash_flow_vnd",
            R.string.xlsx_totals to "TOTAL",
            R.string.app_cash to "CASH",
            R.string.app_bank_account to "BANK",
            R.string.app_credit_card to "CREDIT",
            R.string.app_e_wallet to "EWALLET",
            R.string.app_other to "OTHER"
        )
    }
}
