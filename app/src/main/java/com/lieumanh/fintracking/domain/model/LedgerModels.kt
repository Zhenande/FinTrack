package com.lieumanh.fintracking.domain.model

import com.lieumanh.fintracking.domain.insights.ExpenseSnapshot

object LedgerType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
    const val TRANSFER = "TRANSFER"
}

data class Wallet(
    val id: String,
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

data class Category(
    val id: String,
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

data class Transaction(
    val id: String,
    val type: String,
    val amount: Long,
    val sourceWalletId: String?,
    val destinationWalletId: String?,
    val categoryId: String?,
    val note: String,
    val transactionDate: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val expense: ExpenseSnapshot? = null,
    val combinedOrder: CombinedOrder? = null
)
