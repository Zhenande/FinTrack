package com.lieumanh.fintracking.ui.review

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.review.SavedReview
import com.lieumanh.fintracking.domain.ExactTotals
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.review.*
import com.lieumanh.fintracking.ui.components.PeriodNavigation
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.reports.CreateLocalWorkbook
import com.lieumanh.fintracking.ui.reports.launchWorkbook
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun AiReviewScreen(
    model: AiReviewViewModel,
    wallets: List<Wallet>,
    categories: List<Category>,
    transactions: List<Transaction>,
    selectedWalletId: String?,
    currencyStyle: String,
    onBack: () -> Unit
) {
    val ui by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = appLocale()
    val lang = if (locale.language == "vi") "vi" else "en"
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val create = rememberLauncherForActivityResult(CreateLocalWorkbook, model::exportedTo)
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) model.importFile(it)
    }
    var copied by rememberSaveable(ui.month.toString(), ui.walletId) { mutableStateOf(false) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    var toDelete by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(model) { model.initialize(selectedWalletId) }
    LaunchedEffect(model, wallets, categories, transactions) { model.refresh() }
    val selected = ui.selectedReview
    val disabled = ui.busy || ui.picking
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
    ) {
        item("heading") {
            IconButton(onClick = onBack, enabled = !disabled) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(R.string.app_back))
            }
            Text(tr(R.string.ai_entry), style = MaterialTheme.typography.headlineSmall)
            PeriodNavigation(formatMonth(ui.month), { model.selectMonth(ui.month.minusMonths(1)) },
                if (ui.month < YearMonth.now()) ({ model.selectMonth(ui.month.plusMonths(1)) }) else null)
            Text(tr(if (ui.month == YearMonth.now()) R.string.ai_in_progress else R.string.ai_complete))
            WalletSelector(tr(R.string.ai_scope), wallets, ui.walletId, model::selectWallet, includeTotal = true)
        }
        item("workflow") {
            Text(tr(R.string.ai_manual))
            Text(tr(R.string.ai_privacy), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { model.configure(true) }, enabled = !disabled, modifier = Modifier.fillMaxWidth()) {
                Text(tr(R.string.ai_export))
            }
            ReviewAction(R.string.ai_copy, !disabled) {
                clipboard.setPrimaryClip(ClipData.newPlainText("FinTrack", analysisPrompt(ui.activeExport?.identity?.language ?: lang)))
                copied = true
            }
            if (copied) Text(tr(R.string.ai_copied))
            ui.sharedFile?.let { uri ->
                Text(tr(R.string.ai_exported))
                ReviewAction(R.string.ai_share, !disabled) {
                    if (!launchWorkbook(context, uri, share = true)) model.showError(R.string.xlsx_cannot_share)
                }
            }
            ReviewAction(R.string.ai_paste, !disabled) { pasting = true }
            ReviewAction(R.string.ai_import, !disabled) {
                try { read.launch(arrayOf("application/json", "text/plain")) }
                catch (_: RuntimeException) { model.showError(R.string.ai_failed) }
            }
            if (ui.busy || ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!ui.configuring) ui.error?.let { Feedback(it) }
        }
        item("verified") {
            SectionHeading(R.string.ai_verified)
            val prior = ui.comparison.lastOrNull()
            ui.financial?.let { financial ->
                FinancialMetrics(financial.totals, financial.incomeCount, financial.expenseCount, currencyStyle)
                if (ui.month < YearMonth.now() && prior != null && prior.completeness != Completeness.UNAVAILABLE &&
                    prior.report.totals.expense.signum() > 0) {
                    val change = ratio(financial.totals.expense - prior.report.totals.expense, prior.report.totals.expense)
                    Metric(R.string.ai_month_change, NumberFormat.getPercentInstance(locale).format(change))
                }
                val previous = ui.history.reviews.firstOrNull {
                    it.manifest.month == ui.month.minusMonths(1) && it.wasComplete
                }
                previous?.review?.targets?.firstNotNullOfOrNull { it.expenseLimit }?.let { limit ->
                    Metric(R.string.ai_previous_target, money(limit, currencyStyle, locale))
                    Metric(R.string.ai_difference, money(financial.totals.expense - limit.toBigInteger(), currencyStyle, locale))
                }
            }
        }
        item("assessment") {
            if (selected == null) {
                SectionHeading(R.string.ai_no_review)
                Text(tr(R.string.ai_empty_help))
            } else {
                if (ui.outdated) Feedback(R.string.ai_outdated)
                val claimBasis = ExactTotals(selected.manifest.income, selected.manifest.expenses)
                if (selected.review.conflicts(claimBasis)) Feedback(R.string.ai_discrepancy)
                Metric(R.string.ai_generated, formatTimestamp(selected.manifest.generatedAt))
                Metric(R.string.ai_imported, formatTimestamp(selected.importedAt))
                selected.provider?.let { Metric(R.string.ai_provider, it) }
                ReviewDetails(selected.review, currencyStyle)
                ReviewAction(R.string.ai_delete_action, !disabled) { toDelete = selected.id }
            }
        }
        item("revisions") {
            val revisions = ui.history.reviews.filter { it.manifest.month == ui.month }
            if (revisions.size > 1) {
                ExpandableSection(R.string.ai_revisions) {
                    revisions.forEach { review ->
                        OutlinedButton(onClick = { model.chooseRevision(review.id) }, enabled = review.id != selected?.id) {
                            Text(formatTimestamp(review.importedAt))
                        }
                    }
                }
            }
        }
        item("history") {
            ReviewComparison(ui, currencyStyle, model::selectMonth)
        }
    }
    if (ui.configuring) ExportOptionsDialog(ui, model::setOptions, { model.configure(false) }) {
        model.beginExport(lang)?.let { filename ->
            try { create.launch(filename) } catch (_: RuntimeException) { model.pickerFailed() }
        }
    }
    if (pasting) PasteReviewDialog(clipboard, { pasting = false }) {
        pasting = false
        model.paste(it)
    }
    ui.preview?.let { preview ->
        PreviewReviewDialog(preview, ui, currencyStyle, model::cancelPreview, model::save)
    }
    toDelete?.let { id -> DeleteReviewDialog({ toDelete = null }) {
        toDelete = null
        model.delete(id)
    } }
}

