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
import com.lieumanh.fintracking.domain.CategoryGroup
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.DayGroup
import com.lieumanh.fintracking.domain.TransactionHistory
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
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
    val categoryGroups: List<CategoryGroup> = emptyList()
) {
    val range: DateRange get() = filters.customRange ?: month
    val categoryId: String? get() = filters.categoryId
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
    private var calculation: Job? = null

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
        uncategorized: Boolean = false
    ) {
        this.transactions = transactions
        this.language = language
        this.uncategorized = uncategorized
        val current = _uiState.value
        val month = savedState.get<String>("month")?.let {
            CalendarPeriod.MONTH.containing(LocalDate.parse(it))
        } ?: current.month
        val custom = restoreRange() ?: initialRange?.takeUnless { savedState.contains("rangeStart") }
        val categoryId = if (savedState.contains("categoryId"))
            savedState.get<String>("categoryId")?.takeIf(String::isNotEmpty)
        else initialCategoryId
        recalculate(current.copy(
            ready = true, wallets = wallets, categories = categories,
            selectedWalletId = selectedWalletId, style = style, month = month,
            search = savedState.get<String>("search").orEmpty(),
            filters = TransactionFilters(savedState.get<String>("type") ?: initialType, categoryId, custom)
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
        val rows = transactions
        val localizedLanguage = language
        val onlyUncategorized = uncategorized
        _uiState.value = state.copy(calculating = true)
        calculation = (calculationScope ?: viewModelScope).launch {
            _uiState.value = withContext(background) {
                val zone = ZoneId.systemDefault()
                val categoryMap = state.categories.associateBy { it.id }
                val walletMap = state.wallets.associateBy { it.id }
                val filtered = TransactionHistory.filter(
                    rows, state.selectedWalletId, state.wallets.filter { it.includeInTotal }.map { it.id }.toSet(),
                    state.range, zone, categoryMap, walletMap, state.filters.type, state.categoryId,
                    onlyUncategorized, state.search.trim()
                ) { categoryDisplayName(it, localizedLanguage) }
                state.copy(
                    calculating = false, walletById = walletMap, categoryById = categoryMap,
                    rows = filtered, days = TransactionHistory.byDate(filtered, zone),
                    categoryGroups = TransactionHistory.byCategory(filtered)
                )
            }
        }
    }
}
