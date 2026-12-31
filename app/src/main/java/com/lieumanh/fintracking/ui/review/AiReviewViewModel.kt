package com.lieumanh.fintracking.ui.review

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.export.AiWorkbook
import com.lieumanh.fintracking.data.export.ExcelLimitException
import com.lieumanh.fintracking.data.export.ReportDocumentStore
import com.lieumanh.fintracking.data.review.*
import com.lieumanh.fintracking.domain.ExcelReport
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSnapshotSource
import com.lieumanh.fintracking.domain.review.*
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ReviewUiState(
    val month: YearMonth = YearMonth.now(),
    val walletId: String? = null,
    val history: ReviewHistory = ReviewHistory(emptyList(), emptyList()),
    val selectedId: String? = null,
    val financial: ExcelReport? = null,
    val comparison: List<HistoricalMonth> = emptyList(),
    val loading: Boolean = true,
    val outdated: Boolean = false,
    val options: AiExportOptions = AiExportOptions(),
    val configuring: Boolean = false,
    val picking: Boolean = false,
    val busy: Boolean = false,
    val preview: ReviewPreview? = null,
    val revision: Boolean = false,
    val sharedFile: Uri? = null,
    val error: Int? = null
) {
    val selectedReview get() = history.reviews.firstOrNull { it.id == selectedId && it.manifest.month == month }
        ?: history.reviews.firstOrNull { it.manifest.month == month }
    val activeExport get() = history.exports.firstOrNull { it.month == month }
}

