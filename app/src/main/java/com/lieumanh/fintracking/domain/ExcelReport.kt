package com.lieumanh.fintracking.domain

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import java.time.ZoneId

enum class ReportSection {
    SUMMARY, TRANSACTIONS, CATEGORIES, WALLETS, TIMELINE, TRANSFERS;

    companion object {
        val standard: Set<ReportSection> = entries.filterNot { it == TRANSFERS }.toSet()
    }
}

data class ReportExportRequest(
    val walletId: String?,
    val range: DateRange,
    val period: CalendarPeriod,
    val zone: ZoneId,
    val sections: Set<ReportSection> = ReportSection.standard
) {
    init {
        require(range.start <= range.endInclusive)
        require(sections.isNotEmpty())
    }

    val filename: String get() = "FinTrack_Report_${range.start}_to_${range.endInclusive}.xlsx"
}

data class ReportSnapshot(
    val wallets: List<Wallet>,
    val categories: List<Category>,
    val transactions: List<Transaction>
)

fun interface ReportSnapshotSource {
    suspend fun read(request: ReportExportRequest): ReportSnapshot
}

data class ExportCategory(val type: String, val slice: ReportSlice, val count: Int)

data class ExportWallet(val wallet: Wallet, val totals: ExactTotals, val incomeCount: Int, val expenseCount: Int)

data class ExcelReport(
    val scope: Wallet?,
    val walletById: Map<String, Wallet>,
    val categoryById: Map<String, Category>,
    val transactions: List<Transaction>,
    val transfers: List<Transaction>,
    val totals: ExactTotals,
    val incomeCount: Int,
    val expenseCount: Int,
    val categories: List<ExportCategory>,
    val wallets: List<ExportWallet>,
    val trend: ReportTrend,
    val shopee: ShopeeSpending? = null
) {
    companion object {
        fun calculate(request: ReportExportRequest, snapshot: ReportSnapshot): ExcelReport {
            val walletById = snapshot.wallets.associateBy { it.id }
            val scope = request.walletId?.let { walletById.getValue(it) }
            val included = snapshot.wallets.filter { it.includeInTotal }.map { it.id }.toSet()
            val scoped = FinanceMath.filtered(
                snapshot.transactions, scope?.id, included,
                request.range.fromMillis(request.zone), request.range.toExclusiveMillis(request.zone)
            )
            val financial = scoped.filter { it.type == LedgerType.INCOME || it.type == LedgerType.EXPENSE }
            val totals = FinanceMath.exactTotals(financial)
            val incomeCount = financial.count { it.type == LedgerType.INCOME }
            val categoryById = snapshot.categories.associateBy { it.id }
            return ExcelReport(
                scope, walletById, categoryById,
                financial.sortedWith(compareByDescending<Transaction> { it.transactionDate }
                    .thenByDescending { it.createdAt }.thenBy { it.id }),
                if (ReportSection.TRANSFERS in request.sections) scoped.asSequence()
                    .filter { it.type == LedgerType.TRANSFER }.distinctBy { it.id }
                    .sortedWith(compareByDescending<Transaction> { it.transactionDate }
                        .thenByDescending { it.createdAt }.thenBy { it.id }).toList() else emptyList(),
                totals, incomeCount, financial.size - incomeCount,
                if (ReportSection.CATEGORIES in request.sections)
                    categoryBreakdown(financial, snapshot.categories, categoryById, totals) else emptyList(),
                if (ReportSection.WALLETS in request.sections) {
                    val byWallet = financial.groupBy { it.sourceWalletId ?: it.destinationWalletId }
                    val wallets = if (scope == null) snapshot.wallets.filter { it.id in included } else listOf(scope)
                    wallets.map { wallet ->
                        val rows = byWallet[wallet.id].orEmpty()
                        val incomes = rows.count { it.type == LedgerType.INCOME }
                        ExportWallet(wallet, FinanceMath.exactTotals(rows), incomes, rows.size - incomes)
                    }
                } else emptyList(),
                if (ReportSection.TIMELINE in request.sections)
                    ReportData.aggregateTrend(financial, request.range, request.period, request.zone) else ReportTrend(),
                summarizeShopee(financial, snapshot.categories)
            )
        }

        private fun categoryBreakdown(
            rows: List<Transaction>,
            categories: List<Category>,
            categoryById: Map<String, Category>,
            totals: ExactTotals
        ): List<ExportCategory> {
            val parents = categories.associate { it.id to it.parentId }
            val counts = rows.groupingBy { row ->
                val id = FinanceMath.reportCategoryId(row.categoryId, parents)
                row.type to categoryById[id]?.id
            }.eachCount()
            return listOf(LedgerType.EXPENSE to totals.expense, LedgerType.INCOME to totals.income)
                .flatMap { (type, total) ->
                    ReportData.categorySlices(rows, categories, type, total).map { slice ->
                        ExportCategory(type, slice, counts.getValue(type to slice.category?.id))
                    }
                }
        }
    }
}
