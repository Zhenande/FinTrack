package com.lieumanh.fintracking

import android.graphics.Bitmap
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import com.lieumanh.fintracking.data.export.ReportDocumentStore
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.mapper.toColumns
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.repository.RoomInsightsRepository
import com.lieumanh.fintracking.data.repository.RoomReportSnapshotSource
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.ui.insights.InsightsScreen
import com.lieumanh.fintracking.ui.insights.InsightsViewModel
import com.lieumanh.fintracking.ui.theme.FinTheme
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InsightsUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun overviewAndBudgetShowMonthToDateAndExactStatus() {
        val context = compose.activity.applicationContext
        assertEquals("com.lieumanh.fintracking.instrumented", context.packageName)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val day = LocalDate.of(2026, 12, 20)
        val time = day.minusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val repo = RoomInsightsRepository(database)
        val finance = FinanceRepository(database, AppPreferences(context))
        try {
            runBlocking {
                finance.saveWallet(WalletEntity("bank", "Bank", "BANK", "bank", 0, 0, null, true, 0, false, 1, 1))
                finance.saveCategory(CategoryEntity("coffee", "Coffee", "EXPENSE", null, "food", 0, 0, false, null, 1, 1))
                finance.saveCategory(CategoryEntity("salary", "Salary", "INCOME", null, "bank", 0, 1, false, null, 1, 1))
                repo.saveBudget(BudgetRule("coffee", "Coffee", YearMonth.from(day), BudgetRuleKind.RECURRING, 400_000))
                finance.saveTransaction(TransactionEntity("pay", "INCOME", 5_000_000, null, "bank", "salary", "", time, time, time))
                finance.saveTransaction(TransactionEntity("coffee", "EXPENSE", 380_000, "bank", null, "coffee", "", time, time, time,
                    ExpenseSnapshot(classification = ExpenseClassification(
                        SpendingNature.WANT, ExpenseRecurrence.VARIABLE, PurchaseIntent.PLANNED
                    )).toColumns()))
            }
            val model = InsightsViewModel(repo, ReportDocumentStore(RoomReportSnapshotSource(database),
                context.contentResolver, context.cacheDir), "test", SavedStateHandle(), ZoneOffset.UTC) { day }
            compose.runOnUiThread {
                compose.activity.setContent {
                    FinTheme(AppSettings(language = "EN", theme = "LIGHT")) {
                        InsightsScreen(model, "CODE", onBack = {}, onEditTransaction = {})
                    }
                }
            }
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("Net cash flow")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Month to date").assertIsDisplayed()
            capture("financial-insights-overview.png")
            compose.onNodeWithText("Budget performance").performClick()
            compose.onNodeWithText("Coffee").assertIsDisplayed()
            compose.onNodeWithText("Approaching limit", substring = true).assertIsDisplayed()
            capture("financial-insights-budget.png")
        } finally {
            compose.runOnUiThread { compose.activity.setContent {} }
            database.close()
        }
    }

    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val outputDirectory = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
        if (outputDirectory != null && (outputDirectory.isDirectory || outputDirectory.mkdirs())) {
            File(outputDirectory, name).outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } else if (Build.VERSION.SDK_INT >= 29) {
            // Keep the test artifact accessible after Gradle removes the isolated APK.
            val (read, write) = instrumentation.uiAutomation.executeShellCommandRw("cat > /data/local/tmp/" + name)
            ParcelFileDescriptor.AutoCloseOutputStream(write).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
            ParcelFileDescriptor.AutoCloseInputStream(read).use { it.readBytes() }
        } else {
            val directory = requireNotNull(compose.activity.getExternalFilesDir(null))
            File(directory, name).outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        }
    }
}

