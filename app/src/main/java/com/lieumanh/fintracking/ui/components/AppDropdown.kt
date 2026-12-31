package com.lieumanh.fintracking.ui.components

import com.lieumanh.fintracking.R

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.ui.theme.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> AppDropdown(
    label: String?,
    selected: T?,
    items: List<T>,
    itemLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = tr(R.string.app_select),
    enabled: Boolean = true,
    itemEnabled: (T) -> Boolean = { true },
    itemContent: (@Composable (T) -> Unit)? = null,
    leadingIcon: (@Composable (T) -> Unit)? = null,
    maxMenuHeight: Dp = 300.dp,
    showSelection: Boolean = false,
    dividerAfter: (T) -> Boolean = { false }
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
        }
        ExposedDropdownMenuBox(
            expanded = expanded && enabled,
            onExpandedChange = { expanded = it && enabled },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = { expanded = !expanded },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = false)
            ) {
                if (selected != null && leadingIcon != null) {
                    leadingIcon(selected)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    selected?.let { itemLabel(it) } ?: placeholder,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            ExposedDropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = maxMenuHeight),
                matchAnchorWidth = true,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            if (itemContent != null) itemContent(item)
                            else Text(itemLabel(item), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        leadingIcon = leadingIcon?.let { icon -> { icon(item) } },
                        trailingIcon = if (showSelection && selected == item) {{
                            Icon(Icons.Default.Check, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                        }} else null,
                        modifier = if (showSelection) Modifier.semantics { this.selected = selected == item }
                            else Modifier,
                        contentPadding = if (showSelection) PaddingValues(horizontal = 12.dp)
                            else androidx.compose.material3.MenuDefaults.DropdownMenuItemContentPadding,
                        enabled = itemEnabled(item),
                        onClick = {
                            expanded = false
                            onSelect(item)
                        }
                    )
                    if (dividerAfter(item)) HorizontalDivider()
                }
            }
        }
    }
}
