package com.lieumanh.fintracking

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lieumanh.fintracking.app.AppContainer
import com.lieumanh.fintracking.app.FinanceApp
import com.lieumanh.fintracking.ui.theme.FinTheme
import com.lieumanh.fintracking.ui.reports.ReportExportViewModel
import androidx.compose.runtime.getValue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer(application)
        setContent {
            val model: MainViewModel = viewModel(factory = container.mainViewModelFactory)
            val reportExport: ReportExportViewModel = viewModel(factory = container.reportExportViewModelFactory)
            val state by model.uiState.collectAsStateWithLifecycle()
            FinTheme(state.settings) {
                FinanceApp(state, model, reportExport, container.aiReviewViewModelFactory)
            }
        }
    }
}
