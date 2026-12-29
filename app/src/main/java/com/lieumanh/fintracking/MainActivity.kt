package com.lieumanh.fintracking

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lieumanh.fintracking.ui.categories.CategoriesScreen
import com.lieumanh.fintracking.ui.categories.CategoryForm
import com.lieumanh.fintracking.ui.reports.ReportsScreen
import com.lieumanh.fintracking.ui.settings.MoreScreen
import com.lieumanh.fintracking.ui.theme.FinTheme
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.transactions.TransactionDetails
import com.lieumanh.fintracking.ui.transactions.TransactionForm
import com.lieumanh.fintracking.ui.transactions.TransactionsScreen
import com.lieumanh.fintracking.ui.components.DateRange
import com.lieumanh.fintracking.ui.wallets.WalletForm
import com.lieumanh.fintracking.ui.wallets.WalletsScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val model: MainViewModel = viewModel()
            val state by model.uiState.collectAsStateWithLifecycle()
            FinTheme(state.settings) {
                FinanceApp(state, model)
            }
        }
    }
}

@Composable
private fun FinanceApp(state: AppUiState, model: MainViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "transactions"
    val bottomRoutes = listOf("transactions", "reports", "wallets", "more")
    val showBottom = state.ready && (route in bottomRoutes || route.startsWith("history/"))
    val snackbar = remember { SnackbarHostState() }
    var restoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val backupSuccess = tr("Backup created", "Đã tạo bản sao lưu")
    val restoreSuccess = tr("Backup restored", "Đã khôi phục bản sao lưu")
    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) model.export(uri) { model.messages.tryEmit(backupSuccess) } }
    val chooseBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> restoreUri = uri }

    LaunchedEffect(model) {
        model.messages.collect { snackbar.showSnackbar(it) }
    }
    fun openBottom(destination: String) {
        nav.navigate(destination) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showBottom) NavigationBar {
                val items = listOf(
                    Triple("transactions", Icons.AutoMirrored.Filled.ReceiptLong, tr("Transactions", "Giao dịch")),
                    Triple("reports", Icons.Default.Assessment, tr("Reports", "Báo cáo")),
                    Triple("wallets", Icons.Default.AccountBalanceWallet, tr("Wallets", "Ví")),
                    Triple("more", Icons.Default.MoreHoriz, tr("More", "Thêm"))
                )
                items.forEachIndexed { index, (destination, icon, label) ->
                    if (index == 2) NavigationBarItem(
                        selected = false,
                        onClick = { nav.navigate("form/new") },
                        icon = {
                            Icon(Icons.Default.Add, contentDescription = tr("Add transaction", "Thêm giao dịch"),
                                tint = MaterialTheme.colorScheme.primary)
                        },
                        label = { Text(tr("Transaction", "Giao dịch")) },
                        alwaysShowLabel = true
                    )
                    NavigationBarItem(
                        selected = route == destination ||
                            (destination == "transactions" && route.startsWith("history/")),
                        onClick = { openBottom(destination) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        if (!state.ready) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else NavHost(
            navController = nav,
            startDestination = "transactions",
            modifier = Modifier.padding(padding)
        ) {
            composable("transactions") {
                TransactionsScreen(
                    state.wallets, state.categories, state.transactions,
                    state.settings.lastWalletId, null, state.settings.currencyStyle,
                    model::selectWallet, { nav.navigate("detail/$it") }
                )
            }
            composable("history/{categoryId}/{start}/{end}") { entry ->
                val start = LocalDate.parse(entry.arguments!!.getString("start"))
                val end = LocalDate.parse(entry.arguments!!.getString("end"))
                TransactionsScreen(
                    state.wallets, state.categories, state.transactions,
                    state.settings.lastWalletId, entry.arguments?.getString("categoryId"),
                    state.settings.currencyStyle, model::selectWallet,
                    { nav.navigate("detail/$it") },
                    DateRange(start, end)
                )
            }
            composable("reports") {
                ReportsScreen(
                    state.wallets, state.categories, state.transactions,
                    state.settings.lastWalletId, state.settings.currencyStyle,
                    model::selectWallet, { id, range -> nav.navigate("history/$id/${range.start}/${range.endInclusive}") }
                )
            }
            composable("wallets") {
                WalletsScreen(
                    state.wallets, state.transactions, state.settings.currencyStyle, false,
                    { nav.navigate("walletForm/new") }, { nav.navigate("walletForm/$it") },
                    { model.selectWallet(it); openBottom("transactions") },
                    { model.saveWallet(it) }, model::moveWallet
                )
            }
            composable("more") {
                MoreScreen(
                    state.settings, model::updateSettings,
                    { nav.navigate("categories") },
                    { nav.navigate("archivedWallets") },
                    { nav.navigate("archivedCategories") },
                    { createBackup.launch("fintracking-${LocalDate.now()}.json") },
                    { chooseBackup.launch(arrayOf("application/json", "text/plain")) }
                )
            }
            composable("categories") {
                CategoriesScreen(
                    state.categories, false,
                    { nav.navigate("categoryForm/new/$it") },
                    { id -> nav.navigate("categoryForm/$id/EXPENSE") },
                    { model.saveCategory(it) }, model::moveCategory
                )
            }
            composable("archivedCategories") {
                CategoriesScreen(
                    state.categories, true, {}, {},
                    { model.saveCategory(it) }, model::moveCategory
                )
            }
            composable("archivedWallets") {
                WalletsScreen(
                    state.wallets, state.transactions, state.settings.currencyStyle, true,
                    {}, {}, {}, { model.saveWallet(it) }, model::moveWallet
                )
            }
            composable("walletForm/{id}") { entry ->
                val wallet = state.wallets.firstOrNull { it.id == entry.arguments?.getString("id") }
                WalletForm(wallet, state.wallets.size,
                    { model.saveWallet(it) { nav.popBackStack() } }, { nav.popBackStack() })
            }
            composable("categoryForm/{id}/{type}") { entry ->
                val category = state.categories.firstOrNull { it.id == entry.arguments?.getString("id") }
                CategoryForm(category, entry.arguments?.getString("type") ?: "EXPENSE",
                    state.categories, { model.saveCategory(it) { nav.popBackStack() } },
                    { nav.popBackStack() })
            }
            composable("form/{id}") { entry ->
                val row = state.transactions.firstOrNull { it.id == entry.arguments?.getString("id") }
                TransactionForm(
                    row, false, state.wallets, state.categories, state.settings.lastWalletId,
                    { transaction, onFailure ->
                        model.saveTransaction(transaction, {
                            model.selectWallet(transaction.sourceWalletId ?: transaction.destinationWalletId)
                            nav.popBackStack()
                        }, onFailure)
                    },
                    { nav.navigate("walletForm/new") }, { nav.popBackStack() }
                )
            }
            composable("duplicate/{id}") { entry ->
                val row = state.transactions.firstOrNull { it.id == entry.arguments?.getString("id") }
                TransactionForm(
                    row, true, state.wallets, state.categories, state.settings.lastWalletId,
                    { transaction, onFailure -> model.saveTransaction(transaction, {
                        nav.popBackStack("transactions", false)
                    }, onFailure) }, { nav.navigate("walletForm/new") }, { nav.popBackStack() }
                )
            }
            composable("detail/{id}") { entry ->
                val row = state.transactions.firstOrNull { it.id == entry.arguments?.getString("id") }
                if (row != null) TransactionDetails(
                    row, state.wallets, state.categories, state.settings.currencyStyle,
                    { nav.navigate("form/${row.id}") },
                    { nav.navigate("duplicate/${row.id}") },
                    { model.deleteTransaction(row) { nav.popBackStack() } }
                )
            }
        }
    }
    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(tr("Replace all local data?", "Thay thế toàn bộ dữ liệu cục bộ?")) },
            text = { Text(tr(
                "The backup will replace wallets, categories, transactions and settings. This cannot be undone.",
                "Bản sao lưu sẽ thay thế ví, danh mục, giao dịch và cài đặt. Không thể hoàn tác."
            )) },
            confirmButton = { Button(onClick = {
                restoreUri = null
                model.restore(uri) { model.messages.tryEmit(restoreSuccess) }
            }) { Text(tr("Restore", "Khôi phục")) } },
            dismissButton = { OutlinedButton(onClick = { restoreUri = null }) {
                Text(tr("Cancel", "Hủy"))
            } }
        )
    }
}
