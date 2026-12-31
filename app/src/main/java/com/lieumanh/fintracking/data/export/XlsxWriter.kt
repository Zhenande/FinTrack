package com.lieumanh.fintracking.data.export

import java.io.OutputStream
import java.io.Writer
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class ExcelLimitException : Exception()

internal enum class CellStyle(val format: Int = 0, val font: Int = 0, val fill: Int = 0) {
    DEFAULT, TITLE(font = 1), HEADER(font = 2, fill = 2), NOTE,
    DATE(164), TIME(165), TIMESTAMP(166), MONEY(167), INCOME(167, 3), EXPENSE(167, 4),
    PERCENT(168), TOTAL_LABEL(font = 1, fill = 3), TOTAL_MONEY(167, 1, 3), TOTAL_COUNT(font = 1, fill = 3)
}

internal data class XlsxCell(
    val value: String,
    val style: CellStyle,
    val numeric: Boolean = false,
    val formula: String? = null
) {
    companion object {
        fun text(value: String?, style: CellStyle = CellStyle.DEFAULT): XlsxCell? =
            value?.let { XlsxCell(it, style) }

        fun amount(value: BigInteger, style: CellStyle = CellStyle.MONEY, formula: String? = null): XlsxCell {
            // Excel preserves up to 15 decimal digits. Keep whole-VND cells exact and usable.
            if (value.abs() > MAX_WHOLE_AMOUNT) throw ExcelLimitException()
            return XlsxCell(value.toString(), style, numeric = true, formula = formula)
        }

        fun amount(value: Long, style: CellStyle = CellStyle.MONEY): XlsxCell =
            amount(BigInteger.valueOf(value), style)

        fun count(value: Int, total: Boolean = false): XlsxCell =
            XlsxCell(value.toString(), if (total) CellStyle.TOTAL_COUNT else CellStyle.DEFAULT, true)

        fun percent(value: BigDecimal): XlsxCell =
            decimal(value.setScale(12, RoundingMode.HALF_UP), CellStyle.PERCENT)

        fun date(value: LocalDate): XlsxCell = decimal(serial(value), CellStyle.DATE)

        fun time(value: LocalTime): XlsxCell = decimal(fraction(value), CellStyle.TIME)

        fun timestamp(value: LocalDateTime): XlsxCell =
            decimal(serial(value.toLocalDate()) + fraction(value.toLocalTime()), CellStyle.TIMESTAMP)

        private fun decimal(value: BigDecimal, style: CellStyle): XlsxCell =
            XlsxCell(value.stripTrailingZeros().toPlainString(), style, numeric = true)

        private fun fraction(value: LocalTime): BigDecimal = BigDecimal.valueOf(value.toNanoOfDay())
            .divide(BigDecimal.valueOf(86_400_000_000_000L), 16, RoundingMode.HALF_UP)

        private fun serial(value: LocalDate): BigDecimal {
            if (value < FIRST_DATE || value.year > 9999) throw ExcelLimitException()
            // The 1900 date system reserves serial 60 for Excel's fictional leap day.
            val leapAdjustment = if (value >= LocalDate.of(1900, 3, 1)) 1 else 0
            return BigDecimal.valueOf(value.toEpochDay() - FIRST_DATE.toEpochDay() + 1 + leapAdjustment)
        }

        private val FIRST_DATE = LocalDate.of(1900, 1, 1)
        private val MAX_WHOLE_AMOUNT = BigInteger("999999999999999")
    }
}

internal class XlsxSheet(private val xml: Writer, private val checkCancelled: () -> Unit) {
    var rowNumber = 0
        private set
    var filter: String? = null

    fun row(vararg cells: XlsxCell?) = row(cells.asList())