@Composable
internal fun ReviewDetails(review: AiReview, style: String) {
    SectionHeading(R.string.ai_assessment)
    Text(tr(R.string.ai_subjective), style = MaterialTheme.typography.bodySmall)
    Text(review.assessment, Modifier.padding(vertical = 6.dp))
    Metric(R.string.ai_score, review.score?.let { "$it / 100" } ?: tr(R.string.ai_unscored))
    Metric(R.string.ai_rating, tr(ratingLabel(review.rating)))
    Metric(R.string.ai_confidence, tr(levelLabel(review.confidence.name)))
    ExpandableSection(R.string.ai_scores) {
        review.scores.forEach { (dimension, score) -> Metric(dimensionLabel(dimension), score?.let { "$it / 100" }
            ?: tr(R.string.ai_unscored)) }
    }
    TextList(R.string.ai_strengths, review.strengths)
    FindingList(R.string.ai_findings, review.findings)
    FindingList(R.string.ai_anomalies, review.anomalies)
    TextList(R.string.ai_comparisons, review.comparisons)
    if (review.recommendations.isNotEmpty() || review.savingsOpportunity != null) {
        ExpandableSection(R.string.ai_recommendations) {
            review.recommendations.forEach { Text("${tr(levelLabel(it.priority.name))} · ${it.text}") }
            review.savingsOpportunity?.let { Metric(R.string.ai_opportunities, money(it, style, appLocale())) }
        }
    }
    if (review.targets.isNotEmpty()) ExpandableSection(R.string.ai_targets) {
        review.targets.forEach {
            Text(it.text)
            it.expenseLimit?.let { limit -> Text(money(limit, style, appLocale())) }
        }
    }
    TextList(R.string.ai_assumptions, review.assumptions)
    TextList(R.string.ai_limitations, review.limitations)
}

