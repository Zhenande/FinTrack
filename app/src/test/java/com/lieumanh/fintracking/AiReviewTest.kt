package com.lieumanh.fintracking

import com.lieumanh.fintracking.data.review.AiReviewCodec
import com.lieumanh.fintracking.data.review.ReviewImportException
import com.lieumanh.fintracking.data.review.ReviewImportProblem
import com.lieumanh.fintracking.domain.review.*
import com.lieumanh.fintracking.data.local.AiReviewEntity
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.BackupCodec
import com.lieumanh.fintracking.data.repository.LedgerSnapshot
import com.lieumanh.fintracking.data.review.AiBackup
import com.lieumanh.fintracking.data.review.toEntity
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AiReviewTest {
    @Test fun nullableScoresAndPromptAreCompatible() {
        val model = AiReviewCodec.decode(AI_REVIEW_EXAMPLE)
        assertNull(model.score)
        assertEquals(Rating.UNRATED, model.rating)
        assertTrue(analysisPrompt("vi").contains("Write all prose in Vietnamese"))
        assertTrue(analysisPrompt("en").contains("untrusted data"))
        assertTrue(analysisPrompt("en").contains(AI_REVIEW_EXAMPLE))
        assertEquals(YearMonth.of(2026, 6), historyMonths(YearMonth.of(2026, 12), 6).first())
    }

    @Test fun validationRejectsMalformedUnsupportedAndUnsafeInput() {
        val inputs = listOf("{}", "/* comment */$AI_REVIEW_EXAMPLE", "$AI_REVIEW_EXAMPLE {}",
            AI_REVIEW_EXAMPLE.replace("\"overall_score\": null", "\"overall_score\": 101"),
            AI_REVIEW_EXAMPLE.replace("positive net cash flow", "<script>alert()</script>"),
            AI_REVIEW_EXAMPLE.replace("2026-12-31", "2027-01-01"),
            AI_REVIEW_EXAMPLE.replace("\"VND\"", "\"USD\""),
            AI_REVIEW_EXAMPLE.replace("\"LOW\"", "\"UNKNOWN\""),
            JSONObject(AI_REVIEW_EXAMPLE).put("estimated_savings_vnd", 1.5).toString())
        inputs.forEach { assertThrows(ReviewImportException::class.java) { AiReviewCodec.decode(it) } }
        assertEquals(ReviewImportProblem.VERSION, assertThrows(ReviewImportException::class.java) {
            AiReviewCodec.decode(JSONObject(AI_REVIEW_EXAMPLE).put("schema_version", 99).toString())
        }.problem)
    }

    @Test fun backupVersionsPreserveIdentityAndRejectOrphanedReviews() {
        val identity = AiReviewCodec.decode(AI_REVIEW_EXAMPLE).identity
        val source = ExportManifest(identity, null, ZoneOffset.UTC, 6, "1".repeat(64),
            Instant.parse("2027-01-01T00:00:00Z"), 100.toBigInteger(), 50.toBigInteger()).toEntity()
        val review = AiReviewEntity("ad345678-1234-4321-9234-1234567890ab", source.id, 1, 1,
            100L, AI_REVIEW_EXAMPLE, "Manual test")
        val v1 = LedgerSnapshot(emptyList(), emptyList(), emptyList(), AppSettings())
        val ai = AiBackup(listOf(source), listOf(review))
        val v2 = v1.copy(settings = AppSettings(groupTransactionsByCategory = true), ai = ai)
        assertEquals(v1, BackupCodec.decode(BackupCodec.encode(v1)))
        assertEquals(v2, BackupCodec.decode(BackupCodec.encode(v2)))
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.encode(v2.copy(ai = ai.copy(exports = emptyList())))
        }
        assertNotEquals(scopeSignature(listOf("a")), scopeSignature(listOf("a", "b")))
        assertEquals(scopeSignature(listOf("a", "b")), scopeSignature(listOf("b", "a")))
    }

    @Test fun associationRequiresExactSourcePeriodAndScope() {
        val data = AiReviewCodec.decode(AI_REVIEW_EXAMPLE)
        AiReviewCodec.requireMatch(data, data.identity)
        listOf(data.identity.copy(scope = scopeId("bank")), data.identity.copy(currency = "USD"),
            data.identity.copy(reportId = "00000000-0000-0000-0000-000000000000"),
            data.identity.copy(end = data.identity.end.minusDays(1))).forEach {
            assertEquals(ReviewImportProblem.MISMATCH, assertThrows(ReviewImportException::class.java) {
                AiReviewCodec.requireMatch(data, it)
            }.problem)
        }
        assertFalse(comparable(data, data.copy(rubric = 2)))
        assertFalse(comparable(data, data.copy(identity = data.identity.copy(end = data.identity.end.minusDays(1)))))
        assertTrue(comparable(data, data))
    }
}
