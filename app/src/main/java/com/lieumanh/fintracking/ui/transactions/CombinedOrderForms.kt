package com.lieumanh.fintracking.ui.transactions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.insights.ExpenseClassification
import com.lieumanh.fintracking.domain.insights.ExpenseRecurrence
import com.lieumanh.fintracking.domain.insights.ExpenseSnapshot
import com.lieumanh.fintracking.domain.insights.PurchaseIntent
import com.lieumanh.fintracking.domain.insights.SpendingNature
import com.lieumanh.fintracking.domain.model.AllocationStatus
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.OrderAllocation
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.ui.components.AmountTextField
import com.lieumanh.fintracking.ui.components.CalculatorForm
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.components.rememberAmountFormatter
import com.lieumanh.fintracking.ui.components.rememberAmountInputState
import com.lieumanh.fintracking.ui.components.vndCurrencyLabel
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.insights.AdditionalDetails
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.insights.natureLabel
import com.lieumanh.fintracking.ui.insights.intentLabel
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import java.math.BigInteger
import java.util.UUID

internal val combinedOrderDraftSaver = listSaver<CombinedOrder, String>(
    save = { order ->
        listOf("order") + order.items.flatMap { item ->
            val classification = item.expense?.classification ?: ExpenseClassification()
            listOf(item.id, item.amount.toString(), item.subcategoryId, item.description, item.note,
                item.reference, classification.nature?.name.orEmpty(),
                classification.recurrence.name, classification.intent.name)
        }
    },
    restore = { fields ->
        CombinedOrder(fields.drop(1).chunked(9).map { values ->
            ShopeeOrderItem(values[0], values[1].toLong(), values[2], values[3], values[4], values[5],
                ExpenseSnapshot(classification = ExpenseClassification(
                    values[6].takeIf(String::isNotEmpty)?.let(SpendingNature::valueOf),
                    ExpenseRecurrence.valueOf(values[7]), PurchaseIntent.valueOf(values[8])
                )))
        })
    }
)

@Composable
internal fun AllocationStatus.label(): String = tr(when (this) {
    AllocationStatus.PENDING -> R.string.shopee_pending
    AllocationStatus.PARTIAL -> R.string.shopee_partial
    AllocationStatus.COMPLETE -> R.string.shopee_complete
    AllocationStatus.INVALID -> R.string.shopee_invalid
})

@Composable
internal fun CombineOrderOption(checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChecked)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked, onCheckedChange = null)
        Column {
            Text(tr(R.string.shopee_combine), style = MaterialTheme.typography.titleSmall)
            Text(tr(R.string.shopee_combine_hint), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun OrderAllocationCard(allocation: OrderAllocation, currencyStyle: String) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr(R.string.shopee_summary), style = MaterialTheme.typography.titleMedium)
            Text(allocation.status.label(),
                color = if (allocation.status == AllocationStatus.INVALID) colors.error else colors.primary,
                style = MaterialTheme.typography.labelLarge)
            val progress = if (allocation.payment > 0) {
                (allocation.allocated.toDouble() / allocation.payment).toFloat().coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            listOf(
                tr(R.string.shopee_total) to allocation.payment.toBigInteger(),
                tr(R.string.shopee_allocated) to allocation.allocated,
                tr(R.string.shopee_remaining) to allocation.remaining
            ).forEach { (label, amount) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, Modifier.weight(1f))
                    Text(money(amount, currencyStyle, appLocale()))
                }
            }
        }
    }
}

