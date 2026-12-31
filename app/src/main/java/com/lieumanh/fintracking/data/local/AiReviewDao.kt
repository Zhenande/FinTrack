package com.lieumanh.fintracking.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "ai_exports", indices = [Index("scope", "month")])
data class AiExportEntity(
    @PrimaryKey val id: String,
    val scope: String,
    val month: String,
    val periodEnd: String,
    val walletId: String?,
    val zone: String,
    val historyLength: Int,
    val currency: String,
    val language: String,
    val fingerprint: String,
    val generatedAt: Long,
    val income: String,
    val expenses: String,
    val scopeSignature: String
)

@Entity(
    tableName = "ai_reviews",
    foreignKeys = [ForeignKey(entity = AiExportEntity::class, parentColumns = ["id"],
        childColumns = ["reportId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("reportId")]
)
data class AiReviewEntity(
    @PrimaryKey val id: String,
    val reportId: String,
    val schemaVersion: Int,
    val rubricVersion: Int,
    val importedAt: Long,
    val payload: String,
    val provider: String?
)

@Dao
interface AiReviewDao {
    @Query("SELECT * FROM ai_exports WHERE scope = :scope ORDER BY generatedAt DESC, id DESC")
    fun exports(scope: String): Flow<List<AiExportEntity>>

    @Query("""
        SELECT r.* FROM ai_reviews r INNER JOIN ai_exports e ON r.reportId = e.id
        WHERE e.scope = :scope ORDER BY r.importedAt DESC, r.id DESC
    """)
    fun revisions(scope: String): Flow<List<AiReviewEntity>>

    @Query("SELECT * FROM ai_exports WHERE id = :id")
    suspend fun export(id: String): AiExportEntity?

    @Query("SELECT * FROM ai_exports ORDER BY id")
    suspend fun allExports(): List<AiExportEntity>

    @Query("SELECT * FROM ai_reviews ORDER BY id")
    suspend fun allReviews(): List<AiReviewEntity>

    @Query("""
        SELECT COUNT(*) FROM ai_reviews r INNER JOIN ai_exports e ON r.reportId = e.id
        WHERE e.scope = :scope AND e.month = :month
    """)
    suspend fun revisionCount(scope: String, month: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM ai_reviews WHERE reportId = :reportId AND payload = :payload)")
    suspend fun duplicate(reportId: String, payload: String): Boolean

    @Insert suspend fun insertExport(row: AiExportEntity)
    @Insert suspend fun insertReview(row: AiReviewEntity)
    @Insert suspend fun insertExports(rows: List<AiExportEntity>)
    @Insert suspend fun insertReviews(rows: List<AiReviewEntity>)

    @Query("DELETE FROM ai_reviews WHERE id = :id")
    suspend fun deleteReview(id: String)

    @Query("DELETE FROM ai_exports")
    suspend fun clearExports()
}
