package com.lieumanh.fintracking

import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.mapper.toEntity
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerMapperTest {
    @Test fun ledgerModelsRoundTripWithoutChangingBalanceOrRelationships() {
        val wallet = Wallet("card", "Card", "CREDIT", "credit", 123L, -500L,
            2_000L, true, 4, true, 11L, 12L)
        val category = Category("food", "Food", LedgerType.EXPENSE, null, "cart",
            456L, 2, true, "food", 13L, 14L)
        val purchase = Transaction("purchase", LedgerType.EXPENSE, 200L, "card",
            null, "food", "note", 15L, 16L, 17L)
        val walletEntity = wallet.toEntity()
        val categoryEntity = category.toEntity()
        val transactionEntity = purchase.toEntity()

        assertEquals(wallet, walletEntity.toDomain())
        assertEquals(category, categoryEntity.toDomain())
        assertEquals(purchase, transactionEntity.toDomain())
        assertEquals(-700L, FinanceMath.balance(walletEntity.toDomain(),
            listOf(transactionEntity.toDomain())))
    }
}