@Composable
internal fun OrderItemsEditor(
    order: CombinedOrder,
    categories: List<Category>,
    currencyStyle: String,
    onItem: (String) -> Unit,
    onMove: (Int, Int) -> Unit
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(R.string.shopee_orders, order.items.size), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { onItem("") }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(tr(R.string.shopee_add_item))
                }
            }
            if (order.items.isEmpty()) {
                Text(tr(R.string.shopee_empty), Modifier.padding(8.dp))
            }
            order.items.forEachIndexed { index, item ->
                key(item.id) {
                    HorizontalDivider()
                    OrderItemRow(item, categories.firstOrNull { it.id == item.subcategoryId },
                        currencyStyle, { onItem(item.id) })
                    if (order.items.size > 1) Row {
                        IconButton(onClick = { onMove(index, -1) }, enabled = index > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, tr(R.string.app_move_up))
                        }
                        IconButton(onClick = { onMove(index, 1) }, enabled = index < order.items.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, tr(R.string.app_move_down))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrderItemRow(item: ShopeeOrderItem, category: Category?, currencyStyle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (category != null) FinanceIcon(category.icon, category.color)
        Column(Modifier.weight(1f)) {
            Text(item.description, style = MaterialTheme.typography.bodyLarge)
            Text(orderItemCategoryLabels(item, category), style = MaterialTheme.typography.bodySmall)
            if (item.reference.isNotBlank()) Text(item.reference, style = MaterialTheme.typography.bodySmall)
        }
        Text(money(item.amount, currencyStyle, appLocale()), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun orderItemCategoryLabels(item: ShopeeOrderItem, category: Category?): String {
    val name = item.expense?.categoryName ?: categoryName(category)
    val classification = item.expense?.classification
    return buildList {
        add(name)
        classification?.nature?.takeUnless { it == SpendingNature.UNCLASSIFIED }
            ?.let { add(tr(natureLabel(it))) }
        classification?.intent?.takeUnless { it == PurchaseIntent.UNCLASSIFIED }
            ?.let { add(tr(intentLabel(it))) }
    }.joinToString(" · ")
}

@Composable
internal fun OrderItemForm(
    existing: ShopeeOrderItem?,
    parent: Category,
    subcategories: List<Category>,
    availableAmount: BigInteger,
    currencyStyle: String,
    onSave: (ShopeeOrderItem) -> Unit,
    onRemove: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    addedCategoryId: String? = null,
    onCategoryResultHandled: () -> Unit = {},
    onAddSubcategory: (() -> Unit)? = null
) {
    val formatter = rememberAmountFormatter()
    val amount = rememberAmountInputState(existing?.id, initialText = existing?.amount?.toString().orEmpty(),
        positiveOnly = true, autoFocus = true)
    val id = rememberSaveable(existing?.id) { existing?.id ?: UUID.randomUUID().toString() }
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var reference by rememberSaveable(existing?.id) { mutableStateOf(existing?.reference.orEmpty()) }
    var categoryId by rememberSaveable(existing?.id) { mutableStateOf(existing?.subcategoryId) }
    var details by rememberSaveable { mutableStateOf(false) }
    var showError by rememberSaveable { mutableStateOf(false) }
    val original = existing?.expense?.classification ?: ExpenseClassification()
    var nature by rememberSaveable { mutableStateOf(original.nature?.name) }
    var recurrence by rememberSaveable { mutableStateOf(original.recurrence.name) }
    var intent by rememberSaveable { mutableStateOf(original.intent.name) }
    val classification = ExpenseClassification(nature?.let(SpendingNature::valueOf),
        ExpenseRecurrence.valueOf(recurrence), PurchaseIntent.valueOf(intent))
    LaunchedEffect(addedCategoryId, subcategories) {
        if (addedCategoryId != null && subcategories.any { it.id == addedCategoryId }) {
            categoryId = addedCategoryId
            onCategoryResultHandled()
        }
    }
    val category = subcategories.firstOrNull { it.id == categoryId }
    val exceeds = amount.previewWholeAmount()?.toBigInteger()?.let { it > availableAmount } == true
    val title = tr(if (existing == null) R.string.shopee_add_item else R.string.shopee_edit_item)
    val submit = submit@{
        val value = amount.confirm()?.value?.longValueExact() ?: return@submit
        if (name.isBlank() || category == null || value.toBigInteger() > availableAmount) {
            showError = true
            return@submit
        }
        val snapshot = existing?.expense?.takeIf { category.id == existing.subcategoryId }
            ?: ExpenseSnapshot(categoryId = category.id, categoryName = category.name)
        onSave(ShopeeOrderItem(id, value, category.id, name.trim(), note, reference,
            snapshot.copy(classification = classification)))
    }
    BackHandler(onBack = onBack)
    CalculatorForm(amount, formatter, modifier, onSubmit = submit, submitEnabled = !exceeds, submitLabel = title) {
        AddTransactionHeader(onBack, title = title)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(categoryName(parent), style = MaterialTheme.typography.titleSmall)
                    Text(tr(R.string.shopee_remaining) + " · " + money(availableAmount, currencyStyle, appLocale()))
                }
                if (availableAmount.signum() > 0) {
                    TextButton(onClick = { amount.clear(); amount.insert(availableAmount.toString()) }) {
                        Text(tr(R.string.shopee_use_remaining))
                    }
                }
            }
        }
        AmountTextField(amount, formatter, tr(R.string.shopee_item_amount), vndCurrencyLabel(currencyStyle),
            onFocus = {})
        if (exceeds) Text(tr(R.string.shopee_invalid), color = MaterialTheme.colorScheme.error)
        Text(tr(R.string.app_category) + " · " + categoryName(parent), style = MaterialTheme.typography.labelLarge)
        ChoiceField(tr(R.string.shopee_subcategory), category, subcategories, { categoryName(it) }, { categoryId = it.id })
        if (subcategories.isEmpty()) {
            if (onAddSubcategory == null) Text(tr(R.string.shopee_no_subcategories))
            else TextButton(onClick = onAddSubcategory) { Text(tr(R.string.shopee_add_subcategory)) }
        }
        OutlinedTextField(name, { name = it }, label = { Text(tr(R.string.shopee_item_name)) },
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(note, { note = it }, label = { Text(tr(R.string.app_note_optional)) },
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(reference, { reference = it }, label = { Text(tr(R.string.shopee_reference)) },
            modifier = Modifier.fillMaxWidth())
        AdditionalDetails(details, { details = !details }, classification, allowDefault = existing == null,
            onChange = { nature = it.nature?.name; recurrence = it.recurrence.name; intent = it.intent.name })
        if (showError && (name.isBlank() || category == null)) {
            Text(tr(R.string.shopee_details_required), color = MaterialTheme.colorScheme.error)
        }
        if (existing != null) TextButton(onClick = onRemove) { Text(tr(R.string.shopee_remove_item)) }
    }
}
