package com.lieumanh.fintracking

import com.lieumanh.fintracking.data.export.ExcelLimitException
import com.lieumanh.fintracking.data.export.FinancialWorkbook
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ExcelReport
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSection
import com.lieumanh.fintracking.domain.ReportSnapshot
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.system.measureTimeMillis
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

class FinancialWorkbookTest {
    private val day = LocalDate.of(2026, 12, 1)
    private val request = ReportExportRequest(null, DateRange(day, day.plusDays(30)), CalendarPeriod.MONTH, ZoneOffset.UTC)
    private val millis = request.range.fromMillis(request.zone) + 1_234
    private val note = "=HYPERLINK(\"https://example.test\")\nCà phê & bánh <3 ☕\r\n_x0041_"
    private val wallet = Wallet("0001", "+Tiền mặt", "CASH", "", 0, 0, null, true, 0, false, millis, millis)
    private val other = wallet.copy(id = "0002", name = "@Thẻ", type = "CREDIT", includeInTotal = false)
    private val expense = Transaction("000388", LedgerType.EXPENSE, 123_456_789_012_345, wallet.id, null,
        null, note, millis, millis, millis)
    private val income = expense.copy(id = "000389", type = LedgerType.INCOME, amount = 200_000_000_000_000,
        sourceWalletId = null, destinationWalletId = wallet.id, transactionDate = millis + 1)
    private val transfer = expense.copy(id = "000390", type = LedgerType.TRANSFER, amount = 500,
        destinationWalletId = other.id)
    private val snapshot = ReportSnapshot(listOf(wallet, other), emptyList(), listOf(expense, income, transfer))

    @Test
    fun workbookContainsUsableNumbersDatesAndLiteralUnicodeText() {
        val parts = parts(request)
        assertEquals(10, parts.size)
        parts.values.forEach(::xml)
        assertEquals(listOf("Tổng quan", "Giao dịch", "Danh mục", "Ví", "Dòng thời gian"),
            xml(parts.getValue("xl/workbook.xml")).elements("sheet").map { it.getAttribute("name") })
        val sheet = parts.sheet(2)
        assertEquals(5, sheet.elements("row").size)
        assertEquals("A2:Q4", sheet.elements("autoFilter").single().getAttribute("ref"))
        assertEquals("2", sheet.elements("pane").single().getAttribute("ySplit"))
        assertEquals("inlineStr", sheet.cell("A4").getAttribute("t"))
        assertEquals(expense.id, sheet.cell("A4").textContent)
        assertEquals(wallet.name, sheet.cell("H4").textContent)
        assertEquals(note.replace("_x0041_", "_x005F_x0041_"), sheet.cell("O4").textContent)
        assertTrue(sheet.elements("f").isEmpty())
        assertEquals("n", sheet.cell("B4").getAttribute("t"))
        assertEquals("46357", sheet.cell("B4").textContent)
        assertEquals("164", xml(parts.getValue("xl/styles.xml")).elements("xf")
            .filter { it.hasAttribute("xfId") }[sheet.cell("B4").getAttribute("s").toInt()].getAttribute("numFmtId"))
        assertEquals("n", sheet.cell("K4").getAttribute("t"))
        assertEquals("-123456789012345", sheet.cell("K4").textContent)
        assertEquals("0", sheet.cell("L4").textContent)
        assertEquals("123456789012345", sheet.cell("M4").textContent)
        assertEquals("76543210987655", sheet.cell("K5").textContent)
        assertEquals("B10-B11", parts.sheet(1).cell("B12").getElementsByTagName("f").item(0).textContent)
        assertEquals("76543210987655", parts.sheet(1).cell("B12").getElementsByTagName("v").item(0).textContent)
        assertEquals("1", parts.sheet(3).cell("G3").textContent)
        assertEquals(34, parts.sheet(5).elements("row").size)
    }

