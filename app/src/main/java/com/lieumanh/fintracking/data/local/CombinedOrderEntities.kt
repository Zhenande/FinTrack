package com.lieumanh.fintracking.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

@Entity(
    tableName = "combined_orders",
    foreignKeys = [ForeignKey(
        entity = TransactionEntity::class, parentColumns = ["id"],
        childColumns = ["transactionId"], onDelete = ForeignKey.CASCADE
    )]
)
data class CombinedOrderEntity(@PrimaryKey val transactionId: String)

@Entity(
    tableName = "shopee_order_items",
    foreignKeys = [
        ForeignKey(
            entity = CombinedOrderEntity::class, parentColumns = ["transactionId"],
            childColumns = ["parentId"], onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class, parentColumns = ["id"],
            childColumns = ["subcategoryId"], onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("parentId"), Index("subcategoryId")]
)
data class ShopeeOrderItemEntity(
    @PrimaryKey val id: String,
    val parentId: String,
    val amount: Long,
    val subcategoryId: String,
    val description: String,
    val note: String,
    val reference: String,
    val position: Int,
    @Embedded(prefix = "insight_") val expense: ExpenseSnapshotColumns?
)

@Dao
interface CombinedOrderDao {
    @Query("SELECT * FROM combined_orders")
    suspend fun orders(): List<CombinedOrderEntity>

    @Query("SELECT * FROM shopee_order_items ORDER BY position, id")
    suspend fun items(): List<ShopeeOrderItemEntity>

    @Query("SELECT * FROM shopee_order_items WHERE parentId = :id ORDER BY position, id")
    suspend fun itemsFor(id: String): List<ShopeeOrderItemEntity>

    @Query("SELECT parentId FROM shopee_order_items WHERE id = :id")
    suspend fun parentOfItem(id: String): String?

    @Query("SELECT COUNT(*) FROM shopee_order_items WHERE subcategoryId = :id")
    suspend fun subcategoryReferences(id: String): Int

    @Upsert
    suspend fun putOrders(rows: List<CombinedOrderEntity>)

    @Upsert
    suspend fun putItems(rows: List<ShopeeOrderItemEntity>)

    @Query("DELETE FROM combined_orders WHERE transactionId = :id")
    suspend fun deleteOrder(id: String)

    @Query("DELETE FROM shopee_order_items WHERE parentId = :id")
    suspend fun clearItems(id: String)
}
