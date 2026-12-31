package com.lieumanh.fintracking.ui.reports

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.export.ReportDocumentStore
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.ReportSection
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DatePickerButton
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.periodLabel
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun ReportExportHost(wallets: List<Wallet>, model: ReportExportViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val locale = appLocale()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        CreateLocalWorkbook, model::documentSelected
    )
    when {
        state.writing -> AlertDialog(
            onDismissRequest = {},
            title = { Text(tr(R.string.xlsx_writing)) },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = model::cancelWrite) { Text(tr(R.string.app_cancel)) } }
        )
        state.saved != null -> {
            val uri = requireNotNull(state.saved)
            var actionError by rememberSaveable(uri.toString()) { mutableStateOf<Int?>(null) }
            AlertDialog(
                onDismissRequest = model::dismissResult,
                title = { Text(tr(R.string.xlsx_saved)) },
                text = {
                    Column {
                        TextButton(onClick = {
                            actionError = if (launchWorkbook(context, uri, share = false)) null
                                else R.string.xlsx_cannot_open
                        }) { Text(tr(R.string.xlsx_open)) }
                        TextButton(onClick = {
                            actionError = if (launchWorkbook(context, uri, share = true)) null
                                else R.string.xlsx_cannot_share
                        }) { Text(tr(R.string.xlsx_share)) }
                        actionError?.let { Text(tr(it), color = MaterialTheme.colorScheme.error) }
                    }
                },
                confirmButton = { TextButton(onClick = model::dismissResult) { Text(tr(R.string.xlsx_done)) } }
            )
        }
        state.draft != null -> ReportExportDialog(
            requireNotNull(state.draft), wallets, state.picking, state.error, model::selectWallet,
            { model.selectPeriod(it, locale) }, model::selectStart, model::selectEnd, model::toggle,
            model::dismissDraft, {
                model.startPicker(locale)?.let { filename ->
                    try {
                        picker.launch(filename)
                    } catch (_: ActivityNotFoundException) {
                        model.pickerFailed()
                    } catch (_: SecurityException) {
                        model.pickerFailed()
                    }
                }
            }
        )
        state.error != null -> AlertDialog(
            onDismissRequest = model::dismissResult,
            title = { Text(tr(R.string.xlsx_action)) },
            text = { Text(tr(requireNotNull(state.error))) },
            confirmButton = { TextButton(onClick = model::dismissResult) { Text(tr(R.string.xlsx_done)) } }
        )
    }
}

@Composable
internal fun ReportExportDialog(
    draft: ExportDraft,
    wallets: List<Wallet>,
    picking: Boolean,
    error: Int?,
    onWallet: (String?) -> Unit,
    onPeriod: (ExportPeriod) -> Unit,
    onStart: (LocalDate) -> Unit,
    onEnd: (LocalDate) -> Unit,
    onToggle: (ReportSection) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.xlsx_action)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WalletSelector(tr(R.string.xlsx_wallet_scope), wallets, draft.walletId, onWallet,
                    includeTotal = true)
                ChoiceField(tr(R.string.app_reporting_period), draft.preset, ExportPeriod.entries,
                    { tr(it.label) }, onPeriod)
                if (draft.preset == ExportPeriod.CUSTOM) {
                    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(appLocale())
                    DatePickerButton(tr(R.string.app_date_from, format.format(draft.range.start)),
                        draft.range.start, onStart, Modifier.fillMaxWidth())
                    DatePickerButton(tr(R.string.app_date_to, format.format(draft.range.endInclusive)),
                        draft.range.endInclusive, onEnd, Modifier.fillMaxWidth())
                } else {
                    Text(periodLabel(draft.range, CalendarPeriod.CUSTOM),
                        modifier = Modifier.padding(vertical = 4.dp))
                }
                ReportSection.entries.forEach { section ->
                    val selected = section in draft.sections
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(selected, role = Role.Checkbox, onValueChange = { onToggle(section) }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
                        Text(tr(section.optionLabel))
                    }
                }
                val feedback = when {
                    draft.range.start > draft.range.endInclusive -> R.string.xlsx_start_after_end
                    draft.sections.isEmpty() -> R.string.xlsx_choose_sections
                    else -> error
                }
                feedback?.let { Text(tr(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = onSave, enabled = draft.valid && !picking) { Text(tr(R.string.xlsx_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(R.string.app_cancel)) } }
    )
}

private val ReportSection.optionLabel: Int
    get() = when (this) {
        ReportSection.SUMMARY -> R.string.xlsx_summary_option
        ReportSection.TRANSACTIONS -> R.string.xlsx_transactions_option
        ReportSection.CATEGORIES -> R.string.xlsx_categories_option
        ReportSection.WALLETS -> R.string.xlsx_wallets_option
        ReportSection.TIMELINE -> R.string.xlsx_timeline_option
        ReportSection.TRANSFERS -> R.string.xlsx_transfers_option
    }

internal object CreateLocalWorkbook : ActivityResultContracts.CreateDocument(ReportDocumentStore.MIME) {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

internal fun launchWorkbook(context: Context, uri: Uri, share: Boolean): Boolean {
    val action = if (share) Intent(Intent.ACTION_SEND).apply {
        type = ReportDocumentStore.MIME
        putExtra(Intent.EXTRA_STREAM, uri)
    } else Intent(Intent.ACTION_VIEW).setDataAndType(uri, ReportDocumentStore.MIME)
    action.clipData = ClipData.newRawUri(null, uri)
    action.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return try {
        context.startActivity(if (share) Intent.createChooser(action, null) else action)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