    @Test
    fun enablingTransfersAddsOneTransferRowAndLeavesFinancialSheetsIdentical() {
        val standard = parts(request)
        val optional = parts(request.copy(sections = request.sections + ReportSection.TRANSFERS))
        for (number in 2..5) {
            val path = "xl/worksheets/sheet$number.xml"
            assertEquals(standard[path], optional[path])
        }
        val standardSummary = standard.sheet(1)
        val optionalSummary = optional.sheet(1)
        for (row in 10..17) {
            assertEquals(standardSummary.cell("B$row").textContent, optionalSummary.cell("B$row").textContent)
        }
        val transfers = optional.sheet(6)
        assertEquals(4, transfers.elements("row").size)
        assertEquals(transfer.id, transfers.cell("A4").textContent)
        assertEquals("@Thẻ", transfers.cell("F4").textContent)
        assertEquals("500", transfers.cell("H4").textContent)
    }

    @Test
    fun emptyAndSelectiveWorkbooksRemainReadable() {
        val empty = parts(request, snapshot.copy(transactions = emptyList()))
        assertEquals("0", empty.sheet(1).cell("B10").textContent)
        assertEquals("A2:Q2", empty.sheet(2).elements("autoFilter").single().getAttribute("ref"))
        val timelineOnly = parts(request.copy(sections = setOf(ReportSection.TIMELINE)))
        assertEquals(1, xml(timelineOnly.getValue("xl/workbook.xml")).elements("sheet").size)
        assertEquals("76543210987655", timelineOnly.sheet(1).cell("G34").textContent)
    }

    @Test
    fun refusesOverflowingExcelPrecisionAndOverlongNotes() {
        val limited = snapshot.copy(transactions = listOf(expense.copy(amount = 1_000_000_000_000_000)))
        assertThrows(ExcelLimitException::class.java) { parts(request, limited) }
        val excessText = snapshot.copy(transactions = listOf(expense.copy(note = "x".repeat(32_768))))
        assertThrows(ExcelLimitException::class.java) { parts(request, excessText) }
    }

    @Test
    fun streamsOneHundredThousandTransactions() {
        val file = Files.createTempFile("fintrack-synthetic-report", ".xlsx")
        try {
            val rows = List(100_000) { index ->
                val row = if (index % 8 == 0) income else expense
                row.copy(id = "transaction-$index", amount = (index + 1000) * 100L,
                    transactionDate = millis + index * 23_001L, note = "Hóa đơn số $index\nĂn uống, đi lại & mua sắm")
            }
            val elapsed = measureTimeMillis {
                Files.newOutputStream(file).use { write(it, request, snapshot.copy(transactions = rows)) }
            }
            val size = Files.size(file)
            println("Synthetic 100,000-row workbook: ${elapsed}ms, $size bytes")
            ZipFile(file.toFile()).use { zip ->
                assertEquals(10, zip.size())
                assertTrue(zip.getEntry("xl/worksheets/sheet2.xml").size > 20_000_000)
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }

    private fun parts(
        selection: ReportExportRequest,
        data: ReportSnapshot = snapshot
    ): Map<String, String> {
        val output = ByteArrayOutputStream()
        write(output, selection, data)
        return ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            buildMap {
                while (true) {
                    val entry = zip.nextEntry ?: break
                    put(entry.name, zip.readBytes().decodeToString())
                }
            }
        }
    }

    private fun write(output: OutputStream, selection: ReportExportRequest, data: ReportSnapshot) {
        val titles = mapOf(R.string.xlsx_summary to "Tổng quan", R.string.app_transactions to "Giao dịch",
            R.string.xlsx_categories to "Danh mục", R.string.app_wallets to "Ví", R.string.xlsx_timeline to "Dòng thời gian",
            R.string.xlsx_transfers to "Chuyển tiền", R.string.xlsx_yes to "Có", R.string.xlsx_no to "Không")
        FinancialWorkbook(selection, ExcelReport.calculate(selection, data), { titles[it] ?: "Nhãn $it" },
            { it.name }, Instant.ofEpochMilli(millis)).write(output)
    }

    private fun Map<String, String>.sheet(number: Int) = xml(getValue("xl/worksheets/sheet$number.xml"))

    private fun xml(value: String): Document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(ByteArrayInputStream(value.encodeToByteArray()))

    private fun Document.elements(tag: String): List<Element> = getElementsByTagName(tag).let { nodes ->
        List(nodes.length) { nodes.item(it) as Element }
    }

    private fun Document.cell(reference: String) = elements("c").single { it.getAttribute("r") == reference }
}
