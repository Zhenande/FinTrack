package com.lieumanh.fintracking.data.mapper

import com.lieumanh.fintracking.data.local.CategoryEntity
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
    transactionDate, createdAt, updatedAt
)

fun Transaction.toEntity() = TransactionEntity(
    id, type, amount, sourceWalletId, destinationWalletId, categoryId, note,
    transactionDate, createdAt, updatedAt
)
