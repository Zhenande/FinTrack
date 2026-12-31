package com.lieumanh.fintracking.data.review

import androidx.room.withTransaction
import com.lieumanh.fintracking.data.local.AiExportEntity
import com.lieumanh.fintracking.data.local.AiReviewEntity
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.domain.review.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.combine

internal data class SavedReview(
    val id: String,
    val manifest: ExportManifest,
    val importedAt: Instant,
    val review: AiReview,
    val provider: String?
)

internal data class ReviewHistory(val exports: List<ExportManifest>, val reviews: List<SavedReview>)
internal data class ReviewPreview(val manifest: ExportManifest, val review: AiReview, val raw: String)

internal class AiReviewRepository(private val database: AppDatabase) {
    private val dao = database.aiReviewDao()

    fun history(scope: String) = combine(dao.exports(scope), dao.revisions(scope)) { exports, reviews ->
        val manifests = exports.associate { it.id to it.toManifest() }
        ReviewHistory(manifests.values.toList(), reviews.mapNotNull { row ->
            val manifest = manifests[row.reportId] ?: return@mapNotNull null
            SavedReview(row.id, manifest, Instant.ofEpochMilli(row.importedAt),
                AiReviewCodec.decode(row.payload), row.provider)
        })
    }

    suspend fun recordExport(manifest: ExportManifest) = dao.insertExport(manifest.toEntity())

    suspend fun preview(raw: String, month: YearMonth, scope: String): ReviewPreview {
        val review = AiReviewCodec.decode(raw)
        val manifest = dao.export(review.identity.reportId)?.toManifest()
            ?: throw ReviewImportException(ReviewImportProblem.MISMATCH)
        if (manifest.month != month || manifest.identity.scope != scope)
            throw ReviewImportException(ReviewImportProblem.MISMATCH)
        AiReviewCodec.requireMatch(review, manifest.identity)
        return ReviewPreview(manifest, review, raw)
    }

    suspend fun save(preview: ReviewPreview, provider: String?, confirmedRevision: Boolean): Boolean =
        database.withTransaction {
            val identity = preview.manifest.identity
            val current = dao.export(identity.reportId)?.toManifest()
                ?: throw ReviewImportException(ReviewImportProblem.MISMATCH)
            AiReviewCodec.requireMatch(preview.review, current.identity)
            if (!confirmedRevision && dao.revisionCount(identity.scope, current.month.toString()) > 0)
                return@withTransaction false
            if (!dao.duplicate(identity.reportId, preview.raw)) {
                dao.insertReview(AiReviewEntity(UUID.randomUUID().toString(), identity.reportId,
                    REVIEW_SCHEMA, REVIEW_RUBRIC, System.currentTimeMillis(), preview.raw,
                    provider?.trim()?.take(100)?.takeIf { it.isNotBlank() }))
            }
            true
        }

    suspend fun delete(id: String) = dao.deleteReview(id)
}

internal fun ExportManifest.toEntity() = AiExportEntity(
    identity.reportId, identity.scope, month.toString(), identity.end.toString(),
    walletId, zone.id, historyLength, identity.currency, identity.language, fingerprint,
    generatedAt.toEpochMilli(), income.toString(), expenses.toString(), scopeSignature
)

internal fun AiExportEntity.toManifest(): ExportManifest {
    val start = YearMonth.parse(month).atDay(1)
    return ExportManifest(ReviewIdentity(id, start, LocalDate.parse(periodEnd), scope, currency, language),
        walletId, ZoneId.of(zone), historyLength, fingerprint, Instant.ofEpochMilli(generatedAt),
        income.toBigInteger(), expenses.toBigInteger(), scopeSignature)
}
