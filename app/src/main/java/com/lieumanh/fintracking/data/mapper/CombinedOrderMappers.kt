package com.lieumanh.fintracking.data.mapper

import com.lieumanh.fintracking.data.local.CombinedOrderDao
import com.lieumanh.fintracking.data.local.CombinedOrderEntity
import com.lieumanh.fintracking.data.local.ShopeeOrderItemEntity
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.domain.model.Transaction

internal fun ShopeeOrderItemEntity.toDomain() = ShopeeOrderItem(
    id, amount, subcategoryId, description, note, reference, expense?.toDomain()
)

internal fun List<TransactionEntity>.withCombinedOrders(
    orders: List<CombinedOrderEntity>,
    items: List<ShopeeOrderItemEntity>
): List<Transaction> {
    val parentIds = orders.mapTo(HashSet()) { it.transactionId }
    val itemsByParent = items.groupBy { it.parentId }
    return map { row ->
        val order = if (row.id in parentIds) {
            CombinedOrder(itemsByParent[row.id].orEmpty().map { it.toDomain() })
        } else null
        row.toDomain().copy(combinedOrder = order)
    }
}

internal suspend fun List<TransactionEntity>.withCombinedOrders(dao: CombinedOrderDao): List<Transaction> =
    withCombinedOrders(dao.orders(), dao.items())
