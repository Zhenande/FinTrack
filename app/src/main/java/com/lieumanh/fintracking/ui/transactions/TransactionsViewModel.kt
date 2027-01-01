package com.lieumanh.fintracking.ui.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.CategoryExpenseReport
import com.lieumanh.fintracking.domain.CategoryExpenseSelection
import com.lieumanh.fintracking.domain.CategoryGroup
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.DayGroup
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.TransactionHistory
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.model.supportsCombinedOrders
import com.lieumanh.fintracking.ui.formatting.categoryDisplayName
import java.time.LocalDate
import java.time.ZoneId

data class TransactionFilters(
    val type: String = "ALL",
    val categoryId: String? = null,
    val customRange: DateRange? = null
) {
    val active: Boolean get() = type != "ALL" || categoryId != null || customRange != null
}

data class TransactionsUiState(
    val ready: Boolean = false,
    val calculating: Boolean = false,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val walletById: Map<String, Wallet> = emptyMap(),
    val categoryById: Map<String, Category> = emptyMap(),
    val selectedWalletId: String? = null,
    val style: String = "SYMBOL",
    val month: DateRange = CalendarPeriod.MONTH.containing(LocalDate.now()),
    val filters: TransactionFilters = TransactionFilters(),
    val search: String = "",
    val rows: List<Transaction> = emptyList(),
    val days: List<DayGroup> = emptyList(),
    val categoryGroups: List<CategoryGroup> = emptyList(),
    val expenseReport: CategoryExpenseReport? = null,
    val selectedSubcategoryKey: String? = null,
    val reportSelection: CategoryExpenseSelection? = null,
    val pendingOrders: List<Transaction> = emptyList(),
    val pendingAmount: java.math.BigInteger = java.math.BigInteger.ZERO,
) {
    val range: DateRange get() = filters.customRange ?: month
    val categoryId: String? get() = filters.categoryId
}

internal fun shiftReportRange(range: DateRange, period: CalendarPeriod, direction: Long): DateRange {
    if (period != CalendarPeriod.CUSTOM) return period.shift(range, direction)
    val days = range.endInclusive.toEpochDay() - range.start.toEpochDay() + 1
    return DateRange(range.start.plusDays(days * direction), range.endInclusive.plusDays(days * direction))
}

