package com.lieumanh.fintracking.data.review

import com.lieumanh.fintracking.data.local.AiExportEntity
import com.lieumanh.fintracking.data.local.AiReviewEntity
import com.lieumanh.fintracking.domain.review.AI_CURRENCY
import com.lieumanh.fintracking.domain.review.REVIEW_RUBRIC
import com.lieumanh.fintracking.domain.review.REVIEW_SCHEMA
import com.lieumanh.fintracking.domain.review.scopeId
import java.time.YearMonth
import org.json.JSONArray
import org.json.JSONObject

data class AiBackup(val exports: List<AiExportEntity>, val reviews: List<AiReviewEntity>)

internal object AiBackupCodec {
    fun encode(backup: AiBackup) = JSONObject().apply {
        put("exports", JSONArray().apply { backup.exports.forEach { row ->
            put(JSONObject().apply {
                put("id", row.id)
                put("scope", row.scope)
                put("month", row.month)
                put("period_end", row.periodEnd)
                put("wallet_id", row.walletId ?: JSONObject.NULL)
                put("zone", row.zone)
                put("history_length", row.historyLength)
                put("currency", row.currency)
                put("language", row.language)
                put("fingerprint", row.fingerprint)
                put("generated_at", row.generatedAt)
                put("income", row.income)
                put("expenses", row.expenses)
                put("scope_signature", row.scopeSignature)
            })
        } })
        put("reviews", JSONArray().apply { backup.reviews.forEach { row ->
            put(JSONObject().apply {
                put("id", row.id)
                put("report_id", row.reportId)
                put("schema_version", row.schemaVersion)
                put("rubric_version", row.rubricVersion)
                put("imported_at", row.importedAt)
                put("payload", row.payload)
                put("provider", row.provider ?: JSONObject.NULL)
            })
        } })
    }

    fun decode(value: JSONObject): AiBackup = AiBackup(
        value.getJSONArray("exports").objects { row ->
            AiExportEntity(row.string("id"), row.string("scope"), row.string("month"), row.string("period_end"),
                row.optional("wallet_id"), row.string("zone"), row.int("history_length"), row.string("currency"),
                row.string("language"), row.string("fingerprint"), row.long("generated_at"),
                row.string("income"), row.string("expenses"), row.string("scope_signature"))
        },
        value.getJSONArray("reviews").objects { row ->
            AiReviewEntity(row.string("id"), row.string("report_id"), row.int("schema_version"),
                row.int("rubric_version"), row.long("imported_at"), row.string("payload"), row.optional("provider"))
        }
    )

    fun validate(backup: AiBackup) {
        val exports = backup.exports.associateBy { it.id }
        require(exports.size == backup.exports.size && backup.reviews.map { it.id }.distinct().size == backup.reviews.size)
        backup.exports.forEach {
            require(AiReviewCodec.isReportId(it.id) && it.scope == scopeId(it.walletId))
            require(it.currency == AI_CURRENCY && it.language in setOf("en", "vi") && it.historyLength in 0..12)
            require(it.fingerprint.matches(Regex("[0-9a-f]{64}")) && it.generatedAt >= 0)
            require(it.income.matches(amount) && it.expenses.matches(amount))
            require(it.scopeSignature == "total" || it.scopeSignature.matches(Regex("wallet-[0-9a-f]{64}")))
            val manifest = it.toManifest()
            require(manifest.identity.start.year in 1900..9999 && YearMonth.from(manifest.identity.end) == manifest.month)
        }
        backup.reviews.forEach {
            require(AiReviewCodec.isReportId(it.id) && it.importedAt >= 0 && (it.provider?.length ?: 0) <= 100)
            require(it.schemaVersion == REVIEW_SCHEMA && it.rubricVersion == REVIEW_RUBRIC)
            val manifest = requireNotNull(exports[it.reportId]).toManifest()
            AiReviewCodec.requireMatch(AiReviewCodec.decode(it.payload), manifest.identity)
        }
    }

    private fun JSONObject.string(key: String) = get(key).let { require(it is String); it }
    private fun JSONObject.optional(key: String) = if (get(key) == JSONObject.NULL) null else string(key)
    private fun JSONObject.long(key: String) = get(key).let {
        require(it is Int || it is Long)
        (it as Number).toLong()
    }
    private fun JSONObject.int(key: String) = Math.toIntExact(long(key))
    private fun <T> JSONArray.objects(read: (JSONObject) -> T) = List(length()) { read(getJSONObject(it)) }
    private val amount = Regex("[0-9]{1,36}")
}
