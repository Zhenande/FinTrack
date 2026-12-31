package com.lieumanh.fintracking.domain.model

private val shortcutWalletTypes = setOf("CASH", "BANK", "CREDIT", "EWALLET", "OTHER")

fun Wallet.isQuickTransactionEligible(): Boolean = !isArchived && type in shortcutWalletTypes

fun selectedQuickWallets(wallets: List<Wallet>, ids: List<String>): List<Wallet> {
    val eligibleById = wallets.filter(Wallet::isQuickTransactionEligible).associateBy(Wallet::id)
    return ids.distinct().mapNotNull(eligibleById::get)
}
