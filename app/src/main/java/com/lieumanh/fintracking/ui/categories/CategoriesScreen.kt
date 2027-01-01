package com.lieumanh.fintracking.ui.categories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CategorySetup
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.activeCategories
import com.lieumanh.fintracking.domain.model.inCategoryHierarchyOrder
import com.lieumanh.fintracking.ui.components.AppDropdownActionMenu
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DropdownAction
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.theme.trQuantity
import kotlinx.coroutines.flow.collectLatest

@Composable
fun CategoriesScreen(
    categories: List<Category>,
    archived: Boolean,
    onAdd: (String) -> Unit,
    onEdit: (String) -> Unit,
    onUpdate: (Category) -> Unit,
    onMove: (Category, Int) -> Unit,
    transactions: List<Transaction>,
    setup: CategorySetup?,
    onSetup: (CategorySetup) -> Unit,
    onReorder: (String, String) -> Unit,
    onDelete: (String, String?, Int, () -> Unit, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    var type by rememberSaveable { mutableStateOf(LedgerType.EXPENSE) }
    var confirmArchive by remember { mutableStateOf<Category?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val visible = remember(categories, type, archived) {
        val display = categories.filter { it.isArchived == archived }
        display.filter { it.type == type }.inCategoryHierarchyOrder()
    }
    val childrenByParent = remember(visible) { visible.groupingBy { it.parentId }.eachCount() }
    val namesById = remember(categories) { categories.associateBy { it.id } }
    val listState = rememberLazyListState()
    val rows = remember(visible) { visible.associateBy { it.id } }
    val latestRows by rememberUpdatedState(rows)
    val latestReorder by rememberUpdatedState(onReorder)
    var dragged by remember { mutableStateOf<Category?>(null) }
    var target by remember { mutableStateOf<String?>(null) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var grabOffset by remember { mutableFloatStateOf(0f) }
    val scrollEdge = with(LocalDensity.current) { 56.dp.toPx() }

    fun updateTarget() {
        val source = dragged ?: return
        val candidates = listState.layoutInfo.visibleItemsInfo.filter { item ->
            latestRows[item.key]?.let { it.parentId == source.parentId && it.type == source.type } == true
        }
        candidates.minByOrNull { kotlin.math.abs(pointerY - (it.offset + it.size / 2f)) }?.let {
            target = it.key as String
        }
    }

    fun endDrag(commit: Boolean) {
        val id = dragged?.id
        val destination = target
        dragged = null
        target = null
        if (commit && id != null && destination != null && id != destination) {
            latestReorder(id, destination)
        }
    }

    LaunchedEffect(dragged?.id) {
        if (dragged == null) return@LaunchedEffect
        snapshotFlow {
            val bounds = listState.layoutInfo
            when {
                pointerY < bounds.viewportStartOffset + scrollEdge ->
                    (pointerY - bounds.viewportStartOffset - scrollEdge).coerceAtLeast(-scrollEdge)
                pointerY > bounds.viewportEndOffset - scrollEdge ->
                    (pointerY - bounds.viewportEndOffset + scrollEdge).coerceAtMost(scrollEdge)
                else -> 0f
            }
        }.collectLatest { velocity ->
            if (velocity == 0f) return@collectLatest
            while (true) {
                withFrameNanos { }
                if (listState.scrollBy(velocity * 0.22f) == 0f) break
                updateTarget()
            }
        }
    }

    val addAction: (@Composable RowScope.() -> Unit)? = if (archived) null else {
        {
            Button(
                onClick = { onAdd(type) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(tr(R.string.app_add_category), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }

    CategoryLayout(actions = addAction) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().pointerInput(listState) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val hold = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                    val y = hold.position.y + listState.layoutInfo.viewportStartOffset
                    val item = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                        y >= it.offset && y < it.offset + it.size
                    } ?: return@awaitEachGesture
                    val row = latestRows[item.key] ?: return@awaitEachGesture
                    dragged = row
                    target = row.id
                    pointerY = y
                    grabOffset = y - item.offset

                    try {
                        // Take ownership after the hold, before LazyColumn consumes movement for scrolling.
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == hold.id } ?: break
                            if (change.isConsumed) break
                            change.consume()
                            if (!change.pressed) {
                                endDrag(true)
                                break
                            }
                            pointerY = change.position.y + listState.layoutInfo.viewportStartOffset
                            updateTarget()
                        }
                    } finally {
                        if (dragged != null) endDrag(false)
                    }
                }
            },
            contentPadding = PaddingValues(horizontal = categoryPageMargin, vertical = 16.dp)
        ) {
            item {
                val title = tr(if (archived) R.string.app_archived_categories else R.string.app_categories)
                CategoryHeader(title, onBack) {
                    CategoryCount(visible.size)
                }
            }
            item {
                Box(Modifier.padding(top = 16.dp)) {
                    CategoryTypeSelector(
                        type = type,
                        onSelect = { type = it },
                        role = Role.Tab
                    )
                }
            }
            if (!archived && setup == null) item {
                CategorySetupCard(onSetup, Modifier.padding(top = 20.dp))
            }
            if (visible.isEmpty()) item {
                Surface(
                    modifier = Modifier.padding(top = 20.dp),
                    shape = categoryPanelShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    EmptyMessage(
                        tr(R.string.app_no_categories),
                        tr(if (archived) R.string.category_no_archived_hint
                            else R.string.app_add_one_to_organize_transactions)
                    )
                }
            }
            itemsIndexed(visible, key = { _, category -> category.id }) { index, category ->
                val isDragging = dragged?.id == category.id
                val first = index == 0
                val last = index == visible.lastIndex
                val childCount = childrenByParent[category.id] ?: 0
                val parent = category.parentId?.let(namesById::get)
                val subtitle = when {
                    parent != null -> tr(R.string.category_subcategory_of, categoryName(parent))
                    childCount > 0 -> trQuantity(R.plurals.category_subcategory_count, childCount)
                    else -> tr(R.string.category_top_level)
                }
                CategoryListRow(
                    category = category,
                    archived = archived,
                    subtitle = subtitle,
                    first = first,
                    last = last,
                    highlighted = dragged != null && (target == category.id || isDragging),
                    onEdit = { onEdit(category.id) },
                    onMove = { onMove(category, it) },
                    onDelete = { deleteId = category.id },
                    onArchive = {
                        if (archived) onUpdate(category.copy(isArchived = false))
                        else confirmArchive = category
                    },
                    modifier = Modifier.zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                val item = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == category.id }
                                translationY = item?.let { pointerY - grabOffset - it.offset } ?: 0f
                                alpha = 0.94f
                            } else {
                                translationY = 0f
                                alpha = 1f
                            }
                        }
                        .padding(top = if (first) 20.dp else 0.dp)
                )
            }
        }
    }
    categories.firstOrNull { it.id == deleteId }?.let { category ->
        CategoryDeleteDialog(
            category, categories, transactions.count { it.categoryId == category.id },
            usedByOrders = transactions.any { payment ->
                val order = payment.combinedOrder
                order != null && (payment.categoryId == category.id ||
                    order.items.any { it.subcategoryId == category.id })
            },
            onClose = { deleteId = null },
            onArchive = { confirmArchive = category; deleteId = null },
            onAddReplacement = { onAdd(category.type) },
            onDelete = onDelete
        )
    }
    confirmArchive?.let { category ->
        AlertDialog(
            onDismissRequest = { confirmArchive = null },
            title = { Text(tr(R.string.app_archive_category)) },
            text = { Text(tr(R.string.app_past_transactions_will_retain_this_category)) },
            confirmButton = { Button(onClick = {
                onUpdate(category.copy(isArchived = true)); confirmArchive = null
            }) { Text(tr(R.string.app_archive)) } },
            dismissButton = { OutlinedButton(onClick = { confirmArchive = null }) { Text(tr(R.string.app_cancel)) } }
        )
    }
}

