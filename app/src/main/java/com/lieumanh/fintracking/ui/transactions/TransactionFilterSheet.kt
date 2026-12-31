package com.lieumanh.fintracking.ui.transactions

import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.activeCategories
import com.lieumanh.fintracking.domain.model.inCategoryHierarchyOrder
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DateRangeFields
import com.lieumanh.fintracking.ui.components.DateRangeSaver
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.tr

private val filterTypes = listOf("ALL", LedgerType.EXPENSE, LedgerType.INCOME, LedgerType.TRANSFER)
private data class CategoryOption(val category: Category?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionFilterSheet(
    applied: TransactionFilters,
    categories: List<Category>,
    visibleRange: DateRange,
    onDismiss: () -> Unit,
    onApply: (TransactionFilters) -> Unit
) {
    var type by rememberSaveable { mutableStateOf(applied.type) }
    var categoryId by rememberSaveable { mutableStateOf(applied.categoryId) }
    var useCustomRange by rememberSaveable { mutableStateOf(applied.customRange != null) }
    var range by rememberSaveable(stateSaver = DateRangeSaver) {
        mutableStateOf(applied.customRange ?: visibleRange)
    }
    val options = remember(categories, type, applied.categoryId) {
        val activeIds = categories.activeCategories().mapTo(HashSet()) { it.id }
        val selectable = categories.filter {
            (it.id in activeIds || it.id == applied.categoryId) && (type == "ALL" || it.type == type)
        }.inCategoryHierarchyOrder()
        listOf(CategoryOption(null)) + selectable.map(::CategoryOption)
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(tr(R.string.app_filters), style = MaterialTheme.typography.titleLarge)
            }
            item {
                ChoiceField(tr(R.string.app_type), type, filterTypes, { option ->
                    tr(when (option) {
                        LedgerType.EXPENSE -> R.string.app_expense
                        LedgerType.INCOME -> R.string.app_income
                        LedgerType.TRANSFER -> R.string.app_transfer
                        else -> R.string.app_all
                    })
                }, { option ->
                    type = option
                    if (option != "ALL" && categories.none { it.id == categoryId && it.type == option }) {
                        categoryId = null
                    }
                })
            }
            if (type != LedgerType.TRANSFER) item {
                ChoiceField(
                    tr(R.string.app_category_filter),
                    options.firstOrNull { it.category?.id == categoryId } ?: options.first(),
                    options,
                    { it.category?.let { category -> categoryName(category) } ?: tr(R.string.app_all_categories) },
                    { categoryId = it.category?.id }
                )
            }
            item {
                val toggle = { useCustomRange = !useCustomRange }
                Column {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(value = useCustomRange, role = Role.Checkbox, onValueChange = { toggle() }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = useCustomRange, onCheckedChange = null)
                        Text(tr(R.string.app_custom_range), Modifier.weight(1f))
                    }
                    if (useCustomRange) DateRangeFields(range) { range = it }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        type = "ALL"
                        categoryId = null
                        useCustomRange = false
                        range = visibleRange
                    }) { Text(tr(R.string.app_reset_filters)) }
                    Button(onClick = {
                        onApply(TransactionFilters(type, categoryId, range.takeIf { useCustomRange }))
                    }) { Text(tr(R.string.app_apply_filters)) }
                }
            }
        }
    }
}
