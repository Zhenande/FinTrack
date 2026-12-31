package com.lieumanh.fintracking.ui.categories

import com.lieumanh.fintracking.R

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import com.lieumanh.fintracking.domain.model.CategorySetup
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.activeCategories
import com.lieumanh.fintracking.domain.model.inCategoryHierarchyOrder
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.tr
import java.util.UUID

private val icons = listOf("restaurant", "cart", "car", "bag", "home", "bolt", "health",
    "movie", "school", "pet", "work", "gift", "bank", "more")
private val colors = listOf(0xFFE79A47, 0xFF65B987, 0xFF6299D5, 0xFFDC7F9A, 0xFF9D84CC)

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
    onDelete: (String, String?, Int, () -> Unit, () -> Unit) -> Unit
) {
    var type by rememberSaveable { mutableStateOf(LedgerType.EXPENSE) }
    var confirmArchive by remember { mutableStateOf<Category?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val visible = remember(categories, type, archived) {
        val display = categories.filter { it.isArchived == archived }
        display.filter { it.type == type }.inCategoryHierarchyOrder()
    }
    val listState = rememberLazyListState()
    val rows = remember(visible) { visible.associateBy { it.id } }
    val latestRows by rememberUpdatedState(rows)
    val latestReorder by rememberUpdatedState(onReorder)
    var dragged by remember { mutableStateOf<Category?>(null) }
    var target by remember { mutableStateOf<String?>(null) }
    var pointerY by remember { mutableStateOf(0f) }
    var grabOffset by remember { mutableStateOf(0f) }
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

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pointerInput(listState) {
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
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(if (archived) tr(R.string.app_archived_categories)
                else tr(R.string.app_categories),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(type == LedgerType.EXPENSE, onClick = { type = LedgerType.EXPENSE },
                    label = { Text(tr(R.string.app_expense)) })
                FilterChip(type == LedgerType.INCOME, onClick = { type = LedgerType.INCOME },
                    label = { Text(tr(R.string.app_income)) })
            }
        }
        if (!archived && setup == null) item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr(R.string.category_setup_title), style = MaterialTheme.typography.titleMedium)
                Button(onClick = { onSetup(CategorySetup.SUGGESTED) }) {
                    Text(tr(R.string.category_setup_suggested))
                }
                OutlinedButton(onClick = { onSetup(CategorySetup.EMPTY) }) {
                    Text(tr(R.string.category_setup_empty))
                }
            }
        }
        if (visible.isEmpty()) item {
            EmptyMessage(tr(R.string.app_no_categories),
                tr(R.string.app_add_one_to_organize_transactions))
        }
        items(visible, key = { it.id }) { category ->
            var menuOpen by remember { mutableStateOf(false) }
            val isDragging = dragged?.id == category.id
            val isTarget = target == category.id && dragged != null
            Card(
                modifier = Modifier.fillMaxWidth().zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        if (isDragging) {
                            val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == category.id }
                            translationY = item?.let { pointerY - grabOffset - it.offset } ?: 0f
                            alpha = 0.94f
                        } else {
                            translationY = 0f
                            alpha = 1f
                        }
                    },
                colors = CardDefaults.cardColors(
                    containerColor = if (isTarget) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Row(Modifier.padding(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    if (category.parentId != null) Spacer(Modifier.padding(start = 12.dp))
                    FinanceIcon(category.icon, category.color)
                    Text(categoryName(category), modifier = Modifier.weight(1f).padding(start = 9.dp),
                        style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    Icon(
                        Icons.Default.DragHandle, contentDescription = tr(R.string.category_drag_handle),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = tr(R.string.app_actions))
                        }
                        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(tr(R.string.app_edit)) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = { menuOpen = false; onEdit(category.id) }
                            )
                            DropdownMenuItem(
                                text = { Text(tr(R.string.app_move_up)) },
                                leadingIcon = { Icon(Icons.Default.ArrowUpward, contentDescription = null) },
                                onClick = { menuOpen = false; onMove(category, -1) }
                            )
                            DropdownMenuItem(
                                text = { Text(tr(R.string.app_move_down)) },
                                leadingIcon = { Icon(Icons.Default.ArrowDownward, contentDescription = null) },
                                onClick = { menuOpen = false; onMove(category, 1) }
                            )
                            DropdownMenuItem(
                                text = { Text(tr(R.string.app_delete)) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = { menuOpen = false; deleteId = category.id }
                            )
                            DropdownMenuItem(
                                text = { Text(if (archived) tr(R.string.app_restore) else tr(R.string.app_archive)) },
                                leadingIcon = {
                                    Icon(if (archived) Icons.Default.Unarchive else Icons.Default.Archive,
                                        contentDescription = null)
                                },
                                onClick = {
                                    menuOpen = false
                                    if (archived) onUpdate(category.copy(isArchived = false))
                                    else confirmArchive = category
                                }
                            )
                        }
                    }
                }
            }
        }
        if (!archived) item {
            Button(onClick = { onAdd(type) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(tr(R.string.app_add_category), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
    categories.firstOrNull { it.id == deleteId }?.let { category ->
        CategoryDeleteDialog(
            category, categories, transactions.count { it.categoryId == category.id },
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
private fun CategoryDeleteDialog(
    category: Category,
    categories: List<Category>,
    count: Int,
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
                if (!category.isArchived && (hasChildren || count > 0)) {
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
                enabled = !deleting && !hasChildren && (count == 0 || replacement != null)
            ) {
                Text(tr(if (count > 0) R.string.category_delete_reassign else R.string.app_delete))
            }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !deleting) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
fun CategoryForm(
    existing: Category?,
    initialType: String,
    categories: List<Category>,
    onSave: (Category, () -> Unit) -> Unit,
    onBack: () -> Unit,
    lockType: Boolean = false
) {
    val existingName = categoryName(existing)
    val id = rememberSaveable(existing?.id) { existing?.id ?: UUID.randomUUID().toString() }
    val createdAt = rememberSaveable(existing?.id) { existing?.createdAt ?: System.currentTimeMillis() }
    var saving by remember { mutableStateOf(false) }
    var name by rememberSaveable(existing?.id) { mutableStateOf(if (existing == null) "" else existingName) }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: initialType) }
    var parentId by rememberSaveable(existing?.id) { mutableStateOf(existing?.parentId) }
    var icon by rememberSaveable(existing?.id) { mutableStateOf(existing?.icon ?: "more") }
    var color by rememberSaveable(existing?.id) { mutableStateOf(existing?.color ?: colors[0]) }
    var error by remember { mutableStateOf(false) }
    val parents = categories.filter {
        it.type == type && it.parentId == null && !it.isArchived && it.id != existing?.id
    }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (existing == null) tr(R.string.app_new_category) else tr(R.string.app_edit_category),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { name = it }, label = { Text(tr(R.string.app_category_name)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(type == LedgerType.EXPENSE, enabled = !lockType, onClick = { type = LedgerType.EXPENSE; parentId = null },
                label = { Text(tr(R.string.app_expense)) })
            FilterChip(type == LedgerType.INCOME, enabled = !lockType, onClick = { type = LedgerType.INCOME; parentId = null },
                label = { Text(tr(R.string.app_income)) })
        }
        ChoiceField(tr(R.string.app_parent_category_optional),
            categories.firstOrNull { it.id == parentId }, parents,
            { categoryName(it) }, { parentId = it.id })
        if (parentId != null) OutlinedButton(onClick = { parentId = null }) {
            Text(tr(R.string.app_no_parent))
        }
        Text(tr(R.string.app_icon), style = MaterialTheme.typography.labelMedium)
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(icons) { choice ->
                FilterChip(icon == choice, onClick = { icon = choice },
                    label = { androidx.compose.material3.Icon(
                        com.lieumanh.fintracking.ui.components.financeIcon(choice), contentDescription = choice
                    ) })
            }
        }
        Text(tr(R.string.app_color), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            colors.forEach { swatch ->
                FilterChip(color == swatch, onClick = { color = swatch },
                    label = { Text("●", color = Color(swatch)) })
            }
        }
        if (error) Text(tr(R.string.app_enter_a_category_name),
            color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(tr(R.string.app_cancel)) }
            Button(onClick = {
                if (name.isBlank()) error = true
                else {
                    saving = true
                    onSave(Category(
                        id = id, name = name.trim(), type = type,
                        parentId = parentId, icon = icon, color = color,
                        sortOrder = existing?.sortOrder ?: categories.size,
                        isArchived = existing?.isArchived ?: false,
                        systemKey = existing?.systemKey?.takeIf { name.trim() == existingName },
                        createdAt = createdAt, updatedAt = System.currentTimeMillis()
                    )) { saving = false }
                }
            }, modifier = Modifier.weight(1f), enabled = !saving) { Text(tr(R.string.app_save)) }
        }
    }
}