@Composable
private fun CategoryCount(count: Int) {
    val label = trQuantity(R.plurals.category_count, count)
    Surface(
        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Text(
            tr(R.string.category_count_number, count),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun CategorySetupCard(onSetup: (CategorySetup) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = categoryPanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr(R.string.category_setup_title), style = MaterialTheme.typography.titleMedium)
            Text(
                tr(R.string.category_setup_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { onSetup(CategorySetup.SUGGESTED) }) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(tr(R.string.category_setup_suggested), Modifier.padding(start = 4.dp))
                }
                OutlinedButton(
                    onClick = { onSetup(CategorySetup.EMPTY) },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(tr(R.string.category_setup_empty))
                }
            }
        }
    }
}

@Composable
private fun CategoryListRow(
    category: Category,
    archived: Boolean,
    subtitle: String,
    first: Boolean,
    last: Boolean,
    highlighted: Boolean,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val top = if (first) 20.dp else 0.dp
    val bottom = if (last) 20.dp else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    val name = categoryName(category)
    val editLabel = tr(R.string.category_edit_named, name)
    Column(
        modifier.fillMaxWidth().clip(shape).background(scheme.outlineVariant)
            .padding(start = 1.dp, end = 1.dp, top = if (first) 1.dp else 0.dp,
                bottom = if (last) 1.dp else 0.dp)
    ) {
        val innerTop = (top - 1.dp).coerceAtLeast(0.dp)
        val innerBottom = (bottom - 1.dp).coerceAtLeast(0.dp)
        Surface(
            shape = RoundedCornerShape(innerTop, innerTop, innerBottom, innerBottom),
            color = if (highlighted) scheme.secondaryContainer else scheme.surfaceContainerLowest
        ) {
            Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 62.dp)
                        .padding(start = if (category.parentId != null) 28.dp else 15.dp, end = 4.dp,
                            top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryIconBadge(category.icon, category.color, Modifier.size(36.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            subtitle, color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = editLabel,
                        tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
                    )
                }
                AppDropdownActionMenu(
                    actions = listOf(
                        DropdownAction(tr(R.string.app_edit), Icons.Default.Edit, onEdit),
                        DropdownAction(tr(R.string.app_move_up), Icons.Default.ArrowUpward) { onMove(-1) },
                        DropdownAction(tr(R.string.app_move_down), Icons.Default.ArrowDownward) { onMove(1) },
                        DropdownAction(tr(R.string.app_delete), Icons.Default.Delete, onDelete),
                        DropdownAction(
                            tr(if (archived) R.string.app_restore else R.string.app_archive),
                            if (archived) Icons.Default.Unarchive else Icons.Default.Archive,
                            onArchive,
                        ),
                    ),
                ) { open ->
                    IconButton(onClick = open) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = tr(R.string.category_actions_named, name),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        if (!last) HorizontalDivider(color = scheme.outlineVariant)
    }
}

@Composable
private fun CategoryDeleteDialog(
    category: Category,
    categories: List<Category>,
    count: Int,
    usedByOrders: Boolean,
    onClose: () -> Unit,
    onArchive: () -> Unit,
    onAddReplacement: () -> Unit,
    onDelete: (String, String?, Int, () -> Unit, () -> Unit) -> Unit
) {
    val hasChildren = categories.any { it.parentId == category.id }
    val choices = remember(categories, category.id, category.type) {
        categories.activeCategories().filter { it.id != category.id && it.type == category.type }
            .inCategoryHierarchyOrder()
    }
    var replacementId by rememberSaveable(category.id) { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val replacement = choices.firstOrNull { it.id == replacementId }
    AlertDialog(
        onDismissRequest = { if (!deleting) onClose() },
        title = { Text(tr(R.string.category_delete_title, categoryName(category))) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(tr(R.string.category_delete_count, count))
                when {
                    usedByOrders -> Text(tr(R.string.shopee_archived_reference))
                    hasChildren -> Text(tr(R.string.category_delete_children))
                    count == 0 -> Text(tr(R.string.category_delete_unused))
                    else -> {
                        Text(tr(R.string.category_delete_reassign_explanation))
                        if (choices.isEmpty()) {
                            Text(tr(R.string.category_delete_replacement_required))
                            TextButton(onClick = onAddReplacement) { Text(tr(R.string.app_add_category)) }
                        } else ChoiceField(
                            tr(R.string.category_delete_replacement), replacement, choices,
                            { categoryName(it) }, { replacementId = it.id }
                        )
                    }
                }
                if (!category.isArchived && (usedByOrders || hasChildren || count > 0)) {
                    TextButton(onClick = onArchive, enabled = !deleting) { Text(tr(R.string.app_archive)) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    deleting = true
                    onDelete(category.id, replacement?.id, count, onClose) { deleting = false }
                },
                enabled = !deleting && !usedByOrders && !hasChildren && (count == 0 || replacement != null)
            ) {
                Text(tr(if (count > 0) R.string.category_delete_reassign else R.string.app_delete))
            }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !deleting) { Text(tr(R.string.app_cancel)) } }
    )
}
