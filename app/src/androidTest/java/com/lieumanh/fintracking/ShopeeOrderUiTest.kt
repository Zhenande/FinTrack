package com.lieumanh.fintracking

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.SHOPEE_CATEGORY_KEY
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.theme.FinTheme
import com.lieumanh.fintracking.ui.transactions.TransactionForm
import com.lieumanh.fintracking.ui.transactions.TransactionsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ShopeeOrderUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val wallet = Wallet("cash", "Cash", "CASH", "cash", 0, 0, null, true, 0, false, 1, 1)
    private val shopee = Category("shop", "Shopee", "EXPENSE", null, "bag", 0xFFF15B39, 0, false,
        SHOPEE_CATEGORY_KEY, 1, 1)
    private val children = shopee.copy(id = "kids", name = "Children", parentId = shopee.id,
        icon = "family", systemKey = null)
    private val pets = children.copy(id = "pets", name = "Pets", icon = "pet", sortOrder = 1)
    private val ordinary = shopee.copy(id = "other", name = "Other", systemKey = null)
    private val now = System.currentTimeMillis()
    private val payment = Transaction("pay", LedgerType.EXPENSE, 700_000, wallet.id, null, shopee.id,
        "December orders", now, now, now, combinedOrder = CombinedOrder(listOf(
            ShopeeOrderItem("diapers", 350_000, children.id, "Baby diapers", ""),
            ShopeeOrderItem("food", 200_000, pets.id, "Aquarium food", "")
        )))

    @Test fun addExpenseKeepsSubcategoriesInTheirOwnPicker() {
        var saved: Transaction? = null
        showForm(null, onSave = { saved = it })
        val categoryTrigger = compose.onNodeWithText("Select category")
        categoryTrigger.performScrollTo().performClick()
        compose.onNodeWithText("Children").assertDoesNotExist()
        compose.onNodeWithText("Pets").assertDoesNotExist()
        compose.onNodeWithText("Other").performScrollTo().assertIsDisplayed()
        val shopeeOption = compose.onNodeWithText("Supports combined orders")
        shopeeOption.performScrollTo().assertIsDisplayed()
        assertTrue(shopeeOption.getUnclippedBoundsInRoot().top >= categoryTrigger.getUnclippedBoundsInRoot().bottom)
        shopeeOption.performClick()

        compose.onNodeWithText("Category").performScrollTo().performClick()
        compose.onNode(hasText("Shopee") and isSelected()).performScrollTo().assertIsDisplayed()
        capture("add-transaction-category-dropdown.png")
        compose.onNodeWithText("From wallet").performScrollTo().performClick()
        shopeeOption.assertDoesNotExist()
        compose.onNode(hasText("Cash") and isSelected()).performScrollTo().performClick()

        compose.onNodeWithText("Sub-category").performScrollTo().performClick()
        compose.onNodeWithText("Other").assertDoesNotExist()
        compose.onNodeWithText("Pets").performScrollTo().performClick()
        compose.onNodeWithText("Shopee").assertExists()
        compose.onNodeWithText("Pets").assertExists()

        compose.onNodeWithContentDescription("Amount").performScrollTo().performClick()
        compose.onNodeWithText("7").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle {
            assertEquals(pets.id, saved?.categoryId)
            assertNull(saved?.combinedOrder)
        }
    }

    @Test fun addExpenseDefaultsToRegularAndSavesPendingPayment() {
        var saved: Transaction? = null
        showForm(null, shopee.id, onSave = { saved = it })
        compose.onNodeWithText("Allocation summary").assertDoesNotExist()
        listOf("7", "00", "00", "0").forEach { compose.onNodeWithText(it).performClick() }
        compose.onNodeWithText("Sub-category").performScrollTo().assertIsDisplayed()
        compose.onNode(isToggleable()).performScrollTo().performClick()
        compose.onNodeWithText("Sub-category").assertDoesNotExist()
        compose.onNodeWithText("Allocation summary").performScrollTo().assertIsDisplayed()
        capture("shopee-add-expense.png")
        compose.onNodeWithText("Save & allocate later").performClick()
        compose.runOnIdle {
            assertEquals(700_000L, saved?.amount)
            assertNotNull(saved?.combinedOrder)
            assertEquals(0, saved?.combinedOrder?.items?.size)
        }
    }

    @Test fun partialEditorRequiresConfirmationAndShowsDedicatedItemScreen() {
        var saved: Transaction? = null
        showForm(payment, onRemove = { saved = it })
        compose.onNodeWithText("Partially allocated").performScrollTo().assertIsDisplayed()
        capture("shopee-edit-expense.png")
        compose.onNodeWithText("Add order item").performScrollTo().performClick()
        compose.onNodeWithText("Use remaining amount").assertIsDisplayed().performClick()
        capture("shopee-add-order-item.png")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNode(isToggleable()).performScrollTo().performClick()
        compose.onNodeWithText("Remove order allocations?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Partially allocated").performScrollTo().assertIsDisplayed()
        compose.onNode(isToggleable()).performScrollTo().performClick()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Save changes").performClick()
        compose.runOnIdle {
            assertEquals(700_000L, saved?.amount)
            assertNull(saved?.combinedOrder)
        }
    }

    @Test fun expandableHistoryAndQueueOpenTheExpectedOrder() {
        var opened: String? = null
        val complete = payment.copy(id = "paid", amount = 550_000)
        val pending = payment.copy(id = "pending", amount = 450_000, combinedOrder = CombinedOrder())
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = "EN", theme = "LIGHT")) {
                    TransactionsScreen(listOf(wallet), listOf(shopee, children, pets), listOf(complete, pending),
                        wallet.id, "SYMBOL", false, {}, {}, { opened = it },
                        onOpenOrder = { opened = it }, onOpenOrderItem = { parent, item -> opened = parent + "/" + item })
                }
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Pending allocation (1)")).fetchSemanticsNodes().isNotEmpty()
        }
        val parent = compose.onNodeWithText("2 orders")
        val firstItem = compose.onNodeWithText("Baby diapers")
        val lastItem = compose.onNodeWithText("Aquarium food")
        parent.assertIsDisplayed()
        compose.onNodeWithText("Cash • Combined order", substring = true).assertIsDisplayed()
        firstItem.assertDoesNotExist()
        compose.onNodeWithContentDescription("Expand order items").performClick()
        firstItem.assertIsDisplayed()
        lastItem.assertIsDisplayed()
        val parentBounds = parent.getUnclippedBoundsInRoot()
        val firstBounds = firstItem.getUnclippedBoundsInRoot()
        val lastBounds = lastItem.getUnclippedBoundsInRoot()
        assertEquals(parentBounds.left, firstBounds.left)
        assertEquals(parentBounds.right, firstBounds.right)
        assertEquals(parentBounds.bottom, firstBounds.top)
        assertEquals(firstBounds.bottom, lastBounds.top)
        capture("shopee-expanded-transactions.png")
        compose.runOnIdle { assertNull(opened) }
        firstItem.performClick()
        compose.runOnIdle { assertEquals("paid/diapers", opened) }
        compose.onNodeWithContentDescription("Collapse order items").performClick()
        firstItem.assertDoesNotExist()
        lastItem.assertDoesNotExist()
        compose.onNodeWithText("Pending allocation (1)").performClick()
        compose.onNodeWithText("Current wallet and period").assertIsDisplayed()
        capture("shopee-allocation-queue.png")
        compose.onNodeWithText("Shopee").performClick()
        compose.runOnIdle { assertEquals("pending", opened) }
    }

    private fun showForm(
        existing: Transaction?, addedCategory: String? = null,
        onSave: (Transaction) -> Unit = {}, onRemove: (Transaction) -> Unit = {}
    ) {
        assertEquals("com.lieumanh.fintracking.instrumented", compose.activity.packageName)
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = "EN", theme = "LIGHT")) {
                    TransactionForm(existing, false, listOf(wallet), listOf(shopee, children, pets, ordinary),
                        wallet.id, { row, _ -> onSave(row) }, {}, {}, "SYMBOL",
                        addedCategoryId = addedCategory, onSaveRemovingAllocations = { row, _ -> onRemove(row) })
                }
            }
        }
    }

    private fun capture(name: String) {
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val outputDir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
        if (outputDir != null && (outputDir.isDirectory || outputDir.mkdirs())) {
            File(outputDir, name).outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } else {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            val (read, write) = automation.executeShellCommandRw("cat > /data/local/tmp/" + name)
            ParcelFileDescriptor.AutoCloseOutputStream(write).use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            ParcelFileDescriptor.AutoCloseInputStream(read).use { it.readBytes() }
        }
    }
}
