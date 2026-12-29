package com.lieumanh.fintracking.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object LedgerType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
    const val TRANSFER = "TRANSFER"
}

@Entity(tableName = "wallets", indices = [Index("sortOrder")])
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val icon: String,
    val color: Long,
    val initialBalance: Long,
    val creditLimit: Long?,
    val includeInTotal: Boolean,
    val sortOrder: Int,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "categories",
    foreignKeys = [ForeignKey(
        entity = CategoryEntity::class,
        parentColumns = ["id"],
        childColumns = ["parentId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index("parentId"), Index("type"), Index("sortOrder")]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val parentId: String?,
    val icon: String,
    val color: Long,
    val sortOrder: Int,
    val isArchived: Boolean,
    val systemKey: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["sourceWalletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["destinationWalletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("transactionDate"), Index("sourceWalletId"), Index("destinationWalletId"), Index("categoryId"), Index("type")]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amount: Long,
    val sourceWalletId: String?,
    val destinationWalletId: String?,
    val categoryId: String?,
    val note: String,
    val transactionDate: Long,
    val createdAt: Long,
    val updatedAt: Long
)
