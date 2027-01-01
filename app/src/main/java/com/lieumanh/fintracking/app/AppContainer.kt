package com.lieumanh.fintracking.app

import android.app.Application
import com.lieumanh.fintracking.BuildConfig
import com.lieumanh.fintracking.data.repository.RoomInsightsRepository
import com.lieumanh.fintracking.ui.insights.InsightsViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import com.lieumanh.fintracking.data.review.AiReviewRepository
import com.lieumanh.fintracking.ui.review.AiReviewViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lieumanh.fintracking.data.export.ReportDocumentStore
import com.lieumanh.fintracking.data.repository.RoomReportSnapshotSource
import com.lieumanh.fintracking.ui.reports.ReportExportViewModel
import com.lieumanh.fintracking.MainViewModel
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.BackupDocumentStore
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.repository.RoomLedgerRepository

/** Application-level manual dependency assembly. */
class AppContainer(private val application: Application) {
    private val database by lazy { AppDatabase.get(application) }
    private val repository by lazy {
        FinanceRepository(database, AppPreferences(application))
    }
    private val backupDocuments by lazy {
        BackupDocumentStore(application.contentResolver)
    }

    internal val reportExportViewModelFactory = viewModelFactory {
        initializer {
            val documents = ReportDocumentStore(
                RoomReportSnapshotSource(database), application.contentResolver, application.cacheDir
            )
            ReportExportViewModel(createSavedStateHandle(), documents, application)
        }
    }

    internal val aiReviewViewModelFactory = viewModelFactory {
        initializer {
            val source = RoomReportSnapshotSource(database)
            val documents = ReportDocumentStore(source, application.contentResolver, application.cacheDir)
            @Suppress("DEPRECATION")
            val version = application.packageManager.getPackageInfo(application.packageName, 0).versionName.orEmpty()
            AiReviewViewModel(AiReviewRepository(database), source, documents, application.contentResolver, version)
        }
    }

    internal val insightsViewModelFactory = viewModelFactory {
        initializer {
            val documents = ReportDocumentStore(
                RoomReportSnapshotSource(database), application.contentResolver, application.cacheDir
            )
            InsightsViewModel(RoomInsightsRepository(database), documents, BuildConfig.VERSION_NAME, createSavedStateHandle())
        }
    }

    val mainViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass == MainViewModel::class.java)
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(RoomLedgerRepository(repository), repository, backupDocuments, application) as T
        }
    }
}
