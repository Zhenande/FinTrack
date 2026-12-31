package com.lieumanh.fintracking.data.review

import com.lieumanh.fintracking.domain.review.*
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal const val MAX_REVIEW_BYTES = 256 * 1024
internal enum class ReviewImportProblem { SIZE, MALFORMED, VERSION, MISMATCH }
internal class ReviewImportException(val problem: ReviewImportProblem) : IllegalArgumentException()

internal object AiReviewCodec {
    fun decode(raw: String): AiReview {
        if (raw.length > MAX_REVIEW_BYTES || raw.toByteArray().size > MAX_REVIEW_BYTES)
            throw ReviewImportException(ReviewImportProblem.SIZE)
        try {
            // Android's org.json accepts comments, single quotes, and several unquoted forms.
            StrictJson(raw).validate()
            val root = JSONObject(raw)
            if (root.integer("schema_version") != REVIEW_SCHEMA.toLong() ||
                root.integer("rubric_version") != REVIEW_RUBRIC.toLong())
                throw ReviewImportException(ReviewImportProblem.VERSION)
            val period = root.getJSONObject("review_period")
            val start = LocalDate.parse(period.getString("start"))
            val end = LocalDate.parse(period.getString("end"))
            require(start.dayOfMonth == 1 && start <= end && YearMonth.from(start) == YearMonth.from(end))
            require(start.year in 1900..9999)
            val id = root.requiredString("source_report_id")
            require(isReportId(id))
            val scope = root.requiredString("wallet_scope_id")
            require(scope == "total" || scope.matches(Regex("wallet-[0-9a-f]{64}")))
            val currency = root.requiredString("currency")
            if (currency != AI_CURRENCY) {
                java.util.Currency.getInstance(currency)
                throw ReviewImportException(ReviewImportProblem.MISMATCH)
            }
            val language = root.requiredString("language")
            require(language in setOf("en", "vi"))
            val scores = root.getJSONObject("scores").let { obj ->
                Dimension.entries.associateWith { obj.score(it.key) }
            }
            val score = root.score("overall_score")
            val rating = root.enum<Rating>("rating")
            require(score == scoreFor(scores) && rating == ratingFor(score))
            val claims = root.getJSONObject("financial_claims")
            return AiReview(
                ReviewIdentity(id, start, end, scope, currency, language), REVIEW_RUBRIC,
                root.requiredString("overall_assessment"), score, rating, root.enum("confidence"), scores,
                root.strings("strengths"), root.items("findings", ::finding),
                root.items("spending_anomalies", ::finding), root.strings("historical_comparisons"),
                root.items("recommendations") { ReviewRecommendation(it.requiredString("text"), it.enum("priority")) },
                root.money("estimated_savings_vnd"),
                root.items("next_month_targets") { ReviewTarget(it.requiredString("text"), it.money("expense_limit_vnd")) },
                root.strings("assumptions"), root.strings("limitations"),
                ReviewClaims(claims.money("income_vnd"), claims.money("expenses_vnd"), claims.money("net_vnd", signed = true))
            )
        } catch (known: ReviewImportException) {
            throw known
        } catch (_: Exception) {
            throw ReviewImportException(ReviewImportProblem.MALFORMED)
        }
    }

    fun requireMatch(review: AiReview, identity: ReviewIdentity) {
        if (review.identity != identity) throw ReviewImportException(ReviewImportProblem.MISMATCH)
    }

    fun isReportId(id: String): Boolean = runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

    private fun finding(obj: JSONObject) =
        ReviewFinding(obj.requiredString("text"), obj.enum("severity"), obj.strings("evidence"))

    private fun JSONObject.requiredString(key: String) = plain(get(key))

    private fun plain(value: Any): String {
        require(value is String && value.isNotBlank() && value.length <= 4000)
        require(value.none { it < ' ' && it != '\n' && it != '\r' && it != '\t' })
        require(!markup.containsMatchIn(value))
        return value
    }

    private fun JSONObject.integer(key: String): Long = get(key).let {
        require(it is Int || it is Long)
        (it as Number).toLong()
    }

    private fun JSONObject.money(key: String, signed: Boolean = false): Long? =
        if (get(key) == JSONObject.NULL) null else integer(key).also {
            require(it >= if (signed) -999_999_999_999_999L else 0L)
            require(it <= 999_999_999_999_999L)
        }

    private fun JSONObject.score(key: String): Int? =
        if (get(key) == JSONObject.NULL) null else integer(key).also { require(it in 0..100) }.toInt()

    private inline fun <reified T : Enum<T>> JSONObject.enum(key: String): T = enumValueOf(requiredString(key))

    private fun JSONObject.strings(key: String) = getJSONArray(key).checked { plain(get(it)) }

    private fun <T> JSONObject.items(key: String, read: (JSONObject) -> T) =
        getJSONArray(key).checked { read(getJSONObject(it)) }

    private fun <T> JSONArray.checked(read: JSONArray.(Int) -> T): List<T> {
        require(length() <= 40)
        return List(length()) { read(it) }
    }

    private val markup = Regex("<\\s*[!/?a-zA-Z]")
}
