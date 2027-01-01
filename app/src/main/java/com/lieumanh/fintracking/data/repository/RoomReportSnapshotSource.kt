package com.lieumanh.fintracking.data.repository

import androidx.room.withTransaction
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.mapper.withCombinedOrders
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSection
import com.lieumanh.fintracking.domain.ReportSnapshot
import com.lieumanh.fintracking.domain.ReportSnapshotSource

class RoomReportSnapshotSource(private val database: AppDatabase) : ReportSnapshotSource {
    override suspend fun read(request: ReportExportRequest): ReportSnapshot = database.withTransaction {
        val dao = database.financeDao()
        ReportSnapshot(
            dao.allWallets().map { it.toDomain() },
            dao.allCategories().map { it.toDomain() },
            dao.reportTransactions(
                request.range.fromMillis(request.zone),
                request.range.toExclusiveMillis(request.zone),
                request.walletId,
                ReportSection.TRANSFERS in request.sections
            ).withCombinedOrders(database.combinedOrderDao())
        )
    }
}
