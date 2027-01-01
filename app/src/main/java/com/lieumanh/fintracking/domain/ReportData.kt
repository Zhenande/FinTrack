package com.lieumanh.fintracking.domain

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class ReportSlice(val category: Category?, val amount: BigInteger, val fraction: BigDecimal)

enum class TrendInterval { HOUR, DAY, MONTH }

data class TrendBucket(
    val start: LocalDate,
    val hour: Int?,
    val totals: ExactTotals,
    val incomeCount: Int = 0,
    val expenseCount: Int = 0
)

data class ReportTrend(
    val interval: TrendInterval = TrendInterval.DAY,
    val buckets: List<TrendBucket> = emptyList()
) {
    val maximum: BigInteger = buckets.maxOfOrNull { maxOf(it.totals.income, it.totals.expense) } ?: BigInteger.ZERO
}

data class ReportData(
    val totals: ExactTotals = ExactTotals(),
    val expenses: List<ReportSlice> = emptyList(),
    val income: List<ReportSlice> = emptyList(),
    val trend: ReportTrend = ReportTrend(),
    val shopee: ShopeeSpending? = null
) {
    companion object {
        fun calculate(
            rows: List<Transaction>,
            categories: List<Category>,
            range: DateRange,
            period: CalendarPeriod,
            zone: ZoneId
        ): ReportData {
            val totals = FinanceMath.exactTotals(rows)
            return ReportData(
                totals,
                categorySlices(rows, categories, LedgerType.EXPENSE, totals.expense),
                categorySlices(rows, categories, LedgerType.INCOME, totals.income),
                aggregateTrend(rows, range, period, zone),
                summarizeShopee(rows, categories)
            )
        }

        internal fun categorySlices(
            rows: List<Transaction>,
            categories: List<Category>,
            type: String,
            total: BigInteger
        ): List<ReportSlice> {
            if (total.signum() == 0) return emptyList()
            val byId = categories.associateBy { it.id }
            val parents = categories.associate { it.id to it.parentId }
            val amounts = FinanceMath.exactCategoryTotals(rows, type, parents)
            val known = amounts.mapNotNull { (id, amount) ->
                byId[id]?.let { ReportSlice(it, amount, fraction(amount, total)) }
            }
            val other = total - known.fold(BigInteger.ZERO) { sum, slice -> sum + slice.amount }
            return (if (other.signum() == 0) known else known + ReportSlice(null, other, fraction(other, total)))
                .sortedWith(compareByDescending<ReportSlice> { it.amount }
                    .thenBy { it.category?.id.orEmpty() })
        }

        private fun fraction(amount: BigInteger, total: BigInteger): BigDecimal =
            amount.toBigDecimal().divide(total.toBigDecimal(), 24, RoundingMode.HALF_UP)

        internal fun aggregateTrend(
            rows: List<Transaction>,
            range: DateRange,
            period: CalendarPeriod,
            zone: ZoneId
        ): ReportTrend {
            val days = ChronoUnit.DAYS.between(range.start, range.endInclusive) + 1
            val interval = when {
                period == CalendarPeriod.DAY || days == 1L -> TrendInterval.HOUR
                period == CalendarPeriod.YEAR || days > 35 -> TrendInterval.MONTH
                else -> TrendInterval.DAY
            }
            val firstMonth = range.start.withDayOfMonth(1)
            val monthCount = ChronoUnit.MONTHS.between(firstMonth, range.endInclusive.withDayOfMonth(1)) + 1
            val monthStep = (monthCount + 35) / 36
            val count = when (interval) {
                TrendInterval.HOUR -> 24
                TrendInterval.DAY -> days.toInt()
                TrendInterval.MONTH -> ((monthCount + monthStep - 1) / monthStep).toInt()
            }
            val grouped = rows.asSequence().filter { it.type != LedgerType.TRANSFER }.groupBy { row ->
                val time = Instant.ofEpochMilli(row.transactionDate).atZone(zone)
                when (interval) {
                    TrendInterval.HOUR -> time.hour
                    TrendInterval.DAY -> ChronoUnit.DAYS.between(range.start, time.toLocalDate()).toInt()
                    TrendInterval.MONTH -> (ChronoUnit.MONTHS.between(
                        firstMonth, time.toLocalDate().withDayOfMonth(1)
                    ) / monthStep).toInt()
                }
            }
            return ReportTrend(interval, List(count) { index ->
                val start = when (interval) {
                    TrendInterval.HOUR -> range.start
                    TrendInterval.DAY -> range.start.plusDays(index.toLong())
                    TrendInterval.MONTH -> firstMonth.plusMonths(index * monthStep)
                }
                val bucketRows = grouped[index].orEmpty()
                TrendBucket(
                    start, index.takeIf { interval == TrendInterval.HOUR },
                    FinanceMath.exactTotals(bucketRows),
                    bucketRows.count { it.type == LedgerType.INCOME },
                    bucketRows.count { it.type == LedgerType.EXPENSE }
                )
            })
        }
    }
}