@Composable
private fun ReviewComparison(ui: ReviewUiState, style: String, select: (YearMonth) -> Unit) {
    val reviews = ui.history.reviews.distinctBy { it.manifest.month }.associateBy { it.manifest.month }
    val historical = ui.comparison.associateBy { it.month }
    val months = (reviews.keys + historical.keys).filter { it != ui.month }.sortedDescending()
    if (months.isEmpty()) return
    ExpandableSection(R.string.ai_history) {
        months.forEach { month ->
            val saved = reviews[month]
            val live = historical[month]
            HorizontalDivider()
            OutlinedButton(onClick = { select(month) }) { Text(formatMonth(month)) }
            if (live != null && live.completeness != Completeness.UNAVAILABLE) {
                FinancialMetrics(live.report.totals, live.report.incomeCount, live.report.expenseCount, style)
            } else if (saved != null) {
                Text(tr(R.string.ai_generated) + " · " + formatTimestamp(saved.manifest.generatedAt))
                FinancialMetrics(ExactTotals(saved.manifest.income, saved.manifest.expenses), null, null, style)
            } else Text(tr(R.string.ai_no_history))
            if (saved == null) {
                Text(tr(R.string.ai_missing_review))
            } else {
                if (!saved.wasComplete) Text(tr(R.string.ai_in_progress))
                val reference = ui.selectedReview
                if (reference != null && (!reference.wasComplete || !saved.wasComplete ||
                        reference.manifest.scopeSignature != saved.manifest.scopeSignature ||
                        !comparable(reference.review, saved.review))) Text(tr(R.string.ai_incompatible))
                else {
                    Metric(R.string.ai_score, saved.review.score?.let { "$it / 100" } ?: tr(R.string.ai_unscored))
                    saved.review.scores.forEach { (dimension, score) ->
                        score?.let { Metric(dimensionLabel(dimension), "$it / 100") }
                    }
                }
                saved.review.savingsOpportunity?.let { Metric(R.string.ai_opportunities, money(it, style, appLocale())) }
            }
        }
    }
}

internal val SavedReview.wasComplete: Boolean
    get() = YearMonth.from(manifest.generatedAt.atZone(manifest.zone)) > manifest.month

@Composable
internal fun FinancialMetrics(totals: ExactTotals, incomeCount: Int?, expenseCount: Int?, style: String) {
    val locale = appLocale()
    Metric(R.string.app_period_income, money(totals.income, style, locale))
    Metric(R.string.app_period_expenses, money(totals.expense, style, locale))
    Metric(R.string.app_net_cash_flow, money(totals.net, style, locale))
    ratio(totals.expense, totals.income)?.let {
        Metric(R.string.ai_ratio, NumberFormat.getPercentInstance(locale).format(it))
    }
    if (incomeCount != null && expenseCount != null) Metric(R.string.ai_metrics_counts, "$incomeCount / $expenseCount")
}

@Composable
internal fun Metric(label: Int, value: String) {
    Text(tr(label) + " · " + value, style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun SectionHeading(label: Int) = Text(tr(label), style = MaterialTheme.typography.titleLarge)

@Composable
internal fun Feedback(id: Int) = Text(tr(id), color = MaterialTheme.colorScheme.error,
    style = MaterialTheme.typography.bodyMedium)

@Composable
private fun ReviewAction(label: Int, enabled: Boolean, click: () -> Unit) {
    OutlinedButton(onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(tr(label)) }
}

@Composable
private fun TextList(label: Int, values: List<String>) {
    if (values.isNotEmpty()) ExpandableSection(label) { values.forEach { Text("• $it") } }
}

@Composable
private fun FindingList(label: Int, findings: List<ReviewFinding>) {
    if (findings.isNotEmpty()) ExpandableSection(label) {
        findings.forEach {
            Text("${tr(levelLabel(it.severity.name))} · ${it.text}")
            it.evidence.forEach { evidence -> Text("• $evidence", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
internal fun formatMonth(month: YearMonth) =
    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", appLocale()))

@Composable
private fun formatTimestamp(instant: Instant) = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
    .withLocale(appLocale()).format(instant.atZone(ZoneId.systemDefault()))

private fun levelLabel(level: String) = when (level) {
    "INFO" -> R.string.ai_info
    "LOW" -> R.string.ai_low
    "MEDIUM" -> R.string.ai_medium
    else -> R.string.ai_high
}

private fun ratingLabel(rating: Rating) = when (rating) {
    Rating.UNRATED -> R.string.ai_unrated
    Rating.CRITICAL -> R.string.ai_critical
    Rating.NEEDS_ATTENTION -> R.string.ai_needs_attention
    Rating.STABLE -> R.string.ai_stable
    Rating.STRONG -> R.string.ai_strong
}

private fun dimensionLabel(dimension: Dimension) = when (dimension) {
    Dimension.CASH_FLOW -> R.string.ai_cash_flow
    Dimension.SPENDING -> R.string.ai_spending
    Dimension.RESILIENCE -> R.string.ai_resilience
    Dimension.GOALS -> R.string.ai_goals_score
}
