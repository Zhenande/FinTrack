package com.lieumanh.fintracking.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (column in listOf("categoryId", "categoryName", "groupId", "groupName", "nature", "recurrence", "intent")) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN insight_$column TEXT")
        }
        db.execSQL("""
            UPDATE transactions SET insight_categoryId = categoryId,
                insight_categoryName = (SELECT name FROM categories WHERE id = transactions.categoryId)
            WHERE type = 'EXPENSE'
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE financial_groups (
                id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, position INTEGER NOT NULL, archived INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE expense_category_policy (
                categoryId TEXT NOT NULL PRIMARY KEY, nature TEXT, groupId TEXT,
                FOREIGN KEY(categoryId) REFERENCES categories(id) ON DELETE CASCADE,
                FOREIGN KEY(groupId) REFERENCES financial_groups(id) ON DELETE RESTRICT
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX index_expense_category_policy_groupId ON expense_category_policy(groupId)")
        db.execSQL("""
            CREATE TABLE budget_rules (
                categoryId TEXT NOT NULL, month TEXT NOT NULL, kind TEXT NOT NULL, categoryName TEXT NOT NULL,
                amount INTEGER, PRIMARY KEY(categoryId, month, kind)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE monthly_insight_reviews (
                month TEXT NOT NULL PRIMARY KEY, notes TEXT NOT NULL, exceptions TEXT NOT NULL, confirmation TEXT
            )
        """.trimIndent())
        db.execSQL("CREATE TABLE insight_preferences (id INTEGER NOT NULL PRIMARY KEY, smallThreshold INTEGER NOT NULL)")
    }
}
