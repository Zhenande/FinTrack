package com.lieumanh.fintracking.ui.categories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.ui.components.financeIcon
import com.lieumanh.fintracking.ui.theme.StitchTheme
import com.lieumanh.fintracking.ui.theme.tr

internal val categoryPanelShape = RoundedCornerShape(20.dp)
internal val categoryPageMargin = 20.dp

@Composable
internal fun CategoryLayout(
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    StitchTheme {
        Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth(),
                    content = content
                )
                if (actions != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.widthIn(max = 560.dp).fillMaxWidth()
                            .padding(horizontal = categoryPageMargin, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                }
            }
        }
    }
}

@Composable
internal fun CategoryHeader(
    title: String,
    onBack: () -> Unit,
    backEnabled: Boolean = true,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedIconButton(
            onClick = onBack,
            enabled = backEnabled,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = tr(R.string.app_back),
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        trailing()
    }
}

@Composable
internal fun CategoryTypeSelector(
    type: String,
    onSelect: (String) -> Unit,
    role: Role,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(scheme.surfaceContainerLow, CircleShape)
            .border(1.dp, scheme.outlineVariant, CircleShape).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(LedgerType.EXPENSE, LedgerType.INCOME).forEach { option ->
            val selected = option == type
            Box(
                Modifier.weight(1f).clip(CircleShape)
                    .background(if (selected) scheme.secondaryContainer else Color.Transparent)
                    .selectable(selected, enabled = enabled, role = role, onClick = { onSelect(option) })
                    .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    categoryTypeLabel(option),
                    color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun categoryTypeLabel(type: String): String =
    tr(if (type == LedgerType.INCOME) R.string.app_income else R.string.app_expense)

@Composable
internal fun CategoryIconBadge(icon: String, color: Long, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val accent = Color(color)
    Box(
        modifier.background(accent.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            financeIcon(icon),
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = lerp(accent, scheme.onSurface, 0.62f)
        )
    }
}
