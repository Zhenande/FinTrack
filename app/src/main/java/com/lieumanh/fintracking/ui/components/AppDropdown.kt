package com.lieumanh.fintracking.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.ui.theme.tr

private val menuShape = RoundedCornerShape(20.dp)
private val menuMaxHeight = 300.dp

internal data class InlineDropdownState(
    val expanded: Boolean,
    val onExpandedChange: (Boolean) -> Unit,
)

internal data class DropdownAction(
    val label: String,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> AppDropdown(
    label: String?,
    selected: T?,
    items: List<T>,
    itemLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = tr(R.string.app_select),
    enabled: Boolean = true,
    leadingIcon: (@Composable (T) -> Unit)? = null,
    supportingLabel: (@Composable (T) -> String?)? = null,
    inlineState: InlineDropdownState? = null,
    footerAction: DropdownAction? = null,
    trigger: (@Composable (Modifier, () -> Unit) -> Unit)? = null,
) {
    var popupExpanded by remember { mutableStateOf(false) }
    val expanded = enabled && (inlineState?.expanded ?: popupExpanded)
    val setExpanded: (Boolean) -> Unit = { open ->
        if (inlineState != null) inlineState.onExpandedChange(open && enabled)
        else popupExpanded = open && enabled
    }
    val dismiss = { setExpanded(false) }
    val triggerContent: @Composable (Modifier) -> Unit = { anchor ->
        val toggle = { setExpanded(!expanded) }
        if (trigger != null) trigger(anchor, toggle)
        else OutlinedButton(onClick = toggle, enabled = enabled, modifier = anchor) {
            if (selected != null && leadingIcon != null) {
                leadingIcon(selected)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                selected?.let { itemLabel(it) } ?: placeholder,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
        }
    }
    val options: @Composable () -> Unit = {
        items.forEachIndexed { index, item ->
            if (index > 0) DropdownDivider()
            DropdownOption(
                label = itemLabel(item),
                selected = selected == item,
                supportingLabel = supportingLabel?.invoke(item),
                leadingIcon = leadingIcon?.let { icon -> { icon(item) } },
                onClick = {
                    dismiss()
                    onSelect(item)
                },
            )
        }
        if (footerAction != null) {
            if (items.isNotEmpty()) DropdownDivider()
            DropdownActionOption(footerAction, dismiss)
        }
    }
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
        }
        if (inlineState != null) {
            BackHandler(enabled = expanded, onBack = dismiss)
            triggerContent(Modifier.fillMaxWidth())
            if (expanded) {
                Box(
                    Modifier.fillMaxWidth()
                        .background(colors.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Surface(
                        shape = menuShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                        shadowElevation = 2.dp,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = menuMaxHeight)
                                .selectableGroup().verticalScroll(rememberScrollState()),
                        ) { options() }
                    }
                }
            }
        } else {
            ExposedDropdownMenuBox(expanded, setExpanded, Modifier.fillMaxWidth()) {
                triggerContent(
                    Modifier.fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = false),
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = dismiss,
                    modifier = Modifier.heightIn(max = menuMaxHeight).selectableGroup(),
                    shape = menuShape,
                    containerColor = colors.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, colors.outline),
                ) { options() }
            }
        }
    }
}

@Composable
internal fun AppDropdownActionMenu(
    actions: List<DropdownAction>,
    trigger: @Composable (open: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val dismiss = { expanded = false }
    val colors = MaterialTheme.colorScheme
    Box {
        trigger { expanded = true }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = dismiss,
            modifier = Modifier.heightIn(max = menuMaxHeight),
            shape = menuShape,
            containerColor = colors.surface,
            tonalElevation = 0.dp,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            actions.forEachIndexed { index, action ->
                if (index > 0) DropdownDivider()
                DropdownActionOption(action, dismiss)
            }
        }
    }
}

@Composable
private fun DropdownActionOption(action: DropdownAction, dismiss: () -> Unit) {
    DropdownOption(
        label = action.label,
        leadingIcon = action.icon?.let { icon ->
            { Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) }
        },
        onClick = {
            dismiss()
            action.onClick()
        },
    )
}

@Composable
private fun DropdownOption(
    label: String,
    onClick: () -> Unit,
    selected: Boolean? = null,
    supportingLabel: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = {
            Column {
                Text(
                    label, style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (supportingLabel != null) {
                    Text(
                        supportingLabel, style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        },
        onClick = onClick,
        modifier = Modifier
            .background(if (selected == true) colors.secondaryContainer.copy(alpha = 0.35f) else Color.Transparent)
            .then(if (selected == null) Modifier else Modifier.semantics { this.selected = selected }),
        leadingIcon = leadingIcon?.let { icon ->
            {
                Box(
                    Modifier.size(36.dp).background(
                        if (selected == true) colors.secondaryContainer else colors.surfaceVariant,
                        RoundedCornerShape(14.dp),
                    ),
                    contentAlignment = Alignment.Center,
                ) { icon() }
            }
        },
        trailingIcon = if (selected == true) {
            { Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = colors.primary) }
        } else null,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun DropdownDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}
