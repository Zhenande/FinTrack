package com.lieumanh.fintracking.ui.insights

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.data.export.ReportDocumentStore
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.ui.components.*
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigDecimal
import java.text.NumberFormat
import kotlinx.coroutines.launch

private enum class Page(val label: Int) {
    OVERVIEW(R.string.insights_overview), BUDGETS(R.string.insights_budgets), BEHAVIOR(R.string.insights_behavior),
    HISTORY(R.string.insights_history), REVIEW(R.string.insights_review), MANAGE(R.string.insights_manage)
}

@Composable
internal fun InsightsScreen(
    model: InsightsViewModel,
    style: String,
    onBack: () -> Unit,
    onEditTransaction: (String) -> Unit
) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val vietnamese = appLocale().language == "vi"
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = tr(R.string.insights_copied)
    val saved = tr(R.string.insights_saved)
    val share = tr(R.string.insights_share)
    var page by rememberSaveable { mutableStateOf(Page.OVERVIEW) }
    var choosingExport by rememberSaveable { mutableStateOf(false) }
    var editingBudget by rememberSaveable { mutableStateOf(false) }
    var budgetCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showingUnclassified by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ReportDocumentStore.MIME), model::export)
    LaunchedEffect(state.savedDocument) {
        if (state.savedDocument != null) snackbar.showSnackbar(saved)
    }

    val report = state.report
    val ledger = state.ledger
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 620.dp).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, tr(R.string.app_back))
                        }
                        Text(tr(R.string.insights_title), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall)
                    }
                    val month = state.month
                    PeriodNavigation(
                        periodLabel(DateRange(month.atDay(1), month.atEndOfMonth()), CalendarPeriod.MONTH),
                        { model.selectMonth(month.minusMonths(1)) },
                        if (month < model.currentMonth) ({ model.selectMonth(month.plusMonths(1)) }) else null
                    )
                    Text(tr(R.string.insights_all_wallets), style = MaterialTheme.typography.labelLarge)
                    if (report?.selected?.monthToDate == true) {
                        Text(tr(R.string.insights_month_to_date), color = MaterialTheme.colorScheme.primary)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Page.entries.forEach { option ->
                            FilterChip(page == option, { page = option }, { Text(tr(option.label)) })
                        }
                    }
                }
                if (state.loading || state.busy) item(key = "progress") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (state.error) item(key = "error") {
                    Text(tr(R.string.insights_error), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = model::retry) { Text(tr(R.string.insights_retry)) }
                }
                if (report == null || ledger == null) return@LazyColumn
                when (page) {
                    Page.OVERVIEW -> item(key = "overview") {
                        InsightOverview(report.selected, style)
                        report.selected.summary.shopee?.let { shopee ->
                            InsightPanel(shopee.category.name) {
                                InsightMetric(R.string.shopee_total, money(shopee.total, style))
                                InsightMetric(R.string.shopee_payments, shopee.payments.toString())
                                InsightMetric(R.string.shopee_child_count, shopee.childCount.toString())
                                InsightMetric(R.string.shopee_unallocated, money(shopee.unallocated, style))
                                shopee.subcategories.forEach { sub ->
                                    Text(sub.category.name + " · " + money(sub.amount, style))
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        InsightPanel(R.string.insights_export) {
                            Button({ choosingExport = true }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                                Text(tr(R.string.insights_export))
                            }
                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("FinTracking", insightPrompt(vietnamese)))
                                scope.launch { snackbar.showSnackbar(copied) }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.insights_copy)) }
                            val document = state.savedDocument
                            if (document != null) OutlinedButton(onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = ReportDocumentStore.MIME
                                    putExtra(Intent.EXTRA_STREAM, document)
                                    clipData = ClipData.newRawUri("FinTracking workbook", document)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, share))
                            }, modifier = Modifier.fillMaxWidth()) { Text(share) }
                            Text(AnalysisRules.VERSION, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Page.BUDGETS -> {
                        item(key = "edit-budget") {
                            Button({ budgetCategory = null; editingBudget = true }, enabled = !state.busy) {
                                Text(tr(R.string.insights_new_budget))
                            }
                            if (report.selected.summary.budgets.isEmpty()) Text(tr(R.string.insights_no_budget))
                        }
                        items(report.selected.summary.budgets, key = { "budget:" + it.rule.categoryId }) { budget ->
                            BudgetCard(budget, style) {
                                budgetCategory = budget.rule.categoryId
                                editingBudget = true
                            }
                        }
                        val budgetIds = report.selected.summary.budgets.mapTo(HashSet()) { it.rule.categoryId }
                        items(report.selected.summary.categories.filter { it.id !in budgetIds }, key = { "no-budget:" + it.id }) {
                            ListItem(
                                headlineContent = { Text(it.name ?: tr(R.string.insights_unclassified)) },
                                supportingContent = { Text(tr(R.string.insights_no_budget)) },
                                trailingContent = { Text(money(it.behavior.amount, style, appLocale())) }
                            )
                        }
                    }
                    Page.BEHAVIOR -> {
                        item(key = "behavior") {
                            BehaviorOverview(report.selected.summary, style)
                            Button({ showingUnclassified = true }, enabled = !state.busy) {
                                Text(tr(R.string.insights_edit_unclassified))
                            }
                        }
                        items(report.selected.summary.categories.sortedByDescending { it.behavior.count }, key = { "behavior:" + it.id }) {
                            SpendingCard(it, R.string.insights_unclassified, style)
                        }
                        item(key = "groups-title") { Text(tr(R.string.insights_groups), style = MaterialTheme.typography.titleLarge) }
                        items(report.selected.summary.groups, key = { "group:" + it.id }) {
                            SpendingCard(it, R.string.insights_unmapped, style)
                        }
                    }
                    Page.HISTORY -> item(key = "history") { HistoryContent(report, ledger, style) }
                    Page.REVIEW -> item(key = "review") {
                        ReviewContent(report.selected, state.busy) { notes, exceptions, confirm ->
                            model.review(report.selected, notes, exceptions, confirm)
                        }
                    }
                    Page.MANAGE -> item(key = "manage") { ManageContent(ledger, state.busy, model) }
                }
            }

            if (report != null && choosingExport) {
                ExportInsightsDialog(report.primary.range, model.currentDate, vietnamese,
                    onDismiss = { choosingExport = false }) {
                    choosingExport = false
                    model.rememberExport(it)
                    picker.launch("fintracking-insights-" + it.range.start + "-" + it.range.endInclusive + ".xlsx")
                }
            }
            if (report != null && ledger != null && editingBudget) {
                BudgetEditor(ledger, report.selected, budgetCategory, onDismiss = { editingBudget = false },
                    onSave = { model.saveBudget(it); editingBudget = false },
                    onClearOverride = { id -> model.clearOverride(id, report.selected.month); editingBudget = false })
            }
            if (report != null && showingUnclassified) {
                ClassifyExpensesDialog(
                    report.primary.transactions.filter { it.type == LedgerType.EXPENSE && it.needsClassification() },
                    style, onDismiss = { showingUnclassified = false }, onEdit = {
                        showingUnclassified = false
                        onEditTransaction(it)
                    }, onSave = { ids, value ->
                        model.classify(ids, value)
                        showingUnclassified = false
                    }
                )
            }
        }
    }
}

private fun Transaction.needsClassification(): Boolean {
    val value = expense?.classification ?: return true
    return value.nature == null || value.nature == SpendingNature.UNCLASSIFIED ||
        value.recurrence == ExpenseRecurrence.UNCLASSIFIED || value.intent == PurchaseIntent.UNCLASSIFIED
}

@Composable
internal fun InsightPanel(title: Int, content: @Composable ColumnScope.() -> Unit) =
    InsightPanel(tr(title), content)

@Composable
internal fun InsightPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun InsightMetric(label: Int, value: String) {
    Text(tr(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyLarge)
}

@Composable
internal fun insightPercent(value: BigDecimal?): String {
    val format = NumberFormat.getPercentInstance(appLocale()).apply { maximumFractionDigits = 1 }
    return value?.let { format.format(it) } ?: tr(R.string.insights_unavailable)
}

internal fun reviewLabel(status: ReviewStatus): Int = when (status) {
    ReviewStatus.NOT_REVIEWED -> R.string.insights_not_reviewed
    ReviewStatus.IN_PROGRESS -> R.string.insights_pending
    ReviewStatus.COMPLETED -> R.string.insights_complete
    ReviewStatus.NEEDS_REVIEW -> R.string.insights_stale
}
