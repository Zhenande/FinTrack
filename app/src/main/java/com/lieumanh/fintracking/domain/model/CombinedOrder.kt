package com.lieumanh.fintracking.domain.model

import com.lieumanh.fintracking.domain.insights.ExpenseSnapshot
import java.math.BigInteger

const val SHOPEE_CATEGORY_KEY = "shopee"

val Category.supportsCombinedOrders: Boolean
    get() = type == LedgerType.EXPENSE && parentId == null && systemKey == SHOPEE_CATEGORY_KEY

enum class AllocationStatus { PENDING, PARTIAL, COMPLETE, INVALID }

data class ShopeeOrderItem(
    val id: String,
    val amount: Long,
    val subcategoryId: String,
    val description: String,
    val note: String,
    val reference: String = "",
    val expense: ExpenseSnapshot? = null
)

data class CombinedOrder(val items: List<ShopeeOrderItem> = emptyList()) {
    fun allocation(payment: Long): OrderAllocation {
        val allocated = items.fold(BigInteger.ZERO) { total, item -> total + item.amount.toBigInteger() }
        val remaining = payment.toBigInteger() - allocated
        val status = when {
            payment <= 0 || remaining.signum() < 0 || items.any { it.amount <= 0 } ->
                AllocationStatus.INVALID
            allocated.signum() == 0 -> AllocationStatus.PENDING
            remaining.signum() == 0 -> AllocationStatus.COMPLETE
            else -> AllocationStatus.PARTIAL
        }
        return OrderAllocation(payment, allocated, remaining, status)
    }
}

data class OrderAllocation(
    val payment: Long,
    val allocated: BigInteger,
    val remaining: BigInteger,
    val status: AllocationStatus
) {
    val needsAllocation: Boolean
        get() = status == AllocationStatus.PENDING || status == AllocationStatus.PARTIAL
}
