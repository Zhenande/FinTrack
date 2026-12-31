package com.lieumanh.fintracking.ui.reports

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.export.ExcelLimitException
import com.lieumanh.fintracking.data.export.ReportDocumentStore
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSection
import com.lieumanh.fintracking.ui.formatting.categoryDisplayName
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class ExportPeriod(val period: CalendarPeriod, val label: Int) {
    TODAY(CalendarPeriod.DAY, R.string.xlsx_today),
    THIS_WEEK(CalendarPeriod.WEEK, R.string.xlsx_this_week),
    THIS_MONTH(CalendarPeriod.MONTH, R.string.xlsx_this_month),
    LAST_MONTH(CalendarPeriod.MONTH, R.string.xlsx_last_month),
    THIS_QUARTER(CalendarPeriod.MONTH, R.string.xlsx_this_quarter),
    THIS_YEAR(CalendarPeriod.YEAR, R.string.xlsx_this_year),
    LAST_YEAR(CalendarPeriod.YEAR, R.string.xlsx_last_year),
    CUSTOM(CalendarPeriod.CUSTOM, R.string.app_custom_range);

    fun range(today: LocalDate, firstDay: DayOfWeek): DateRange = when (this) {
        LAST_MONTH -> period.containing(today.minusMonths(1))
        LAST_YEAR -> period.containing(today.minusYears(1))
        THIS_QUARTER -> {
            val start = today.withDayOfMonth(1).minusMonths(((today.monthValue - 1) % 3).toLong())
            DateRange(start, start.plusMonths(3).minusDays(1))
        }
        else -> period.containing(today, firstDay)
    }
}

internal data class ExportDraft(
    val walletId: String?,
    val range: DateRange,
    val preset: ExportPeriod,
    val sections: Set<ReportSection> = ReportSection.standard
) {
    val valid: Boolean get() = range.start <= range.endInclusive && sections.isNotEmpty()
}

internal data class ReportExportUiState(
    val draft: ExportDraft? = null,
    val picking: Boolean = false,
    val writing: Boolean = false,
    val saved: Uri? = null,
    val error: Int? = null
)

internal class ReportExportViewModel(
    private val savedState: SavedStateHandle,
    private val documents: ReportDocumentStore,
    private val context: Context
) : ViewModel() {
    private val _state = MutableStateFlow(ReportExportUiState(picking = savedState.get<Bundle>(PENDING) != null))
    val state = _state.asStateFlow()
    private var job: Job? = null

    fun open(report: ReportsUiState, locale: Locale) {
        if (_state.value.picking || _state.value.writing) return
        val today = LocalDate.now()
        val firstDay = WeekFields.of(locale).firstDayOfWeek
        val preset = if (report.period == CalendarPeriod.CUSTOM) ExportPeriod.CUSTOM else
            ExportPeriod.entries.firstOrNull {
                it != ExportPeriod.CUSTOM && it.range(today, firstDay) == report.range
            } ?: ExportPeriod.CUSTOM
        _state.value = ReportExportUiState(draft = ExportDraft(report.selectedWalletId, report.range, preset))
    }

    fun selectWallet(id: String?) = changeDraft { it.copy(walletId = id) }

    fun selectPeriod(period: ExportPeriod, locale: Locale) = changeDraft {
        val range = if (period == ExportPeriod.CUSTOM) it.range
            else period.range(LocalDate.now(), WeekFields.of(locale).firstDayOfWeek)
        it.copy(preset = period, range = range)
    }

    fun selectStart(day: LocalDate) = changeDraft { it.copy(range = it.range.copy(start = day)) }

    fun selectEnd(day: LocalDate) = changeDraft { it.copy(range = it.range.copy(endInclusive = day)) }

    fun toggle(section: ReportSection) = changeDraft {
        it.copy(sections = if (section in it.sections) it.sections - section else it.sections + section)
    }

    fun dismissDraft() {
        _state.update { if (it.picking || it.writing) it else it.copy(draft = null, error = null) }
    }

    fun startPicker(locale: Locale): String? {
        val state = _state.value
        val draft = state.draft ?: return null
        if (!draft.valid || state.picking || state.writing) return null
        val zone = ZoneId.systemDefault()
        savedState[PENDING] = Bundle().apply {
            putString("wallet", draft.walletId)
            putString("start", draft.range.start.toString())
            putString("end", draft.range.endInclusive.toString())
            putString("period", draft.preset.period.name)
            putStringArray("sections", draft.sections.map { it.name }.toTypedArray())
            putString("zone", zone.id)
            putString("locale", locale.toLanguageTag())
        }
        _state.value = state.copy(picking = true, error = null)
        return ReportExportRequest(draft.walletId, draft.range, draft.preset.period, zone, draft.sections).filename
    }

    fun pickerFailed() {
        savedState.remove<Bundle>(PENDING)
        _state.update { it.copy(picking = false, error = R.string.xlsx_failed) }
    }

    fun documentSelected(uri: Uri?) {
        val pending = savedState.remove<Bundle>(PENDING) ?: return
        if (uri == null) {
            _state.update { it.copy(picking = false) }
            return
        }
        val request = ReportExportRequest(
            pending.getString("wallet"),
            DateRange(LocalDate.parse(pending.getString("start")), LocalDate.parse(pending.getString("end"))),
            CalendarPeriod.valueOf(requireNotNull(pending.getString("period"))),
            ZoneId.of(pending.getString("zone")),
            requireNotNull(pending.getStringArray("sections")).map(ReportSection::valueOf).toSet()
        )
        val locale = Locale.forLanguageTag(requireNotNull(pending.getString("locale")))
        val localized = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            setLocale(locale)
        })
        _state.update { it.copy(picking = false, writing = true) }
        job = viewModelScope.launch {
            try {
                documents.write(uri, request, localized::getString) { category ->
                    categoryDisplayName(category, if (locale.language == "vi") "VI" else "EN")
                }
                _state.value = ReportExportUiState(saved = uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: ExcelLimitException) {
                _state.update { it.copy(error = R.string.xlsx_limit) }
            } catch (_: Exception) {
                _state.update { it.copy(error = R.string.xlsx_failed) }
            } finally {
                _state.update { it.copy(writing = false) }
            }
        }
    }

    fun cancelWrite() {
        job?.cancel()
    }

    fun dismissResult() {
        _state.update { it.copy(saved = null, error = null) }
    }

    private fun changeDraft(change: (ExportDraft) -> ExportDraft) {
        _state.update { state ->
            val draft = state.draft
            if (draft == null || state.picking || state.writing) state
            else state.copy(draft = change(draft), error = null)
        }
    }

    private companion object {
        const val PENDING = "reportExportPending"
    }
}
