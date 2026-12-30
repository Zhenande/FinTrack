package com.lieumanh.fintracking

import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.BackupValidator
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.repository.LedgerSnapshot
import com.lieumanh.fintracking.data.mapper.toEntity
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.LedgerValidationException
import com.lieumanh.fintracking.domain.LedgerValidationReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FinanceMathTest {
    private val bank = wallet("bank", 10_000_000)
    private val cash = wallet("cash", 500_000)
    private val credit = wallet("credit", 0, type = "CREDIT")
    private val food = category("food", LedgerType.EXPENSE)
    private val salary = category("salary", LedgerType.INCOME)

    @Test fun incomeAndExpenseChangeOnlyTheirWallet() {
        val income = income(1_000_000, "bank")
        val expense = expense(200_000, "bank")
        assertEquals(10_800_000, FinanceMath.balance(bank, listOf(income, expense)))
        assertEquals(500_000, FinanceMath.balance(cash, listOf(income, expense)))
        assertEquals(1_000_000, FinanceMath.totals(listOf(income, expense)).income)
        assertEquals(200_000, FinanceMath.totals(listOf(income, expense)).expense)
    }

    @Test fun transferChangesBothWalletsAndNotCombinedBalance() {
        val move = transfer(300_000, "bank", "cash")
        assertEquals(9_700_000, FinanceMath.balance(bank, listOf(move)))
        assertEquals(800_000, FinanceMath.balance(cash, listOf(move)))
        assertEquals(10_500_000, FinanceMath.totalBalance(listOf(bank, cash), listOf(move)))
        assertEquals(0, FinanceMath.totals(listOf(move)).net)
        assertEquals(1, FinanceMath.filtered(listOf(move), null, setOf("bank", "cash"), 0, 10).size)
        assertEquals(1, FinanceMath.filtered(listOf(move), "bank", emptySet(), 0, 10).size)
        assertEquals(1, FinanceMath.filtered(listOf(move), "cash", emptySet(), 0, 10).size)
    }

    @Test fun creditCardPurchaseAndRepaymentDoNotDoubleExpense() {
        val purchase = expense(2_000_000, "credit")
        val repayment = transfer(2_000_000, "bank", "credit")
        val rows = listOf(purchase, repayment)
        assertEquals(8_000_000, FinanceMath.balance(bank, rows))
        assertEquals(0, FinanceMath.balance(credit, rows))
        assertEquals(2_000_000, FinanceMath.totals(rows).expense)
        assertEquals(-2_000_000, FinanceMath.totals(rows).net)
    }

    @Test fun initialBalancesNeverCountAsIncome() {
        assertEquals(10_000_000, FinanceMath.totalBalance(listOf(bank), emptyList()))
        assertEquals(0, FinanceMath.totals(emptyList()).income)
    }

    @Test fun totalWalletRespectsInclusionAndNegativeDebt() {
        val indebted = credit.copy(initialBalance = -2_000_000)
        assertEquals(8_500_000, FinanceMath.totalBalance(listOf(bank, cash, indebted), emptyList()))
        assertEquals(10_500_000, FinanceMath.totalBalance(
            listOf(bank, cash, indebted.copy(includeInTotal = false)), emptyList()
        ))
        val move = transfer(300_000, "bank", "cash")
        assertEquals(9_700_000, FinanceMath.totalBalance(
            listOf(bank, cash.copy(includeInTotal = false)), listOf(move)
        ))
    }

    @Test fun editingAndDeletingUseCurrentLedgerRows() {
        val original = expense(200_000, "bank")
        val edited = original.copy(amount = 300_000)
        assertEquals(9_800_000, FinanceMath.balance(bank, listOf(original)))
        assertEquals(9_700_000, FinanceMath.balance(bank, listOf(edited)))
        assertEquals(10_000_000, FinanceMath.balance(bank, emptyList()))
    }

    @Test fun childCategoriesAggregateIntoParent() {
        val parent = food
        val child = food.copy(id = "groceries", parentId = parent.id)
        val rows = listOf(expense(100, "bank").copy(categoryId = parent.id),
            expense(200, "bank").copy(id = "second", categoryId = child.id))
        assertEquals(mapOf(parent.id to 300L), FinanceMath.categoryTotals(
            rows, LedgerType.EXPENSE, mapOf(parent.id to null, child.id to parent.id)
        ))
    }

    @Test fun dateRangeIsStartInclusiveAndEndExclusive() {
        val rows = listOf(
            income(100, "bank").copy(id = "a", transactionDate = 10),
            income(200, "bank").copy(id = "b", transactionDate = 20),
            income(300, "bank").copy(id = "c", transactionDate = 30)
        )
        assertEquals(listOf("b"), FinanceMath.filtered(rows, null, setOf("bank"), 20, 30).map { it.id })
    }

    @Test fun invalidTransfersAndBackupsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            FinanceRepository.validateTransaction(transfer(100, "bank", "bank").toEntity(),
                listOf(bank, cash).map { it.toEntity() }, listOf(food, salary).map { it.toEntity() })
        }
        assertThrows(IllegalArgumentException::class.java) {
            FinanceRepository.validateTransaction(transfer(0, "bank", "cash").toEntity(),
                listOf(bank, cash).map { it.toEntity() }, listOf(food, salary).map { it.toEntity() })
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(LedgerSnapshot(
                listOf(bank, cash).map { it.toEntity() }, listOf(food, salary).map { it.toEntity() },
                listOf(expense(10, "missing").toEntity()), AppSettings()
            ))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(LedgerSnapshot(
                listOf(bank, bank).map { it.toEntity() }, listOf(food, salary).map { it.toEntity() }, emptyList(), AppSettings()
            ))
        }
    }

    @Test fun backupAcceptsAValidLedgerAndRejectsBrokenSettings() {
        val valid = LedgerSnapshot(
            listOf(bank, cash).map { it.toEntity() }, listOf(food, salary).map { it.toEntity() },
            listOf(expense(100, "bank"), transfer(50, "bank", "cash")).map { it.toEntity() },
            AppSettings(lastWalletId = bank.id)
        )
        BackupValidator.validate(valid)
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validate(valid.copy(settings = AppSettings(lastWalletId = "missing")))
        }
    }

    @Test fun transactionRelationshipsRejectWrongCategoryAndTransferCategory() {
        assertThrows(IllegalArgumentException::class.java) {
            FinanceRepository.validateTransaction(
                income(100, "bank").copy(categoryId = food.id).toEntity(),
                listOf(bank.toEntity()), listOf(food, salary).map { it.toEntity() }
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            FinanceRepository.validateTransaction(
                transfer(100, "bank", "cash").copy(categoryId = food.id).toEntity(),
                listOf(bank, cash).map { it.toEntity() }, listOf(food, salary).map { it.toEntity() }
            )
        }
    }

    @Test fun completeCreditCardAcceptanceScenario() {
        val bank = wallet("bank", 10_000_000)
        val cash = wallet("cash", 2_000_000)
        val credit = wallet("credit", 0, "CREDIT")
        val wallets = listOf(bank, cash, credit)
        var rows = emptyList<Transaction>()
        fun verify(bankBalance: Long, cashBalance: Long, creditBalance: Long,
                   total: Long, income: Long, expense: Long) {
            assertEquals(bankBalance, FinanceMath.balance(bank, rows))
            assertEquals(cashBalance, FinanceMath.balance(cash, rows))
            assertEquals(creditBalance, FinanceMath.balance(credit, rows))
            assertEquals(total, FinanceMath.totalBalance(wallets, rows))
            val report = FinanceMath.filtered(rows, null, wallets.map { it.id }.toSet(), 0, 10)
            assertEquals(rows.size, report.size)
            assertEquals(income, FinanceMath.totals(report).income)
            assertEquals(expense, FinanceMath.totals(report).expense)
            assertEquals(income - expense, FinanceMath.totals(report).net)
        }
        verify(10_000_000, 2_000_000, 0, 12_000_000, 0, 0)
        rows = rows + transfer(1_000_000, "bank", "cash").copy(id = "withdrawal")
        verify(9_000_000, 3_000_000, 0, 12_000_000, 0, 0)
        rows = rows + expense(500_000, "credit").copy(id = "purchase")
        verify(9_000_000, 3_000_000, -500_000, 11_500_000, 0, 500_000)
        val repayment = transfer(500_000, "bank", "credit").copy(id = "repayment")
        rows = rows + repayment
        verify(8_500_000, 3_000_000, 0, 11_500_000, 0, 500_000)
        rows = rows.map { if (it.id == repayment.id) it.copy(amount = 300_000) else it }
        verify(8_700_000, 3_000_000, -200_000, 11_500_000, 0, 500_000)
        rows = rows.filterNot { it.id == repayment.id }
        verify(9_000_000, 3_000_000, -500_000, 11_500_000, 0, 500_000)
    }

    @Test fun excludedWalletTransferChangesTotalWithoutChangingReport() {
        val excluded = cash.copy(includeInTotal = false)
        val move = transfer(300_000, "bank", "cash")
        assertEquals(9_700_000, FinanceMath.totalBalance(listOf(bank, excluded), listOf(move)))
        val report = FinanceMath.filtered(listOf(move), null, setOf("bank"), 0, 10)
        assertEquals(1, report.size)
        assertEquals(0L, FinanceMath.totals(report).income)
        assertEquals(0L, FinanceMath.totals(report).expense)
        assertEquals(emptyMap<String, Long>(), FinanceMath.categoryTotals(
            report, LedgerType.EXPENSE, mapOf(food.id to null)
        ))
    }

    @Test fun archivedRecordsRemainInHistoryAndReports() {
        val archivedBank = bank.copy(isArchived = true)
        val archivedFood = food.copy(isArchived = true)
        val purchase = expense(200, "bank").copy(categoryId = archivedFood.id)
        val report = FinanceMath.filtered(listOf(purchase), null, setOf(archivedBank.id), 0, 10)
        assertEquals(listOf(purchase), report)
        assertEquals(200L, FinanceMath.totals(report).expense)
        assertEquals(mapOf(archivedFood.id to 200L), FinanceMath.categoryTotals(
            report, LedgerType.EXPENSE, mapOf(archivedFood.id to null)
        ))
    }

    @Test fun emptyAndMonthBoundaryPeriodsAreExact() {
        val from = java.time.LocalDate.of(2026, 12, 1)
            .atStartOfDay(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli()
        val end = java.time.LocalDate.of(2027, 1, 1)
            .atStartOfDay(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli()
        val rows = listOf(
            income(100, "bank").copy(id = "before", transactionDate = from - 1),
            income(200, "bank").copy(id = "first", transactionDate = from),
            income(300, "bank").copy(id = "last", transactionDate = end - 1),
            income(400, "bank").copy(id = "after", transactionDate = end)
        )
        val december = FinanceMath.filtered(rows, null, setOf("bank"), from, end)
        assertEquals(listOf("first", "last"), december.map { it.id })
        assertEquals(500L, FinanceMath.totals(december).income)
        assertEquals(com.lieumanh.fintracking.domain.Totals(), FinanceMath.totals(emptyList()))
    }

    @Test fun invalidTransactionReportsTypedReason() {
        val error = assertThrows(LedgerValidationException::class.java) {
            FinanceRepository.validateTransaction(transfer(0, "bank", "cash").toEntity(),
                listOf(bank, cash).map { it.toEntity() },
                listOf(food, salary).map { it.toEntity() })
        }
        assertEquals(LedgerValidationReason.AMOUNT_NOT_POSITIVE, error.reason)
    }

    private fun wallet(id: String, opening: Long, type: String = "BANK") = Wallet(
        id, id, type, "wallet", 0xFF219653, opening, null, true, 0, false, 0, 0
    )

    private fun category(id: String, type: String) = Category(
        id, id, type, null, "more", 0xFF219653, 0, false, null, 0, 0
    )

    private fun income(amount: Long, destination: String) = Transaction(
        "income", LedgerType.INCOME, amount, null, destination, salary.id, "", 1, 0, 0
    )

    private fun expense(amount: Long, source: String) = Transaction(
        "expense", LedgerType.EXPENSE, amount, source, null, food.id, "", 1, 0, 0
    )

    private fun transfer(amount: Long, source: String, destination: String) = Transaction(
        "transfer", LedgerType.TRANSFER, amount, source, destination, null, "", 1, 0, 0
    )
}