internal class AiReviewViewModel(
    private val repository: AiReviewRepository,
    private val reports: ReportSnapshotSource,
    private val documents: ReportDocumentStore,
    private val resolver: ContentResolver,
    private val appVersion: String
) : ViewModel() {
    private val _state = MutableStateFlow(ReviewUiState())
    val state = _state.asStateFlow()
    private var observing: Job? = null
    private var projecting: Job? = null
    private var initialized = false
    private var pending: PendingExport? = null

    fun initialize(walletId: String?) {
        if (initialized) return
        initialized = true
        selectWallet(walletId)
    }

    fun selectWallet(walletId: String?) {
        if (locked()) return
        observing?.cancel()
        _state.update { it.copy(walletId = walletId, selectedId = null, financial = null, sharedFile = null,
            history = ReviewHistory(emptyList(), emptyList()), comparison = emptyList(), loading = true, error = null) }
        observing = viewModelScope.launch {
            repository.history(scopeId(walletId)).flowOn(Dispatchers.Default).collect { history ->
                _state.update { it.copy(history = history) }
                refresh()
            }
        }
        refresh()
    }

    fun selectMonth(month: YearMonth) {
        if (locked() || month > YearMonth.now() || month.year < 1901) return
        _state.update { it.copy(month = month, selectedId = null, sharedFile = null, comparison = emptyList(), error = null) }
        refresh()
    }

    fun chooseRevision(id: String) {
        _state.update { it.copy(selectedId = id) }
        refresh()
    }

    fun refresh() {
        projecting?.cancel()
        val now = _state.value
        val request = reviewRequest(now.walletId, now.month, LocalDate.now(), ZoneId.systemDefault())
        val saved = now.selectedReview
        _state.update { it.copy(loading = true, outdated = false, financial = null) }
        projecting = viewModelScope.launch {
            try {
                val (financial, comparison, stale) = withContext(Dispatchers.Default) {
                    val snapshot = reports.read(AiAnalysis.requestWithHistory(request, 6))
                    val live = AiAnalysis.calculate(request, 6, snapshot)
                    val outdated = saved?.manifest?.let { manifest ->
                        val exported = manifest.request()
                        exported.range != request.range || exported.zone != request.zone ||
                            AiAnalysis.calculate(exported, manifest.historyLength,
                                if (manifest.historyLength <= 6) snapshot
                                else reports.read(AiAnalysis.requestWithHistory(exported, manifest.historyLength)))
                                .fingerprint != manifest.fingerprint
                    } ?: false
                    Triple(live.current, live.history, outdated)
                }
                _state.update { it.copy(financial = financial, comparison = comparison, outdated = stale, loading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(loading = false, error = R.string.ai_failed) }
            }
        }
    }

    fun configure(open: Boolean) {
        if (!locked()) _state.update { it.copy(configuring = open, error = null) }
    }

    fun setOptions(options: AiExportOptions) {
        if (!locked()) _state.update { it.copy(options = options) }
    }

    fun beginExport(language: String): String? {
        if (locked()) return null
        val current = _state.value
        val options = current.options
        val context = if (options.includeContext)
            options.context.mapValues { it.value.trim() }.filterValues { it.isNotBlank() } else emptyMap()
        val valid = context.all { (key, value) ->
            value.length <= 4_000 && (key !in AiWorkbook.numericContext ||
                value.toLongOrNull() in (if (key == "household_size") 1L..999L else 0L..999_999_999_999_999L))
        }
        if (!valid) {
            _state.update { it.copy(error = R.string.ai_invalid_context) }
            return null
        }
        val request = reviewRequest(current.walletId, current.month, LocalDate.now(), ZoneId.systemDefault())
        pending = PendingExport(request, options.copy(context = context), language)
        _state.update { it.copy(picking = true, error = null) }
        return "FinTrack_AI_${current.month}.xlsx"
    }

    fun exportedTo(uri: Uri?) {
        val export = pending
        pending = null
        _state.update { it.copy(picking = false) }
        if (uri == null || export == null) return
        runOperation {
            documents.writeAi(uri, export.request, export.options, export.language, appVersion, repository::recordExport)
            _state.update { it.copy(configuring = false, sharedFile = uri) }
        }
    }

    fun pickerFailed() {
        pending = null
        _state.update { it.copy(picking = false, error = R.string.ai_failed) }
    }

    fun paste(raw: String) = preview { raw }

    fun importFile(uri: Uri) = preview {
        resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                if (output.size() + size > MAX_REVIEW_BYTES) throw ReviewImportException(ReviewImportProblem.SIZE)
                output.write(buffer, 0, size)
            }
            output.toByteArray().decodeToString(throwOnInvalidSequence = true)
        } ?: throw ReviewImportException(ReviewImportProblem.MALFORMED)
    }

    private fun preview(raw: () -> String) {
        if (locked()) return
        val current = _state.value
        runOperation {
            val candidate = withContext(Dispatchers.IO) {
                repository.preview(raw(), current.month, scopeId(current.walletId))
            }
            _state.update { it.copy(preview = candidate, revision = current.history.reviews.any {
                row -> row.manifest.month == current.month
            }) }
        }
    }

    fun cancelPreview() {
        if (!locked()) _state.update { it.copy(preview = null, revision = false) }
    }

    fun save(provider: String) {
        if (locked()) return
        val current = _state.value
        val preview = current.preview ?: return
        runOperation {
            if (repository.save(preview, provider, current.revision)) {
                _state.update { it.copy(preview = null, revision = false, selectedId = null) }
            } else {
                _state.update { it.copy(revision = true) }
            }
        }
    }

    fun delete(id: String) {
        if (locked()) return
        runOperation { repository.delete(id); _state.update { it.copy(selectedId = null) } }
    }

    fun showError(error: Int) = _state.update { it.copy(error = error) }

    private fun locked() = _state.value.busy || _state.value.picking

    private fun runOperation(work: suspend () -> Unit) {
        if (locked()) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                work()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: ReviewImportException) {
                showError(when (error.problem) {
                    ReviewImportProblem.SIZE -> R.string.ai_too_large
                    ReviewImportProblem.MALFORMED -> R.string.ai_invalid_json
                    ReviewImportProblem.VERSION -> R.string.ai_version_unsupported
                    ReviewImportProblem.MISMATCH -> R.string.ai_mismatch
                })
            } catch (_: ExcelLimitException) {
                showError(R.string.xlsx_limit)
            } catch (_: Exception) {
                showError(R.string.ai_failed)
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private data class PendingExport(val request: ReportExportRequest, val options: AiExportOptions, val language: String)
}
