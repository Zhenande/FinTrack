package com.lieumanh.fintracking.ui.components

import com.lieumanh.fintracking.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalDining
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.lieumanh.fintracking.ui.theme.ExpenseRed
import com.lieumanh.fintracking.ui.theme.TransferBlue
import com.lieumanh.fintracking.ui.theme.tr

fun financeIcon(name: String, fallback: ImageVector = Icons.Default.MoreHoriz): ImageVector = when (name) {
    "restaurant" -> Icons.Default.LocalDining
    "cart" -> Icons.Default.ShoppingCart
    "car" -> Icons.Default.DirectionsCar
    "bag" -> Icons.Default.ShoppingBag
    "home" -> Icons.Default.Home
    "bolt" -> Icons.Default.Bolt
    "health" -> Icons.Default.Favorite
    "family" -> Icons.Default.Favorite
    "movie" -> Icons.Default.Movie
    "school" -> Icons.Default.School
    "pet" -> Icons.Default.Pets
    "work" -> Icons.Default.Paid
    "payments" -> Icons.Default.Payments
    "savings" -> Icons.Default.Savings
    "gift" -> Icons.Default.Celebration
    "bank" -> Icons.Default.AccountBalance
    "credit" -> Icons.Default.CreditCard
    "wallet" -> Icons.Default.Wallet
    "transfer" -> Icons.Default.SwapHoriz
    "spark" -> Icons.Default.AutoAwesome
    "more" -> Icons.Default.MoreHoriz
    else -> fallback
}

@Composable
fun FinanceIcon(icon: String, color: Long, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(40.dp).background(Color(color).copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(financeIcon(icon), contentDescription = null, tint = Color(color), modifier = Modifier.size(21.dp))
    }
}

@Composable
fun MoneyText(
    amount: Long,
    style: String,
    kind: String,
    modifier: Modifier = Modifier,
    locale: Locale? = null
) {
    val color = when (kind) {
        "INCOME" -> MaterialTheme.colorScheme.primary
        "EXPENSE" -> ExpenseRed
        "TRANSFER" -> TransferBlue
        else -> MaterialTheme.colorScheme.onSurface
    }
    val prefix = if (kind == "INCOME") "+" else if (kind == "EXPENSE") "−" else ""
    val amountText = if (locale == null) moneyMagnitude(amount, style) else moneyMagnitude(amount, style, locale)
    Text(prefix + amountText, color = color,
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = modifier)
}

@Composable
fun SummaryCard(label: String, amount: Long, style: String, kind: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            MoneyText(amount, style, kind)
        }
    }
}

@Composable
fun <T> ChoiceField(
    label: String,
    selected: T?,
    options: List<T>,
    text: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    emptyLabel: String = tr(R.string.app_select)
) {
    AppDropdown(
        label = label,
        selected = selected,
        items = options,
        itemLabel = text,
        onSelect = onSelect,
        modifier = modifier,
        placeholder = emptyLabel
    )
}

@Composable
fun EmptyMessage(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(detail, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
