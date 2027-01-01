package com.lieumanh.fintracking.ui.review

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.review.MAX_REVIEW_BYTES
import com.lieumanh.fintracking.data.review.ReviewPreview
import com.lieumanh.fintracking.domain.ExactTotals
import com.lieumanh.fintracking.domain.review.AiExportOptions
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.formatting.normalizeWholeNumberInput
import com.lieumanh.fintracking.ui.theme.tr

@Composable
internal fun ExportOptionsDialog(
    ui: ReviewUiState,
    onOptions: (AiExportOptions) -> Unit,
    dismiss: () -> Unit,
    save: () -> Unit
) {
    val options = ui.options
    val enabled = !ui.busy && !ui.picking
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr(R.string.ai_export)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(R.string.ai_privacy))
                ChoiceField(tr(R.string.ai_history_length), options.historyLength,
                    listOf(0, 3, 6, 12), { it.toString() }, { onOptions(options.copy(historyLength = it)) })
                ReviewToggle(R.string.ai_notes, options.notes) { onOptions(options.copy(notes = it)) }
                ReviewToggle(R.string.ai_names, options.walletNames) { onOptions(options.copy(walletNames = it)) }
                ReviewToggle(R.string.ai_identifiers, options.internalIds) { onOptions(options.copy(internalIds = it)) }
                ReviewToggle(R.string.ai_context, options.includeContext) { onOptions(options.copy(includeContext = it)) }
                if (options.includeContext) {
                    contextFields.forEach { field ->
                        OutlinedTextField(
                            value = options.context[field.key].orEmpty(),
                            onValueChange = { input ->
                                val value = if (field.numeric) input.trim().normalizeWholeNumberInput(field.allowZero) else input
                                onOptions(options.copy(context = options.context + (field.key to value.take(4000))))
                            },
                            label = { Text(tr(field.label)) }, modifier = Modifier.fillMaxWidth(),
                            enabled = enabled, maxLines = if (field.numeric) 1 else 4,
                            keyboardOptions = KeyboardOptions(keyboardType =
                                if (field.numeric) KeyboardType.Number else KeyboardType.Text)
                        )
                    }
                }
                if (ui.busy) Text(tr(R.string.ai_writing))
                ui.error?.let { Feedback(it) }
            }
        },
        confirmButton = { Button(onClick = save, enabled = enabled) { Text(tr(R.string.xlsx_save)) } },
        dismissButton = { TextButton(onClick = dismiss, enabled = enabled) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
internal fun PasteReviewDialog(clipboard: ClipboardManager, dismiss: () -> Unit, preview: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    var tooLarge by rememberSaveable { mutableStateOf(false) }
    fun edit(value: CharSequence) {
        tooLarge = value.length > MAX_REVIEW_BYTES
        if (!tooLarge) input = value.toString()
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr(R.string.ai_paste)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.let(::edit)
                }) { Text(tr(R.string.ai_paste)) }
                OutlinedTextField(input, ::edit, label = { Text("JSON") },
                    minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
                if (tooLarge) Feedback(R.string.ai_too_large)
            }
        },
        confirmButton = {
            Button(onClick = { preview(input) }, enabled = input.isNotBlank() && !tooLarge) {
                Text(tr(R.string.ai_validate))
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
internal fun PreviewReviewDialog(
    preview: ReviewPreview, ui: ReviewUiState, style: String, dismiss: () -> Unit, save: (String) -> Unit
) {
    var provider by rememberSaveable(preview.manifest.identity.reportId) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr(R.string.ai_preview)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val identity = preview.manifest.identity
                Text(formatMonth(preview.manifest.month))
                Text("${identity.start} – ${identity.end} · ${identity.currency}")
                Text(identity.reportId, style = MaterialTheme.typography.bodySmall)
                if (ui.activeExport?.identity?.reportId != identity.reportId) Feedback(R.string.ai_earlier_source)
                if (ui.revision) Text(tr(R.string.ai_revision_notice))
                val totals = ExactTotals(preview.manifest.income, preview.manifest.expenses)
                if (preview.review.conflicts(totals)) Feedback(R.string.ai_discrepancy)
                ReviewDetails(preview.review, style)
                OutlinedTextField(provider, { provider = it.take(100) }, label = { Text(tr(R.string.ai_provider)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                ui.error?.let { Feedback(it) }
            }
        },
        confirmButton = { Button(onClick = { save(provider) }, enabled = !ui.busy) { Text(tr(R.string.app_save)) } },
        dismissButton = { TextButton(onClick = dismiss, enabled = !ui.busy) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
internal fun DeleteReviewDialog(dismiss: () -> Unit, delete: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(tr(R.string.ai_delete)) },
        confirmButton = { TextButton(onClick = delete) { Text(tr(R.string.ai_delete_action)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr(R.string.app_cancel)) } })
}

@Composable
internal fun ExpandableSection(label: Int, content: @Composable () -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text((if (open) "▾ " else "▸ ") + tr(label)) }
    if (open) Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
private fun ReviewToggle(label: Int, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox,
        onValueChange = change), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
        Text(tr(label))
    }
}

private data class ContextField(
    val key: String,
    val label: Int,
    val numeric: Boolean = false,
    val allowZero: Boolean = true,
)
private val contextFields = listOf(
    ContextField("monthly_savings_target_vnd", R.string.ai_savings_target, true),
    ContextField("monthly_spending_target_vnd", R.string.ai_spending_target, true),
    ContextField("household_size", R.string.ai_household, numeric = true, allowZero = false),
    ContextField("fixed_recurring_expenses_vnd", R.string.ai_recurring, true),
    ContextField("financial_goals", R.string.ai_goals),
    ContextField("essential_categories", R.string.ai_essential),
    ContextField("discretionary_categories", R.string.ai_discretionary),
    ContextField("context_notes", R.string.ai_context_notes)
)
