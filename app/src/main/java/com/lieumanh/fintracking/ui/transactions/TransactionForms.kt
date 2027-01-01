package com.lieumanh.fintracking.ui.transactions

import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.insights.ExpenseClassification
import com.lieumanh.fintracking.domain.insights.ExpenseRecurrence
import com.lieumanh.fintracking.domain.insights.ExpenseSnapshot
import com.lieumanh.fintracking.domain.insights.PurchaseIntent
import com.lieumanh.fintracking.domain.insights.SpendingNature
import com.lieumanh.fintracking.ui.insights.AdditionalDetails

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.font.FontWeight
import com.lieumanh.fintracking.ui.components.EmptyMessage
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.AllocationStatus
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.supportsCombinedOrders
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalFocusManager
import com.lieumanh.fintracking.domain.model.activeCategories
import com.lieumanh.fintracking.domain.model.inCategoryHierarchyOrder
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.AmountInputState
import com.lieumanh.fintracking.ui.components.AmountTextField
import com.lieumanh.fintracking.ui.components.CalculatorForm
import com.lieumanh.fintracking.ui.components.rememberAmountFormatter
import com.lieumanh.fintracking.ui.components.rememberAmountInputState
import com.lieumanh.fintracking.ui.components.vndCurrencyLabel
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.InlineDropdownState
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.DatePickerButton
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.tr
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

