package com.lieumanh.fintracking.domain.review

import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ExcelReport
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSection
import com.lieumanh.fintracking.domain.ReportSnapshot
import java.math.BigInteger
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

internal data class AiExportOptions(
    val historyLength: Int = 6,
    val notes: Boolean = false,
    val walletNames: Boolean = false,
    val internalIds: Boolean = false,
    val includeContext: Boolean = false,
    val context: Map<String, String> = emptyMap()
)

internal enum class Completeness { IN_PROGRESS, RECORDED, ZERO_IN_LEDGER, UNAVAILABLE }

internal data class HistoricalMonth(val month: YearMonth, val report: ExcelReport, val completeness: Completeness)

internal data class AiAnalysis(
    val current: ExcelReport,
    val history: List<HistoricalMonth>,
    val fingerprint: String
) {
    companion object {
        fun requestWithHistory(request: ReportExportRequest, historyLength: Int): ReportExportRequest =
            request.copy(range = DateRange(request.range.start.minusMonths(historyLength.toLong()), request.range.endInclusive))

        fun calculate(request: ReportExportRequest, historyLength: Int, snapshot: ReportSnapshot): AiAnalysis {
            val current = ExcelReport.calculate(request, snapshot)
            val month = YearMonth.from(request.range.start)
            val included = snapshot.wallets.filter { it.includeInTotal }.map { it.id }.toSet()
            val historyRange = requestWithHistory(request, historyLength).range
            val rowsByMonth = FinanceMath.filtered(snapshot.transactions, request.walletId, included,
                historyRange.fromMillis(request.zone), historyRange.toExclusiveMillis(request.zone))
                .filter { it.type == LedgerType.INCOME || it.type == LedgerType.EXPENSE }
                .groupBy { YearMonth.from(Instant.ofEpochMilli(it.transactionDate).atZone(request.zone)) }
            val earliest = rowsByMonth.keys.minOrNull()
            val history = historyMonths(month, historyLength).map { older ->
                val range = CalendarPeriod.MONTH.containing(older.atDay(1))
                val report = ExcelReport.calculate(
                    request.copy(range = range, sections = setOf(ReportSection.CATEGORIES)),
                    snapshot.copy(transactions = rowsByMonth[older].orEmpty())
                )
                val status = when {
                    report.transactions.isNotEmpty() -> Completeness.RECORDED
                    earliest != null && older > earliest -> Completeness.ZERO_IN_LEDGER
                    else -> Completeness.UNAVAILABLE
                }
                HistoricalMonth(older, report, status)
            }
            return AiAnalysis(current, history, fingerprint(current, history))
        }

        private fun fingerprint(current: ExcelReport, history: List<HistoricalMonth>): String {
            val digest = MessageDigest.getInstance("SHA-256")
            fun add(value: Any?) {
                val data = value?.toString()?.toByteArray(Charsets.UTF_8)
                digest.update(((data?.size ?: -1).toString() + ":").toByteArray(Charsets.UTF_8))
                if (data != null) digest.update(data)
            }
            current.wallets.sortedBy { it.wallet.id }.forEach { entry ->
                add(entry.wallet.id)
                add(entry.wallet.name)
                add(entry.wallet.type)
            }
            (listOf(current) + history.map { it.report }).forEach { report ->
                add(report.transactions.size)
                report.transactions.forEach { row ->
                    add(row.id)
                    add(row.type)
                    add(row.amount)
                    add(row.transactionDate)
                    add(row.sourceWalletId)
                    add(row.destinationWalletId)
                    add(row.note)
                    add(row.updatedAt)
                    var category = report.categoryById[row.categoryId]
                    add(category?.id)
                    add(category?.name)
                    category = report.categoryById[category?.parentId]
                    add(category?.id)
                    add(category?.name)
                    row.combinedOrder?.let { order ->
                        add("combined")
                        add(order.items.size)
                        order.items.forEach { item ->
                            add(item.id)
                            add(item.amount)
                            add(item.subcategoryId)
                            add(report.categoryById[item.subcategoryId]?.name)
                            add(item.description)
                            add(item.note)
                            add(item.reference)
                            add(item.expense)
                        }
                    }
                }
            }
            return digest.digest().hex()
        }
    }
}

internal data class ExportManifest(
    val identity: ReviewIdentity,
    val walletId: String?,
    val zone: ZoneId,
    val historyLength: Int,
    val fingerprint: String,
    val generatedAt: Instant,
    val income: BigInteger,
    val expenses: BigInteger,
    val scopeSignature: String = scopeId(walletId)
) {
    val month: YearMonth get() = YearMonth.from(identity.start)
    fun request() = ReportExportRequest(walletId, DateRange(identity.start, identity.end), CalendarPeriod.MONTH, zone)
}

internal fun scopeSignature(walletIds: Collection<String>): String =
    scopeId(walletIds.sorted().joinToString(separator = "") { "${it.length}:$it" })

internal fun scopeId(walletId: String?): String = if (walletId == null) "total" else
    "wallet-" + MessageDigest.getInstance("SHA-256").digest(walletId.toByteArray(Charsets.UTF_8)).hex()

private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }
