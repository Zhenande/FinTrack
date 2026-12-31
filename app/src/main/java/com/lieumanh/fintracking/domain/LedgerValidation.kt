package com.lieumanh.fintracking.domain

enum class LedgerValidationReason {
    AMOUNT_NOT_POSITIVE,
    TRANSACTION_ID_REQUIRED,
    INVALID_INCOME,
    INVALID_EXPENSE,
    INVALID_TRANSFER,
    INVALID_TRANSACTION_TYPE,
    ARCHIVED_WALLET,
    ARCHIVED_CATEGORY
}

class LedgerValidationException(
    val reason: LedgerValidationReason,
    message: String = reason.name,
) : IllegalArgumentException(message)

fun requireLedger(condition: Boolean, reason: LedgerValidationReason, message: String = reason.name) {
    if (!condition) throw LedgerValidationException(reason, message)
}
