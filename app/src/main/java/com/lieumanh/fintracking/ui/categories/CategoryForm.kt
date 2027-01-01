package com.lieumanh.fintracking.ui.categories

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.SHOPEE_CATEGORY_KEY
import com.lieumanh.fintracking.domain.model.supportsCombinedOrders
import androidx.compose.material3.Checkbox
import com.lieumanh.fintracking.ui.components.AppDropdown
import com.lieumanh.fintracking.ui.components.financeIcon
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.tr
import java.util.UUID

private val iconOptions = listOf(
    "restaurant" to R.string.category_icon_dining,
    "cart" to R.string.category_icon_cart,
    "car" to R.string.category_icon_car,
    "bag" to R.string.category_icon_bag,
    "home" to R.string.category_icon_home,
    "bolt" to R.string.category_icon_utilities,
    "payments" to R.string.category_icon_payments,
    "savings" to R.string.category_icon_savings,
    "health" to R.string.category_icon_health,
    "movie" to R.string.category_icon_movie,
    "school" to R.string.category_icon_school,
    "pet" to R.string.category_icon_pet,
    "work" to R.string.category_icon_work,
    "gift" to R.string.category_icon_gift,
    "bank" to R.string.category_icon_bank,
    "more" to R.string.category_icon_other
)
private val colorOptions = listOf(
    0xFF00543D to R.string.category_color_emerald,
    0xFF0D6E52 to R.string.category_color_forest,
    0xFF476557 to R.string.category_color_sage,
    0xFF79332E to R.string.category_color_terracotta,
    0xFFBA1A1A to R.string.category_color_crimson,
    0xFFE79A47 to R.string.category_color_orange,
    0xFF65B987 to R.string.category_color_green,
    0xFF6299D5 to R.string.category_color_blue,
    0xFFDC7F9A to R.string.category_color_pink,
    0xFF9D84CC to R.string.category_color_purple
)

