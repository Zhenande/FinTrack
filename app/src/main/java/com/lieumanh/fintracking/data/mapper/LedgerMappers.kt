package com.lieumanh.fintracking.data.mapper

import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.ExpenseSnapshotColumns
import com.lieumanh.fintracking.domain.insights.ExpenseClassification
import com.lieumanh.fintracking.domain.insights.ExpenseRecurrence
import com.lieumanh.fintracking.domain.insights.ExpenseSnapshot
import com.lieumanh.fintracking.domain.insights.PurchaseIntent
import com.lieumanh.fintracking.domain.insights.SpendingNature
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet

fun WalletEntity.toDomain() = Wallet(
    id, name, type, icon, color, initialBalance, creditLimit, includeInTotal,
    sortOrder, isArchived, createdAt, updatedAt
)

fun Wallet.toEntity() = WalletEntity(
    id, name, type, icon, color, initialBalance, creditLimit, includeInTotal,
    sortOrder, isArchived, createdAt, updatedAt
)

fun CategoryEntity.toDomain() = Category(
    id, name, type, parentId, icon, color, sortOrder, isArchived, systemKey, createdAt, updatedAt
)

fun Category.toEntity() = CategoryEntity(
    id, name, type, parentId, icon, color, sortOrder, isArchived, systemKey, createdAt, updatedAt
)

fun TransactionEntity.toDomain() = Transaction(
    id, type, amount, sourceWalletId, destinationWalletId, categoryId, note,
    transactionDate, createdAt, updatedAt, expense?.let { it.toDomain() }
)

fun Transaction.toEntity() = TransactionEntity(
    id, type, amount, sourceWalletId, destinationWalletId, categoryId, note,
    transactionDate, createdAt, updatedAt, expense?.let { it.toColumns() }
)

internal fun ExpenseSnapshotColumns.toDomain() = ExpenseSnapshot(
    categoryId, categoryName, groupId, groupName,
    ExpenseClassification(
        nature?.let(SpendingNature::valueOf),
        recurrence?.let(ExpenseRecurrence::valueOf) ?: ExpenseRecurrence.UNCLASSIFIED,
        intent?.let(PurchaseIntent::valueOf) ?: PurchaseIntent.UNCLASSIFIED
    )
)

internal fun ExpenseSnapshot.toColumns() = ExpenseSnapshotColumns(
    categoryId, categoryName, groupId, groupName, classification.nature?.name,
    classification.recurrence.name, classification.intent.name
)
