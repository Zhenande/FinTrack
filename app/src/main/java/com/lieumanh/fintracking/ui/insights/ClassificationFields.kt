package com.lieumanh.fintracking.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.insights.ExpenseClassification
import com.lieumanh.fintracking.domain.insights.ExpenseRecurrence
import com.lieumanh.fintracking.domain.insights.PurchaseIntent
import com.lieumanh.fintracking.domain.insights.SpendingNature
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.theme.tr

@Composable
internal fun AdditionalDetails(
    expanded: Boolean,
    onToggle: () -> Unit,
    value: ExpenseClassification,
    allowDefault: Boolean,
    onChange: (ExpenseClassification) -> Unit
) {
    TextButton(onClick = onToggle) {
        Text(tr(R.string.insights_details) + if (expanded) " ▴" else " ▾")
    }
    if (expanded) ClassificationFields(value, allowDefault, onChange = onChange)
}

@Composable
internal fun ClassificationFields(
    value: ExpenseClassification,
    allowDefault: Boolean,
    keepUnspecified: Boolean = false,
    onChange: (ExpenseClassification) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NatureChoice(value.nature, allowDefault, if (keepUnspecified) R.string.insights_keep else R.string.insights_default) { onChange(value.copy(nature = it)) }
        ChoiceField(
            tr(R.string.insights_recurrence), value.recurrence, ExpenseRecurrence.entries,
            { tr(if (keepUnspecified && it == ExpenseRecurrence.UNCLASSIFIED) R.string.insights_keep else recurrenceLabel(it)) }, { onChange(value.copy(recurrence = it)) }, Modifier.fillMaxWidth()
        )
        ChoiceField(
            tr(R.string.insights_intent), value.intent, PurchaseIntent.entries,
            { tr(if (keepUnspecified && it == PurchaseIntent.UNCLASSIFIED) R.string.insights_keep else intentLabel(it)) }, { onChange(value.copy(intent = it)) }, Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun NatureChoice(
    value: SpendingNature?,
    allowDefault: Boolean,
    defaultLabel: Int = R.string.insights_default,
    onChange: (SpendingNature?) -> Unit
) {
    val options = SpendingNature.entries.map { it to natureLabel(it) } +
        if (allowDefault) listOf(null to defaultLabel) else emptyList()
    val selected = options.firstOrNull { it.first == value } ?: options.last {
        it.first == SpendingNature.UNCLASSIFIED
    }
    ChoiceField(tr(R.string.insights_nature), selected, options, { tr(it.second) }, { onChange(it.first) }, Modifier.fillMaxWidth())
}

internal fun natureLabel(value: SpendingNature): Int = when (value) {
    SpendingNature.NEED -> R.string.insights_need
    SpendingNature.WANT -> R.string.insights_want
    SpendingNature.UNCLASSIFIED -> R.string.insights_unclassified
}

private fun recurrenceLabel(value: ExpenseRecurrence): Int = when (value) {
    ExpenseRecurrence.FIXED -> R.string.insights_fixed
    ExpenseRecurrence.VARIABLE -> R.string.insights_variable
    ExpenseRecurrence.UNCLASSIFIED -> R.string.insights_unclassified
}

internal fun intentLabel(value: PurchaseIntent): Int = when (value) {
    PurchaseIntent.PLANNED -> R.string.insights_planned
    PurchaseIntent.UNPLANNED -> R.string.insights_unplanned
    PurchaseIntent.IMPULSIVE -> R.string.insights_impulsive
    PurchaseIntent.UNCLASSIFIED -> R.string.insights_unclassified
}