    fun row(cells: List<XlsxCell?>) {
        checkCancelled()
        if (++rowNumber > 1_048_576 || cells.size > 16_384) throw ExcelLimitException()
        xml.append("<row r=\"").append(rowNumber.toString()).append("\">")
        cells.forEachIndexed { index, cell ->
            if (cell != null) {
                xml.append("<c r=\"").append(column(index + 1)).append(rowNumber.toString())
                    .append("\" s=\"").append(cell.style.ordinal.toString())
                if (cell.numeric) {
                    xml.append("\" t=\"n\">")
                    cell.formula?.let { xml.append("<f>").append(it).append("</f>") }
                    xml.append("<v>").append(cell.value).append("</v>")
                } else {
                    xml.append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    xml.append(escapeSpreadsheetText(cell.value)).append("</t></is>")
                }
                xml.append("</c>")
            }
        }
        xml.append("</row>")
    }

    companion object {
        fun column(number: Int): String {
            var remaining = number
            return buildString {
                while (remaining > 0) {
                    remaining--
                    append('A' + remaining % 26)
                    remaining /= 26
                }
            }.reversed()
        }
    }
}

internal data class SheetSpec(
    val name: String,
    val widths: List<Int>,
    val frozenRows: Int,
    val rows: XlsxSheet.() -> Unit
)

/** Streams SpreadsheetML parts into a ZIP. Cells and worksheet XML are written one row at a time. */
internal object XlsxWriter {
    fun write(output: OutputStream, sheets: List<SheetSpec>, checkCancelled: () -> Unit = {}) {
        require(sheets.isNotEmpty())
        require(sheets.map { it.name.lowercase() }.distinct().size == sheets.size)
        require(sheets.all { it.name.length in 1..31 && it.name.none { ch -> ch in "[]:*?/\\\\" } &&
            !it.name.startsWith("'") && !it.name.endsWith("'") })
        ZipOutputStream(output.buffered()).use { zip ->
            zip.part("[Content_Types].xml") {
                append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
                append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
                append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
                override("/xl/workbook.xml", "sheet.main")
                override("/xl/styles.xml", "styles")
                sheets.indices.forEach { override("/xl/worksheets/sheet${it + 1}.xml", "worksheet") }
                append("</Types>")
            }
            zip.part("_rels/.rels") {
                relationships {
                    relationship(1, "officeDocument", "xl/workbook.xml")
                }
            }
            zip.part("xl/workbook.xml") {
                append("<workbook xmlns=\"$SHEET_NS\" xmlns:r=\"$OFFICE_REL\">")
                append("<bookViews><workbookView/></bookViews><sheets>")
                sheets.forEachIndexed { index, spec ->
                    val id = index + 1
                    append("<sheet name=\"").append(escapeSpreadsheetText(spec.name))
                        .append("\" sheetId=\"$id\" r:id=\"rId$id\"/>")
                }
                append("</sheets></workbook>")
            }
            zip.part("xl/_rels/workbook.xml.rels") {
                relationships {
                    sheets.indices.forEach { relationship(it + 1, "worksheet", "worksheets/sheet${it + 1}.xml") }
                    relationship(sheets.size + 1, "styles", "styles.xml")
                }
            }
            zip.part("xl/styles.xml") { append(styles()) }
            sheets.forEachIndexed { index, spec ->
                zip.part("xl/worksheets/sheet${index + 1}.xml") {
                    append("<worksheet xmlns=\"$SHEET_NS\">")
                    append("<sheetViews><sheetView workbookViewId=\"0\">")
                    if (spec.frozenRows > 0) {
                        val cell = "A${spec.frozenRows + 1}"
                        append("<pane ySplit=\"${spec.frozenRows}\" topLeftCell=\"$cell\" activePane=\"bottomLeft\" state=\"frozen\"/>")
                        append("<selection pane=\"bottomLeft\" activeCell=\"$cell\" sqref=\"$cell\"/>")
                    }
                    append("</sheetView></sheetViews><sheetFormatPr defaultRowHeight=\"16\"/><cols>")
                    spec.widths.forEachIndexed { col, width ->
                        val number = col + 1
                        append("<col min=\"$number\" max=\"$number\" width=\"$width\" customWidth=\"1\"/>")
                    }
                    append("</cols><sheetData>")
                    val sheet = XlsxSheet(this, checkCancelled)
                    spec.rows(sheet)
                    append("</sheetData>")
                    sheet.filter?.let { append("<autoFilter ref=\"$it\"/>") }
                    append("</worksheet>")
                }
            }
        }
    }