private enum class TransactionDropdown { SOURCE_WALLET, DESTINATION_WALLET, CATEGORY, SUBCATEGORY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionForm(
    existing: Transaction?,
    duplicate: Boolean,
    wallets: List<Wallet>,
    categories: List<Category>,
    lastWalletId: String?,
    onSave: (Transaction, () -> Unit) -> Unit,
    onAddWallet: () -> Unit,
    onBack: () -> Unit,
    currencyStyle: String,
    modifier: Modifier = Modifier,
    onAddCategory: ((String) -> Unit)? = null,
    addedCategoryId: String? = null,
    onCategoryResultHandled: () -> Unit = {},
    onSaveRemovingAllocations: ((Transaction, () -> Unit) -> Unit)? = null,
    initialOrderItemId: String? = null,
    onAddOrderSubcategory: ((String) -> Unit)? = null,
) {
    val activeWallets = wallets.filter {
        !it.isArchived || (!duplicate &&
            (it.id == existing?.sourceWalletId || it.id == existing?.destinationWalletId))
    }
    val initialWallet = activeWallets.firstOrNull { it.id == lastWalletId }?.id ?: activeWallets.firstOrNull()?.id
    var type by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.type ?: LedgerType.EXPENSE) }
    val amount = rememberAmountInputState(
        existing?.id, duplicate, initialText = existing?.amount?.toString().orEmpty(),
        positiveOnly = true, autoFocus = true,
    )
    val formatter = rememberAmountFormatter()
    var activeAmount by remember { mutableStateOf<AmountInputState?>(null) }
    var sourceId by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf(if (duplicate) initialWallet else existing?.sourceWalletId ?: initialWallet)
    }
    var destinationId by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf(if (duplicate) initialWallet else existing?.destinationWalletId ?: initialWallet)
    }
    LaunchedEffect(initialWallet) {
        if (sourceId == null) sourceId = initialWallet
        if (destinationId == null) destinationId = initialWallet
    }
    var categoryId by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.categoryId) }
    var note by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.note ?: "") }
    var dateMillis by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf(existing?.transactionDate ?: System.currentTimeMillis())
    }
    var error by remember { mutableStateOf(false) }
    var saving by rememberSaveable(existing?.id, duplicate) { mutableStateOf(false) }
    var timeOpen by remember { mutableStateOf(false) }
    val dateTime = Instant.ofEpochMilli(dateMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val timeState = rememberTimePickerState(dateTime.hour, dateTime.minute, is24Hour = true)
    val availableCategories = remember(categories, type, existing?.categoryId, duplicate) {
        val activeIds = categories.activeCategories().mapTo(HashSet()) { it.id }
        categories.filter {
            it.type == type && (it.id in activeIds || (!duplicate && it.id == existing?.categoryId))
        }.inCategoryHierarchyOrder()
    }
    val parentChoices = remember(availableCategories) { availableCategories.filter { it.parentId == null } }
    val regularCategory = availableCategories.firstOrNull { it.id == categoryId }
    val parentCategory = regularCategory?.parentId?.let { parentId -> categories.firstOrNull { it.id == parentId } }
        ?: regularCategory
    val subcategoryChoices = remember(availableCategories, parentCategory?.id) {
        parentCategory?.let { parent -> availableCategories.filter { it.parentId == parent.id } }.orEmpty()
    }
    val canCombine = type == LedgerType.EXPENSE && parentCategory?.supportsCombinedOrders == true &&
        parentCategory in parentChoices
    var combined by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf(!duplicate && existing?.combinedOrder != null)
    }
    val selectedCategory = if (combined && canCombine) parentCategory else regularCategory
    var draft by rememberSaveable(existing?.id, duplicate, stateSaver = combinedOrderDraftSaver) {
        mutableStateOf(if (duplicate) CombinedOrder() else existing?.combinedOrder ?: CombinedOrder())
    }
    var itemEditor by rememberSaveable(existing?.id, duplicate, initialOrderItemId) {
        mutableStateOf(initialOrderItemId)
    }
    var confirmDiscard by remember { mutableStateOf<(() -> Unit)?>(null) }
    val changeScope: (() -> Unit) -> Unit = { apply ->
        val change: () -> Unit = {
            combined = false
            draft = CombinedOrder()
            itemEditor = null
            apply()
        }
        if (draft.items.isEmpty()) change() else confirmDiscard = change
    }
    val focusManager = LocalFocusManager.current
    val dismissAmountKeypad: () -> Unit = {
        focusManager.clearFocus()
        amount.keyboardRequested = false
    }
    val toggleCombined: (Boolean) -> Unit = { enabled ->
        if (enabled) {
            dismissAmountKeypad()
            combined = true
        } else changeScope {}
    }
    val selectCategory: (String) -> Unit = { id ->
        if (id != categoryId) changeScope { categoryId = id }
    }
    val selectParent: (Category) -> Unit = { parent ->
        if (parent.id != parentCategory?.id) selectCategory(parent.id)
    }
    val clearSubcategory = parentCategory?.takeIf { it in parentChoices }?.let { parent ->
        { selectCategory(parent.id) }
    }
    val order = draft.takeIf { combined && canCombine }
    val showSubcategory = order == null && subcategoryChoices.isNotEmpty()
    val selectedSubcategory = regularCategory?.takeIf { it.parentId != null }
    val paymentAmount = if (order == null) 0L else amount.previewWholeAmount() ?: 0L
    val allocation = remember(order, paymentAmount) { order?.allocation(paymentAmount) }
    LaunchedEffect(addedCategoryId, availableCategories) {
        val id = addedCategoryId ?: return@LaunchedEffect
        if (itemEditor == null && availableCategories.any { it.id == id }) {
            selectCategory(id)
            onCategoryResultHandled()
        }
    }
    var detailsExpanded by rememberSaveable(existing?.id, duplicate) { mutableStateOf(false) }
    val originalClassification = existing?.expense?.classification
    var natureOverride by rememberSaveable(existing?.id, duplicate, selectedCategory?.id) { mutableStateOf<String?>(null) }
    var recurrence by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf((originalClassification?.recurrence ?: ExpenseRecurrence.UNCLASSIFIED).name)
    }
    var intent by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf((originalClassification?.intent ?: PurchaseIntent.UNCLASSIFIED).name)
    }
    val sameCategory = !duplicate && existing?.type == LedgerType.EXPENSE && existing.categoryId == selectedCategory?.id
    val classification = ExpenseClassification(
        natureOverride?.let(SpendingNature::valueOf) ?: originalClassification?.nature?.takeIf { sameCategory },
        ExpenseRecurrence.valueOf(recurrence), PurchaseIntent.valueOf(intent)
    )
    val changeClassification: (ExpenseClassification) -> Unit = {
        natureOverride = it.nature?.name
        recurrence = it.recurrence.name
        intent = it.intent.name
    }
    val canSubmit = activeWallets.isNotEmpty() && !saving &&
        (order == null || paymentAmount <= 0L || allocation?.status != AllocationStatus.INVALID)
    val submit: () -> Unit = submit@{
        if (saving) return@submit
        val value = amount.confirm()?.value?.longValueExact()
        if (value == null) {
            amount.focusRequester.requestFocus()
            return@submit
        }
        val valid = when (type) {
            LedgerType.EXPENSE -> sourceId != null && selectedCategory?.type == LedgerType.EXPENSE
            LedgerType.INCOME -> destinationId != null && selectedCategory?.type == LedgerType.INCOME
            else -> sourceId != null && destinationId != null && sourceId != destinationId
        }
        if (!valid || order?.allocation(value)?.status == AllocationStatus.INVALID) error = true
        else {
            val now = System.currentTimeMillis()
            saving = true
            val save = if (!duplicate && existing?.combinedOrder?.items?.isNotEmpty() == true && order == null)
                onSaveRemovingAllocations ?: onSave else onSave
            save(Transaction(
                id = if (duplicate) UUID.randomUUID().toString() else existing?.id ?: UUID.randomUUID().toString(),
                type = type, amount = value,
                sourceWalletId = if (type == LedgerType.INCOME) null else sourceId,
                destinationWalletId = if (type == LedgerType.EXPENSE) null else destinationId,
                categoryId = if (type == LedgerType.TRANSFER) null else selectedCategory?.id,
                note = note, transactionDate = dateMillis,
                createdAt = if (duplicate) now else existing?.createdAt ?: now, updatedAt = now,
                expense = if (type == LedgerType.EXPENSE) ExpenseSnapshot(classification = classification) else null,
                combinedOrder = order
            )) {
                saving = false
                error = true
            }
        }
    }
    val selectType: (String) -> Unit = { option ->
        if (type != option) changeScope {
            type = option
            categoryId = null
            if (option == LedgerType.TRANSFER && sourceId == destinationId) {
                destinationId = activeWallets.firstOrNull { it.id != sourceId }?.id
            }
        }
    }
    val selectSource: (String?) -> Unit = { id ->
        sourceId = id
        if (type == LedgerType.TRANSFER && destinationId == id) {
            destinationId = activeWallets.firstOrNull { it.id != id }?.id
        }
    }
    val selectDate: (LocalDate) -> Unit = { date ->
        dateMillis = LocalDateTime.of(date, dateTime.toLocalTime()).atZone(ZoneId.systemDefault())
            .toInstant().toEpochMilli()
    }
    val destinations = if (type == LedgerType.TRANSFER)
        activeWallets.filter { it.id != sourceId } else activeWallets
    val onAmountFocus: (Boolean) -> Unit = { focused -> activeAmount = if (focused) amount else null }

    val activeEditor = itemEditor
    if (activeEditor != null && order != null && selectedCategory != null) {
        val item = order.items.firstOrNull { it.id == activeEditor }
        val children = remember(categories, selectedCategory.id, item?.subcategoryId) {
            categories.filter { it.parentId == selectedCategory.id &&
                (!it.isArchived || it.id == item?.subcategoryId) }
        }
        val available = order.copy(items = order.items.filterNot { it.id == item?.id })
            .allocation(paymentAmount).remaining
        key(activeEditor) {
            OrderItemForm(item, selectedCategory, children, available, currencyStyle,
                onSave = { saved ->
                    draft = CombinedOrder(if (item == null) draft.items + saved
                        else draft.items.map { if (it.id == saved.id) saved else it })
                    itemEditor = null
                },
                onRemove = {
                    draft = CombinedOrder(draft.items.filterNot { it.id == item?.id })
                    itemEditor = null
                },
                onBack = { itemEditor = null },
                modifier = modifier,
                addedCategoryId = addedCategoryId,
                onCategoryResultHandled = onCategoryResultHandled,
                onAddSubcategory = onAddOrderSubcategory?.let { add -> { add(selectedCategory.id) } })
        }
        return
    }
    val orderSections: @Composable () -> Unit = {
        if (order != null && allocation != null) {
            OrderAllocationCard(allocation, currencyStyle)
            if (order.items.isNotEmpty()) {
                Text(tr(R.string.shopee_voucher), style = MaterialTheme.typography.bodySmall)
            }
            OrderItemsEditor(order, categories, currencyStyle, onItem = { itemEditor = it },
                onMove = { index, direction ->
                    val items = draft.items.toMutableList()
                    val item = items.removeAt(index)
                    items.add(index + direction, item)
                    draft = CombinedOrder(items)
                })
        }
    }

    if (!duplicate && (existing == null || existing.combinedOrder != null || order != null)) {
        var openDropdown by remember(type, existing?.id, order != null) {
            mutableStateOf<TransactionDropdown?>(null)
        }
        val dropdownState: (TransactionDropdown) -> InlineDropdownState = { field ->
            InlineDropdownState(openDropdown == field) { expanded ->
                openDropdown = field.takeIf { expanded }
            }
        }
        val colors = MaterialTheme.colorScheme
        val label = when {
            existing != null -> tr(R.string.shopee_save_changes)
            order != null && allocation?.needsAllocation == true -> tr(R.string.shopee_save_later)
            order != null -> tr(R.string.app_save)
            else -> null
        }
        var amountCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var contentCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        val contentModifier = if (existing == null) {
            Modifier
                .onGloballyPositioned { contentCoordinates = it }
                .pointerInput(amount, focusManager) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val content = contentCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                        val field = amountCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                        if (!amount.keyboardRequested || field.boundsInRoot().contains(content.localToRoot(down.position))) {
                            return@awaitEachGesture
                        }

                        // Observe the tap so the tapped control can still handle it.
                        if (waitForUpOrCancellation(PointerEventPass.Initial) != null && amount.keyboardRequested) {
                            dismissAmountKeypad()
                        }
                    }
                }
        } else {
            Modifier
        }
        CalculatorForm(
            amount, formatter, modifier,
            onSubmit = submit,
            submitEnabled = canSubmit,
            submitLabel = label,
            contentModifier = contentModifier,
            onKeypadDone = dismissAmountKeypad.takeIf { existing == null },
        ) {
            AddTransactionHeader(onBack, title = if (existing != null) tr(R.string.shopee_edit_order) else null)
            TransactionTypeSelector(type, selectType)
            AmountTextField(
                amount, formatter, tr(if (order != null) R.string.shopee_total else R.string.app_amount), vndCurrencyLabel(currencyStyle),
                onFocus = {},
                modifier = Modifier.onGloballyPositioned { amountCoordinates = it },
                displayColor = if (type == LedgerType.EXPENSE) colors.error else colors.primary,
            )
            if (error) {
                Text(
                    tr(R.string.app_check_the_amount_wallet_and_category),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = colors.error,
                )
            }
            if (activeWallets.isEmpty()) {
                EmptyMessage(tr(R.string.app_a_wallet_is_required),
                    tr(R.string.app_create_a_wallet_before_adding_a_transaction))
                Button(onClick = onAddWallet) { Text(tr(R.string.app_add_wallet)) }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
            ) {
                Column {
                    if (activeWallets.isNotEmpty()) {
                        if (type != LedgerType.INCOME) {
                            TransactionWalletRow(
                                tr(R.string.app_from_wallet), activeWallets, sourceId, selectSource,
                                dropdownState(TransactionDropdown.SOURCE_WALLET),
                            )
                            HorizontalDivider(color = colors.outline)
                        }
                        if (type != LedgerType.EXPENSE) {
                            TransactionWalletRow(
                                tr(R.string.app_to_wallet), destinations, destinationId, { destinationId = it },
                                dropdownState(TransactionDropdown.DESTINATION_WALLET),
                            )
                            HorizontalDivider(color = colors.outline)
                        }
                        if (type != LedgerType.TRANSFER) {
                            TransactionCategoryRow(
                                parentChoices, parentCategory, selectParent,
                                onAddCategory?.let { add -> { add(type) } },
                                dropdownState(TransactionDropdown.CATEGORY),
                            )
                            HorizontalDivider(color = colors.outline)
                        }
                    }
                    if (canCombine) {
                        CombineOrderOption(combined, toggleCombined)
                        HorizontalDivider(color = colors.outline)
                    }
                    if (showSubcategory) {
                        TransactionSubcategoryPicker(
                            subcategoryChoices, selectedSubcategory, { selectCategory(it.id) },
                            clearSubcategory, dropdownState(TransactionDropdown.SUBCATEGORY),
                        )
                        HorizontalDivider(color = colors.outline)
                    }
                    TransactionDateRow(dateTime, selectDate, { timeOpen = true })
                    HorizontalDivider(color = colors.outline)
                    TransactionNoteRow(note, { note = it })
                }
            }
            orderSections()
            if (type == LedgerType.EXPENSE && order == null) AdditionalDetails(
                detailsExpanded, { detailsExpanded = !detailsExpanded }, classification,
                allowDefault = !sameCategory, onChange = changeClassification
            )

        }
    } else {
        CalculatorForm(activeAmount, formatter, modifier) {
            Text(if (duplicate) tr(R.string.app_duplicate_transaction) else tr(R.string.app_edit_transaction),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(LedgerType.EXPENSE, LedgerType.INCOME, LedgerType.TRANSFER).forEach { option ->
                    FilterChip(type == option, onClick = { selectType(option) },
                        label = { Text(when (option) {
                            LedgerType.EXPENSE -> tr(R.string.app_expense)
                            LedgerType.INCOME -> tr(R.string.app_income)
                            else -> tr(R.string.app_transfer)
                        }) })
                }
            }
            AmountTextField(
                amount, formatter, tr(if (order != null) R.string.shopee_total else R.string.app_amount), vndCurrencyLabel(currencyStyle),
                onFocus = onAmountFocus,
            )
            if (activeWallets.isEmpty()) {
                EmptyMessage(tr(R.string.app_a_wallet_is_required),
                    tr(R.string.app_create_a_wallet_before_adding_a_transaction))
                Button(onClick = onAddWallet) { Text(tr(R.string.app_add_wallet)) }
            } else {
                if (type == LedgerType.EXPENSE || type == LedgerType.TRANSFER) {
                    WalletSelector(tr(R.string.app_from_wallet), activeWallets, sourceId, selectSource)
                }
                if (type == LedgerType.INCOME || type == LedgerType.TRANSFER) {
                    WalletSelector(tr(R.string.app_to_wallet), destinations, destinationId, { destinationId = it })
                }
                if (type != LedgerType.TRANSFER) {
                    ChoiceField(tr(R.string.app_category), parentCategory,
                        parentChoices, { categoryName(it) }, selectParent)
                    if (canCombine) CombineOrderOption(combined, toggleCombined)
                    if (showSubcategory) {
                        TransactionSubcategoryPicker(
                            subcategoryChoices, selectedSubcategory, { selectCategory(it.id) },
                            clearSubcategory,
                        )
                    }
                }
            }
            if (type != LedgerType.TRANSFER && onAddCategory != null) {
                if (parentChoices.isEmpty() && parentCategory == null) {
                    Text(tr(R.string.category_empty_transaction), style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { onAddCategory(type) }) { Text(tr(R.string.app_add_category)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DatePickerButton(dateTime.toLocalDate().toString(), dateTime.toLocalDate(), selectDate, Modifier.weight(1f))
                OutlinedButton(onClick = { timeOpen = true }, modifier = Modifier.weight(1f)) {
                    Text(dateTime.format(DateTimeFormatter.ofPattern("HH:mm")))
                }
            }
            OutlinedTextField(note, { note = it }, label = { Text(tr(R.string.app_note_optional)) },
                modifier = Modifier.fillMaxWidth(), maxLines = 3)
            orderSections()
            if (type == LedgerType.EXPENSE && order == null) AdditionalDetails(
                detailsExpanded, { detailsExpanded = !detailsExpanded }, classification,
                allowDefault = !sameCategory, onChange = changeClassification
            )
            if (error) Text(tr(R.string.app_check_the_amount_wallet_and_category),
                color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(tr(R.string.app_cancel)) }
                Button(onClick = submit, modifier = Modifier.weight(1f), enabled = canSubmit) {
                    Text(tr(R.string.app_save))
                }
            }
        }
    }
    confirmDiscard?.let { discard ->
        AlertDialog(
            onDismissRequest = { confirmDiscard = null },
            title = { Text(tr(R.string.shopee_remove_title)) },
            text = { Text(tr(R.string.shopee_remove_message)) },
            confirmButton = { TextButton(onClick = { confirmDiscard = null; discard() }) {
                Text(tr(R.string.app_ok))
            } },
            dismissButton = { TextButton(onClick = { confirmDiscard = null }) {
                Text(tr(R.string.app_cancel))
            } }
        )
    }
    if (timeOpen) AlertDialog(
        onDismissRequest = { timeOpen = false },
        title = { Text(tr(R.string.app_select_time)) },
        text = { TimePicker(state = timeState) },
        confirmButton = { TextButton(onClick = {
            dateMillis = LocalDateTime.of(dateTime.toLocalDate(), java.time.LocalTime.of(timeState.hour, timeState.minute))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            timeOpen = false
        }) { Text(tr(R.string.app_ok)) } },
        dismissButton = { TextButton(onClick = { timeOpen = false }) { Text(tr(R.string.app_cancel)) } }
    )
}
