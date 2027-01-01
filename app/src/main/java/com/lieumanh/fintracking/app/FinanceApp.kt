package com.lieumanh.fintracking.app

import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.app.quick.QuickNotifications
import com.lieumanh.fintracking.app.quick.QuickTransactionRequest
import com.lieumanh.fintracking.domain.model.selectedQuickWallets
import com.lieumanh.fintracking.ui.settings.QuickTransactionSettings
import com.lieumanh.fintracking.ui.settings.QuickWalletPicker
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lieumanh.fintracking.ui.review.AiReviewScreen
import com.lieumanh.fintracking.ui.insights.InsightsScreen
import androidx.navigation.navArgument
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lieumanh.fintracking.ui.categories.CategoriesScreen
import com.lieumanh.fintracking.ui.categories.CategoryForm
import com.lieumanh.fintracking.ui.reports.ReportsScreen
import com.lieumanh.fintracking.ui.reports.ReportExportHost
import com.lieumanh.fintracking.ui.reports.ReportExportViewModel
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.settings.MoreScreen
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.transactions.TransactionDetails
import com.lieumanh.fintracking.ui.transactions.TransactionForm
import com.lieumanh.fintracking.ui.transactions.TransactionsScreen
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.ui.transactions.ReportHistory
import com.lieumanh.fintracking.ui.wallets.WalletForm
import com.lieumanh.fintracking.ui.wallets.WalletsScreen
import java.time.LocalDate
import com.lieumanh.fintracking.AppUiState
import com.lieumanh.fintracking.MainViewModel

private const val TRANSACTION_FORM = "form/{id}?quickWallet={quickWallet}&orderItem={orderItem}"
private const val DUPLICATE_FORM = "duplicate/{id}"
private const val CATEGORY_RESULT = "createdCategory"

@Composable
private fun BottomBarLabel(label: String) {
    Text(
        text = label,
        modifier = Modifier.padding(horizontal = 4.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 10.sp,
            maxFontSize = LocalTextStyle.current.fontSize,
            stepSize = 0.5.sp
        )
    )
}