@Composable
fun CategoryForm(
    existing: Category?,
    initialType: String,
    categories: List<Category>,
    onSave: (Category, () -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    lockType: Boolean = false,
    initialParentId: String? = null
) {
    val existingName = categoryName(existing)
    val id = rememberSaveable(existing?.id) { existing?.id ?: UUID.randomUUID().toString() }
    val createdAt = rememberSaveable(existing?.id) { existing?.createdAt ?: System.currentTimeMillis() }
    var saving by remember { mutableStateOf(false) }
    var name by rememberSaveable(existing?.id) { mutableStateOf(if (existing == null) "" else existingName) }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: initialType) }
    var parentId by rememberSaveable(existing?.id) { mutableStateOf(existing?.parentId ?: initialParentId) }
    var useShopee by rememberSaveable(existing?.id) { mutableStateOf(existing?.supportsCombinedOrders == true) }
    val canDesignate = categories.none { it.id != existing?.id && it.supportsCombinedOrders }
    var icon by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.icon ?: if (initialType == LedgerType.INCOME) "payments" else "restaurant")
    }
    var color by rememberSaveable(existing?.id) { mutableLongStateOf(existing?.color ?: colorOptions.first().first) }
    val nameFocus = remember { FocusRequester() }
    var nameError by rememberSaveable(existing?.id) { mutableStateOf(false) }
    val parents = remember(categories, type, existing?.id) {
        categories.filter { it.type == type && it.parentId == null && !it.isArchived && it.id != existing?.id }
    }
    val parent = categories.firstOrNull { it.id == parentId }
    val submit: () -> Unit = {
        if (!saving) {
            if (name.isBlank()) {
                nameError = true
                nameFocus.requestFocus()
            } else {
                saving = true
                val trimmedName = name.trim()
                onSave(
                    Category(
                        id = id,
                        name = trimmedName,
                        type = type,
                        parentId = parentId,
                        icon = icon,
                        color = color,
                        sortOrder = existing?.sortOrder ?: categories.size,
                        isArchived = existing?.isArchived ?: false,
                        systemKey = if ((useShopee || existing?.supportsCombinedOrders == true) &&
                            type == LedgerType.EXPENSE && parentId == null) SHOPEE_CATEGORY_KEY
                        else existing?.systemKey?.takeIf { trimmedName == existingName },
                        createdAt = createdAt,
                        updatedAt = System.currentTimeMillis()
                    )
                ) { saving = false }
            }
        }
    }

    BackHandler(enabled = saving) {}
    CategoryLayout(
        modifier = modifier.imePadding(),
        actions = {
            OutlinedButton(
                onClick = onBack,
                enabled = !saving,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(tr(R.string.app_cancel))
            }
            Button(
                onClick = submit, enabled = !saving,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(tr(R.string.app_save))
            }
        }
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = categoryPageMargin, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            CategoryHeader(
                title = tr(if (existing == null) R.string.app_new_category else R.string.app_edit_category),
                onBack = onBack,
                backEnabled = !saving
            )
            CategoryPreview(name, parent, type, icon, color)
            CategoryField(tr(R.string.app_category_name)) {
                val fieldName = tr(R.string.app_category_name)
                val scheme = MaterialTheme.colorScheme
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = false
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(nameFocus)
                        .semantics { contentDescription = fieldName },
                    enabled = !saving,
                    placeholder = { Text(tr(R.string.category_name_example)) },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(tr(R.string.app_enter_a_category_name)) }
                    } else null,
                    shape = categoryPanelShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = scheme.surfaceContainerLowest,
                        unfocusedContainerColor = scheme.surfaceContainerLowest,
                        unfocusedBorderColor = scheme.outlineVariant
                    )
                )
            }
            CategoryField(tr(R.string.category_type_label)) {
                CategoryTypeSelector(type, { selection ->
                    if (type != selection) {
                        type = selection
                        parentId = null
                    }
                }, role = Role.RadioButton, enabled = !lockType && !saving && existing?.supportsCombinedOrders != true)
            }
            if (canDesignate && type == LedgerType.EXPENSE && parentId == null && initialParentId == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(useShopee, { useShopee = it }, enabled = !saving && existing?.supportsCombinedOrders != true)
                    Text(tr(R.string.shopee_enable_category))
                }
            }
            if (initialParentId == null && existing?.supportsCombinedOrders != true) CategoryField(tr(R.string.app_parent_category_optional)) {
                val parentLabel = tr(R.string.app_parent_category_optional)
                val noParent = tr(R.string.category_no_parent)
                AppDropdown(
                    label = null,
                    selected = parent,
                    items = listOf(null) + parents,
                    itemLabel = { if (it == null) noParent else categoryName(it) },
                    onSelect = { parentId = it?.id },
                    enabled = !saving,
                    leadingIcon = { option ->
                        Icon(option?.let { financeIcon(it.icon) } ?: Icons.Default.Remove, null, Modifier.size(20.dp))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    trigger = { anchor, toggle ->
                        val scheme = MaterialTheme.colorScheme
                        Surface(color = scheme.surfaceContainerLowest, shape = categoryPanelShape) {
                            OutlinedButton(
                                onClick = toggle,
                                enabled = !saving,
                                modifier = anchor.heightIn(min = 48.dp)
                                    .semantics { contentDescription = parentLabel },
                                shape = categoryPanelShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                border = BorderStroke(1.dp, scheme.outlineVariant)
                            ) {
                                Text(
                                    if (parent == null) noParent else categoryName(parent),
                                    Modifier.weight(1f),
                                    color = scheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                )
            }
            CategoryPicker(
                label = tr(R.string.app_icon),
                options = iconOptions, selected = icon, onSelect = { icon = it },
                columns = 4, initialCount = 8, enabled = !saving,
                showMore = tr(R.string.category_more_icons), showLess = tr(R.string.category_fewer_icons)
            ) { option, selected ->
                val scheme = MaterialTheme.colorScheme
                Icon(
                    financeIcon(option), contentDescription = null, modifier = Modifier.size(22.dp),
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant
                )
            }
            val savedColor = existing?.color?.takeUnless { original -> colorOptions.any { it.first == original } }
            val swatches = if (savedColor == null) colorOptions
                else colorOptions + (savedColor to R.string.category_color_custom)
            CategoryPicker(
                label = tr(R.string.app_color),
                options = swatches, selected = color, onSelect = { color = it },
                columns = 5, initialCount = 5, enabled = !saving,
                showMore = tr(R.string.category_more_colors), showLess = tr(R.string.category_fewer_colors)
            ) { swatch, _ ->
                Box(
                    Modifier.size(18.dp).background(Color(swatch), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun CategoryPreview(name: String, parent: Category?, type: String, icon: String, color: Long) {
    val scheme = MaterialTheme.colorScheme
    val income = type == LedgerType.INCOME
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = categoryPanelShape,
        color = scheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIconBadge(icon, color, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name.ifBlank { tr(R.string.app_category_name) },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    if (parent == null) tr(R.string.category_top_level)
                    else tr(R.string.category_subcategory_of, categoryName(parent)),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = if (income) scheme.secondaryContainer else scheme.errorContainer,
                contentColor = if (income) scheme.onSecondaryContainer else scheme.onErrorContainer
            ) {
                Text(
                    categoryTypeLabel(type), Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun CategoryField(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        content()
    }
}

@Composable
private fun <T> CategoryPicker(
    label: String,
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
    columns: Int,
    initialCount: Int,
    enabled: Boolean,
    showMore: String,
    showLess: String,
    swatch: @Composable (T, Boolean) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(options.drop(initialCount).any { it.first == selected }) }
    val visible = if (expanded) options else options.take(initialCount)
    val scheme = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { expanded = !expanded }, enabled = enabled) {
                Text(if (expanded) showLess else showMore)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columnsThatFit = ((maxWidth.value + 8f) / 56f).toInt().coerceIn(1, columns)
            val cellWidth = (maxWidth - 8.dp * (columnsThatFit - 1)) / columnsThatFit
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visible.chunked(columnsThatFit).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (option, descriptionRes) ->
                            val isSelected = selected == option
                            val description = tr(descriptionRes)
                            Box(
                                Modifier.size(width = cellWidth, height = 48.dp)
                                    .clip(categoryPanelShape)
                                    .background(if (isSelected) scheme.secondaryContainer else scheme.surfaceContainerLowest)
                                    .border(1.dp, if (isSelected) scheme.primary else scheme.outlineVariant, categoryPanelShape)
                                    .selectable(isSelected, enabled = enabled, role = Role.RadioButton,
                                        onClick = { onSelect(option) })
                                    .semantics { contentDescription = description },
                                contentAlignment = Alignment.Center
                            ) {
                                swatch(option, isSelected)
                            }
                        }
                    }
                }
            }
        }
    }
}
