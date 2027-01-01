package com.lieumanh.fintracking

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lieumanh.fintracking.app.AppContainer
import com.lieumanh.fintracking.app.FinanceApp
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ReportData
import com.lieumanh.fintracking.domain.TransactionHistory
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.reports.ReportsContent
import com.lieumanh.fintracking.ui.reports.ReportsUiState
import com.lieumanh.fintracking.ui.theme.FinTheme
import com.lieumanh.fintracking.ui.transactions.TransactionDetails
import com.lieumanh.fintracking.ui.transactions.TransactionsContent
import com.lieumanh.fintracking.ui.transactions.TransactionsUiState
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionReportUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val zone = ZoneId.systemDefault()
    private val date = LocalDate.of(2026, 12, 30)
    private val month = CalendarPeriod.MONTH.containing(date)
    private val wallet = Wallet("bank", "Everyday bank", "BANK", "bank", 0xFF427CC7, 800, null,
        true, 0, false, 1, 1)
    private val food = Category("food", "Groceries", LedgerType.EXPENSE, null, "cart", 0xFF427CC7,
        0, false, null, 1, 1)
    private val row = Transaction("expense", LedgerType.EXPENSE, 200, wallet.id, null, food.id, "Weekly shop",
        date.atStartOfDay(zone).toInstant().toEpochMilli(), 1, 1)

    @Test fun walletMenuShowsSelectedOptionAndReturnsSelection() {
        show {
            var selection by remember { mutableStateOf<String?>(null) }
            WalletSelector(null, listOf(wallet), selection, { selection = it },
                Modifier.fillMaxWidth().padding(16.dp), includeTotal = true)
        }
        compose.onNodeWithText("Total Wallet").performClick()
        compose.onNode(hasText("Total Wallet") and isSelected()).assertIsDisplayed()
        compose.onNodeWithText(wallet.name).performClick()
        compose.onNodeWithText(wallet.name).assertIsDisplayed().performClick()
        compose.onNode(hasText(wallet.name) and isSelected()).assertIsDisplayed()
    }

    @Test fun transactionListWalletAndMonthControlsPreserveRowNavigation() {
        var openedId: String? = null
        show {
            var selectedWalletId by remember { mutableStateOf<String?>(null) }
            var selectedMonth by remember { mutableStateOf(month) }
            val visibleRows = if (selectedMonth == month) listOf(row) else emptyList()
            TransactionsContent(
                state = TransactionsUiState(
                    ready = true, wallets = listOf(wallet), walletById = mapOf(wallet.id to wallet),
                    categoryById = mapOf(food.id to food), selectedWalletId = selectedWalletId,
                    month = selectedMonth, rows = visibleRows, days = TransactionHistory.byDate(visibleRows, zone)
                ),
                groupByCategory = false,
                onGroupingChange = {},
                onSelectWallet = { selectedWalletId = it },
                onOpen = { openedId = it },
                onShiftMonth = { selectedMonth = CalendarPeriod.MONTH.shift(selectedMonth, it) },
                onSearch = {},
                onFilters = {}
            )
        }
        compose.onNodeWithText("Total Wallet").performClick()
        compose.onNodeWithText(wallet.name).performClick()
        compose.onNodeWithText(wallet.name).assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous period").performClick()
        compose.onNodeWithText("Weekly shop", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Next period").performClick()
        compose.onNodeWithText("Weekly shop", substring = true).performClick()
        compose.runOnIdle { assertEquals(row.id, openedId) }
    }

    @Test fun searchCanBeClearedAndDismissedAndFiltersSurviveGrouping() {
        show {
            var categoryMode by remember { mutableStateOf(false) }
            var state by remember { mutableStateOf(TransactionsUiState(
                ready = true, wallets = listOf(wallet), categories = listOf(food),
                walletById = mapOf(wallet.id to wallet), categoryById = mapOf(food.id to food),
                month = month, rows = listOf(row), days = TransactionHistory.byDate(listOf(row), zone),
                categoryGroups = TransactionHistory.byCategory(listOf(row))
            )) }
            TransactionsContent(
                state, categoryMode, { categoryMode = it }, {}, {}, {},
                { state = state.copy(search = it) }, { state = state.copy(filters = it) }
            )
        }
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Weekly")
        compose.onNodeWithContentDescription("Clear search").performClick().assertDoesNotExist()
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.onNodeWithContentDescription("Filters").performClick()
        compose.onNodeWithText("All", ignoreCase = true).performClick()
        compose.onNodeWithText("Expense").performClick()
        compose.onNodeWithText("Apply").performClick()
        compose.onNodeWithContentDescription("Filters, active").assertIsDisplayed()
        compose.onNodeWithText("By category").performClick().assertIsSelected()
        compose.onNodeWithText("Expense · 1 transaction").assertIsDisplayed().performClick()
        compose.onNodeWithText("Weekly shop", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Filters, active").assertIsDisplayed()
    }

    @Test fun reportPeriodAndCategoryActionWorkAtIncreasedFontSize() {
        var selectedCategory: String? = null
        show(fontScale = 1.6f) {
            var period by remember { mutableStateOf(CalendarPeriod.MONTH) }
            var breakdownType by remember { mutableStateOf(LedgerType.EXPENSE) }
            val range: DateRange = period.containing(date)
            val data = remember(period) { ReportData.calculate(listOf(row), listOf(food), range, period, zone) }
            ReportsContent(
                ReportsUiState(ready = true, wallets = listOf(wallet), selectedWalletId = wallet.id,
                    period = period, range = range, currentBalance = 600, data = data, breakdownType = breakdownType),
                onSelectWallet = {}, onCategory = { selectedCategory = it.category?.id },
                onPeriod = { period = it }, onShift = {}, onRange = {}, onBreakdownType = { breakdownType = it }
            )
        }
        compose.onNodeWithText("Month").performClick()
        compose.onNodeWithText("Year").performClick()
        compose.onNodeWithText("2026").assertIsDisplayed()
        val incomeTab = hasText("Income") and hasClickAction()
        compose.onNode(hasScrollAction()).performScrollToNode(incomeTab)
        compose.onNode(incomeTab).performClick().assertIsSelected()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("No income in this period"))
        compose.onNodeWithText("No income in this period").assertIsDisplayed()
        val expenseTab = hasText("Expense") and hasClickAction()
        compose.onNode(hasScrollAction()).performScrollToNode(expenseTab)
        compose.onNode(expenseTab).performClick().assertIsSelected()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(food.name))
        compose.onNodeWithText(food.name).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(food.id, selectedCategory) }
    }

    @Test fun reportTrendArrowsShowTheSelectedIntervalsExactAmount() {
        val day = DateRange(date, date)
        val data = ReportData.calculate(listOf(row), listOf(food), day, CalendarPeriod.DAY, zone)
        show {
            ReportsContent(
                ReportsUiState(ready = true, range = day, period = CalendarPeriod.DAY, data = data),
                onSelectWallet = {}, onCategory = {}, onPeriod = {}, onShift = {},
                onRange = {}, onBreakdownType = {}
            )
        }
        val amount = money(row.amount, "SYMBOL", Locale.US)
        val next = hasContentDescription("Next interval")
        compose.onNode(hasScrollAction()).performScrollToNode(next)
        compose.onNode(next).performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Expense · $amount"))
        compose.onNodeWithText("Expense · $amount").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(next)
        compose.onNode(next).performClick()
        compose.onNodeWithText("Expense · $amount").assertDoesNotExist()
    }

    @Test fun reportCategoryOpensScopedHistoryAndBackRestoresPeriod() {
        val today = LocalDate.now()
        val settings = AppSettings(language = "EN", lastWalletId = wallet.id)
        val data = AppUiState(
            listOf(wallet), listOf(food),
            listOf(row.copy(transactionDate = DateRange(today, today).fromMillis())),
            settings, ready = true
        )
        val container = AppContainer(compose.activity.application)
        show {
            FinanceApp(data, viewModel(factory = container.mainViewModelFactory),
                viewModel(factory = container.reportExportViewModelFactory))
        }
        compose.onNodeWithText("Reports").performClick()
        compose.onNodeWithText("Month").performClick()
        compose.onNodeWithText("Day").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(food.name))
        compose.onNodeWithText(food.name).performClick()
        compose.onNodeWithText(wallet.name).assertIsDisplayed()
        compose.onNodeWithText("Weekly shop", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Day"))
        compose.onNodeWithText("Day").assertIsDisplayed()
    }

    @Test fun vietnameseTransactionControlsFitAtIncreasedFontSize() {
        show(fontScale = 1.6f, language = "VI") {
            val state = TransactionsUiState(ready = true, month = month, wallets = listOf(wallet))
            TransactionsContent(state, false, {}, {}, {}, {}, {}, {})
        }
        compose.onNodeWithText("Tổng ví").assertIsDisplayed()
        compose.onNodeWithText("Theo ngày").assertIsDisplayed()
        compose.onNodeWithText("Theo danh mục").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tìm kiếm").assertIsDisplayed()
    }

    @Test fun expenseDetailsExposeActionsAndConfirmDeletion() {
        val actions = mutableListOf<String>()
        show {
            TransactionDetails(
                transaction = row,
                wallets = listOf(wallet),
                categories = listOf(food),
                currencyStyle = "SYMBOL",
                onEdit = { actions += "edit" },
                onDuplicate = { actions += "duplicate" },
                onDelete = { actions += "delete" },
                onBack = { actions += "back" },
            )
        }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Payment account").assertIsDisplayed()
        compose.onNodeWithText("Edit").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Duplicate").assertIsDisplayed().performClick()
        compose.onNodeWithText("Delete").performScrollTo().performClick()
        compose.onNodeWithText("Delete transaction?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(listOf("back", "edit", "duplicate"), actions) }
        compose.onNodeWithText("Delete").performClick()
        compose.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals(listOf("back", "edit", "duplicate", "delete"), actions) }
    }

    @Test fun transferDetailsWithLargeVietnameseTextKeepBothWalletsAndActionsReachable() {
        val destination = wallet.copy(id = "cash", name = "Tiền mặt")
        val transfer = row.copy(
            type = LedgerType.TRANSFER,
            destinationWalletId = destination.id,
            categoryId = null,
            note = List(18) { "Ghi chú dài cho giao dịch chuyển tiền." }.joinToString(" "),
        )
        show(fontScale = 1.6f, language = "VI", theme = "DARK") {
            TransactionDetails(
                transaction = transfer,
                wallets = listOf(wallet, destination),
                categories = emptyList(),
                currencyStyle = "CODE",
                onEdit = {},
                onDuplicate = {},
                onDelete = {},
                onBack = {},
            )
        }
        compose.onNodeWithText("Từ ví").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Đến ví").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Tiền mặt").assertIsDisplayed()
        compose.onNodeWithText("Xóa").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Nhân bản").assertDoesNotExist()
    }

    private fun show(
        fontScale: Float = 1f,
        language: String = "EN",
        theme: String = "SYSTEM",
        body: @Composable () -> Unit,
    ) {
        compose.runOnUiThread {
            compose.activity.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                    FinTheme(AppSettings(language = language, theme = theme), content = body)
                }
            }
        }
    }
}
