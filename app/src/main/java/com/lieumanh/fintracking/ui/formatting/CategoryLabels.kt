package com.lieumanh.fintracking.ui.formatting

import androidx.compose.runtime.Composable
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.ui.theme.LocalLanguage

private val systemNames = mapOf(
        "food" to ("Food and drinks" to "Ăn uống"),
        "groceries" to ("Groceries" to "Tạp hóa"),
        "transport" to ("Transportation" to "Đi lại"),
        "shopping" to ("Shopping" to "Mua sắm"),
        "housing" to ("Housing" to "Nhà ở"),
        "utilities" to ("Utilities" to "Hóa đơn"),
        "health" to ("Healthcare" to "Sức khỏe"),
        "family" to ("Family" to "Gia đình"),
        "entertainment" to ("Entertainment" to "Giải trí"),
        "education" to ("Education" to "Giáo dục"),
        "pets" to ("Pets" to "Thú cưng"),
        "other_expense" to ("Other expenses" to "Chi khác"),
        "salary" to ("Salary" to "Lương"),
        "bonus" to ("Bonus" to "Thưởng"),
        "interest" to ("Interest" to "Lãi"),
        "gifts" to ("Gifts" to "Quà tặng"),
        "other_income" to ("Other income" to "Thu khác")
    )

fun categoryDisplayName(category: Category?, language: String): String {
    if (category == null) return if (language == "VI") "Chuyển tiền" else "Transfer"
    val names = systemNames
    val label = category.systemKey?.let { names[it] }
    return if (label == null) category.name else if (language == "VI") label.second else label.first
}

@Composable
fun categoryName(category: Category?): String =
    categoryDisplayName(category, LocalLanguage.current)

