package com.lieumanh.fintracking.data.export

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import com.lieumanh.fintracking.domain.ExcelReport
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSnapshotSource
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.review.AI_CURRENCY
import com.lieumanh.fintracking.domain.review.AiAnalysis
import com.lieumanh.fintracking.domain.review.AiExportOptions
import com.lieumanh.fintracking.domain.review.ExportManifest
import com.lieumanh.fintracking.domain.review.ReviewIdentity
import com.lieumanh.fintracking.domain.review.scopeId
import com.lieumanh.fintracking.domain.review.scopeSignature
import java.time.YearMonth
import java.util.UUID
import java.io.File
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class ReportDocumentStore(
    private val source: ReportSnapshotSource,
    private val resolver: ContentResolver,
    private val cacheDir: File
) {
    suspend fun write(
        uri: Uri,
        request: ReportExportRequest,
        label: (Int) -> String,
        categoryName: (Category) -> String
    ) = writeDocument(uri) { file, checkCancelled ->
        val report = ExcelReport.calculate(request, source.read(request))
        file.outputStream().use {
            FinancialWorkbook(request, report, label, categoryName, Instant.now()).write(it, checkCancelled)
        }
        suspend {}
    }

    suspend fun writeAi(
        uri: Uri,
        request: ReportExportRequest,
        options: AiExportOptions,
        language: String,
        appVersion: String,
        record: suspend (ExportManifest) -> Unit
    ) = writeDocument(uri) { file, checkCancelled ->
        val snapshot = source.read(AiAnalysis.requestWithHistory(request, options.historyLength))
        val analysis = AiAnalysis.calculate(request, options.historyLength, snapshot)
        val generated = Instant.now()
        val identity = ReviewIdentity(UUID.randomUUID().toString(), request.range.start, request.range.endInclusive,
            scopeId(request.walletId), AI_CURRENCY, language)
        val manifest = ExportManifest(identity, request.walletId, request.zone, options.historyLength,
            analysis.fingerprint, generated, analysis.current.totals.income, analysis.current.totals.expense,
            scopeSignature(analysis.current.wallets.map { it.wallet.id }))
        val inProgress = manifest.month == YearMonth.from(generated.atZone(request.zone))
        file.outputStream().use { AiWorkbook(manifest, analysis, options, appVersion, inProgress).write(it, checkCancelled) }
        suspend { record(manifest) }
    }

    suspend fun writeInsights(uri: Uri, workbook: suspend () -> InsightsWorkbook) = writeDocument(uri) { file, checkCancelled ->
        val report = workbook()
        file.outputStream().use { report.write(it, checkCancelled) }
        suspend {}
    }

    private suspend fun writeDocument(
        uri: Uri,
        stage: suspend (File, () -> Unit) -> (suspend () -> Unit)
    ) = withContext(Dispatchers.IO) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        val context = currentCoroutineContext()
        var staged: File? = null
        var complete = false
        try {
            staged = File.createTempFile("fintrack-report-", ".xlsx", cacheDir)
            val finish = stage(staged, context::ensureActive)
            context.ensureActive()
            resolver.openOutputStream(uri, "w")?.use { output ->
                staged.inputStream().buffered().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        context.ensureActive()
                        val count = input.read(buffer)
                        if (count == -1) break
                        output.write(buffer, 0, count)
                    }
                }
            } ?: throw IOException("Document output is unavailable")
            context.ensureActive()
            finish()
            complete = true
        } finally {
            staged?.delete()
            // The URI came from CreateDocument, which always creates a new document.
            if (!complete) try {
                DocumentsContract.deleteDocument(resolver, uri)
            } catch (_: IOException) {
                // Some providers cannot remove an incomplete document.
            } catch (_: RuntimeException) {
                // Some providers do not support deletion or revoke the grant.
            }
        }
    }

    companion object {
        const val MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }
}
