package com.lieumanh.fintracking.ui.categories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.LedgerType
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.categoryName
import com.lieumanh.fintracking.ui.theme.tr
import java.util.UUID

private val icons = listOf("restaurant", "cart", "car", "bag", "home", "bolt", "health",
    "movie", "school", "pet", "work", "gift", "bank", "more")
private val colors = listOf(0xFFE79A47, 0xFF65B987, 0xFF6299D5, 0xFFDC7F9A, 0xFF9D84CC)

@Composable
fun CategoriesScreen(
    categories: List<CategoryEntity>,
    archived: Boolean,
    onAdd: (String) -> Unit,
    onEdit: (String) -> Unit,
    onUpdate: (CategoryEntity) -> Unit,
    onMove: (CategoryEntity, Int) -> Unit
) {
    var type by rememberSaveable { mutableStateOf(LedgerType.EXPENSE) }
    var confirmArchive by remember { mutableStateOf<CategoryEntity?>(null) }
    val candidates = categories.filter { it.type == type && it.isArchived == archived }
    val roots = candidates.filter { it.parentId == null }.sortedBy { it.sortOrder }
    val rootIds = roots.map { it.id }.toSet()
    val visible = roots.flatMap { parent ->
        listOf(parent) + candidates.filter { it.parentId == parent.id }.sortedBy { it.sortOrder }
    } + candidates.filter { it.parentId != null && it.parentId !in rootIds }
        .sortedBy { it.sortOrder }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(if (archived) tr("Archived categories", "Danh mục đã lưu trữ")
                else tr("Categories", "Danh mục"),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(type == LedgerType.EXPENSE, onClick = { type = LedgerType.EXPENSE },
                    label = { Text(tr("Expense", "Chi tiêu")) })
                FilterChip(type == LedgerType.INCOME, onClick = { type = LedgerType.INCOME },
                    label = { Text(tr("Income", "Thu nhập")) })
            }
        }
        if (visible.isEmpty()) item {
            EmptyMessage(tr("No categories", "Chưa có danh mục"),
                tr("Add one to organize transactions.", "Thêm danh mục để quản lý giao dịch."))
        }
        items(visible, key = { it.id }) { category ->
            var menuOpen by remember { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Row(Modifier.padding(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    if (category.parentId != null) Spacer(Modifier.padding(start = 12.dp))
                    FinanceIcon(category.icon, category.color)
                    Text(categoryName(category), modifier = Modifier.weight(1f).padding(start = 9.dp),
                        style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = tr("Actions", "Tùy chọn"))
                        }
                        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (!archived) DropdownMenuItem(
                                text = { Text(tr("Edit", "Sửa")) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = { menuOpen = false; onEdit(category.id) }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Move up", "Lên")) },
                                leadingIcon = { Icon(Icons.Default.ArrowUpward, contentDescription = null) },
                                onClick = { menuOpen = false; onMove(category, -1) }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Move down", "Xuống")) },
                                leadingIcon = { Icon(Icons.Default.ArrowDownward, contentDescription = null) },
                                onClick = { menuOpen = false; onMove(category, 1) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (archived) tr("Restore", "Khôi phục") else tr("Archive", "Lưu trữ")) },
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
                Text(tr("Add category", "Thêm danh mục"), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
    confirmArchive?.let { category ->
        AlertDialog(
            onDismissRequest = { confirmArchive = null },
            title = { Text(tr("Archive category?", "Lưu trữ danh mục?")) },
            text = { Text(tr("Past transactions will retain this category.", "Giao dịch cũ vẫn giữ danh mục này.")) },
            confirmButton = { Button(onClick = {
                onUpdate(category.copy(isArchived = true)); confirmArchive = null
            }) { Text(tr("Archive", "Lưu trữ")) } },
            dismissButton = { OutlinedButton(onClick = { confirmArchive = null }) { Text(tr("Cancel", "Hủy")) } }
        )
    }
}

@Composable
fun CategoryForm(
    existing: CategoryEntity?,
    initialType: String,
    categories: List<CategoryEntity>,
    onSave: (CategoryEntity) -> Unit,
    onBack: () -> Unit
) {
    val existingName = categoryName(existing)
    var name by rememberSaveable(existing?.id) { mutableStateOf(if (existing == null) "" else existingName) }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: initialType) }
    var parentId by rememberSaveable(existing?.id) { mutableStateOf(existing?.parentId) }
    var icon by rememberSaveable(existing?.id) { mutableStateOf(existing?.icon ?: "more") }
    var color by rememberSaveable(existing?.id) { mutableStateOf(existing?.color ?: colors[0]) }
    var error by remember { mutableStateOf(false) }
    val parents = categories.filter {
        it.type == type && it.parentId == null && !it.isArchived && it.id != existing?.id
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (existing == null) tr("New category", "Danh mục mới") else tr("Edit category", "Sửa danh mục"),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { name = it }, label = { Text(tr("Category name", "Tên danh mục")) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(type == LedgerType.EXPENSE, onClick = { type = LedgerType.EXPENSE; parentId = null },
                label = { Text(tr("Expense", "Chi tiêu")) })
            FilterChip(type == LedgerType.INCOME, onClick = { type = LedgerType.INCOME; parentId = null },
                label = { Text(tr("Income", "Thu nhập")) })
        }
        ChoiceField(tr("Parent category (optional)", "Danh mục cha (tùy chọn)"),
            categories.firstOrNull { it.id == parentId }, parents,
            { categoryName(it) }, { parentId = it.id })
        if (parentId != null) OutlinedButton(onClick = { parentId = null }) {
            Text(tr("No parent", "Không có danh mục cha"))
        }
        Text(tr("Icon", "Biểu tượng"), style = MaterialTheme.typography.labelMedium)
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(icons) { choice ->
                FilterChip(icon == choice, onClick = { icon = choice },
                    label = { androidx.compose.material3.Icon(
                        com.lieumanh.fintracking.ui.components.financeIcon(choice), contentDescription = choice
                    ) })
            }
        }
        Text(tr("Color", "Màu"), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            colors.forEach { swatch ->
                FilterChip(color == swatch, onClick = { color = swatch },
                    label = { Text("●", color = Color(swatch)) })
            }
        }
        if (error) Text(tr("Enter a category name.", "Nhập tên danh mục."),
            color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(tr("Cancel", "Hủy")) }
            Button(onClick = {
                if (name.isBlank()) error = true
                else {
                    val now = System.currentTimeMillis()
                    onSave(CategoryEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(), name = name.trim(), type = type,
                        parentId = parentId, icon = icon, color = color,
                        sortOrder = existing?.sortOrder ?: categories.size,
                        isArchived = existing?.isArchived ?: false,
                        systemKey = existing?.systemKey?.takeIf { name.trim() == existingName },
                        createdAt = existing?.createdAt ?: now, updatedAt = now
                    ))
                }
            }, modifier = Modifier.weight(1f)) { Text(tr("Save", "Lưu")) }
        }
    }
}
