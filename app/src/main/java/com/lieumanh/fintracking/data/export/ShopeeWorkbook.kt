package com.lieumanh.fintracking.data.export

import com.lieumanh.fintracking.data.export.XlsxCell.Companion.amount
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.count
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.text
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.timestamp
import com.lieumanh.fintracking.domain.ShopeeSpending
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.review.scopeId
import java.time.Instant
import java.time.ZoneId

internal fun orderExportId(id: String, privacy: AiWorkbookPrivacy?): String =
    if (privacy?.includeIds == false) scopeId(id).replaceFirst("wallet-", "order-") else id

internal fun shopeeItemsSheet(
    transactions: List<Transaction>, categories: Map<String, Category>, zone: ZoneId,
    walletName: (String) -> String?, privacy: AiWorkbookPrivacy? = null
): SheetSpec {
    val headers = listOf(
        "Item ID", "Parent Transaction ID", "Role", "Payment date", "Wallet", "Category", "Sub-category",
        "Allocated VND", "Wallet posting VND", "Description", "Note", "Order reference",
        "Spending nature", "Recurrence", "Purchase intent", "Parent allocation status"
    )
    return SheetSpec("Shopee Order Items", headers.map { maxOf(it.length + 2, 22) }, 1) {
        row(headers.map { text(it, CellStyle.HEADER) })
        transactions.forEach { payment ->
            val order = payment.combinedOrder ?: return@forEach
            val status = order.allocation(payment.amount).status.name
            order.items.forEach { item ->
                val historical = item.expense
                val classification = historical?.classification
                val includeDetails = privacy?.includeNotes != false
                row(
                    text(orderExportId(item.id, privacy)), text(orderExportId(payment.id, privacy)),
                    text("COMBINED_CHILD"), timestamp(Instant.ofEpochMilli(payment.transactionDate).atZone(zone).toLocalDateTime()),
                    text(payment.sourceWalletId?.let(walletName)), text(categories[payment.categoryId]?.name),
                    text(historical?.categoryName ?: categories[item.subcategoryId]?.name),
                    amount(item.amount), amount(0L),
                    text(item.description.takeIf { includeDetails }), text(item.note.takeIf { includeDetails }),
                    text(item.reference.takeIf { includeDetails }), text(classification?.nature?.name),
                    text(classification?.recurrence?.name), text(classification?.intent?.name), text(status)
                )
            }
        }
    }
}

internal fun shopeeSpendingSheet(summaries: List<Pair<String, ShopeeSpending>>) =
    SheetSpec("Shopee Spending", listOf(36, 29, 33, 25, 24), 1) {
        row(listOf("Period", "Measure", "Sub-category", "Amount VND", "Count").map { text(it, CellStyle.HEADER) })
        summaries.forEach { (period, summary) ->
            row(text(period), text("TOTAL"), null, amount(summary.total), count(summary.payments))
            row(text(period), text("COMBINED_PAYMENTS"), null, null, count(summary.combinedPayments))
            row(text(period), text("INCOMPLETE_COMBINED_PAYMENTS"), null, null, count(summary.pendingOrders))
            row(text(period), text("ORDER_ITEMS"), null, null, count(summary.childCount))
            row(text(period), text("UNALLOCATED"), null, amount(summary.unallocated))
            row(text(period), text("AVERAGE_PAYMENT"), null, summary.averagePayment?.let { amount(it) })
            row(text(period), text("AVERAGE_ORDER_ITEM"), null, summary.averageChild?.let { amount(it) })
            summary.subcategories.forEach { bucket ->
                row(text(period), text("SUBCATEGORY"), text(bucket.category.name),
                    amount(bucket.amount), count(bucket.childCount))
            }
        }
    }