    private fun ZipOutputStream.part(path: String, body: Writer.() -> Unit) {
        putNextEntry(ZipEntry(path))
        val writer = bufferedWriter(Charsets.UTF_8)
        writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        writer.body()
        writer.flush()
        closeEntry()
    }

    private fun Writer.override(path: String, kind: String) {
        append("<Override PartName=\"$path\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.$kind+xml\"/>")
    }

    private fun Writer.relationships(body: Writer.() -> Unit) {
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        body()
        append("</Relationships>")
    }

    private fun Writer.relationship(id: Int, kind: String, target: String) {
        append("<Relationship Id=\"rId$id\" Type=\"$OFFICE_REL/$kind\" Target=\"$target\"/>")
    }

    private fun styles(): String = buildString {
        append("<styleSheet xmlns=\"$SHEET_NS\">")
        append("<numFmts count=\"5\">")
        listOf("yyyy-mm-dd", "hh:mm:ss.000", "yyyy-mm-dd hh:mm:ss.000", "#,##0", "0.00%")
            .forEachIndexed { index, format -> append("<numFmt numFmtId=\"${164 + index}\" formatCode=\"$format\"/>") }
        append("</numFmts><fonts count=\"5\">")
        listOf("FF202B32", "FF202B32", "FFFFFFFF", "FF16603A", "FFAB2B2B").forEachIndexed { index, color ->
            append("<font>")
            if (index == 1 || index == 2) append("<b/>")
            append("<sz val=\"11\"/><color rgb=\"$color\"/><name val=\"Calibri\"/></font>")
        }
        append("</fonts><fills count=\"4\"><fill><patternFill patternType=\"none\"/></fill>")
        append("<fill><patternFill patternType=\"gray125\"/></fill>")
        listOf("FF245448", "FFE5F0EB").forEach {
            append("<fill><patternFill patternType=\"solid\"><fgColor rgb=\"$it\"/><bgColor indexed=\"64\"/></patternFill></fill>")
        }
        append("</fills><borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>")
        append("<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>")
        append("<cellXfs count=\"${CellStyle.entries.size}\">")
        CellStyle.entries.forEach { style ->
            append("<xf numFmtId=\"${style.format}\" fontId=\"${style.font}\" fillId=\"${style.fill}\" borderId=\"0\" xfId=\"0\"")
            if (style.format != 0) append(" applyNumberFormat=\"1\"")
            if (style.font != 0) append(" applyFont=\"1\"")
            if (style.fill != 0) append(" applyFill=\"1\"")
            if (style == CellStyle.NOTE || style == CellStyle.HEADER) {
                append(" applyAlignment=\"1\"><alignment vertical=\"top\" wrapText=\"1\"/></xf>")
            } else append("/>")
        }
        append("</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>")
    }

    private const val SHEET_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val OFFICE_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
}

private val spreadsheetEscape = Regex("_x[0-9a-fA-F]{4}_")

private fun escapeSpreadsheetText(value: String): String {
    if (value.length > 32_767) throw ExcelLimitException()
    return buildString(value.length) {
        value.forEachIndexed { index, char ->
            when (char) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\r' -> append("&#13;")
                '_' -> if (spreadsheetEscape.matchAt(value, index) != null) append("_x005F_") else append(char)
                else -> {
                    val invalid = (char < ' ' && char != '\t' && char != '\n') || char in '\uFFFE'..'\uFFFF' ||
                        (char.isHighSurrogate() && value.getOrNull(index + 1)?.isLowSurrogate() != true) ||
                        (char.isLowSurrogate() && value.getOrNull(index - 1)?.isHighSurrogate() != true)
                    if (invalid) append("_x").append(char.code.toString(16).padStart(4, '0')).append('_')
                    else append(char)
                }
            }
        }
    }
}
