package com.lieumanh.fintracking

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.mutableStateOf
import com.lieumanh.fintracking.app.quick.QuickNotifications
import com.lieumanh.fintracking.app.quick.QuickTransactionIntents
import com.lieumanh.fintracking.app.quick.QuickTransactionRequest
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
    private val notifications by lazy { QuickNotifications.get(application) }
    private val quickRequest = mutableStateOf<QuickTransactionRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        quickRequest.value = when {
            savedInstanceState == null -> QuickTransactionIntents.read(intent)
            savedInstanceState.getBoolean("quickManage") -> QuickTransactionRequest.Manage
            savedInstanceState.getBoolean("quickPending") ->
                QuickTransactionRequest.Add(savedInstanceState.getString("quickWallet"))
            else -> null
        }
        notifications.start()
        val container = AppContainer(application)
        setContent {
            val model: MainViewModel = viewModel(factory = container.mainViewModelFactory)
            val reportExport: ReportExportViewModel = viewModel(factory = container.reportExportViewModelFactory)
            val state by model.uiState.collectAsStateWithLifecycle()
            FinTheme(state.settings) {
                FinanceApp(
                    state, model, reportExport, container.aiReviewViewModelFactory,
                    notifications, quickRequest.value, { quickRequest.value = null },
                    insightsFactory = container.insightsViewModelFactory
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        QuickTransactionIntents.read(intent)?.let { quickRequest.value = it }
    }

    override fun onResume() {
        super.onResume()
        notifications.refreshPermission()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        when (val request = quickRequest.value) {
            is QuickTransactionRequest.Add -> {
                outState.putBoolean("quickPending", true)
                outState.putString("quickWallet", request.walletId)
            }
            QuickTransactionRequest.Manage -> outState.putBoolean("quickManage", true)
            null -> Unit
        }
    }
}