@Composable
internal fun FinanceApp(
    state: AppUiState,
    model: MainViewModel,
    reportExport: ReportExportViewModel,
    aiReviewFactory: ViewModelProvider.Factory? = null,
    notifications: QuickNotifications? = null,
    quickRequest: QuickTransactionRequest? = null,
    onQuickConsumed: () -> Unit = {},
    insightsFactory: ViewModelProvider.Factory? = null
) {
    val locale = appLocale()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "transactions"
    val bottomRoutes = listOf("transactions", "reports", "wallets", "more")
    val showBottom = state.ready && route in bottomRoutes
    val snackbar = remember { SnackbarHostState() }
    var restoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val backupSuccess = tr(R.string.app_backup_created)
    val restoreSuccess = tr(R.string.app_backup_restored)
    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) model.export(uri) { model.showMessage(backupSuccess) } }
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
    val quickWallets = remember(state.wallets, state.settings.quickWalletIds, state.settings.quickEnabled) {
        if (state.settings.quickEnabled) selectedQuickWallets(state.wallets, state.settings.quickWalletIds)
        else emptyList()
    }
    val unavailable = tr(R.string.quick_wallet_unavailable)
    var draftRoute by remember { mutableStateOf<String?>(null) }

    fun openQuick(request: QuickTransactionRequest.Add, discardRoute: String? = null) {
        val wallet = quickWallets.firstOrNull { it.id == request.walletId }
        if (request.walletId != null && wallet == null) model.showMessage(unavailable)
        val destination = wallet?.let { "form/new?quickWallet=" + Uri.encode(it.id) } ?: "quickWallets"
        nav.navigate(destination) {
            val popRoute = discardRoute ?: "quickWallets".takeIf { route == it && wallet != null }
            if (popRoute != null) popUpTo(popRoute) { inclusive = true }
            launchSingleTop = true
        }
        draftRoute = null
        onQuickConsumed()
    }

    LaunchedEffect(quickRequest, state.ready, backStack) {
        val request = quickRequest ?: return@LaunchedEffect
        if (!state.ready || backStack == null) return@LaunchedEffect
        if (request == QuickTransactionRequest.Manage) {
            draftRoute = null
            nav.navigate("quickSettings") { launchSingleTop = true }
            onQuickConsumed()
            return@LaunchedEffect
        }
        if (request !is QuickTransactionRequest.Add || draftRoute != null) return@LaunchedEffect
        if (route == TRANSACTION_FORM && request.walletId != null &&
            backStack?.arguments?.getString("quickWallet") == request.walletId) {
            onQuickConsumed()
            return@LaunchedEffect
        }
        val existingForm = listOf(TRANSACTION_FORM, DUPLICATE_FORM).firstOrNull {
            runCatching { nav.getBackStackEntry(it) }.isSuccess
        }
        if (existingForm == null) openQuick(request)
        else draftRoute = existingForm
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showBottom) NavigationBar {
                val items = listOf(
                    Triple("transactions", Icons.AutoMirrored.Filled.ReceiptLong, tr(R.string.app_transactions)),
                    Triple("reports", Icons.Default.Assessment, tr(R.string.app_reports)),
                    Triple("wallets", Icons.Default.AccountBalanceWallet, tr(R.string.app_wallets)),
                    Triple("more", Icons.Default.MoreHoriz, tr(R.string.app_more))
                )
                items.forEachIndexed { index, (destination, icon, label) ->
                    if (index == 2) Box(
                        modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                        contentAlignment = Alignment.Center
                    ) {
                        FilledIconButton(onClick = { nav.navigate("form/new") }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Add, contentDescription = tr(R.string.app_add_transaction))
                        }
                    }
                    NavigationBarItem(
                        selected = route == destination,
                        onClick = { openBottom(destination) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { BottomBarLabel(label) }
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
                    state.settings.lastWalletId, state.settings.currencyStyle,
                    state.settings.groupTransactionsByCategory, model::setTransactionGrouping,
                    model::selectWallet, { nav.navigate("detail/$it") },
                    onOpenOrder = { id -> nav.navigate("form/" + Uri.encode(id)) },
                    onOpenOrderItem = { id, item ->
                        nav.navigate("form/" + Uri.encode(id) + "?orderItem=" + Uri.encode(item))
                    }
                )
            }
            composable(
                "history/{type}/{start}/{end}?category={category}&wallet={wallet}&period={period}",
                arguments = listOf("category", "wallet", "period").map { name ->
                    navArgument(name) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                }
            ) { entry ->
                val args = requireNotNull(entry.arguments)
                val range = DateRange(
                    LocalDate.parse(requireNotNull(args.getString("start"))),
                    LocalDate.parse(requireNotNull(args.getString("end")))
                )
                TransactionsScreen(
                    state.wallets, state.categories, state.transactions,
                    args.getString("wallet"), state.settings.currencyStyle,
                    false, {}, {}, { nav.navigate("detail/$it") },
                    history = ReportHistory(
                        range, requireNotNull(args.getString("type")), args.getString("category"),
                        CalendarPeriod.entries.firstOrNull { it.name == args.getString("period") } ?: CalendarPeriod.CUSTOM
                    ),
                    onOpenOrder = { id -> nav.navigate("form/" + Uri.encode(id)) },
                    onOpenOrderItem = { id, item ->
                        nav.navigate("form/" + Uri.encode(id) + "?orderItem=" + Uri.encode(item))
                    },
                    onBack = { nav.popBackStack() },
                    onAddReportExpense = {
                        val wallet = args.getString("wallet")
                        nav.navigate(wallet?.let { "form/new?quickWallet=" + Uri.encode(it) } ?: "form/new")
                    }
                )
            }
            composable("reports") {
                ReportsScreen(
                    state.wallets, state.categories, state.transactions,
                    state.settings.lastWalletId, state.settings.currencyStyle,
                    model::selectWallet, { id, type, range, wallet, period ->
                        val query = listOfNotNull(
                            id?.let { "category=" + Uri.encode(it) },
                            wallet?.let { "wallet=" + Uri.encode(it) },
                            "period=" + period.name
                        ).joinToString("&")
                        val path = "history/$type/${range.start}/${range.endInclusive}"
                        nav.navigate(path + "?" + query)
                    },
                    onExport = { reportExport.open(it, locale) },
                    onAiReview = aiReviewFactory?.let { { nav.navigate("aiReview") } },
                    onInsights = insightsFactory?.let { { nav.navigate("insights") } }
                )
            }
            composable("insights") {
                if (insightsFactory != null) InsightsScreen(
                    viewModel(factory = insightsFactory), state.settings.currencyStyle,
                    onBack = { nav.popBackStack() },
                    onEditTransaction = { id -> nav.navigate("form/" + Uri.encode(id)) }
                )
            }
            composable("aiReview") {
                if (aiReviewFactory != null) AiReviewScreen(
                    viewModel(factory = aiReviewFactory), state.wallets, state.categories,
                    state.transactions, state.settings.lastWalletId, state.settings.currencyStyle,
                    onBack = { nav.popBackStack() }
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
                    { chooseBackup.launch(arrayOf("application/json", "text/plain")) },
                    onQuickSettings = { nav.navigate("quickSettings") }
                )
            }
            composable("quickSettings") {
                if (notifications != null) QuickTransactionSettings(
                    state.settings, state.wallets, notifications, model::setQuickEnabled,
                    model::setQuickWallet, model::moveQuickWallet
                )
            }
            composable("quickWallets") {
                QuickWalletPicker(quickWallets) { openQuick(QuickTransactionRequest.Add(it)) }
            }
            composable("categories") {
                CategoriesScreen(
                    state.categories, false,
                    { nav.navigate("categoryForm/new/$it") },
                    { id -> nav.navigate("categoryForm/$id/EXPENSE") },
                    { model.saveCategory(it) }, model::moveCategory,
                    state.transactions, state.categorySetup, model::initializeCategories,
                    model::reorderCategories, model::deleteCategory,
                    onBack = { nav.popBackStack() }
                )
            }
            composable("archivedCategories") {
                CategoriesScreen(
                    state.categories, true,
                    { nav.navigate("categoryForm/new/$it") },
                    { id -> nav.navigate("categoryForm/$id/EXPENSE") },
                    { model.saveCategory(it) }, model::moveCategory,
                    state.transactions, state.categorySetup, model::initializeCategories,
                    model::reorderCategories, model::deleteCategory,
                    onBack = { nav.popBackStack() }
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
                    { value, selected, failed ->
                        model.saveWalletWithShortcut(value, selected, { nav.popBackStack() }, failed)
                    }, { nav.popBackStack() },
                    currencyStyle = state.settings.currencyStyle,
                    modifier = Modifier.consumeWindowInsets(padding),
                    shortcutSelected = wallet?.id?.let(state.settings.quickWalletIds::contains) == true,
                )
            }
            composable(
                "categoryForm/{id}/{type}?fromTransaction={fromTransaction}&orderParent={orderParent}",
                arguments = listOf(navArgument("fromTransaction") {
                    type = NavType.BoolType
                    defaultValue = false
                }, navArgument("orderParent") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) { entry ->
                val category = state.categories.firstOrNull { it.id == entry.arguments?.getString("id") }
                val fromTransaction = entry.arguments?.getBoolean("fromTransaction") == true
                CategoryForm(
                    category, entry.arguments?.getString("type") ?: "EXPENSE", state.categories,
                    { value, failed ->
                        model.saveCategory(value, done = {
                            if (fromTransaction) {
                                nav.previousBackStackEntry?.savedStateHandle?.set(CATEGORY_RESULT, value.id)
                            }
                            nav.popBackStack()
                        }, failed = failed)
                    },
                    { nav.popBackStack() }, lockType = fromTransaction,
                    initialParentId = entry.arguments?.getString("orderParent"),
                    modifier = Modifier.consumeWindowInsets(padding)
                )
            }
            composable(
                TRANSACTION_FORM,
                arguments = listOf("quickWallet", "orderItem").map { name ->
                    navArgument(name) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                }
            ) { entry ->
                val row = state.transactions.firstOrNull { it.id == entry.arguments?.getString("id") }
                val addedCategory by entry.savedStateHandle.getStateFlow<String?>(CATEGORY_RESULT, null)
                    .collectAsStateWithLifecycle()
                TransactionForm(
                    row, false, state.wallets, state.categories,
                    entry.arguments?.getString("quickWallet") ?: state.settings.lastWalletId,
                    { transaction, onFailure ->
                        model.saveTransaction(transaction, {
                            model.selectWallet(transaction.sourceWalletId ?: transaction.destinationWalletId)
                            nav.popBackStack()
                        }, onFailure)
                    },
                    { nav.navigate("walletForm/new") }, { nav.popBackStack() },
                    currencyStyle = state.settings.currencyStyle,
                    modifier = Modifier.consumeWindowInsets(padding),
                    onAddCategory = { nav.navigate("categoryForm/new/$it?fromTransaction=true") },
                    addedCategoryId = addedCategory,
                    onCategoryResultHandled = { entry.savedStateHandle.set<String?>(CATEGORY_RESULT, null) },
                    onSaveRemovingAllocations = { transaction, failed ->
                        model.saveTransactionRemovingAllocations(transaction, {
                            model.selectWallet(transaction.sourceWalletId ?: transaction.destinationWalletId)
                            nav.popBackStack()
                        }, failed)
                    },
                    initialOrderItemId = entry.arguments?.getString("orderItem"),
                    onAddOrderSubcategory = { id ->
                        nav.navigate("categoryForm/new/EXPENSE?fromTransaction=true&orderParent=" + Uri.encode(id))
                    }
                )
            }
            composable(DUPLICATE_FORM) { entry ->
                val row = state.transactions.firstOrNull { it.id == entry.arguments?.getString("id") }
                val addedCategory by entry.savedStateHandle.getStateFlow<String?>(CATEGORY_RESULT, null)
                    .collectAsStateWithLifecycle()
                TransactionForm(
                    row, true, state.wallets, state.categories, state.settings.lastWalletId,
                    { transaction, onFailure -> model.saveTransaction(transaction, {
                        nav.popBackStack()
                        nav.popBackStack()
                    }, onFailure) }, { nav.navigate("walletForm/new") }, { nav.popBackStack() },
                    currencyStyle = state.settings.currencyStyle,
                    modifier = Modifier.consumeWindowInsets(padding),
                    onAddCategory = { nav.navigate("categoryForm/new/$it?fromTransaction=true") },
                    addedCategoryId = addedCategory,
                    onCategoryResultHandled = { entry.savedStateHandle.set<String?>(CATEGORY_RESULT, null) }
                )
            }
            composable("detail/{id}") { entry ->
                val row = state.transactions.firstOrNull { it.id == entry.arguments?.getString("id") }
                if (row != null) TransactionDetails(
                    row, state.wallets, state.categories, state.settings.currencyStyle,
                    { nav.navigate("form/${row.id}") },
                    onDuplicate = { nav.navigate("duplicate/${row.id}") },
                    onDelete = { model.deleteTransaction(row) { nav.popBackStack() } },
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
    if (quickRequest is QuickTransactionRequest.Add && draftRoute != null) {
        val keepEditing = {
            draftRoute = null
            onQuickConsumed()
        }
        AlertDialog(
            onDismissRequest = keepEditing,
            title = { Text(tr(R.string.quick_draft_title)) },
            text = { Text(tr(R.string.quick_draft_message)) },
            confirmButton = {
                Button(onClick = { openQuick(quickRequest, draftRoute) }) {
                    Text(tr(R.string.quick_discard_draft))
                }
            },
            dismissButton = { OutlinedButton(onClick = keepEditing) { Text(tr(R.string.quick_keep_draft)) } }
        )
    }
    ReportExportHost(state.wallets, reportExport)
    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(tr(R.string.app_replace_all_local_data)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(tr(R.string.app_the_backup_will_replace_wallets_categories_transactions))
                    Text(tr(R.string.ai_backup_notice), Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { Button(onClick = {
                restoreUri = null
                model.restore(uri) { model.showMessage(restoreSuccess) }
            }) { Text(tr(R.string.app_restore)) } },
            dismissButton = { OutlinedButton(onClick = { restoreUri = null }) {
                Text(tr(R.string.app_cancel))
            } }
        )
    }
}
