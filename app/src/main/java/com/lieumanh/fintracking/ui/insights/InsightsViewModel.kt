package com.lieumanh.fintracking.ui.insights

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lieumanh.fintracking.data.export.InsightsWorkbook
import com.lieumanh.fintracking.data.export.ReportDocumentStore
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.insights.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class InsightsUiState(
    val month: YearMonth,
    val ledger: InsightLedger? = null,
    val report: InsightReport? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: Boolean = false,
    val savedDocument: Uri? = null
)

internal data class InsightExportRequest(val range: DateRange, val history: Boolean, val vietnamese: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
internal class InsightsViewModel(
    private val repository: InsightsRepository,
    private val documents: ReportDocumentStore,
    private val version: String,
    private val savedState: SavedStateHandle,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val today: () -> LocalDate = { LocalDate.now(zone) }
) : ViewModel() {
    private val initialMonth = YearMonth.from(today())
    private val month = savedState.getStateFlow("insights.month", initialMonth.toString())
    private val refresh = MutableStateFlow(0)
    private val actions = MutableStateFlow(InsightsUiState(YearMonth.parse(month.value)))

    private val snapshots = refresh.flatMapLatest {
        combine(month, repository.ledger) { value, ledger ->
            val selected = YearMonth.parse(value)
            val date = today()
            InsightsUiState(
                selected, ledger, InsightHistory.report(DateRange(selected.atDay(1), selected.atEndOfMonth()), date, zone, ledger),
                loading = false
            )
        }.onStart { emit(InsightsUiState(YearMonth.parse(month.value))) }
            .catch { emit(InsightsUiState(YearMonth.parse(month.value), loading = false, error = true)) }
    }.flowOn(Dispatchers.Default)

    val state = combine(snapshots, actions) { snapshot, action ->
        snapshot.copy(busy = action.busy, error = snapshot.error || action.error, savedDocument = action.savedDocument)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState(YearMonth.parse(month.value)))

    val currentDate get() = today()
    val currentMonth get() = YearMonth.from(currentDate)

    fun selectMonth(value: YearMonth) {
        if (value <= currentMonth) savedState["insights.month"] = value.toString()
    }

    fun retry() {
        actions.update { it.copy(error = false) }
        refresh.update { it + 1 }
    }

    fun saveGroup(group: FinancialGroup) = perform { repository.saveGroup(group) }
    fun moveGroup(id: String, direction: Int) = perform { repository.moveGroup(id, direction) }
    fun setPolicy(policy: CategoryPolicy) = perform { repository.savePolicy(policy) }
    fun saveBudget(rule: BudgetRule) = perform { repository.saveBudget(rule) }
    fun clearOverride(id: String, month: YearMonth) = perform { repository.clearMonthOverride(id, month) }
    fun threshold(amount: Long) = perform { repository.saveSmallThreshold(amount) }
    fun classify(ids: Set<String>, classification: ExpenseClassification) = perform { repository.classify(ids, classification) }

    fun review(snapshot: InsightMonth, notes: String, exceptions: String, confirm: Boolean) = perform {
        repository.saveReview(MonthlyReview(snapshot.month, notes, exceptions, snapshot.signature.takeIf { confirm }))
    }

    fun rememberExport(request: InsightExportRequest) {
        savedState["insights.export.start"] = request.range.start.toString()
        savedState["insights.export.end"] = request.range.endInclusive.toString()
        savedState["insights.export.history"] = request.history
        savedState["insights.export.vi"] = request.vietnamese
    }

    fun export(uri: Uri?) {
        val start = savedState.remove<String>("insights.export.start") ?: return
        val end = savedState.remove<String>("insights.export.end") ?: return
        val history = savedState.remove<Boolean>("insights.export.history") ?: true
        val vietnamese = savedState.remove<Boolean>("insights.export.vi") ?: false
        if (uri == null) return
        perform {
            documents.writeInsights(uri) {
                withContext(Dispatchers.Default) {
                    val ledger = repository.ledger.first()
                    val report = InsightHistory.report(DateRange(LocalDate.parse(start), LocalDate.parse(end)),
                        today(), zone, ledger, history)
                    InsightsWorkbook(report, ledger, zone, version, Instant.now(), vietnamese)
                }
            }
            actions.update { it.copy(savedDocument = uri) }
        }
    }

    private fun perform(action: suspend () -> Unit) {
        if (actions.value.busy) return
        actions.update { it.copy(busy = true, error = false) }
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                actions.update { it.copy(error = true) }
            } finally {
                actions.update { it.copy(busy = false) }
            }
        }
    }
}
