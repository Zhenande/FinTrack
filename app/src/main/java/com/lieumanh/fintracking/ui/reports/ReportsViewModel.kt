package com.lieumanh.fintracking.ui.reports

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
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.ReportData
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

data class ReportsUiState(
    val ready: Boolean = false,
    val calculating: Boolean = false,
    val wallets: List<Wallet> = emptyList(),
    val selectedWalletId: String? = null,
    val style: String = "SYMBOL",
    val range: DateRange = CalendarPeriod.MONTH.containing(LocalDate.now()),
    val period: CalendarPeriod = CalendarPeriod.MONTH,
    val breakdownType: String = LedgerType.EXPENSE,
    val currentBalance: Long = 0,
    val data: ReportData = ReportData()
) {
    val totals get() = data.totals
    val breakdown get() = if (breakdownType == LedgerType.EXPENSE) data.expenses else data.income
    val trend get() = data.trend
}

class ReportsViewModel(
    private val savedState: SavedStateHandle,
    private val background: CoroutineDispatcher,
    private val calculationScope: CoroutineScope?
) : ViewModel() {
    constructor(savedState: SavedStateHandle) : this(savedState, Dispatchers.Default, null)

    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState = _uiState.asStateFlow()
    private var categories: List<Category> = emptyList()
    private var transactions: List<Transaction> = emptyList()
    private var firstDayOfWeek = DayOfWeek.MONDAY
    private var calculation: Job? = null

    fun setSources(
        wallets: List<Wallet>,
        categories: List<Category>,
        transactions: List<Transaction>,
        selectedWalletId: String?,
        style: String,
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY
    ) {
        this.categories = categories
        this.transactions = transactions
        this.firstDayOfWeek = firstDayOfWeek
        val state = _uiState.value
        val start = savedState.get<String>("rangeStart")?.let(LocalDate::parse)
        val end = savedState.get<String>("rangeEnd")?.let(LocalDate::parse)
        val period = CalendarPeriod.entries.firstOrNull { it.name == savedState.get<String>("period") }
            ?: state.period
        val range = when {
            start == null || end == null -> state.range
            period == CalendarPeriod.WEEK -> period.containing(
                start.plusDays(3), firstDayOfWeek
            )
            else -> DateRange(start, end)
        }
        recalculate(state.copy(
            ready = true, wallets = wallets, selectedWalletId = selectedWalletId, style = style,
            period = period, range = range,
            breakdownType = savedState.get<String>("breakdownType") ?: state.breakdownType
        ))
    }

    fun setPeriod(value: CalendarPeriod) {
        val state = _uiState.value
        if (state.period == value) return
        val anchor = LocalDate.now().takeIf { it in state.range.start..state.range.endInclusive }
            ?: state.range.start
        updatePeriod(value, if (value == CalendarPeriod.CUSTOM) state.range
            else value.containing(anchor, firstDayOfWeek))
    }

    fun shiftPeriod(direction: Long) {
        val state = _uiState.value
        updatePeriod(state.period, state.period.shift(state.range, direction))
    }

    fun setRange(value: DateRange) = updatePeriod(CalendarPeriod.CUSTOM, value)

    private fun updatePeriod(value: CalendarPeriod, range: DateRange) {
        savedState["period"] = value.name
        savedState["rangeStart"] = range.start.toString()
        savedState["rangeEnd"] = range.endInclusive.toString()
        recalculate(_uiState.value.copy(period = value, range = range))
    }

    fun setBreakdownType(value: String) {
        savedState["breakdownType"] = value
        _uiState.value = _uiState.value.copy(breakdownType = value)
    }

    private fun recalculate(state: ReportsUiState) {
        calculation?.cancel()
        val allRows = transactions
        val categoryList = categories
        _uiState.value = state.copy(calculating = true)
        calculation = (calculationScope ?: viewModelScope).launch {
            val (balance, data) = withContext(background) {
                val zone = ZoneId.systemDefault()
                val included = state.wallets.filter { it.includeInTotal }.map { it.id }.toSet()
                val rows = FinanceMath.filtered(
                    allRows, state.selectedWalletId, included,
                    state.range.fromMillis(zone), state.range.toExclusiveMillis(zone)
                )
                val wallet = state.wallets.firstOrNull { it.id == state.selectedWalletId }
                val balance = if (wallet == null) FinanceMath.totalBalance(state.wallets, allRows)
                    else FinanceMath.balance(wallet, allRows)
                balance to ReportData.calculate(rows, categoryList, state.range, state.period, zone)
            }
            _uiState.value = _uiState.value.copy(calculating = false, currentBalance = balance, data = data)
        }
    }
}