class TransactionsViewModel(
    private val savedState: SavedStateHandle,
    private val background: CoroutineDispatcher,
    private val calculationScope: CoroutineScope?
) : ViewModel() {
    constructor(savedState: SavedStateHandle) : this(savedState, Dispatchers.Default, null)

    private val _uiState = MutableStateFlow(TransactionsUiState())
    val uiState = _uiState.asStateFlow()
    private var transactions: List<Transaction> = emptyList()
    private var language: String = "EN"
    private var uncategorized = false
    private var reportRange: DateRange? = null
    private var calculation: Job? = null
    private var selectionCalculation: Job? = null

    fun setSources(
        wallets: List<Wallet>,
        categories: List<Category>,
        transactions: List<Transaction>,
        selectedWalletId: String?,
        style: String,
        language: String,
        initialCategoryId: String?,
        initialRange: DateRange?,
        initialType: String = "ALL",
        uncategorized: Boolean = false,
        isReportHistory: Boolean = false
    ) {
        this.transactions = transactions
        this.language = language
        this.uncategorized = uncategorized
        if (reportRange != null && reportRange != initialRange) {
            savedState.remove<String>("rangeStart")
            savedState.remove<String>("rangeEnd")
        }
        reportRange = initialRange.takeIf { isReportHistory }
        val current = _uiState.value
        val month = savedState.get<String>("month")?.let {
            CalendarPeriod.MONTH.containing(LocalDate.parse(it))
        } ?: current.month
        val custom = restoreRange() ?: initialRange?.takeUnless { savedState.contains("rangeStart") }
        val categoryId = when {
            isReportHistory -> initialCategoryId
            savedState.contains("categoryId") -> savedState.get<String>("categoryId")?.takeIf(String::isNotEmpty)
            else -> initialCategoryId
        }
        val type = if (isReportHistory) initialType else savedState.get<String>("type") ?: initialType
        recalculate(current.copy(
            ready = true, wallets = wallets, categories = categories,
            selectedWalletId = selectedWalletId, style = style, month = month,
            search = savedState.get<String>("search").orEmpty(),
            filters = TransactionFilters(type, categoryId, custom)
        ))
    }

    fun shiftMonth(direction: Long) {
        val state = _uiState.value
        val month = CalendarPeriod.MONTH.shift(
            CalendarPeriod.MONTH.containing(state.range.start), direction
        )
        savedState["month"] = month.start.toString()
        applyFilters(state.filters.copy(customRange = null), month)
    }

    fun shiftReportPeriod(period: CalendarPeriod, direction: Long) {
        val state = _uiState.value
        val next = shiftReportRange(state.range, period, direction)
        applyFilters(state.filters.copy(customRange = next))
    }

    fun selectSubcategory(key: String?) {
        val state = _uiState.value
        if (state.calculating) return
        val slice = state.expenseReport?.slices?.firstOrNull { it.key == key && key != state.selectedSubcategoryKey }
        selectionCalculation?.cancel()
        _uiState.value = state.copy(selectedSubcategoryKey = slice?.key, reportSelection = null)
        if (slice != null) {
            selectionCalculation = (calculationScope ?: viewModelScope).launch {
                val selection = withContext(background) { slice.selection(ZoneId.systemDefault()) }
                _uiState.value = _uiState.value.copy(reportSelection = selection)
            }
        }
    }

    fun applyFilters(value: TransactionFilters) = applyFilters(value, _uiState.value.month)

    private fun applyFilters(value: TransactionFilters, month: DateRange) {
        savedState["type"] = value.type
        savedState["categoryId"] = value.categoryId.orEmpty()
        savedState["rangeStart"] = value.customRange?.start?.toString().orEmpty()
        savedState["rangeEnd"] = value.customRange?.endInclusive?.toString().orEmpty()
        recalculate(_uiState.value.copy(filters = value, month = month))
    }

    fun setSearch(value: String) {
        if (_uiState.value.search == value) return
        savedState["search"] = value
        recalculate(_uiState.value.copy(search = value))
    }

    private fun restoreRange(): DateRange? {
        val start = savedState.get<String>("rangeStart")?.takeIf(String::isNotEmpty) ?: return null
        val end = savedState.get<String>("rangeEnd")?.takeIf(String::isNotEmpty) ?: return null
        return DateRange(LocalDate.parse(start), LocalDate.parse(end))
    }

    private fun recalculate(state: TransactionsUiState) {
        calculation?.cancel()
        selectionCalculation?.cancel()
        val previous = _uiState.value
        val selectedKey = previous.selectedSubcategoryKey.takeIf {
            previous.range == state.range && previous.selectedWalletId == state.selectedWalletId &&
                previous.categoryId == state.categoryId && previous.filters.type == state.filters.type
        }
        val rows = transactions
        val localizedLanguage = language
        val onlyUncategorized = uncategorized
        val isReportHistory = reportRange != null
        _uiState.value = state.copy(calculating = true)
        calculation = (calculationScope ?: viewModelScope).launch {
            _uiState.value = withContext(background) {
                val zone = ZoneId.systemDefault()
                val categoryMap = state.categories.associateBy { it.id }
                val walletMap = state.wallets.associateBy { it.id }
                val included = state.wallets.filter { it.includeInTotal }.mapTo(HashSet()) { it.id }
                val filtered = TransactionHistory.filter(
                    rows, state.selectedWalletId, included,
                    state.range, zone, categoryMap, walletMap, state.filters.type, state.categoryId,
                    onlyUncategorized, state.search.trim()
                ) { categoryDisplayName(it, localizedLanguage) }
                val pending = FinanceMath.filtered(rows, state.selectedWalletId, included,
                    state.range.fromMillis(zone), state.range.toExclusiveMillis(zone))
                    .mapNotNull { row ->
                        row.combinedOrder?.allocation(row.amount)?.takeIf { it.needsAllocation }?.let { row to it.remaining }
                    }
                val expenseReport = if (state.filters.type == LedgerType.EXPENSE &&
                    isReportHistory && categoryMap[state.categoryId]?.parentId == null
                ) {
                    CategoryExpenseReport.calculate(filtered, state.categoryId, categoryMap)
                } else null
                val selected = expenseReport?.slices?.firstOrNull { it.key == selectedKey }
                state.copy(
                    expenseReport = expenseReport, selectedSubcategoryKey = selected?.key,
                    reportSelection = selected?.selection(zone),
                    pendingOrders = pending.map { it.first },
                    pendingAmount = pending.fold(java.math.BigInteger.ZERO) { sum, (_, remaining) -> sum + remaining },
                    calculating = false, walletById = walletMap, categoryById = categoryMap,
                    rows = filtered, days = TransactionHistory.byDate(filtered, zone),
                    categoryGroups = TransactionHistory.byCategory(
                        filtered, state.categories.firstOrNull { it.supportsCombinedOrders }, categoryMap
                    )
                )
            }
        }
    }
}
