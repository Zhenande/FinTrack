package com.lieumanh.fintracking.domain.review

import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ExactTotals
import com.lieumanh.fintracking.domain.ReportExportRequest
import java.math.BigInteger
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

internal const val REVIEW_SCHEMA = 1
internal const val REVIEW_RUBRIC = 1
internal const val AI_CURRENCY = "VND"

internal enum class Rating { UNRATED, CRITICAL, NEEDS_ATTENTION, STABLE, STRONG }
internal enum class Confidence { LOW, MEDIUM, HIGH }
internal enum class Severity { INFO, LOW, MEDIUM, HIGH }
internal enum class Priority { LOW, MEDIUM, HIGH }
internal enum class Dimension(val key: String, val weight: Int) {
    CASH_FLOW("cash_flow", 30), SPENDING("spending", 30),
    RESILIENCE("resilience", 25), GOALS("goals", 15)
}

internal data class ReviewIdentity(
    val reportId: String,
    val start: LocalDate,
    val end: LocalDate,
    val scope: String,
    val currency: String,
    val language: String
)

internal data class ReviewFinding(val text: String, val severity: Severity, val evidence: List<String>)
internal data class ReviewRecommendation(val text: String, val priority: Priority)
internal data class ReviewTarget(val text: String, val expenseLimit: Long?)
internal data class ReviewClaims(val income: Long?, val expenses: Long?, val net: Long?)

internal data class AiReview(
    val identity: ReviewIdentity,
    val rubric: Int,
    val assessment: String,
    val score: Int?,
    val rating: Rating,
    val confidence: Confidence,
    val scores: Map<Dimension, Int?>,
    val strengths: List<String>,
    val findings: List<ReviewFinding>,
    val anomalies: List<ReviewFinding>,
    val comparisons: List<String>,
    val recommendations: List<ReviewRecommendation>,
    val savingsOpportunity: Long?,
    val targets: List<ReviewTarget>,
    val assumptions: List<String>,
    val limitations: List<String>,
    val claims: ReviewClaims
) {
    fun conflicts(totals: ExactTotals): Boolean =
        listOf(claims.income to totals.income, claims.expenses to totals.expense, claims.net to totals.net)
            .any { (claim, verified) -> claim != null && claim.toBigInteger() != verified }
}

internal fun reviewRange(month: YearMonth, today: LocalDate): DateRange =
    DateRange(month.atDay(1), minOf(month.atEndOfMonth(), today))

internal fun reviewRequest(wallet: String?, month: YearMonth, today: LocalDate, zone: ZoneId) =
    ReportExportRequest(wallet, reviewRange(month, today), CalendarPeriod.MONTH, zone)

internal fun historyMonths(month: YearMonth, length: Int): List<YearMonth> {
    require(length in 0..12)
    return (length downTo 1).map { month.minusMonths(it.toLong()) }
}

internal fun scoreFor(scores: Map<Dimension, Int?>): Int? {
    if (Dimension.entries.any { scores[it] == null }) return null
    return (Dimension.entries.sumOf { it.weight * scores.getValue(it)!! } + 50) / 100
}

internal fun ratingFor(score: Int?) = when (score) {
    null -> Rating.UNRATED
    in 0..39 -> Rating.CRITICAL
    in 40..59 -> Rating.NEEDS_ATTENTION
    in 60..79 -> Rating.STABLE
    else -> Rating.STRONG
}

internal fun ratio(numerator: BigInteger, denominator: BigInteger) =
    if (denominator.signum() == 0) null
    else numerator.toBigDecimal().divide(denominator.toBigDecimal(), 12, RoundingMode.HALF_UP)

internal fun comparable(left: AiReview, right: AiReview): Boolean =
    left.rubric == right.rubric && left.identity.scope == right.identity.scope &&
        left.identity.currency == right.identity.currency &&
        listOf(left, right).all { it.identity.end == YearMonth.from(it.identity.start).atEndOfMonth() }
