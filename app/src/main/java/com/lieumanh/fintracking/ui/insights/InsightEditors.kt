package com.lieumanh.fintracking.ui.insights

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DateRangeFields
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.formatting.normalizeWholeNumberInput
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.time.LocalDate
import java.util.UUID

private data class BudgetCategory(val id: String, val name: String)
private enum class BudgetAction(val label: Int, val kind: BudgetRuleKind) {
    MONTH(R.string.insights_one_month, BudgetRuleKind.MONTH_ONLY),
    REPEAT(R.string.insights_repeat, BudgetRuleKind.RECURRING),
    STOP(R.string.insights_stop_budget, BudgetRuleKind.RECURRING),
    HIDE(R.string.insights_hide_budget, BudgetRuleKind.MONTH_ONLY)
}

@Composable
internal fun BudgetEditor(
    ledger: InsightLedger,
    month: InsightMonth,
    initialId: String?,
    onDismiss: () -> Unit,
    onSave: (BudgetRule) -> Unit,
    onClearOverride: (String) -> Unit
) {
    val categories = ledger.categories.filter { it.type == LedgerType.EXPENSE && !it.isArchived }
    val historical = ledger.settings.budgets.filter { it.month <= month.month }.asReversed()
    val options = (categories.map { BudgetCategory(it.id, it.name) } +
        historical.map { BudgetCategory(it.categoryId, it.categoryName) }).distinctBy { it.id }
    var selectedId by rememberSaveable { mutableStateOf(initialId) }
    val option = options.firstOrNull { it.id == selectedId }
    val rules = ledger.settings.budgets.filter { it.categoryId == selectedId && it.month <= month.month }
    val recurring = rules.filter { it.kind == BudgetRuleKind.RECURRING }.maxByOrNull { it.month }
    val monthRule = rules.firstOrNull { it.kind == BudgetRuleKind.MONTH_ONLY && it.month == month.month }
    val effective = if (monthRule != null) monthRule.amount else recurring?.amount
    var action by rememberSaveable(selectedId) {
        mutableStateOf(if (monthRule == null && recurring?.amount != null) BudgetAction.REPEAT else BudgetAction.MONTH)
    }
    var amount by rememberSaveable(selectedId) { mutableStateOf(effective?.toString().orEmpty()) }
    val needsAmount = action == BudgetAction.MONTH || action == BudgetAction.REPEAT
    val numeric = amount.toLongOrNull()?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.insights_new_budget)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceField(tr(R.string.app_category), option, options, { item ->
                    categories.firstOrNull { it.id == item.id }?.let { categoryName(it) } ?: item.name
                }, { selectedId = it.id }, Modifier.fillMaxWidth())
                ChoiceField(tr(R.string.insights_budgets), action, BudgetAction.entries, { tr(it.label) },
                    { action = it }, Modifier.fillMaxWidth())
                if (needsAmount) WholeAmountField(amount, { amount = it }, R.string.insights_budget_amount, allowZero = false)
                if (monthRule != null) TextButton(onClick = { onClearOverride(monthRule.categoryId) }) {
                    Text(tr(R.string.insights_use_series))
                }
            }
        },
        confirmButton = {
            Button(enabled = option != null && (!needsAmount || numeric != null), onClick = {
                val category = requireNotNull(option)
                onSave(BudgetRule(category.id, category.name, month.month, action.kind, numeric.takeIf { needsAmount }))
            }) { Text(tr(R.string.app_save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
internal fun ReviewContent(month: InsightMonth, busy: Boolean, onSave: (String, String, Boolean) -> Unit) {
    val review = month.review
    var notes by rememberSaveable(month.month, review?.notes) { mutableStateOf(review?.notes.orEmpty()) }
    var exceptions by rememberSaveable(month.month, review?.exceptions) { mutableStateOf(review?.exceptions.orEmpty()) }
    var confirm by rememberSaveable(month.month, month.confirmed) { mutableStateOf(month.confirmed) }
    InsightPanel(R.string.insights_review) {
        Text(tr(reviewLabel(month.status)))
        Text(tr(R.string.insights_check_data))
        OutlinedTextField(notes, { notes = it.take(8_000) }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.insights_notes)) },
            minLines = 2, maxLines = 5)
        OutlinedTextField(exceptions, { exceptions = it.take(8_000) }, Modifier.fillMaxWidth(),
            label = { Text(tr(R.string.insights_exceptions)) }, minLines = 2, maxLines = 5)
        ToggleRow(if (month.status == ReviewStatus.NEEDS_REVIEW) R.string.insights_confirm_again else R.string.insights_confirm,
            confirm, { confirm = it })
        Button({ onSave(notes, exceptions, confirm) }, enabled = !busy) { Text(tr(R.string.app_save)) }
    }
}

@Composable
internal fun ManageContent(ledger: InsightLedger, busy: Boolean, model: InsightsViewModel) {
    val settings = ledger.settings
    var selectedGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = settings.groups.firstOrNull { it.id == selectedGroupId }
    var name by rememberSaveable(selected?.id, selected?.name) { mutableStateOf(selected?.name.orEmpty()) }
    var archived by rememberSaveable(selected?.id, selected?.archived) { mutableStateOf(selected?.archived ?: false) }

    InsightPanel(R.string.insights_groups) {
        ChoiceField(tr(R.string.insights_groups), selected, settings.groups, { it.name },
            { selectedGroupId = it.id }, Modifier.fillMaxWidth(), emptyLabel = tr(R.string.insights_add_group))
        OutlinedTextField(name, { name = it.take(120) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr(R.string.insights_group_name)) })
        if (selected != null) {
            ToggleRow(R.string.app_archive, archived, { archived = it })
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ model.moveGroup(selected.id, -1) }, enabled = !busy) { Text(tr(R.string.insights_up)) }
                TextButton({ model.moveGroup(selected.id, 1) }, enabled = !busy) { Text(tr(R.string.insights_down)) }
            }
            TextButton({ selectedGroupId = null }) { Text(tr(R.string.insights_add_group)) }
        }
        Button(enabled = name.isNotBlank() && !busy, onClick = {
            val id = selected?.id ?: UUID.randomUUID().toString()
            model.saveGroup(FinancialGroup(id, name.trim(), selected?.position ?: settings.groups.size, archived))
            selectedGroupId = id
        }) { Text(tr(R.string.app_save)) }
    }
    Spacer(Modifier.height(12.dp))
    val categories = ledger.categories.filter { it.type == LedgerType.EXPENSE }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val category = categories.firstOrNull { it.id == categoryId }
    val policy = settings.policies.firstOrNull { it.categoryId == categoryId }
    var nature by rememberSaveable(categoryId, policy?.nature) { mutableStateOf(policy?.nature) }
    var groupId by rememberSaveable(categoryId, policy?.groupId) { mutableStateOf(policy?.groupId) }
    InsightPanel(R.string.insights_category_defaults) {
        ChoiceField(tr(R.string.app_category), category, categories, { categoryName(it) }, { categoryId = it.id }, Modifier.fillMaxWidth())
        if (category != null) {
            NatureChoice(nature, false) { nature = it }
            val options = settings.groups.filter { !it.archived || it.id == policy?.groupId }
                .map { it.id to it.name } + (null to tr(R.string.insights_unmapped))
            ChoiceField(tr(R.string.insights_groups), options.firstOrNull { it.first == groupId }, options,
                { it.second }, { groupId = it.first }, Modifier.fillMaxWidth())
            Button({ model.setPolicy(CategoryPolicy(category.id, nature, groupId)) }, enabled = !busy) {
                Text(tr(R.string.app_save))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    var threshold by rememberSaveable(settings.smallThreshold) { mutableStateOf(settings.smallThreshold.toString()) }
    InsightPanel(R.string.insights_small) {
        WholeAmountField(threshold, { threshold = it }, R.string.insights_small_threshold, allowZero = true)
        val value = threshold.toLongOrNull()
        Button({ value?.let(model::threshold) }, enabled = !busy && value != null) { Text(tr(R.string.app_save)) }
    }
}

@Composable
internal fun ClassifyExpensesDialog(
    rows: List<Transaction>,
    style: String,
    onDismiss: () -> Unit,
    onEdit: (String) -> Unit,
    onSave: (Set<String>, ExpenseClassification) -> Unit
) {
    var ids by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var nature by rememberSaveable { mutableStateOf<SpendingNature?>(null) }
    var recurrence by rememberSaveable { mutableStateOf(ExpenseRecurrence.UNCLASSIFIED) }
    var intent by rememberSaveable { mutableStateOf(PurchaseIntent.UNCLASSIFIED) }
    val changes = nature != null || recurrence != ExpenseRecurrence.UNCLASSIFIED || intent != PurchaseIntent.UNCLASSIFIED
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.insights_edit_unclassified)) },
        text = {
            if (rows.isEmpty()) Text(tr(R.string.insights_nothing_unclassified))
            else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ClassificationFields(ExpenseClassification(nature, recurrence, intent), true, keepUnspecified = true) {
                    nature = it.nature
                    recurrence = it.recurrence
                    intent = it.intent
                }
                LazyColumn(Modifier.heightIn(max = 210.dp)) {
                    items(rows, key = { it.id }) { row ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(row.id in ids, {
                                ids = ArrayList(if (it) ids + row.id else ids - row.id)
                            })
                            TextButton({ onEdit(row.id) }, Modifier.weight(1f)) {
                                Text(listOfNotNull(row.expense?.categoryName, money(row.amount, style, appLocale()),
                                    row.note.takeIf(String::isNotBlank)).joinToString(" · "))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button({ onSave(ids.toSet(), ExpenseClassification(nature, recurrence, intent)) },
                enabled = ids.isNotEmpty() && changes) { Text(tr(R.string.insights_apply_selected)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
internal fun ExportInsightsDialog(
    initial: DateRange,
    latest: LocalDate,
    vietnamese: Boolean,
    onDismiss: () -> Unit,
    onExport: (InsightExportRequest) -> Unit
) {
    var custom by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf(initial.start.toString()) }
    var end by rememberSaveable { mutableStateOf(initial.endInclusive.toString()) }
    var history by rememberSaveable { mutableStateOf(true) }
    val range = if (custom) DateRange(LocalDate.parse(start), LocalDate.parse(end)) else initial
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.insights_export)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr(R.string.insights_export_privacy))
                ToggleRow(R.string.insights_custom, custom, { custom = it })
                if (custom) DateRangeFields(range) {
                    start = it.start.toString()
                    end = it.endInclusive.toString()
                }
                ToggleRow(R.string.insights_include_history, history, { history = it })
            }
        },
        confirmButton = {
            Button({ onExport(InsightExportRequest(range, history, vietnamese)) }, enabled = range.start <= latest) {
                Text(tr(R.string.insights_export))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
private fun ToggleRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(tr(label), Modifier.weight(1f))
    }
}

@Composable
private fun WholeAmountField(value: String, update: (String) -> Unit, label: Int, allowZero: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            update(input.filter { it in '0'..'9' }.normalizeWholeNumberInput(allowZero).take(19))
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        label = { Text(tr(label)) },
    )
}
