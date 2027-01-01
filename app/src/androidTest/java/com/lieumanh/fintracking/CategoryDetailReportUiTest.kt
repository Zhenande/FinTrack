package com.lieumanh.fintracking

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.theme.FinTheme
import com.lieumanh.fintracking.ui.transactions.ReportHistory
import com.lieumanh.fintracking.ui.transactions.TransactionsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class CategoryDetailReportUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val wallet = Wallet("cash", "Cash", "CASH", "cash", 0, 0, null, true, 0, false, 1, 1)
    private val shop = Category("shop", "Shopee", LedgerType.EXPENSE, null, "bag", 0xFFF15B39, 0, false,
        "shopee", 1, 1)
    private val kids = shop.copy(id = "kids", name = "Con", parentId = shop.id, icon = "family",
        systemKey = null, color = 0xFF187A53)
    private val pets = kids.copy(id = "pets", name = "Pets", icon = "pet", color = 0xFF77AE8C)
    private val home = kids.copy(id = "home", name = "Houseware", icon = "home", color = 0xFFB890CC)
    private val transport = shop.copy(id = "transport", name = "Transport", icon = "car", systemKey = null,
        color = 0xFF526CB4)
    private val december = LocalDate.of(2026, 12, 1)
    private val payment = expense("payment", shop, 1_200_000, "December combined order", 31).copy(
        combinedOrder = CombinedOrder(listOf(
            ShopeeOrderItem("diapers", 900_000, kids.id, "Baby diapers", ""),
            ShopeeOrderItem("aquarium", 300_000, pets.id, "Aquarium food", "")
        ))
    )
    private val rows = listOf(
        payment,
        expense("dishes", home, 600_000, "Kitchen supplies", 31),
        expense("clothes", kids, 900_000, "Children’s clothing", 24),
        expense("pet-food", pets, 1_050_000, "Pet supplies", 24),
        expense("lighting", home, 300_000, "Home lighting", 15),
        expense("gift", shop, 450_000, "Gift purchase", 15),
        expense("parking", transport, 1_250_000, "Parking", 30)
    )

    @Test fun chartAndRowsFilterTheHistoryAndPreserveTheCategoryTotal() {
        var opened: String? = null
        var itemOpened: String? = null
        show(shop, onOpen = { opened = it }, onOpenItem = { parent, item -> itemOpened = "$parent/$item" })
        awaitText("Sub-category breakdown")
        compose.onNodeWithText("6 transactions").assertIsDisplayed()
        compose.onNodeWithText("4,500,000 ₫").assertIsDisplayed()
        capture("category-report-default.png")

        val chart = compose.onNodeWithContentDescription("Category breakdown chart", substring = true)
        // Clockwise from twelve o'clock, the first 40% includes the rightmost point.
        chart.performTouchInput { click(center.copy(x = width * 0.94f)) }
        scrollTo("Filtered by: Con")
        scrollTo("Clear filter").performClick()

        val petsRow = hasText("Pets") and hasClickAction()
        list().performScrollToNode(petsRow)
        compose.onNode(petsRow).performClick()
        scrollTo("Filtered by: Pets")
        list().performScrollToIndex(0)
        compose.onNodeWithText("4,500,000 ₫").assertIsDisplayed()
        capture("category-report-selected.png")

        list().performScrollToNode(hasText("Matching expense:", substring = true))
        compose.onNodeWithText("Matching expense: 300,000 ₫").assertIsDisplayed()
        compose.onNodeWithText("Full order: 1,200,000 ₫", substring = true).assertExists()
        compose.onNodeWithText("December combined order", substring = true).performClick()
        compose.runOnIdle { assertEquals(payment.id, opened) }
        compose.onNodeWithContentDescription("Expand order items").performClick()
        scrollTo("Aquarium food").performClick()
        compose.runOnIdle { assertEquals("payment/aquarium", itemOpened) }
        compose.onNodeWithText("Baby diapers").assertDoesNotExist()
        compose.onNodeWithText("Kitchen supplies", substring = true).assertDoesNotExist()
        capture("category-report-selected-transactions.png")
        compose.onNodeWithContentDescription("Collapse order items").performClick()
        compose.onNodeWithText("Aquarium food").assertDoesNotExist()
        scrollTo("Pet supplies", substring = true).assertIsDisplayed()

        list().performScrollToNode(petsRow and isSelected())
        compose.onNode(petsRow and isSelected()).performClick()
        scrollTo("Kitchen supplies", substring = true).assertIsDisplayed()
    }

    @Test fun categoryWithoutChildrenKeepsDateGroupedTransactions() {
        show(transport)
        awaitText("1 transaction")
        compose.onNodeWithText("Sub-category breakdown").assertDoesNotExist()
        compose.onNodeWithText("Parking", substring = true).assertIsDisplayed()
        capture("category-report-no-subcategories.png")
    }

    @Test fun emptyPeriodHasActionsAndPreviousPeriodRestoresTheReport() {
        var added = false
        show(shop, december.plusMonths(1), onAdd = { added = true })
        awaitText("No transactions in January 2027")
        compose.onNodeWithText("Sub-category breakdown").assertDoesNotExist()
        capture("category-report-empty.png")
        compose.onNodeWithText("Add expense").performClick()
        compose.runOnIdle { assertEquals(true, added) }
        compose.onNodeWithText("View December 2026").performClick()
        awaitText("Sub-category breakdown")
    }

    private fun list() = compose.onNode(hasScrollAction())

    private fun scrollTo(label: String, substring: Boolean = false) =
        compose.onNodeWithText(label, substring = substring).also {
            list().performScrollToNode(hasText(label, substring = substring))
        }

    private fun awaitText(label: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(label)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun show(
        category: Category,
        month: LocalDate = december,
        onOpen: (String) -> Unit = {},
        onOpenItem: (String, String) -> Unit = { _, _ -> },
        onAdd: () -> Unit = {}
    ) {
        assertEquals("com.lieumanh.fintracking.instrumented", compose.activity.packageName)
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = "EN", theme = "LIGHT")) {
                    TransactionsScreen(listOf(wallet), listOf(shop, kids, pets, home, transport), rows,
                        null, "SYMBOL", false, {}, {}, onOpen,
                        history = ReportHistory(CalendarPeriod.MONTH.containing(month), LedgerType.EXPENSE,
                            category.id, CalendarPeriod.MONTH),
                        onBack = {}, onOpenOrderItem = onOpenItem, onAddReportExpense = onAdd)
                }
            }
        }
    }

    private fun expense(id: String, category: Category, amount: Long, note: String, day: Int): Transaction {
        val time = december.withDayOfMonth(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return Transaction(id, LedgerType.EXPENSE, amount, wallet.id, null, category.id, note, time, time, time)
    }

    private fun capture(name: String) {
        val output = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        val directory = File(output)
        check(directory.isDirectory || directory.mkdirs())
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, name).outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }
}
