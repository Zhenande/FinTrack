package com.lieumanh.fintracking

import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CategorySetup
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.ui.categories.CategoriesScreen
import com.lieumanh.fintracking.ui.categories.CategoryForm
import com.lieumanh.fintracking.ui.theme.FinTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryManagementUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun holdingAndDraggingACategoryCommitsOneMoveOnDrop() {
        val food = category("Food", 0)
        val travel = category("Travel", 1)
        val moves = mutableListOf<Pair<String, String>>()
        val edited = mutableListOf<String>()
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = "EN")) {
                    CategoriesScreen(
                        categories = listOf(food, travel),
                        archived = false,
                        onAdd = {}, onEdit = { edited += it }, onUpdate = {}, onMove = { _, _ -> },
                        transactions = emptyList(),
                        setup = CategorySetup.EMPTY,
                        onSetup = {},
                        onReorder = { id, target -> moves += id to target },
                        onDelete = { _, _, _, _, _ -> },
                        onBack = {}
                    )
                }
            }
        }
        val source = compose.onNodeWithText(travel.name)
        val delta = compose.onNodeWithText(food.name).fetchSemanticsNode().boundsInRoot.center.y -
            source.fetchSemanticsNode().boundsInRoot.center.y
        source.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(750)
        source.performTouchInput { moveBy(Offset(0f, delta)) }
        compose.runOnIdle { assertEquals(emptyList<Pair<String, String>>(), moves) }
        source.performTouchInput { up() }
        compose.runOnIdle {
            assertEquals(listOf(travel.id to food.id), moves)
            assertEquals(emptyList<String>(), edited)
        }
        compose.onNodeWithContentDescription("Edit Travel").performClick()
        compose.onNodeWithContentDescription("Actions for Travel").performClick()
        compose.onNodeWithText("Edit").assertIsDisplayed().performClick()
        compose.onNodeWithText("Edit").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(travel.id, travel.id), edited) }
    }

    @Test fun categoryEditorPreviewsAndSubmitsTheSelectedDetails() {
        val food = category("Food", 0)
        var saved: Category? = null
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = "EN")) {
                    CategoryForm(
                        existing = null,
                        initialType = LedgerType.EXPENSE,
                        categories = listOf(food),
                        onSave = { value, _ -> saved = value },
                        onBack = {}
                    )
                }
            }
        }

        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Enter a category name.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Category name").performTextInput("Coffee")

        compose.onNodeWithContentDescription("Parent category (optional)").performScrollTo().performClick()
        compose.onNodeWithText("Food").performClick()
        compose.onNodeWithText("Subcategory of Food").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Shopping cart").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Crimson").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle {
            assertEquals("Coffee", saved?.name)
            assertEquals(LedgerType.EXPENSE, saved?.type)
            assertEquals(food.id, saved?.parentId)
            assertEquals("cart", saved?.icon)
            assertEquals(0xFFBA1A1AL, saved?.color)
        }
    }

    private fun category(name: String, order: Int) = Category(
        id = name.lowercase(), name = name, type = LedgerType.EXPENSE, parentId = null,
        icon = "cart", color = 0xFF219653, sortOrder = order, isArchived = false,
        systemKey = null, createdAt = 1, updatedAt = 1
    )
}
