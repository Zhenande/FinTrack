package com.lieumanh.fintracking

import com.lieumanh.fintracking.data.export.AiWorkbook
import com.lieumanh.fintracking.domain.ReportSnapshot
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.review.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.zip.ZipInputStream
import org.junit.Assert.*
import org.junit.Test

class AiWorkbookTest {
    private val month = YearMonth.of(2026, 12)
    private val end = LocalDate.of(2026, 12, 17)
    private val request = reviewRequest("private-wallet-id", month, end, ZoneOffset.UTC)
    private val wallet = Wallet("private-wallet-id", "private-wallet-name", "BANK", "", 0, 1000,
        null, true, 0, false, 1, 1)
    private val other = wallet.copy(id = "other-wallet-id", includeInTotal = false)
    private val category = Category("private-category-id", "Food", LedgerType.EXPENSE, null, "", 0,
        0, true, null, 1, 1)
    private val rows = listOf(
        row("private-id-current", 12, 50),
        row("private-id-history", 10, 30),
        row("private-id-transfer", 12, 999).copy(type = LedgerType.TRANSFER, destinationWalletId = other.id),
        row("private-id-other-wallet", 12, 999).copy(sourceWalletId = other.id)
    )
    private val snapshot = ReportSnapshot(listOf(wallet, other), listOf(category), rows)
    private val ai = AiAnalysis.calculate(request, 6, snapshot)
    private val identity = ReviewIdentity("12345678-1234-4321-9234-1234567890ab", month.atDay(1), end,
        scopeId(wallet.id), AI_CURRENCY, "vi")
    private val manifest = ExportManifest(identity, wallet.id, ZoneOffset.UTC, 6, ai.fingerprint,
        Instant.parse("2026-12-17T10:00:00Z"), ai.current.totals.income, ai.current.totals.expense)

    @Test fun historicalRangesRespectScopeAndDistinguishZeroFromUnavailable() {
        assertEquals(50.toBigInteger(), ai.current.totals.expense)
        assertEquals(6, ai.history.size)
        assertEquals(Completeness.UNAVAILABLE, ai.history.first().completeness)
        assertEquals(Completeness.ZERO_IN_LEDGER, ai.history.last().completeness)
        val october = ai.history[4]
        assertEquals(Completeness.RECORDED, october.completeness)
        assertEquals(30.toBigInteger(), october.report.categories.single().slice.amount)
        assertTrue(ai.current.transfers.isEmpty())
        val amended = AiAnalysis.calculate(request, 6, snapshot.copy(
            transactions = listOf(rows.first().copy(amount = 77)) + rows.drop(1)))
        assertNotEquals(ai.fingerprint, amended.fingerprint)
        assertEquals(ai.fingerprint, AiAnalysis.calculate(request, 6,
            snapshot.copy(transactions = rows.reversed())).fingerprint)
    }

    @Test fun workbookProvidesMetadataAndTogglesSensitiveFields() {
        val standard = workbook(AiExportOptions())
        val parts = standard.getValue("xl/workbook.xml")
        for (sheet in listOf("Summary", "Transactions", "Categories", "Wallets", "Timeline",
            "HistoricalSummary", "HistoricalCategories", "UserContext", "Metadata")) assertTrue(parts.contains(sheet))
        assertFalse(parts.contains("Transfers"))
        val xml = standard.values.joinToString()
        assertFalse(xml.contains("private-id-history"))
        assertFalse(xml.contains(wallet.name))
        assertFalse(xml.contains(wallet.id))
        assertFalse(xml.contains(category.id))
        assertFalse(xml.contains("private memo"))
        assertTrue(xml.contains("Wallet 1"))
        assertTrue(xml.contains("data_fingerprint_sha256"))
        assertTrue(xml.contains(identity.reportId))
        assertTrue(xml.contains("IN_PROGRESS"))
        assertTrue(xml.contains("2026-12-17"))
        val privateData = workbook(AiExportOptions(notes = true, walletNames = true, internalIds = true,
            includeContext = true, context = mapOf("household_size" to "2", "financial_goals" to "Pay down debt")))
        val combined = privateData.values.joinToString()
        assertTrue(combined.contains(wallet.name))
        assertTrue(combined.contains("private-id-current"))
        assertTrue(combined.contains("private memo"))
        assertTrue(combined.contains("Pay down debt"))
        assertFalse(combined.contains("private-id-history"))
    }

    private fun workbook(options: AiExportOptions): Map<String, String> {
        val bytes = ByteArrayOutputStream()
        AiWorkbook(manifest, ai, options, "1.0", incompleteMonth = true).write(bytes)
        return ZipInputStream(ByteArrayInputStream(bytes.toByteArray())).use { zip ->
            buildMap {
                while (true) {
                    val entry = zip.nextEntry ?: break
                    put(entry.name, zip.readBytes().decodeToString())
                }
            }
        }
    }

    private fun row(id: String, month: Int, amount: Long) = Transaction(id, LedgerType.EXPENSE, amount,
        wallet.id, null, category.id, "=private memo", Instant.parse("2026-${month}-01T08:00:00Z").toEpochMilli(), 1, 1)
}
